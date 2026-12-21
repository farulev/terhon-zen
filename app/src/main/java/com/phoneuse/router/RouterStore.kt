package com.phoneuse.router

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** One router task shown as one assistant bubble in the chat. */
data class RTask(
    val id: String,
    val base: String,
    val cid: Long,
    val text: String,
    val capability: String = "",
    val title: String = "",
    val where: String = "",
    val status: String = "routing",
    val answer: String = "",
    val summary: String = "",
    val progress: String = "",
    val seq: Int = 0,
    val created: Long = System.currentTimeMillis(),
    val scheduled: Boolean = false,
    val notified: Boolean = false,
) {
    val terminal: Boolean get() = status in TERMINAL
    fun json(): JSONObject = JSONObject().put("id", id).put("base", base).put("cid", cid).put("text", text).put("capability", capability)
        .put("title", title).put("where", where).put("status", status).put("answer", answer).put("summary", summary).put("progress", progress)
        .put("seq", seq).put("created", created).put("scheduled", scheduled).put("notified", notified)
    companion object {
        val TERMINAL = setOf("done", "failed", "cancelled", "rejected", "lost")
        fun of(j: JSONObject) = RTask(j.getString("id"), j.getString("base"), j.getLong("cid"), j.optString("text"), j.optString("capability"),
            j.optString("title"), j.optString("where"), j.optString("status", "routing"), j.optString("answer"), j.optString("summary"),
            j.optString("progress"), j.optInt("seq"), j.optLong("created"), j.optBoolean("scheduled"), j.optBoolean("notified"))
    }
}

/**
 * Router pairing (the phone token, sealed with the Android keystore), the per-task state of router bubbles and the
 * delivery bookkeeping of scheduled items. Chat messages only hold [marker]; the bubble draws from [tasks].
 */
object RouterStore {
    const val PREFIX = "\u2063terhon-router:"
    fun marker(taskId: String) = PREFIX + taskId
    fun taskIdOf(text: String): String? = if (text.startsWith(PREFIX)) text.removePrefix(PREFIX).trim().takeIf { it.matches(Regex("[0-9a-f]{12}")) } else null

    private val secret by lazy { KeystoreSecretBox("terhon_router_token_v1") }
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("terhon_router", Context.MODE_PRIVATE)
    private val _tasks = MutableStateFlow<Map<String, RTask>>(emptyMap())
    val tasks: StateFlow<Map<String, RTask>> = _tasks.asStateFlow()
    private val _paired = MutableStateFlow(false)
    val pairedFlow: StateFlow<Boolean> = _paired.asStateFlow()
    @Volatile private var loaded = false

    @Synchronized fun load(c: Context) {
        if (loaded) return
        loaded = true
        val raw = prefs(c).getString("tasks", null)
        val map = LinkedHashMap<String, RTask>()
        if (raw != null) runCatching {
            val j = JSONObject(raw)
            for (k in j.keys()) runCatching { map[k] = RTask.of(j.getJSONObject(k)) }
        }
        _tasks.value = map
        _paired.value = token(c) != null
        RouterEndpoints.token = token(c)
    }

    fun token(c: Context): String? = prefs(c).getString("token", null)?.let { runCatching { secret.open(it) }.getOrNull() }
    fun deviceName(c: Context): String = prefs(c).getString("device", null) ?: ("terhon-" + android.os.Build.MODEL.replace(Regex("\\W"), "").take(20).lowercase())
    fun saveToken(c: Context, token: String, device: String) {
        prefs(c).edit().putString("token", secret.seal(token)).putString("device", device).putLong("paired_at", System.currentTimeMillis()).commit()
        _paired.value = true; RouterEndpoints.token = token; RouterEndpoints.forget()
    }
    fun pairedAt(c: Context): Long = prefs(c).getLong("paired_at", 0)
    fun clear(c: Context) { prefs(c).edit().remove("token").commit(); _paired.value = false; RouterEndpoints.token = null; RouterEndpoints.forget() }
    fun paired(c: Context): Boolean { load(c); return _paired.value }
    fun enabled(c: Context): Boolean = paired(c) && prefs(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, on: Boolean) { prefs(c).edit().putBoolean("enabled", on).apply(); _paired.value = token(c) != null }

    fun task(id: String): RTask? = _tasks.value[id]
    @Synchronized fun put(c: Context, t: RTask) {
        load(c)
        val m = LinkedHashMap(_tasks.value); m.remove(t.id); m[t.id] = t
        while (m.size > 300) m.remove(m.keys.first())
        _tasks.value = m
        val j = JSONObject(); for ((k, v) in m) j.put(k, v.json())
        prefs(c).edit().putString("tasks", j.toString()).apply()
    }
    @Synchronized fun update(c: Context, id: String, f: (RTask) -> RTask): RTask? {
        val cur = task(id) ?: return null
        val next = f(cur); put(c, next); return next
    }
    fun awaitingInput(c: Context, cid: Long): RTask? { load(c); return _tasks.value.values.lastOrNull { it.cid == cid && it.status == "needs_input" } }
    fun unfinished(c: Context): List<RTask> { load(c); return _tasks.value.values.filter { !it.terminal && it.status != "needs_confirmation" && it.status != "needs_input" } }

    fun delivered(c: Context): Set<String> = prefs(c).getStringSet("delivered", emptySet()) ?: emptySet()
    @Synchronized fun markDelivered(c: Context, id: String) {
        val s = delivered(c).toMutableSet(); s.add(id)
        prefs(c).edit().putStringSet("delivered", if (s.size > 500) s.toList().takeLast(400).toSet() else s).apply()
    }
    fun origin(c: Context, scheduleId: String): Long? = prefs(c).getLong("origin_$scheduleId", -1).takeIf { it > 0 }
    fun setOrigin(c: Context, scheduleId: String, cid: Long) { prefs(c).edit().putLong("origin_$scheduleId", cid).apply() }
    fun scheduleConversation(c: Context): Long? = prefs(c).getLong("schedule_cid", -1).takeIf { it > 0 }
    fun setScheduleConversation(c: Context, cid: Long) { prefs(c).edit().putLong("schedule_cid", cid).apply() }

    /** Short Russian label of the mode the router chose. */
    fun modeLabel(cap: String, title: String): String = when (cap) {
        "chat" -> "Чат"
        "swarm_research" -> "Рой"
        "pc_swarm" -> "Рой на ПК"
        "outreach_status" -> "Статус рассылки"
        "crm_due" -> "CRM"
        "organism_state" -> "Организм"
        "messenger_send" -> "Агент мессенджера"
        "outreach_send_due" -> "Отправка рассылки"
        "pc_status" -> "Статус ПК"
        "build_app" -> "Сборка"
        "computer_use" -> "Управление ПК"
        "image_gen" -> "Картинка"
        "music_gen" -> "Музыка"
        "video_gen" -> "Видео"
        "calendar_check" -> "Календарь"
        "schedule" -> "Расписание"
        "" -> "Определяю режим"
        else -> title.ifBlank { cap }
    }
    fun whereLabel(t: RTask): String {
        val via = when (t.base) { RouterEndpoints.PC -> "резервный роутер на ПК"; RouterEndpoints.USB -> "роутер ПК через USB"; else -> "" }
        val w = when (t.where) { "pc" -> "ПК"; "vps" -> if (t.base == RouterEndpoints.VPS || t.base == RouterEndpoints.HTTPS) "сервер" else ""; "unavailable" -> "ждёт ПК"; else -> "" }
        return listOf(w, via).filter { it.isNotBlank() }.joinToString(", ")
    }
}
