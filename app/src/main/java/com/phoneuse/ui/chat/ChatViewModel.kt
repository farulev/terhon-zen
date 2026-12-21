package com.phoneuse.ui.chat

import com.phoneuse.app.AgentRunner
import com.phoneuse.app.ChatCard
import com.phoneuse.app.Source
import com.phoneuse.chat.Attachment
import com.phoneuse.chat.ChatMessage
import com.phoneuse.chat.ChatRepository
import com.phoneuse.chat.Conversation
import com.phoneuse.chat.MessageRole
import com.phoneuse.chat.StepLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the chat screen needs from [AgentRunner]; tests use a fake. */
interface ChatRunner {
    val running: StateFlow<Boolean>
    val activeConversation: StateFlow<Long?>
    val streamingText: StateFlow<String>
    val liveSteps: StateFlow<List<StepLog>>
    val card: StateFlow<ChatCard?>

    /** Web searches of the current run so far. */
    val liveSearches: StateFlow<Int> get() = NO_SEARCHES

    /**
     * Returns true when a run started. A null [conversationId] makes the runner create one. [fromCard] marks text
     * sent by a result-card button, which never authorizes a send by itself and never carries [attachments].
     */
    fun send(
        conversationId: Long?,
        text: String,
        fromCard: Boolean = false,
        attachments: List<Attachment> = emptyList(),
    ): Boolean
    fun steer(text: String): Boolean
    fun stop()
    fun endChatSession(conversationId: Long?) {}

    /** Stops the run and returns once it has fully ended (its last writes done). */
    suspend fun stopAndWait() = stop()
    fun answer(cardId: Long, text: String): Boolean
}

private val NO_SEARCHES: StateFlow<Int> = MutableStateFlow(0)

internal class AttachmentDraft {
    val files = MutableStateFlow<List<Attachment>>(emptyList())
    val room: Int get() = Attachment.MAX_PER_MESSAGE - files.value.size
}

fun AgentRunner.asChatRunner(): ChatRunner {
    val runner = this
    return object : ChatRunner {
        override val running = runner.running
        override val activeConversation = runner.activeConversation
        override val streamingText = runner.streamingText
        override val liveSteps = runner.liveSteps
        override val liveSearches = runner.liveSearches
        override val card = runner.chatGate.card
        override fun send(conversationId: Long?, text: String, fromCard: Boolean, attachments: List<Attachment>) =
            (if (fromCard) Source.CARD else Source.APP).let { source -> runner.send(conversationId, text, source, source.allowed(attachments)) }
        override fun steer(text: String) = runner.steer(text)
        override fun stop() = runner.stop()
        override fun endChatSession(conversationId: Long?) = runner.endChatSession(conversationId)
        override suspend fun stopAndWait() = runner.stopAndWait()
        override fun answer(cardId: Long, text: String) = runner.chatGate.answer(cardId, text)
    }
}

/**
 * State of the chat screen: the conversation list, the shown conversation and its messages.
 * A plain class kept by the activity's composition; [scope] bounds its collectors.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repo: ChatRepository,
    private val runner: ChatRunner,
    private val scope: CoroutineScope,
    private val onTypedAsk: (text: String, conversationId: Long) -> Unit = { _, _ -> },
    /** Conversations the user deleted (their asks.json entries go too). */
    private val onDeleted: (Set<Long>) -> Unit = {},
    private val onDraftMoved: (from: Long?, to: Long) -> Unit = { _, _ -> },
) {
    private val _current = MutableStateFlow<Long?>(null)

    /** The shown conversation; null is a new, not yet created chat (the home screen). */
    val current: StateFlow<Long?> = _current.asStateFlow()

    val conversations: StateFlow<List<Conversation>> =
        repo.conversations().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val messages: StateFlow<List<ChatMessage>> = _current
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.messages(id) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val running: StateFlow<Boolean> get() = runner.running
    val activeConversation: StateFlow<Long?> get() = runner.activeConversation
    val streamingText: StateFlow<String> get() = runner.streamingText
    val liveSteps: StateFlow<List<StepLog>> get() = runner.liveSteps
    val liveSearches: StateFlow<Int> get() = runner.liveSearches
    val card: StateFlow<ChatCard?> get() = runner.card

    /**
     * True while a run of the shown conversation has not stored its reply yet, i.e. the in-progress
     * answer should be drawn. The runner keeps running briefly after saving the reply; that tail is excluded.
     */
    val live: StateFlow<Boolean> =
        combine(runner.running, runner.activeConversation, _current, messages) { running, active, current, msgs ->
            running && current != null && active == current && msgs.lastOrNull()?.role == MessageRole.USER
        }.stateIn(scope, SharingStarted.Eagerly, false)

    private val attachmentDrafts = mutableMapOf<Long?, AttachmentDraft>()

    private fun draftFor(id: Long?) = attachmentDrafts.getOrPut(id, ::AttachmentDraft)

    /** Attachments of the visible draft. Reads during Send use its exact owner even before the UI redraws. */
    val pending = current.flatMapLatest { draftFor(it).files }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** An import holds this draft through navigation and through assignment of a new conversation ID. */
    internal fun attachmentDraft(): AttachmentDraft = draftFor(_current.value)

    internal fun attachTo(draft: AttachmentDraft, list: List<Attachment>): List<Attachment> {
        if (draft !in attachmentDrafts.values) return list // The conversation was deleted while importing.
        val room = draft.room
        draft.files.value += list.take(room)
        return list.drop(room)
    }

    fun attach(list: List<Attachment>): List<Attachment> = attachTo(attachmentDraft(), list)

    fun detach(attachment: Attachment) {
        attachmentDraft().files.value -= attachment
    }

    /** Set when a send started a new conversation; the screen follows it once the runner has created it. */
    private val following = MutableStateFlow(false)
    @Volatile private var staleActive: Long? = null

    /**
     * What the user typed to start the new conversation being followed; handed to [onTypedAsk] with its id once the
     * runner has created it. Card prompts never set it.
     */
    @Volatile private var typedAsk: String? = null

    /** Set while a run is seen running, so its end (and only its end) clears [following]. */
    @Volatile private var sawRunning = false

    /**
     * The conversation a run was sent to from here. When it was gone by then, the runner moves the run to a new
     * conversation; the screen goes along.
     */
    @Volatile private var sentTo: Long? = null

    /**
     * Whether the in-progress run belongs to the shown conversation: it runs there, or this screen is the
     * new chat that started it and its conversation does not exist yet. Stop and steering apply only then.
     */
    val runningHere: StateFlow<Boolean> =
        combine(runner.running, runner.activeConversation, _current, following) { running, active, current, follow ->
            isHere(running, active, current, follow)
        }.stateIn(scope, SharingStarted.Eagerly, false)

    private fun isHere(running: Boolean, active: Long?, current: Long?, follow: Boolean) =
        running && (if (current == null) follow else active == current)

    /**
     * The question card of the run shown here, or null; a card of another conversation's run (or a routine's) is
     * never drawn here or answered from this composer: the "working in another chat" banner leads to it.
     */
    val cardHere: StateFlow<ChatCard?> =
        combine(runner.card, _current) { card, current -> card?.takeIf { it.belongsTo(current) } }
            .stateIn(scope, SharingStarted.Eagerly, null)

    /** Whether the screen is following a new conversation it started (kept across activity recreation). */
    val followingNew: StateFlow<Boolean> = following.asStateFlow()

    /** The run's conversation when [followingNew] was set: not the one to follow. */
    val followStale: Long? get() = staleActive

    /** Only a send from the new-chat composer transfers its draft when the run gets a conversation. */
    var moveDraftOnFollow = false
        private set

    /**
     * Back after activity recreation while a new chat was being followed: follow it again, so its run stays
     * "here" (Stop and steering) and the screen opens its conversation once the runner has created it.
     */
    fun resumeFollowing(stale: Long?, moveDraft: Boolean = false) {
        if (_current.value != null) return
        staleActive = stale
        moveDraftOnFollow = moveDraft
        following.value = true
        follow(runner.activeConversation.value)
        if (!runner.running.value) following.value = false
    }

    init {
        // The shown conversation was deleted (retention, another screen, a restored id that is gone): back to the
        // new chat, never a screen whose messages can no longer be stored.
        scope.launch {
            combine(repo.conversations(), _current) { list, shown -> shown?.takeIf { s -> list.none { it.id == s } } }
                .collect { gone ->
                    if (gone == null || runner.activeConversation.value == gone) return@collect
                    // A run sent from here moves to a new conversation by itself (see [moved]).
                    if (sentTo == gone && runner.running.value) return@collect
                    if (_current.value == gone) newChat()
                }
        }
        scope.launch {
            runner.activeConversation.collect { id ->
                follow(id)
                moved(id)
            }
        }
        scope.launch {
            runner.running.collect { running ->
                if (running) {
                    sawRunning = true
                } else if (sawRunning) {
                    sawRunning = false
                    follow(runner.activeConversation.value)
                    // A run that ended without creating a conversation must not leave a stale follow behind.
                    following.value = false
                    typedAsk = null
                    sentTo = null
                }
            }
        }
    }

    private fun moved(active: Long?) {
        val from = sentTo ?: return
        if (active == null || active == from) return
        sentTo = null
        if (_current.value == from) {
            moveDraft(from, active)
            _current.value = active
        }
    }

    private fun moveDraft(from: Long?, to: Long) {
        attachmentDrafts.remove(from)?.let { attachmentDrafts[to] = it }
        onDraftMoved(from, to)
    }

    private fun follow(active: Long?) {
        if (!following.value || active == null || active == staleActive) return
        following.value = false
        typedAsk?.let { text ->
            typedAsk = null
            onTypedAsk(text, active)
        }
        if (_current.value == null) {
            if (moveDraftOnFollow) {
                moveDraft(null, active)
                sentTo = active // The initial id can still be replaced while storing the first message.
            }
            _current.value = active
        }
    }

    /**
     * Text from the composer: answers an open question card, steers a running agent, or starts a run in
     * the shown conversation (a new one when none is shown). Returns false when nothing took the text,
     * so the composer can keep it. With [pending] attachments only a new run takes it (they are sent with it).
     */
    private val _desktopSession = MutableStateFlow(org.json.JSONObject())
    val desktopSession: StateFlow<org.json.JSONObject> = _desktopSession.asStateFlow()
    private val _desktopBusy = MutableStateFlow(false)
    val desktopBusy: StateFlow<Boolean> = _desktopBusy.asStateFlow()
    private var desktopPoll: kotlinx.coroutines.Job? = null
    private var desktopEndpoint: String? = null
    private var desktopOwner: Long? = null
    private val desktopMutex = kotlinx.coroutines.sync.Mutex()
    private fun desktopPrefs(c:android.content.Context)=c.getSharedPreferences("terhon_brain_session",android.content.Context.MODE_PRIVATE)
    private suspend fun desktopRequest(c:android.content.Context,action:String,extra:org.json.JSONObject=org.json.JSONObject()):org.json.JSONObject =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){
            val cfg=CommanderConnection.config(c)?:error("Pair Commander in the side menu first.")
            val ep=desktopEndpoint?:CommanderConnection.reachableEndpoint(cfg)
            try{CommanderConnection.request(ep,cfg.token,"/session",extra.put("action",action)).also{desktopEndpoint=ep}}
            catch(e:Exception){desktopEndpoint=null;throw e}
        }
    private suspend fun syncDesktop(c:android.content.Context,cid:Long,s:org.json.JSONObject){
        _desktopSession.value=s
        val id=s.optString("id")
        if(id.isBlank()||id=="null")return
        val prefs=desktopPrefs(c)
        val owner=prefs.getLong("owner_"+id,-1)
        if(owner!=cid)return
        val entries=s.optJSONArray("history")
        val existing=repo.messages(cid).first().map{it.text}.toMutableSet()
        if(entries!=null)for(i in 0 until entries.length()){
            val e=entries.getJSONObject(i)
            val key=e.optString("at")+" | "+e.optString("tool")
            val marker="Commander | "+key+"\n"
            val result=marker+e.optString("result")
            if(result !in existing){
                repo.addMessage(cid,if(e.optString("tool")=="user_instruction")MessageRole.USER else MessageRole.ASSISTANT,result,thirdParty=e.optString("tool")!="user_instruction")
                existing.add(result)
            }
        }
        if(s.optString("status") in setOf("completed","paused","blocked","stopped")){
            val text="Terhon Commander | "+id.take(8)+" | "+s.optInt("step")+" | "+s.optString("status")+"\n"+s.optString("message")
            if(text !in existing)repo.addMessage(cid,MessageRole.ASSISTANT,text)
        }
    }
    private fun watchDesktop(c:android.content.Context,cid:Long){
        desktopPoll?.cancel()
        desktopOwner=cid
        desktopPoll=scope.launch{
            while(true){
                kotlinx.coroutines.delay(1800)
                if(_desktopBusy.value)continue
                try{
                    desktopMutex.lock()
                    try{syncDesktop(c,cid,desktopRequest(c,"status"))}finally{desktopMutex.unlock()}
                }catch(e:kotlinx.coroutines.CancellationException){throw e}
                catch(e:Exception){_desktopSession.value=org.json.JSONObject().put("status","disconnected").put("message",e.message)}
            }
        }
    }
    fun desktopIsOwner(c:android.content.Context,cid:Long?):Boolean=
        cid!=null&&(desktopOwner==cid||desktopPrefs(c).getLong("last_owner",-1)==cid)
    fun restoreDesktop(c:android.content.Context,cid:Long?){
        if(cid==null||!desktopIsOwner(c,cid))return
        if(desktopOwner!=cid||desktopPoll?.isActive!=true)watchDesktop(c.applicationContext,cid)
    }
    fun useDesktop(context:android.content.Context,text:String,auto:Boolean=true):Boolean {
        val goal=text.trim().replace(Regex("""^@terhoncommander(?:\s+|$)""",RegexOption.IGNORE_CASE),"").trim()
        if(goal.isBlank()||_desktopBusy.value||runner.running.value||runner.card.value!=null||attachmentDraft().files.value.isNotEmpty())return false
        _desktopBusy.value=true
        val c=context.applicationContext
        val target=_current.value
        scope.launch{
            try{
                desktopMutex.lock()
                try{
                    val previous=desktopRequest(c,"status")
                    val existingId=previous.optString("id")
                    val oldOwner=desktopPrefs(c).getLong("owner_"+existingId,-1)
                    if(previous.optString("status")=="running"||previous.optBoolean("busy"))error("Commander is running. Pause it before adding a new instruction.")
                    val cid=target?:repo.createConversation(goal.take(60))
                    val continuing=oldOwner==cid&&previous.optString("status") in setOf("paused","blocked")
                    val next=if(continuing)desktopRequest(c,"continue",org.json.JSONObject().put("instruction",goal))
                        else desktopRequest(c,"start",org.json.JSONObject().put("goal",goal).put("auto",auto))
                    val id=next.optString("id")
                    check(id.isNotBlank()&&id!="null")
                    desktopPrefs(c).edit().putLong("owner_"+id,cid).putLong("last_owner",cid).apply()
                    if(target==null&&_current.value==null)select(cid)
                    if(!continuing)repo.addMessage(cid,MessageRole.USER,"@terhoncommander "+goal)
                    syncDesktop(c,cid,next)
                    watchDesktop(c,cid)
                }finally{desktopMutex.unlock()}
            }catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(e:Exception){_desktopSession.value=org.json.JSONObject().put("status","error").put("message",e.message);android.widget.Toast.makeText(c,e.message?:"Commander unavailable",android.widget.Toast.LENGTH_LONG).show()}
            finally{_desktopBusy.value=false}
        }
        return true
    }
    fun desktopControl(context:android.content.Context,action:String,enabled:Boolean?=null){
        if(_desktopBusy.value)return
        val cid=_current.value?:return
        val c=context.applicationContext
        if(!desktopIsOwner(c,cid))return
        _desktopBusy.value=true
        scope.launch{
            try{
                desktopMutex.lock()
                try{
                    val cur=desktopRequest(c,"status")
                    if(desktopPrefs(c).getLong("owner_"+cur.optString("id"),-1)!=cid)error("This conversation does not own the active Commander session.")
                    val args=org.json.JSONObject()
                    if(enabled!=null)args.put("enabled",enabled)
                    syncDesktop(c,cid,desktopRequest(c,action,args))
                    watchDesktop(c,cid)
                }finally{desktopMutex.unlock()}
            }catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(e:Exception){_desktopSession.value=org.json.JSONObject().put("status","error").put("message",e.message)}
            finally{_desktopBusy.value=false}
        }
    }

    fun generateImage(context:android.content.Context,text:String):Boolean {
        if(runner.running.value||runner.card.value!=null||attachmentDraft().files.value.isNotEmpty()||text.length !in 1..600)return false
        val target=_current.value
        val app=context.applicationContext
        val id=java.util.UUID.randomUUID().toString().replace("-","")
        scope.launch{
            try{
                val cid=target ?: repo.createConversation(text.take(60))
                if(target==null&&_current.value==null)select(cid)
                repo.addMessage(cid,MessageRole.USER,text)
                com.phoneuse.organism.GeneratedImages.saveRequest(app,id,text)
                repo.addMessage(cid,MessageRole.ASSISTANT,com.phoneuse.organism.GeneratedImages.PREFIX+id)
            }catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(e:Exception){android.widget.Toast.makeText(app,"Image request not confirmed. Check connection.",android.widget.Toast.LENGTH_LONG).show()}
        }
        return true
    }

    fun send(text: String): Boolean {
        val t = text.trim()
        val draft = attachmentDraft().files
        val files = draft.value
        if (t.isEmpty() && files.isEmpty()) return false
        val open = runner.card.value
        if (files.isNotEmpty() && (open != null || runner.running.value)) return false
        return when {
            // Only a question of the run shown here; elsewhere the text is a steer or stays in the composer.
            open is ChatCard.Ask && open.belongsTo(_current.value) -> runner.answer(open.id, t)
            // Only the run shown here can be steered; text typed elsewhere stays in the composer.
            runner.running.value -> {
                val here = isHere(true, runner.activeConversation.value, _current.value, following.value)
                here && runner.steer(t)
            }
            else -> {
                val ctx = appContext
                if (ctx != null && files.isEmpty() && routerActive(ctx)) routeSend(ctx, t) else directSend(t, draft)
            }
        }
    }

    // ---------------- alpha115: one chat through the Terhon intent router ----------------
    /** Set by the chat screen: true on the main (Brain) chat, where every message goes through the router. */
    @Volatile var routerMode: Boolean = false
    @Volatile var appContext: android.content.Context? = null
    fun routerActive(c: android.content.Context) = routerMode && com.phoneuse.router.RouterStore.enabled(c)

    /** Routes [raw] through the router (VPS, else the PC copy); when neither answers, the old chat path takes it. */
    private fun routeSend(c: android.content.Context, raw: String): Boolean {
        val text = com.phoneuse.router.RouterHub.stripPrefix(raw)
        if (text.isBlank()) return false
        val target = _current.value
        scope.launch {
            val waiting = target?.let { com.phoneuse.router.RouterStore.awaitingInput(c, it) }
            if (waiting != null && target != null) {
                repo.addMessage(target, MessageRole.USER, text)
                com.phoneuse.router.RouterHub.answer(c, waiting.id, text)
                return@launch
            }
            val sub = com.phoneuse.router.RouterHub.submit(c, text)
            if (sub == null) {
                android.widget.Toast.makeText(c, "Роутер недоступен, отвечаю обычным чатом", android.widget.Toast.LENGTH_SHORT).show()
                if (!runner.running.value && runner.card.value == null) directSend(raw, draftFor(_current.value).files)
                return@launch
            }
            val cid = target ?: repo.createConversation(text.take(60))
            if (target == null && _current.value == null) select(cid)
            repo.addMessage(cid, MessageRole.USER, text)
            repo.addMessage(cid, MessageRole.ASSISTANT, com.phoneuse.router.RouterStore.marker(sub.second))
            com.phoneuse.router.RouterHub.start(c, com.phoneuse.router.RTask(sub.second, sub.first, cid, text))
        }
        return true
    }

    /** Long-press on Send: the router stores the item and runs it at [atMillis], even with the phone off. */
    fun scheduleSend(c: android.content.Context, raw: String, atMillis: Long): Boolean {
        val text = com.phoneuse.router.RouterHub.stripPrefix(raw)
        if (text.isBlank()) return false
        val target = _current.value
        scope.launch {
            val item = com.phoneuse.router.RouterHub.schedule(c, text, atMillis, target)
            if (item == null) {
                android.widget.Toast.makeText(c, "Роутер недоступен, запланировать не получилось", android.widget.Toast.LENGTH_LONG).show()
                return@launch
            }
            val cid = target ?: repo.createConversation(text.take(60))
            com.phoneuse.router.RouterStore.setOrigin(c, item.getString("id"), cid)
            if (target == null && _current.value == null) select(cid)
            repo.addMessage(cid, MessageRole.USER, text)
            repo.addMessage(cid, MessageRole.ASSISTANT, "Запланировано на " + com.phoneuse.router.formatWhen(item.getLong("at") * 1000) + ". Результат придёт в этот чат.")
        }
        return true
    }

    private fun directSend(t: String, draft: MutableStateFlow<List<Attachment>>): Boolean {
        val files = draft.value
        return run {
            run {
                val target = _current.value
                if (target == null) {
                    staleActive = runner.activeConversation.value
                    moveDraftOnFollow = true
                    following.value = true
                    typedAsk = t.takeIf { it.isNotEmpty() }
                }
                if (target != null) sentTo = target
                runner.send(target, t, attachments = files).also { started ->
                    if (started) {
                        draft.value -= files.toSet()
                    } else {
                        sentTo = null
                        following.value = false
                        typedAsk = null
                    }
                }
            }
        }
    }

    /**
     * A result-card button's text, sent as the next message of the shown conversation and marked as card-originated.
     * Refused (false) while any run is going: it must not become a steering instruction.
     */
    fun sendCardPrompt(text: String): Boolean {
        val target = _current.value ?: return false
        if (runner.running.value || runner.card.value != null) return false
        return runner.send(target, text, fromCard = true)
    }

    /**
     * A prompt from a screen outside the chat (알림 요약's buttons), started as a new conversation and marked as
     * card-originated like [sendCardPrompt]. Refused (false) while any run is going.
     */
    fun startCardPrompt(text: String): Boolean {
        if (runner.running.value || runner.card.value != null) return false
        _current.value = null
        staleActive = runner.activeConversation.value
        moveDraftOnFollow = false
        following.value = true
        typedAsk = null
        return runner.send(null, text, fromCard = true).also { started -> if (!started) following.value = false }
    }

    /**
     * The user's own sentence from a screen outside the chat (the routines screen), started as a new conversation:
     * typed, not card-originated, and without the composer's attachments. Refused (false) while a run is going or a
     * question card is open, so it never becomes that card's answer or a steering instruction.
     */
    fun startTyped(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty() || runner.running.value || runner.card.value != null) return false
        _current.value = null
        staleActive = runner.activeConversation.value
        moveDraftOnFollow = false
        following.value = true
        typedAsk = null
        return runner.send(null, t).also { started -> if (!started) following.value = false }
    }

    fun answer(cardId: Long, text: String) = runner.answer(cardId, text)

    fun stop() = runner.stop()

    fun newChat() {
        runner.endChatSession(_current.value)
        following.value = false
        typedAsk = null
        sentTo = null
        _current.value = null
    }

    fun select(id: Long) {
        following.value = false
        typedAsk = null
        sentTo = null
        _current.value = id
    }

    /** Deletes a conversation; a run inside it is stopped, and the screen falls back to a new chat. */
    fun delete(id: Long) {
        if (runner.running.value && runner.activeConversation.value == id) runner.stop()
        if (_current.value == id) newChat()
        attachmentDrafts.remove(id)
        scope.launch {
            repo.delete(id)
            onDeleted(setOf(id))
        }
    }

    fun deleteAll() {
        newChat()
        attachmentDrafts.values.forEach { it.files.value = emptyList() }
        attachmentDrafts.keys.removeAll { it != null }
        scope.launch {
            // The run ends (and makes its last writes) before anything is deleted.
            if (runner.running.value) runner.stopAndWait()
            val ids = repo.conversations().first().map { it.id }
            for (id in ids) repo.delete(id)
            if (ids.isNotEmpty()) onDeleted(ids.toSet())
        }
    }
}
