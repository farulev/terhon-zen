package com.phoneuse.ui.chat

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown

import androidx.compose.ui.input.pointer.pointerInput

import com.phoneuse.i18n.tr
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.withFrameNanos
import com.phoneuse.chat.MessageRole
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import com.phoneuse.app.ChatCard
import com.phoneuse.chat.Attachment
import com.phoneuse.files.AttachmentStore
import com.phoneuse.phone.NotificationStore
import com.phoneuse.proactive.ProactiveSystem
import com.phoneuse.today.TodayLoader
import com.phoneuse.today.TodaySummary
import com.phoneuse.today.TodayTile
import com.phoneuse.ui.home.runNudgeAction
import com.phoneuse.ui.theme.FastTag
import com.phoneuse.ui.theme.IconBtn
import com.phoneuse.ui.theme.PuIcons
import com.phoneuse.ui.theme.pu
import com.phoneuse.ui.fold.FoldLayoutPolicy

/** Where the chat pane sits in the fold layouts (FoldLayoutPolicy). */
enum class ChatPaneLayout {
    NORMAL,

    /** Beside the unfolded result pane: the pane's card is not repeated in the conversation. */
    BESIDE_RESULT,

    /** A small window beside the app being operated (board UnfoldedSplit): progress header and the current request only. */
    PROGRESS,
}

/**
 * The chat screen: top bar (☰, model chip, 새 대화), the home screen or the conversation,
 * a question card when the agent asks, and the composer. Lays itself out above the keyboard.
 * The composer draft ([input]) is owned by the caller so it survives moving between layouts (fold/unfold).
 */
@Composable
fun ChatScreen(
    vm: ChatViewModel,
    current: Long?,
    attach: AttachActions,
    model: String,
    fast: Boolean,
    showMenuButton: Boolean,
    onMenu: () -> Unit,
    onModelChip: () -> Unit,
    input: TextFieldValue,
    onInput: (TextFieldValue) -> Unit,
    onAppendSpeech: (String) -> Unit,
    modifier: Modifier = Modifier,
    memoryIds: Set<Long>? = null,
    onForgetMemory: (Long) -> Unit = {},
    memoryTexts: Set<String>? = null,
    onRestoreMemory: (com.phoneuse.chat.ForgottenMemory) -> Unit = {},
    onOpenMemory: () -> Unit = {},
    layout: ChatPaneLayout = ChatPaneLayout.NORMAL,
    /** Board Digest, from the home notification tile. */
    onOpenDigest: () -> Unit = {},
    /** Scroll position and attach sheet; held by the caller so they survive flex mode, where no chat is drawn. */
    paneState: ChatPaneState = remember { ChatPaneState() },
) {
    val c = pu
    val messages by vm.messages.collectAsState()
    val conversations by vm.conversations.collectAsState()
    val live by vm.live.collectAsState()
    val running by vm.running.collectAsState()
    val runningHere by vm.runningHere.collectAsState()
    val active by vm.activeConversation.collectAsState()
    val streaming by vm.streamingText.collectAsState()
    val liveSteps by vm.liveSteps.collectAsState()
    val liveSearches by vm.liveSearches.collectAsState()
    // Only the card of the run shown here; another chat's question shows as the banner below.
    val card by vm.cardHere.collectAsState()
    val anyCard by vm.card.collectAsState()
    val pending by vm.pending.collectAsState()

    val context = LocalContext.current
    val modePrefs = remember(context) { context.getSharedPreferences("terhon_ui_mode", android.content.Context.MODE_PRIVATE) }
    var mode by remember { mutableStateOf(modePrefs.getString("mode",if(modePrefs.getBoolean("agent",true))"agent" else "chat").let{if(it in setOf("chat","agent","bot"))it!! else "agent"}) }
    val agentMode=mode=="agent"
    val botMode=mode=="bot"
    var botActive by remember { mutableStateOf(false) }
    var integrationProvider by remember { mutableStateOf<String?>(null) }
    val botSession by com.phoneuse.organism.BotConnection.session.collectAsState()
    var voiceOpen by remember { mutableStateOf(false) }
    var voiceCamera by remember { mutableStateOf(false) }
    val themeMode by com.phoneuse.app.AppGraph.settings.themeMode.collectAsState(com.phoneuse.app.ThemeMode.SYSTEM)
    var chatConversation by remember { mutableStateOf<Long?>(null) }
    var agentConversation by remember { mutableStateOf<Long?>(null) }
    var swarmMode by remember { mutableStateOf(mode=="bot") }
    fun switchMode(next:String) {
        if(next!="bot")swarmMode=false
        if(next==mode) return
        if(mode=="agent")agentConversation=current else if(mode=="chat")chatConversation=current
        mode=next
        modePrefs.edit().putString("mode",next).apply()
        val target=when(next){"agent"->agentConversation;"chat"->chatConversation;else->null}
        if(target==null)vm.newChat() else vm.select(target)
    }
    var desktopMode by remember { mutableStateOf(false) }
    val desktopSession by vm.desktopSession.collectAsState()
    val desktopBusy by vm.desktopBusy.collectAsState()
    LaunchedEffect(current){desktopMode=vm.desktopIsOwner(context,current);vm.restoreDesktop(context,current)}
    var commanderOpen by remember { mutableStateOf(false) }
    var schedulePickerOpen by remember { mutableStateOf(false) }
    var schedulesOpen by remember { mutableStateOf(false) }
    val routerPaired by com.phoneuse.router.RouterStore.pairedFlow.collectAsState()
    var integrationsOpen by remember { mutableStateOf(false) }
    var terrariumOpen by remember { mutableStateOf(false) }
    var agentCallOpen by remember { mutableStateOf(false) }
    val navRequest by TerhonNav.request.collectAsState()
    LaunchedEffect(navRequest){
        val next=navRequest ?: return@LaunchedEffect
        TerhonNav.consume()
        if(next.startsWith("commander_session:")){switchMode("chat");desktopMode=true;val t=next.removePrefix("commander_session:");onInput(TextFieldValue(t,TextRange(t.length)));return@LaunchedEffect}
        when(next){
            "commander_session"->{switchMode("chat");desktopMode=true;onInput(TextFieldValue("@terhoncommander ",TextRange(17)))}
            "commander"->commanderOpen=true
            "integrations"->integrationsOpen=true
            "terrarium"->terrariumOpen=true
            "home"->{integrationProvider=null;switchMode("chat");vm.newChat()}
            "agent","bot"->{integrationProvider=null;swarmMode=false;switchMode(next)}
        }
    }
    val scope = rememberCoroutineScope()
    val store = remember { AttachmentStore(context) }
    var attachOpen by paneState::attachOpen
    val focus = remember { FocusRequester() }
    var focusRequest by remember { mutableStateOf(0) }
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) runCatching { focus.requestFocus() }
    }

    var actionDraft by remember { mutableStateOf<WelcomeAction?>(null) }
    var actionTarget by remember { mutableStateOf<Long?>(null) }
    // alpha122: Make a call is an in-chat dialogue (CallChatFlow), no modal.
    val callFlow = com.phoneuse.organism.CallChatFlow
    val callRepo = com.phoneuse.app.AppGraph.chats
    val contactsLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    val callPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { _ ->
        callFlow.pendingDial.value?.let { n -> callFlow.pendingDial.value = null; callFlow.dial(context, n) }
    }
    val pendingDial by callFlow.pendingDial.collectAsState()
    LaunchedEffect(pendingDial) {
        val n = pendingDial ?: return@LaunchedEffect
        if (callFlow.canCallDirectly(context)) { callFlow.pendingDial.value = null; callFlow.dial(context, n) }
        else callPermLauncher.launch(android.Manifest.permission.CALL_PHONE)
    }
    fun askContactsIfNeeded() {
        if (callFlow.needsContactsPrompt(context)) contactsLauncher.launch(android.Manifest.permission.READ_CONTACTS)
    }
    fun startCallChat() {
        scope.launch {
            val id = callFlow.start(context, callRepo, current, null)
            if (current == null) vm.select(id)
            focusRequest++
        }
    }

    fun chooseAction(action:WelcomeAction){
        if(running||card!=null||pending.isNotEmpty())return
        integrationProvider=null
        if(action==WelcomeAction.DESKTOP){desktopMode=true;switchMode("chat");onInput(TextFieldValue(action.prompt,TextRange(action.prompt.length)));return}
        if(action==WelcomeAction.CALL){
            if(!com.phoneuse.organism.CallChatFlow.LEGACY_TEXT_CALL_DIALOG){ startCallChat(); return }
            swarmMode=false
            switchMode("agent")
            agentCallOpen=true
            return
        }
        actionTarget=when(action.mode){
            mode->current
            "chat"->chatConversation
            "agent"->agentConversation
            else->null
        }
        actionDraft=action
        swarmMode=action.mode=="bot"
        switchMode(action.mode)
    }
    LaunchedEffect(actionDraft,mode,current){
        val action=actionDraft ?: return@LaunchedEffect
        if(action.mode==mode&&mode!="bot"&&current==actionTarget){
            val text=action.prompt
            onInput(TextFieldValue(text,TextRange(text.length)))
            actionDraft=null
        }
    }

    val home = current == null && messages.isEmpty()
    val listState = paneState.listState(current)
    // Newest content is item 0 of the reversed list. The list keeps its position by item key, so a new
    // message would land below the screen: follow new messages and the start/end of a live answer.
    // Only for a change: coming back from flex mode keeps the position the user scrolled to.
    val followKey = Triple(current, messages.lastOrNull()?.id, live)
    val reveal = paneState.reveal
    LaunchedEffect(followKey, reveal) {
        if (paneState.follow.shouldFollow(followKey) && !home) listState.animateScrollToItem(0)
        // Opened from a result notification: once that conversation's answer is here, show it from its start.
        val newest = messages.lastOrNull()
        if (reveal != null && reveal == current && !live && newest?.conversationId == reveal && newest.role == MessageRole.ASSISTANT) {
            paneState.reveal = null
            withFrameNanos { }
            revealNewestStart(listState)
        }
    }

    fun submit() {
        val t = input.text
        if (pending.isEmpty() && t.isNotBlank() && (callFlow.active || callFlow.isStart(t)) && !desktopMode) {
            onInput(TextFieldValue(""))
            scope.launch {
                callFlow.onUserText(context, callRepo, current, t)
                askContactsIfNeeded()
            }
            return
        }
        if(desktopMode||Regex("""^@terhoncommander(?:\s|$)""",RegexOption.IGNORE_CASE).containsMatchIn(t.trim())){desktopMode=true;if(t.trim().equals("@terhoncommander",true)){onInput(TextFieldValue("@terhoncommander ",TextRange(17)));return};if(vm.useDesktop(context,t)){onInput(TextFieldValue(""));attachOpen=false};return}
        if (t.isBlank() && pending.isEmpty()) return
        if(!running && card==null && pending.isEmpty() && !vm.routerActive(context) && com.phoneuse.organism.GeneratedImages.isRequest(t)){
            if(vm.generateImage(context,t.trim())){onInput(TextFieldValue(""));attachOpen=false}
            return
        }
        when {
            (if (runningHere || card != null) vm.send(t) else if(agentMode && running && pending.isEmpty() && t.isNotBlank()) {
                // Keep the new text in the composer until the old run ends.
                false
            } else if(agentMode && pending.isNotEmpty()){
                Toast.makeText(context,"Switch to Chat to discuss attachments.",Toast.LENGTH_SHORT).show()
                false
            } else vm.send(com.phoneuse.organism.AgentFirst.routed(if(t.isBlank() && pending.isNotEmpty()) "Describe the attachment." else t,agentMode))) -> {
                onInput(TextFieldValue(""))
                attachOpen = false
            }
            pending.isNotEmpty() && (running || card != null) ->
                Toast.makeText(context, tr("You can send photos and files when the current task finishes", "사진과 파일은 지금 작업이 끝나면 보낼 수 있어요"), Toast.LENGTH_SHORT).show()
            runningHere -> Toast.makeText(context, tr("Your instruction is still here. Try Send again when the task finishes.", "지시가 입력창에 남아 있어요. 작업이 끝나면 다시 보내 주세요."), Toast.LENGTH_SHORT).show()
            running -> Toast.makeText(context, tr("You can send when the task in the other chat finishes", "다른 대화의 작업이 끝나면 보낼 수 있어요"), Toast.LENGTH_SHORT).show()
        }
    }

    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current)>0
    val progress = layout == ChatPaneLayout.PROGRESS
    // alpha113: the ambience player is app-scoped (MainActivity root); the chat only reports its state.
    val routerOn = mode=="chat" && !desktopMode && routerPaired && com.phoneuse.router.RouterStore.enabled(context)
    androidx.compose.runtime.SideEffect{ vm.routerMode = mode=="chat" && !desktopMode; vm.appContext = context.applicationContext }
    LaunchedEffect(routerPaired){
        com.phoneuse.router.RouterStore.load(context)
        if(!routerPaired) return@LaunchedEffect
        com.phoneuse.router.RouterHub.resumeAll(context)
        com.phoneuse.router.RouterHub.ensureWorker(context)
        while(true){
            try{ com.phoneuse.router.RouterHub.pollFired(context, com.phoneuse.app.AppGraph.chats) }
            catch(e:kotlinx.coroutines.CancellationException){throw e} catch(e:Exception){}
            kotlinx.coroutines.delay(20_000)
        }
    }
    androidx.compose.runtime.SideEffect{
        com.phoneuse.ui.voice.OrganismSound.working.value=running||(botMode&&botActive)
        com.phoneuse.ui.voice.OrganismSound.suppressed.value=progress||voiceOpen
    }
    // alpha117: nature scene + frosted glass on the Brain home (swipe up / down), see SceneBackdrop.kt.
    val sceneOn = com.phoneuse.ui.voice.OrganismSound.scene(context) && mode=="chat" && home && !progress && !botMode && !agentMode
    SceneHost(sceneOn, modifier.fillMaxSize().background(c.bg)) {
    Column(Modifier.fillMaxSize().then(if(!progress) Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)) else Modifier)) {
        if (progress) {
            ProgressHeader(onStop = { vm.stop() })
        } else {
            TopBar(model, fast, showMenuButton, onMenu, onModelChip,
                organismPhase=if(running || (botMode && botActive))"Working" else "Idle",
                onNewChat = {
                    if(botMode)com.phoneuse.organism.BotConnection.newSession(context)
                    vm.newChat()
                    onInput(TextFieldValue(""))
                    attachOpen=false
                },
                onVoice={voiceCamera=false;voiceOpen=true},
                themeMode=themeMode,
                onTheme = { next -> scope.launch { com.phoneuse.app.AppGraph.settings.setThemeMode(next) } }
            )
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=4.dp).glass(RoundedCornerShape(24.dp)),
                horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                val glassy = LocalScene.current != null
                for((id,label) in listOf("chat" to "Brain","agent" to "Organism","bot" to "Swarm")){
                    val active=mode==id
                    androidx.compose.material3.OutlinedButton(
                        onClick={
                            integrationProvider=null;swarmMode=id=="bot";switchMode(id)
                            if(id=="agent")scope.launch{
                                try{
                                    val current=com.phoneuse.organism.MirrorConnection.request(context)
                                    val account=com.phoneuse.organism.TerhonAccount.status.value
                                    val allowed=account.signedIn&&account.accountId!=null&&com.phoneuse.organism.MirrorConsent.account(context)==account.accountId
                                    if(current.optBoolean("enabled")) Unit
                                    else if(allowed)com.phoneuse.organism.MirrorConnection.request(context,"start")
                                    else android.app.AlertDialog.Builder(context)
                                        .setTitle("Connect Organism to laptop?")
                                        .setMessage("Allow the paired laptop to display and control this phone with scrcpy. Stop mirror in Settings at any time.")
                                        .setNegativeButton("Cancel",null)
                                        .setPositiveButton("Connect"){_,_->
                                            scope.launch{
                                                try{
                                                    if(account.signedIn)account.accountId?.let{com.phoneuse.organism.MirrorConsent.allow(context,it)}
                                                    com.phoneuse.organism.MirrorConnection.request(context,"start")
                                                }catch(e:kotlinx.coroutines.CancellationException){throw e}
                                                catch(e:Exception){android.util.Log.w("TerhonMirror","Connection unavailable: "+e.javaClass.simpleName)}
                                            }
                                        }.show()
                                }catch(e:kotlinx.coroutines.CancellationException){throw e}
                                catch(e:Exception){android.util.Log.w("TerhonMirror","Connection unavailable: "+e.javaClass.simpleName)}
                            }
                        },
                        colors=androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            containerColor=if(glassy) {
                                if(active) androidx.compose.ui.graphics.Color(0x40FFFFFF) else androidx.compose.ui.graphics.Color.Transparent
                            } else if(c.dark) {
                                if(active) androidx.compose.ui.graphics.Color(0xFF353535) else androidx.compose.ui.graphics.Color.Transparent
                            } else {
                                if(active) androidx.compose.ui.graphics.Color(0xFFDCDCDC) else androidx.compose.ui.graphics.Color.Transparent
                            },
                            contentColor=if(glassy || c.dark) androidx.compose.ui.graphics.Color.White else if(active) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color(0xFF4A4A4A)),
                        border=null,
                        modifier=Modifier.weight(1f),contentPadding=androidx.compose.foundation.layout.PaddingValues(4.dp)
                    ){Text(label,maxLines=1,fontWeight=if(active)FontWeight.Bold else FontWeight.Normal)}
                }
            }
        }

        if(mode=="chat"&&!progress&&!keyboardVisible){
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp).glass(RoundedCornerShape(22.dp)),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically){
                androidx.compose.material3.OutlinedButton(onClick={desktopMode=true;vm.desktopControl(context,"continue")},enabled=!desktopBusy&&vm.desktopIsOwner(context,current),contentPadding=PaddingValues(horizontal=10.dp)){Text("Continue")}
                androidx.compose.material3.OutlinedButton(onClick={desktopMode=true;vm.desktopControl(context,"auto",!desktopSession.optBoolean("auto",true))},enabled=!desktopBusy&&vm.desktopIsOwner(context,current),contentPadding=PaddingValues(horizontal=8.dp)){Text(if(desktopSession.optBoolean("auto",true))"Auto: On" else "Auto: Off")}
                androidx.compose.material3.TextButton(onClick={vm.desktopControl(context,"pause")},enabled=!desktopBusy&&vm.desktopIsOwner(context,current),contentPadding=PaddingValues(horizontal=4.dp)){Text("Pause")}
                androidx.compose.material3.TextButton(onClick={vm.desktopControl(context,"stop");desktopMode=false},enabled=!desktopBusy&&vm.desktopIsOwner(context,current),contentPadding=PaddingValues(horizontal=4.dp)){Text("Stop")}
            }
            if(desktopMode){Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){Text("Desktop | "+desktopSession.optString("status","ready"),modifier=Modifier.weight(1f),fontSize=12.sp,color=c.text2,maxLines=1,overflow=TextOverflow.Ellipsis);androidx.compose.material3.TextButton(onClick={desktopMode=false},contentPadding=PaddingValues(horizontal=4.dp,vertical=0.dp)){Text("Normal chat",fontSize=12.sp)}}}
        }
        if(agentMode&&!progress){
            androidx.compose.material3.OutlinedButton(
                onClick={voiceCamera=true;voiceOpen=true},
                modifier=Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp),
            ){Text("Camera + Voice")}
        }
        if(botMode && !progress){
            androidx.compose.runtime.key(botSession){com.phoneuse.organism.BotPanel(Modifier.weight(1f),onVoiceConversation={},onActivityChanged={botActive=it},integrationProvider=integrationProvider,onCloseIntegration={integrationProvider=null},swarmMode=swarmMode,onWelcomeAction={chooseAction(it)},initialPrompt=actionDraft?.takeIf{it.mode=="bot"}?.prompt,onPromptConsumed={actionDraft=null})}
        } else {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (home && agentMode) {
                // Agent is a task conversation, not a technical dashboard.
                // Keep the content area empty until a task is submitted.
                // alpha113: the Organism tab shows the organism's live state and real functions.
                Column(Modifier.align(Alignment.TopCenter).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    WelcomeHero(Modifier)
                    com.phoneuse.organism.OrganismHomeCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            } else if (home) {
                val notifications = remember { NotificationStore.get(context) }
                val notificationVersion by notifications.changes.collectAsState()
                // Board Main "오늘 챙길 것": read again whenever a notification arrives or the home is shown.
                // A burst of notifications reads once: each arrival restarts this, and only the first read is
                // immediate (the loader queries SMS, the calendar and the notification store).
                val tilesLoaded = remember { booleanArrayOf(false) }
                val tiles by produceState(emptyList<TodayTile>(), notificationVersion) {
                    if (tilesLoaded[0]) kotlinx.coroutines.delay(TILES_DEBOUNCE_MS)
                    tilesLoaded[0] = true
                    value = try {
                        val now = ZonedDateTime.now()
                        TodaySummary.build(now, TodayLoader.load(context, now))
                    } catch (e: Exception) {
                        emptyList()
                    }
                }
                val proactive = remember { ProactiveSystem.get(context) }
                val nudgeLog by proactive.log.entries.collectAsState()
                HomeContent(
                    latest = null,
                    agentMode = agentMode,
                    onQuickAction = { qa ->
                        onInput(TextFieldValue(qa.prompt, TextRange(qa.prompt.length)))
                        focusRequest++
                    },
                    onContinue = { vm.select(it) },
                    modifier = Modifier.fillMaxSize(),
                    tiles = tiles,
                    tileActions = TodayTileActions(
                        onParcel = {
                            onInput(TextFieldValue(TodaySummary.PARCEL_PROMPT, TextRange(TodaySummary.PARCEL_PROMPT.length)))
                            focusRequest++
                        },
                        onDigest = onOpenDigest,
                        // The event by its time only (its title may come from someone else's invitation).
                        onEvent = { item ->
                            if (!vm.startCardPrompt(tr("Show my ${item.time} event today as a card", "오늘 ${item.time} 일정 카드로 보여줘"))) {
                                Toast.makeText(context, tr("You can do that when the current task finishes", "지금 작업이 끝나면 할 수 있어요"), Toast.LENGTH_SHORT).show()
                            }
                        },
                    ),
                    nudgeLog = nudgeLog,
                    onNudgeAction = { sent, action -> runNudgeAction(context, sent.dedupeKey, action) { vm.startCardPrompt(it) } },
                    onNudgeClose = { proactive.ignored(it.dedupeKey) },
                )
                AmbientControls(Modifier.matchParentSize())
            } else {
                MessageList(
                    if (progress) FoldLayoutPolicy.latestExchange(messages) else messages,
                    live, streaming, liveSteps, listState, Modifier.fillMaxSize(),
                    liveSearches = liveSearches,
                    memoryIds = memoryIds,
                    onForgetMemory = onForgetMemory,
                    memoryTexts = memoryTexts,
                    onRestoreMemory = onRestoreMemory,
                    onOpenMemory = onOpenMemory,
                    paneCardKey = if (layout == ChatPaneLayout.BESIDE_RESULT) FoldLayoutPolicy.resultCard(messages)?.key else null,
                    // A card button that needs the agent sends its text as the next message here.
                    onCardPrompt = { text ->
                        if (!agentMode || !vm.sendCardPrompt(text)) Toast.makeText(context, tr("You can do that when the current task finishes", "지금 작업이 끝나면 할 수 있어요"), Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                 .then(if(progress) Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)) else Modifier)
                .padding(start = 12.dp, end = 12.dp, top = if(keyboardVisible) 2.dp else 8.dp, bottom = if(keyboardVisible) 4.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if(keyboardVisible) 2.dp else 10.dp),
        ) {
            AnimatedVisibility(
                visible = card != null,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut() + slideOutVertically { it / 3 },
            ) {
                // Keep showing the last card while it animates out.
                var shown by remember { mutableStateOf<ChatCard?>(null) }
                card?.let { shown = it }
                shown?.let { ChatCardView(it, onAnswer = { id, text -> vm.answer(id, text) }) }
            }
            if (running && !runningHere) {
                OtherRunBanner(asking = anyCard != null && card == null, onShow = { active?.let { vm.select(it) } })
            }
            if (pending.isNotEmpty() || attach.busy()) {
                PendingAttachments(
                    pending,
                    busy = attach.busy(),
                    onRemove = { a ->
                        vm.detach(a)
                        scope.launch { store.discard(listOf(a)) }
                    },
                )
            }
            AnimatedVisibility(
                visible = attachOpen,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut() + slideOutVertically { it / 3 },
            ) {
                AttachSheet(attach)
            }
            if(home&&!keyboardVisible&&!progress&&!running&&card==null&&pending.isEmpty()&&input.text.isBlank()) WelcomeActions(onAction={chooseAction(it)})
            Composer(
                conversationId = current,
                value = input,
                onValueChange = onInput,
                onAppendSpeech = onAppendSpeech,
                placeholder = when {
                    card is ChatCard.Confirm -> tr("Say here if you want it different", "다르게 하려면 여기에 말해요")
                    card is ChatCard.Ask -> tr("You can type another answer", "다른 답을 써도 돼요")
                    progress && runningHere -> tr("Instruct differently", "다르게 지시")
                    runningHere -> tr("You can instruct while I work", "작업 중에도 지시할 수 있어요")
                    attachOpen || pending.isNotEmpty() -> tr("Ask with the photo", "사진과 함께 물어보기")
                    desktopMode -> "Ask Terhon to use your desktop"
                    else -> "Ask anything"
                },
                // Stop and steering belong to the run shown here; another conversation's run has the banner.
                running = runningHere,
                showMic = card !is ChatCard.Confirm,
                onSend = { submit() },
                onStop = { vm.stop() },
                focusRequester = focus,
                attachOpen = attachOpen,
                onAttach = { attachOpen = !attachOpen },
                hasAttachments = pending.isNotEmpty(),
                onVoiceConversation = if(agentMode&&!running&&card==null) {{ if(!com.phoneuse.organism.CallChatFlow.LEGACY_TEXT_CALL_DIALOG) startCallChat() else agentCallOpen=true }} else null,
                onSendLongPress = if(routerOn && !running && card==null) {{
                    if(input.text.isBlank()) Toast.makeText(context, "Сначала напишите сообщение", Toast.LENGTH_SHORT).show()
                    else if(pending.isNotEmpty()) Toast.makeText(context, "Файлы по расписанию пока не отправляются", Toast.LENGTH_SHORT).show()
                    else schedulePickerOpen = true
                }} else null,
                onSchedules = if(routerOn) {{ schedulesOpen = true }} else null,
            )
        }
        }
    }
    }
    if(commanderOpen)CommanderDialog(onClose={commanderOpen=false})
    if(schedulePickerOpen)com.phoneuse.router.SchedulePickerDialog(input.text, onPick={ at ->
        schedulePickerOpen=false
        if(vm.scheduleSend(context, input.text, at)){ onInput(TextFieldValue("")); attachOpen=false }
    }, onDismiss={schedulePickerOpen=false})
    if(schedulesOpen)com.phoneuse.router.SchedulesDialog(onDismiss={schedulesOpen=false})
    if(integrationsOpen)com.phoneuse.organism.IntegrationsDialog(
        onDismiss={integrationsOpen=false},
        onNewChat={integrationsOpen=false;vm.newChat()},
        onSelect={id->integrationsOpen=false;if(id=="terrarium")terrariumOpen=true else {swarmMode=true;integrationProvider=id;switchMode("bot")}}
    )
    if(terrariumOpen)com.phoneuse.organism.TerrariumScreen(onClose={terrariumOpen=false})
    if(agentCallOpen&&com.phoneuse.organism.CallChatFlow.LEGACY_TEXT_CALL_DIALOG)com.phoneuse.ui.voice.CallRequestDialog(onClose={agentCallOpen=false})
    if(voiceOpen) com.phoneuse.ui.voice.VoiceConversation(
        mode=mode,
        startCamera=voiceCamera,
        onTask=if(agentMode || botMode) { task ->
            if(running || card!=null || pending.isNotEmpty())false
            else if(agentMode && com.phoneuse.organism.GeneratedImages.isRequest(task))vm.generateImage(context,task)
            else if(agentMode)vm.send(com.phoneuse.organism.AgentFirst.routed(task,true))
            else{
                scope.launch{
                    try{
                        val id=java.util.UUID.randomUUID().toString().replace("-","")
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){com.phoneuse.organism.BotConnection.addJob(context,id,task)}
                        if(com.phoneuse.organism.TextFailover.pairedAvailable(context))com.phoneuse.organism.BotConnection.submit(context,id)
                        else com.phoneuse.organism.BotConnection.localText(context,id,task,null)
                    }catch(e:kotlinx.coroutines.CancellationException){throw e}
                    catch(e:Exception){Toast.makeText(context,"Bot will retry the saved task",Toast.LENGTH_SHORT).show()}
                }
                true
            }
        } else null,
        onClose={voiceOpen=false}
    )
}

@Composable
private fun TopBar(
    model: String,
    fast: Boolean,
    showMenuButton: Boolean,
    onMenu: () -> Unit,
    onModelChip: () -> Unit,
    onNewChat: () -> Unit,
    organismPhase:String,
    onVoice:()->Unit,
    themeMode: com.phoneuse.app.ThemeMode,
    onTheme: (com.phoneuse.app.ThemeMode) -> Unit,
) {
    val c = pu
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(start = 6.dp, end = 6.dp, top = 8.dp).glass(RoundedCornerShape(24.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showMenuButton) IconBtn(PuIcons.Menu, tr("Conversations", "대화 목록"), onMenu) else Spacer(Modifier.width(44.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Row(
                Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .clickable(role = Role.Button, onClick = onModelChip)
                    .semantics { contentDescription = tr("Model: ${modelDisplayName(model)}${if (fast) ", fast mode" else ""}. Change", "모델: ${modelDisplayName(model)}${if (fast) ", 빠른 모드" else ""}. 바꾸기") }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                com.phoneuse.ui.voice.HeartbeatLogo(organismPhase,modifier=Modifier.size(36.dp))
                Text(
                    modelChipName(model),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (fast) FastTag()
                Icon(PuIcons.ChevronDown, null, tint = c.textSub, modifier = Modifier.size(14.dp))
            }
        }
        androidx.compose.material3.TextButton(
            onClick={onTheme(if(c.dark) com.phoneuse.app.ThemeMode.LIGHT else com.phoneuse.app.ThemeMode.DARK)},
            contentPadding=androidx.compose.foundation.layout.PaddingValues(horizontal=6.dp)
        ){
            Text(if(c.dark)"Dark" else "Light",color=c.text,fontSize=13.sp,maxLines=1)
        }
        TerhonNavIcon("voice","Voice conversation",onVoice)

    }
}

/** Board UnfoldedSplit: "● 다른 앱 조작 중 [■ 중단]" in place of the top bar. */
@Composable
private fun ProgressHeader(onStop: () -> Unit) {
    val c = pu
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(start = 18.dp, end = 12.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.phoneuse.ui.voice.HeartbeatLogo("Working",modifier=Modifier.size(36.dp))
        Spacer(Modifier.width(10.dp))
        Text(tr("Operating another app", "다른 앱 조작 중"), Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text, maxLines = 1)
        Row(
            Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(c.dangerSoft)
                .clickable(role = Role.Button, onClickLabel = tr("Stop task", "작업 중단"), onClick = onStop)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(c.danger))
            Text(tr("Stop", "중단"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.danger)
        }
    }
}

/** Shown when the agent is working in a different conversation than the one on screen. */
@Composable
private fun OtherRunBanner(asking: Boolean, onShow: () -> Unit) {
    val c = pu
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.liveBg)
            .clickable(role = Role.Button, onClick = onShow)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.phoneuse.ui.voice.HeartbeatLogo("Working",modifier=Modifier.size(36.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            if (asking) tr("A question is waiting in another chat", "다른 대화에서 답을 기다리고 있어요") else tr("Working in another chat", "다른 대화에서 작업 중이에요"),
            Modifier.weight(1f),
            fontSize = 13.5.sp,
            color = c.liveText,
        )
        Text(tr("View", "보기"), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = c.liveText)
    }
}

/**
 * Scrolls the reversed message list so the newest item (index 0) shows from its top: an answer taller than the
 * list would otherwise show only its end. A short answer is left where it is.
 */
private suspend fun revealNewestStart(state: LazyListState) {
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == 0 } ?: return
    val viewport = info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding
    if (viewport <= 0 || item.size <= viewport) return
    state.scrollToItem(0, item.size - viewport)
}

/** Notifications arriving within this of each other re-read the home tiles once. */
private const val TILES_DEBOUNCE_MS = 2_000L


/** alpha113: ambient sound on the Brain home only. A glowing orb in the top-left corner (the right edge is where the floating side button sits) plays/pauses; a horizontal
 *  swipe anywhere on the home switches soundscape (the home has no other horizontal gestures; the drawer only
 *  drags when it is already open). The sound name shows briefly on switch. */
@Composable
private fun AmbientControls(modifier: Modifier) {
    val context = LocalContext.current
    val S = com.phoneuse.ui.voice.OrganismSound
    val on = S.enabled(context)
    val scape = S.scape(context)
    var label by remember { mutableStateOf<String?>(null) }
    var labelTick by remember { mutableStateOf(0) }
    LaunchedEffect(labelTick) { if (labelTick > 0) { kotlinx.coroutines.delay(1600); label = null } }
    val threshold = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.toPx() }
    val vThreshold = with(androidx.compose.ui.platform.LocalDensity.current) { 90.dp.toPx() }
    Box(modifier.pointerInput(Unit) {
        // Swipe up: nature scene on; swipe down: back to the dark look. Observed without consuming, so the
        // home content can still scroll.
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            var dx = 0f; var dy = 0f
            while (true) {
                val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                dx = ch.position.x - down.position.x; dy = ch.position.y - down.position.y
                if (!ch.pressed) break
            }
            if (kotlin.math.abs(dy) > vThreshold && kotlin.math.abs(dy) > 2 * kotlin.math.abs(dx)) {
                val up = dy < 0
                if (up != S.scene(context)) {
                    S.setScene(context, up)
                    label = (if (up) S.header(S.scape(context)) else S.loc("Terhon")) + "\n" + S.soundName(S.scape(context)); labelTick++
                }
            }
        }
    }.pointerInput(Unit) {
        var acc = 0f
        detectHorizontalDragGestures(
            onDragStart = { acc = 0f },
            onDragEnd = {
                if (kotlin.math.abs(acc) > threshold) {
                    val next = S.stripStep(S.scape(context), acc < 0)
                    S.setScape(context, next)
                    if (!S.enabled(context)) S.setEnabled(context, true)
                    label = S.header(S.scape(context)) + "\n" + S.soundName(S.scape(context)) + "\n" + S.hint(); labelTick++
                }
            },
        ) { change, dx -> acc += dx; change.consume() }
    }) {
        com.phoneuse.ui.voice.SoundOrb(on, S.title(scape), {
            val v = S.toggle(context)
            label = (if (v) S.loc2("Sound on") else S.loc2("Sound off")) + "\n" + S.title(S.scape(context)); labelTick++
        }, Modifier.align(Alignment.TopStart).padding(top = 4.dp, start = 8.dp))
        val text = label
        androidx.compose.animation.AnimatedVisibility(
            visible = text != null,
            // alpha117: bottom of the home area, so the card never covers "What's next?" (both looks).
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
            enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut(),
        ) {
            val parts = (text ?: "").split("\n")
            Column(
                Modifier.glass(RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
                    .background(androidx.compose.ui.graphics.Color(if (LocalScene.current != null) 0x662A1405 else 0xDD2A1405)).padding(horizontal = 26.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (parts.size > 1) Text(parts[0].uppercase(), color = androidx.compose.ui.graphics.Color(0xFFF69915), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(parts.getOrElse(1) { parts[0] }, color = androidx.compose.ui.graphics.Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                if (parts.size > 2) Text(parts[2], color = androidx.compose.ui.graphics.Color(0xFFBBA894), fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
