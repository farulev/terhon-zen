package com.phoneuse.organism

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateOf
import com.phoneuse.ui.voice.OrganismSound
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * alpha121: focus session in one chat message ("фокус 25 минут математика"). It does three things on the phone:
 * picks a soundscape by the kind of work (only sounds with a published study behind them, see LICENSES/sounds.md),
 * turns on Do Not Disturb if Terhon already has that access, and sets an exact alarm that puts everything back.
 * It never asks for new permissions by itself and never touches other apps. The original sound and Do Not Disturb
 * state are saved and restored when the time is up, on "фокус стоп", and after a reboot or an app update.
 */
object FocusSession {
    private const val PREFS = "focus_session"
    private const val ACTION_END = "com.phoneuse.FOCUS_END"
    private const val CHANNEL = "focus_done"
    private const val REQ = 7121
    private const val NOTIF = 7122

    /** True while a session runs; the ambience player keeps playing when the app goes to the background. */
    val active = mutableStateOf(false)
    private val main = Handler(Looper.getMainLooper())

    private fun ru() = com.phoneuse.i18n.Lang.tag == "ru"

    fun sync(c: Context) {
        val p = c.applicationContext.getSharedPreferences(PREFS, 0)
        active.value = p.getLong("end_at", 0L) > System.currentTimeMillis()
    }

    fun run(c: Context, r: FocusCommand.Request): String = if (r.stop) stop(c) else begin(c, r)

    private fun soundIndex(k: FocusCommand.Kind): Int = when (k) {
        FocusCommand.Kind.ANALYTIC -> 3   // rain
        FocusCommand.Kind.CREATIVE -> 6   // café
        FocusCommand.Kind.ADHD -> 4       // pink noise
        FocusCommand.Kind.CALM -> 3
        FocusCommand.Kind.GENERAL -> 3
        FocusCommand.Kind.SILENT -> -1
    }

    private fun evidence(k: FocusCommand.Kind): String = if (ru()) when (k) {
        FocusCommand.Kind.ANALYTIC -> "Дождь: в опыте на 50 студентах (PLOS ONE, 2018) арифметика шла быстрее под дождь, чем в тишине."
        FocusCommand.Kind.CREATIVE -> "Кафе: умеренный фоновый шум около 70 дБ повышал творческое мышление (Mehta, Zhu, Cheema, Journal of Consumer Research, 2012)."
        FocusCommand.Kind.ADHD -> "Розовый шум: небольшая польза при СДВГ и небольшой вред без него (Nigg и др., JAACAP, 2024). Включи тихо и выключи, если мешает."
        FocusCommand.Kind.CALM -> "Дождь: звуки природы снижают стресс (Buxton и др., PNAS, 2021)."
        FocusCommand.Kind.GENERAL -> "Дождь: звуки природы снижают стресс (Buxton и др., PNAS, 2021). Если звук мешает, напиши фокус стоп."
        FocusCommand.Kind.SILENT -> "Без звука."
    } else when (k) {
        FocusCommand.Kind.ANALYTIC -> "Rain: in a 50 student study (PLOS ONE, 2018) arithmetic was faster with rain than in silence."
        FocusCommand.Kind.CREATIVE -> "Café: moderate background noise of about 70 dB raised creative thinking (Mehta, Zhu, Cheema, Journal of Consumer Research, 2012)."
        FocusCommand.Kind.ADHD -> "Pink noise: a small benefit with ADHD and a small harm without it (Nigg et al., JAACAP, 2024). Keep it quiet and stop it if it bothers you."
        FocusCommand.Kind.CALM -> "Rain: nature sounds lower stress (Buxton et al., PNAS, 2021)."
        FocusCommand.Kind.GENERAL -> "Rain: nature sounds lower stress (Buxton et al., PNAS, 2021). If the sound bothers you, write: focus stop."
        FocusCommand.Kind.SILENT -> "No sound."
    }

    private fun begin(c: Context, r: FocusCommand.Request): String {
        val ctx = c.applicationContext
        val p = ctx.getSharedPreferences(PREFS, 0)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val granted = runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)
        if (!p.contains("end_at")) {
            // First start: remember how things were. A second start only prolongs the same session.
            p.edit()
                .putInt("prev_filter", if (granted) nm.currentInterruptionFilter else -1)
                .putInt("prev_scape", OrganismSound.scape(ctx))
                .putBoolean("prev_enabled", OrganismSound.enabled(ctx))
                .apply()
        }
        var dnd = false
        if (granted) {
            dnd = runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY); true }.getOrDefault(false)
        }
        val idx = soundIndex(r.kind)
        main.post {
            if (idx > 0) { OrganismSound.setScape(ctx, idx); OrganismSound.setEnabled(ctx, true) }
            else OrganismSound.setEnabled(ctx, false)
        }
        val endAt = System.currentTimeMillis() + r.minutes * 60_000L
        p.edit().putLong("end_at", endAt).putInt("minutes", r.minutes).putBoolean("dnd", dnd || p.getBoolean("dnd", false)).apply()
        main.post { active.value = true }
        schedule(ctx, endAt)
        val until = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(endAt))
        val soundLine = evidence(r.kind) + (if (idx > 0) (if (ru()) "\nЗвук играет, пока идёт сессия, даже если уйти из приложения." else "\nThe sound keeps playing during the session even if you leave the app.") else "")
        return if (ru()) {
            "Фокус-сессия на ${r.minutes} мин запущена, до $until.\n" + soundLine + "\n" +
                (if (dnd) "Не беспокоить включён и вернётся сам." else "Не беспокоить не включён: у Terhon нет доступа. Включи его один раз в настройках телефона (Уведомления, Не беспокоить, Доступ к режиму), тогда я смогу включать его сам.") +
                "\nОстановить: фокус стоп."
        } else {
            "Focus session for ${r.minutes} min started, until $until.\n" + soundLine + "\n" +
                (if (dnd) "Do Not Disturb is on and will switch back by itself." else "Do Not Disturb is not on because Terhon has no access. Grant it once in the phone settings (Notifications, Do Not Disturb, Access) and I can turn it on myself.") +
                "\nTo stop: focus stop."
        }
    }

    private fun stop(c: Context): String {
        val ctx = c.applicationContext
        val had = ctx.getSharedPreferences(PREFS, 0).contains("end_at")
        if (had) finish(ctx, false)
        return if (ru()) { if (had) "Фокус-сессия остановлена. Звук и Не беспокоить вернулись как были." else "Фокус-сессии сейчас нет." }
        else { if (had) "Focus session stopped. Sound and Do Not Disturb are back as they were." else "There is no focus session right now." }
    }

    private fun pending(ctx: Context): PendingIntent =
        PendingIntent.getBroadcast(ctx, REQ, Intent(ctx, FocusEndReceiver::class.java).setAction(ACTION_END), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun schedule(ctx: Context, endAt: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = pending(ctx)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pi)
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pi)
        }
    }

    /** After a reboot or an app update: the alarm is gone, so set it again or, if the time has passed, put things back. */
    fun resume(c: Context) {
        val ctx = c.applicationContext
        val p = ctx.getSharedPreferences(PREFS, 0)
        val endAt = p.getLong("end_at", 0L)
        if (endAt == 0L) return
        if (endAt > System.currentTimeMillis()) { schedule(ctx, endAt); main.post { active.value = true } } else finish(ctx, true)
    }

    /** Puts the sound and Do Not Disturb back. [completed] is true when the time ran out (then a notification is shown). */
    fun finish(c: Context, completed: Boolean) {
        val ctx = c.applicationContext
        val p = ctx.getSharedPreferences(PREFS, 0)
        if (!p.contains("end_at")) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val minutes = p.getInt("minutes", 0)
        if (p.getBoolean("dnd", false) && runCatching { nm.isNotificationPolicyAccessGranted }.getOrDefault(false)) {
            val prev = p.getInt("prev_filter", -1)
            runCatching { nm.setInterruptionFilter(if (prev > 0) prev else NotificationManager.INTERRUPTION_FILTER_ALL) }
        }
        val scape = p.getInt("prev_scape", 0)
        val enabled = p.getBoolean("prev_enabled", true)
        main.post { OrganismSound.setScape(ctx, scape); OrganismSound.setEnabled(ctx, enabled); active.value = false }
        p.edit().clear().apply()
        runCatching { ctx.getSystemService(AlarmManager::class.java).cancel(pending(ctx)) }
        if (completed) notifyDone(ctx, minutes)
    }

    private fun notifyDone(ctx: Context, minutes: Int) {
        runCatching {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, if (ru()) "Фокус-сессия" else "Focus session", NotificationManager.IMPORTANCE_DEFAULT))
            val open = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
            val pi = open?.let { PendingIntent.getActivity(ctx, REQ, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
            val n = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(ctx.applicationInfo.icon)
                .setContentTitle(if (ru()) "Фокус-сессия завершена" else "Focus session finished")
                .setContentText(if (ru()) "$minutes мин. Звук и Не беспокоить возвращены как были." else "$minutes min. Sound and Do Not Disturb are back as they were.")
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(NOTIF, n)
        }
    }
}

/** Ends a focus session when its alarm fires, and re-arms or closes it after a reboot or an app update. */
class FocusEndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runCatching {
            when (intent.action) {
                Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> FocusSession.resume(context)
                else -> FocusSession.finish(context, true)
            }
        }
    }
}
