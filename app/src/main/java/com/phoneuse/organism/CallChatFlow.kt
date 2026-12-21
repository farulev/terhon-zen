package com.phoneuse.organism

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.phoneuse.chat.ChatRepository
import com.phoneuse.chat.MessageRole
import com.phoneuse.i18n.Lang
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

/**
 * alpha122: "Make a call" as a dialogue in the chat, no modal.
 * The agent asks "Кому звоним?", the user answers with a number or a contact name, and the app opens the system
 * call. Before the call the agent explains that it cannot speak inside a cellular call on the same phone and asks to
 * open Terhon on another phone or the laptop (voice mode) and put the call on speaker. An optional "скажи ..." part
 * is shown as a short script for the agent on the speaker side. The old Samsung Text Call dialog stays in the code
 * but is dormant (LEGACY_TEXT_CALL_DIALOG = false).
 */
object CallChatFlow {
    const val LEGACY_TEXT_CALL_DIALOG = false

    private enum class Stage { IDLE, RECIPIENT, CHOICE, CONFIRM }
    private data class Candidate(val name: String, val number: String)
    private data class Target(val name: String?, val number: String)

    @Volatile private var stage = Stage.IDLE
    @Volatile private var conv: Long? = null
    @Volatile private var ru = true
    private var choices: List<Candidate> = emptyList()
    private var target: Target? = null
    private var script: String? = null
    @Volatile private var contactsAsked = false

    /** Number to dial once the CALL_PHONE permission answer arrives. */
    val pendingDial = MutableStateFlow<String?>(null)

    val active: Boolean get() = stage != Stage.IDLE

    private fun t(r: String, e: String) = if (ru) r else e

    private fun detectRu(c: Context, text: String) =
        Lang.tag == "ru" || text.any { it in '\u0400'..'\u04FF' } ||
            (Lang.tag == "en" && c.resources.configuration.locales[0].language == "ru")

    // ---------------- parsing ----------------
    private val opts = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    private val startRx = Regex(
        "^(?:(?:пожалуйста|плиз|please|можешь|можете|can you|could you|давай|нужно|надо)[,\\s]+)*" +
            "(?:позвони(?:ть)?|набери|набрать|сделай звонок|звонок|make a call|place a call|call)(?![\\p{L}])[\\s,:]*(.*)$", opts)
    private val scriptRx = Regex(
        "\\s*(?:,|\\.|;)?\\s*(?:и\\s+)?(?:скажи(?:те)?(?:\\s+(?:ему|ей|им))?|передай|and\\s+say|and\\s+tell(?:\\s+(?:him|her|them))?|say)\\s*[:,]?\\s*(.+)$", opts)
    private val cancelRx = Regex("^(?:отмена|отмени|отменить|не надо|не нужно|стоп|cancel|stop|never mind|nevermind)[.!]?$", opts)
    private val yesRx = Regex("^(?:да|ага|давай|звони|позвони|ок|окей|хорошо|yes|yep|ok|okay|call|go)[.!]?$", opts)
    private val noRx = Regex("^(?:нет|не тот|другой|no|nope|wrong)[.!]?$", opts)

    fun isStart(text: String): Boolean {
        val s = text.trim()
        if (s.length !in 3..400) return false
        return startRx.matches(s)
    }

    private fun splitScript(s: String): Pair<String, String?> {
        val m = scriptRx.find(s) ?: return s.trim() to null
        val head = s.substring(0, m.range.first).trim()
        if (head.isBlank()) return s.trim() to null
        return head to m.groupValues[1].trim().trimEnd('.').ifBlank { null }
    }

    private fun cleanName(s: String) = s.replace(Regex("^(?:на\\s+номер|по\\s+номеру|номер|to|number)\\s+", RegexOption.IGNORE_CASE), "")
        .trim().trim(',', '.', ':', '!', '?').trim()

    fun normalizeNumber(raw: String): String? {
        val n = raw.replace(Regex("[^0-9+]"), "").let { if (it.startsWith("+")) "+" + it.drop(1).replace("+", "") else it.replace("+", "") }
        return n.takeIf { Regex("^\\+?[0-9]{3,15}$").matches(it) }
    }

    private fun looksLikeNumber(s: String) = s.isNotBlank() && s.all { it.isDigit() || it in "+()- ." } && s.count { it.isDigit() } >= 3

    // ---------------- dialogue ----------------
    private suspend fun say(repo: ChatRepository, cid: Long, text: String) { repo.addMessage(cid, MessageRole.ASSISTANT, text) }

    private fun reset() { stage = Stage.IDLE; conv = null; choices = emptyList(); target = null; script = null }

    /** The Make a call button or a typed "позвони" / "call". Adds the question to the chat. */
    suspend fun start(c: Context, repo: ChatRepository, cid: Long?, userText: String?): Long {
        ru = detectRu(c, userText.orEmpty())
        val id = cid ?: repo.createConversation(t("Звонок", "Call"))
        conv = id
        stage = Stage.RECIPIENT; choices = emptyList(); target = null; script = null
        if (!userText.isNullOrBlank()) repo.addMessage(id, MessageRole.USER, userText.trim())
        val rest = userText?.let { startRx.matchEntire(it.trim())?.groupValues?.get(1) }.orEmpty()
        if (rest.isNotBlank()) { handleRecipient(c, repo, id, rest); return id }
        say(repo, id, t("Кому звоним? Напишите имя контакта или номер телефона.", "Who are we calling? Type a contact name or a phone number."))
        return id
    }

    /** Returns true when [text] was consumed by the call dialogue. */
    suspend fun onUserText(c: Context, repo: ChatRepository, current: Long?, text: String): Boolean {
        val s = text.trim()
        if (s.isEmpty()) return false
        if (stage == Stage.IDLE || conv == null) {
            if (!isStart(s)) return false
            start(c, repo, current, s)
            return true
        }
        val id = conv!!
        repo.addMessage(id, MessageRole.USER, s)
        if (cancelRx.matches(s)) {
            say(repo, id, t("Хорошо, звонить не буду.", "Okay, I won't call."))
            reset(); return true
        }
        if (isStart(s)) { start(c, repo, id, null); return true }
        when (stage) {
            Stage.RECIPIENT -> handleRecipient(c, repo, id, s)
            Stage.CHOICE -> handleChoice(c, repo, id, s)
            Stage.CONFIRM -> handleConfirm(c, repo, id, s)
            Stage.IDLE -> {}
        }
        return true
    }

    private suspend fun handleRecipient(c: Context, repo: ChatRepository, id: Long, raw: String) {
        val (head, sc) = splitScript(raw)
        if (sc != null) script = sc
        val who = cleanName(head)
        if (looksLikeNumber(who)) {
            val n = normalizeNumber(who)
            if (n == null) { say(repo, id, t("Не разобрал номер. Напишите его ещё раз, пожалуйста.", "I couldn't read that number. Please type it again.")); return }
            ready(c, repo, id, Target(null, n)); return
        }
        val granted = ContextCompat.checkSelfPermission(c, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            contactsAsked = true
            say(repo, id, t("Чтобы найти «$who» в контактах, нужен доступ к контактам. Если доступа нет, просто напишите номер телефона.",
                "To find \"$who\" in your contacts I need contacts access. If there is none, just type the phone number."))
            return
        }
        val found = lookup(c, who)
        when {
            found.isEmpty() -> say(repo, id, t("Не нашёл «$who» в контактах. Напишите номер телефона или другое имя.", "I couldn't find \"$who\" in your contacts. Type the phone number or another name."))
            found.size == 1 -> ready(c, repo, id, Target(found[0].name, found[0].number))
            else -> {
                choices = found.take(8); stage = Stage.CHOICE
                val list = choices.mapIndexed { i, x -> "${i + 1}. ${x.name}, ${x.number}" }.joinToString("\n")
                say(repo, id, t("Нашёл несколько вариантов:\n$list\nКому звоним? Ответьте номером строки или именем.", "I found several matches:\n$list\nWho are we calling? Reply with the line number or the name."))
            }
        }
    }

    private suspend fun handleChoice(c: Context, repo: ChatRepository, id: Long, s: String) {
        val (head, sc) = splitScript(s)
        if (sc != null) script = sc
        val idx = head.trim().trimEnd('.', ')').toIntOrNull()
        if (idx != null && idx in 1..choices.size) { val x = choices[idx - 1]; ready(c, repo, id, Target(x.name, x.number)); return }
        if (looksLikeNumber(head)) { handleRecipient(c, repo, id, s); return }
        val q = head.trim().lowercase(Locale.ROOT)
        val m = choices.filter { it.name.lowercase(Locale.ROOT).contains(q) || q.contains(it.name.lowercase(Locale.ROOT)) }
        if (m.size == 1) { ready(c, repo, id, Target(m[0].name, m[0].number)); return }
        say(repo, id, t("Не понял, какой вариант. Ответьте номером строки, например 1.", "I didn't get which one. Reply with the line number, for example 1."))
    }

    private suspend fun handleConfirm(c: Context, repo: ChatRepository, id: Long, s: String) {
        val tg = target
        if (tg == null) { stage = Stage.RECIPIENT; handleRecipient(c, repo, id, s); return }
        if (yesRx.matches(s)) { place(c, repo, id, tg); return }
        if (noRx.matches(s)) { stage = Stage.RECIPIENT; target = null; say(repo, id, t("Кому звоним тогда?", "Who should I call instead?")); return }
        stage = Stage.RECIPIENT
        handleRecipient(c, repo, id, s)
    }

    private fun lookup(c: Context, name: String): List<Candidate> {
        val out = LinkedHashMap<String, Candidate>()
        try {
            val uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(name))
            c.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { cur ->
                while (cur.moveToNext() && out.size < 20) {
                    val n = cur.getString(0).orEmpty(); val p = cur.getString(1).orEmpty()
                    val norm = normalizeNumber(p) ?: continue
                    out.putIfAbsent(n.lowercase(Locale.ROOT) + "|" + norm.filter { it.isDigit() }.takeLast(10), Candidate(n.ifBlank { p }, p))
                }
            }
        } catch (_: Exception) {}
        return out.values.toList()
    }

    private fun isEmergency(c: Context, n: String): Boolean = try {
        Build.VERSION.SDK_INT >= 29 && c.getSystemService(TelephonyManager::class.java)?.isEmergencyNumber(n) == true
    } catch (_: Exception) { false }

    private suspend fun ready(c: Context, repo: ChatRepository, id: Long, tg: Target) {
        if (isEmergency(c, tg.number)) {
            say(repo, id, t("Для экстренных вызовов используйте приложение Телефон.", "For emergency calls please use the Phone app."))
            reset(); return
        }
        target = tg
        val label = if (tg.name != null) "${tg.name} (${tg.number})" else tg.number
        val digits = tg.number.filter { it.isDigit() }.length
        if (digits < 7) {
            stage = Stage.CONFIRM
            say(repo, id, t("Номер $label короткий. Звоним на него? Ответьте «да» или напишите другой номер.", "The number $label is short. Call it? Reply \"yes\" or type another number."))
            return
        }
        place(c, repo, id, tg)
    }

    private suspend fun place(c: Context, repo: ChatRepository, id: Long, tg: Target) {
        val label = if (tg.name != null) "${tg.name} (${tg.number})" else tg.number
        val sb = StringBuilder()
        sb.append(t("Звоню: $label.", "Calling: $label."))
        sb.append("\n\n")
        sb.append(t(
            "Сам я не могу говорить внутри обычного звонка на этом же телефоне. Откройте Terhon на другом телефоне или ноутбуке, включите на этом телефоне громкую связь и запустите там голосовой режим (кнопка голосового режима в чате). Агент там будет слушать разговор и отвечать.",
            "I can't speak inside a regular phone call on this same phone. Open Terhon on another phone or on the laptop, turn on speakerphone here and start voice mode there (the voice mode button in the chat). The agent there will listen to the conversation and answer."))
        script?.let { sb.append("\n\n").append(t("📝 Что сказать (для агента на громкой связи):\n«$it»", "📝 What to say (for the speaker-side agent):\n\"$it\"")) }
        say(repo, id, sb.toString())
        reset()
        pendingDial.value = tg.number
    }

    fun dialIntent(c: Context, number: String, direct: Boolean): Intent =
        Intent(if (direct) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
            .also { if (c !is Activity) it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    fun canCallDirectly(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    /** Places the call with ACTION_CALL when allowed, otherwise opens the dialer with the number (ACTION_DIAL). */
    fun dial(c: Context, number: String) {
        val direct = canCallDirectly(c)
        try { c.startActivity(dialIntent(c, number, direct)) }
        catch (_: Exception) { try { c.startActivity(dialIntent(c, number, false)) } catch (_: Exception) {} }
    }

    fun needsContactsPrompt(c: Context) = contactsAsked.also { contactsAsked = false } &&
        ContextCompat.checkSelfPermission(c, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED
}
