package com.phoneuse.router

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** One router task in the chat: the mode label, progress, the answer, and Confirm/Cancel when the router asks. */
@Composable
fun RouterBubble(taskId: String, answer: @Composable (String) -> Unit) {
    val c = pu
    val context = LocalContext.current
    val tasks by RouterStore.tasks.collectAsState()
    LaunchedEffect(taskId) { RouterStore.load(context) }
    val t = tasks[taskId]
    if (t == null) { Text("Задача роутера", fontSize = 13.sp, color = c.textSub); return }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val where = RouterStore.whereLabel(t)
        Text(
            (if (t.scheduled) "По расписанию · " else "") + "Режим: " + RouterStore.modeLabel(t.capability, t.title) + (if (where.isNotBlank()) " · $where" else ""),
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(c.bubble).padding(horizontal = 8.dp, vertical = 3.dp),
            fontSize = 12.sp, color = c.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        when (t.status) {
            "routing", "running", "confirmed" -> if (t.answer.isBlank()) Text((t.progress.ifBlank { if (t.status == "routing") "Выбираю, кто выполнит" else "Выполняю" }) + "…", fontSize = 14.sp, color = c.textSub)
            "waiting_for_pc" -> Text("Ждёт ПК: " + t.progress.ifBlank { "задача запустится, когда ПК будет на связи" } + ". Ответ придёт сюда.", fontSize = 14.sp, color = c.textSub)
            "lost" -> {}
        }
        if (t.answer.isNotBlank()) answer(t.answer)
        if (t.status == "needs_confirmation") {
            Text(t.summary.ifBlank { "Подтвердите действие" }, fontSize = 14.5.sp, color = c.text, fontWeight = FontWeight.Medium)
            if (t.progress.isNotBlank()) Text(t.progress, fontSize = 12.5.sp, color = c.textSub)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { RouterHub.confirm(context, t.id, true) }) { Text("Подтвердить") }
                OutlinedButton(onClick = { RouterHub.confirm(context, t.id, false) }) { Text("Отмена") }
            }
        }
        if (t.status == "needs_input") Text("Ответьте следующим сообщением.", fontSize = 12.5.sp, color = c.textSub)
        if (t.status == "rejected" || t.status == "cancelled") { if (t.answer.isBlank()) Text("Отменено, ничего не выполнено.", fontSize = 14.sp, color = c.textSub) }
    }
}

private val PRESETS = listOf("Через 15 минут" to (Calendar.MINUTE to 15), "Через 20 минут" to (Calendar.MINUTE to 20), "Через 1 час" to (Calendar.HOUR_OF_DAY to 1),
    "Через 3 часа" to (Calendar.HOUR_OF_DAY to 3), "Через 1 день" to (Calendar.DAY_OF_YEAR to 1), "Через 1 неделю" to (Calendar.WEEK_OF_YEAR to 1),
    "Через 1 месяц" to (Calendar.MONTH to 1), "Через 1 год" to (Calendar.YEAR to 1))

/** Long-press on Send: when to send the typed message (Telegram-style). */
@Composable
fun SchedulePickerDialog(preview: String, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Отправить позже") },
        text = {
            Column {
                Text(preview.take(120), fontSize = 13.sp, color = pu.textSub, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.padding(4.dp))
                for ((label, add) in PRESETS) TextButton(onClick = {
                    val cal = Calendar.getInstance(); cal.add(add.first, add.second); onPick(cal.timeInMillis)
                }, modifier = Modifier.fillMaxWidth()) { Text(label, Modifier.fillMaxWidth()) }
                TextButton(onClick = {
                    val now = Calendar.getInstance()
                    android.app.DatePickerDialog(context, { _, y, m, d ->
                        android.app.TimePickerDialog(context, { _, h, min ->
                            val cal = Calendar.getInstance(); cal.set(y, m, d, h, min, 0)
                            if (cal.timeInMillis < System.currentTimeMillis() + 30_000) Toast.makeText(context, "Это время уже прошло", Toast.LENGTH_SHORT).show()
                            else onPick(cal.timeInMillis)
                        }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), true).show()
                    }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).apply { datePicker.minDate = now.timeInMillis - 1000 }.show()
                }, modifier = Modifier.fillMaxWidth()) { Text("Выбрать дату и время", Modifier.fillMaxWidth(), fontWeight = FontWeight.Medium) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
    )
}

fun formatWhen(ms: Long): String = SimpleDateFormat("d MMM, HH:mm", Locale("ru")).format(Date(ms))

private fun statusRu(s: String) = when (s) {
    "pending" -> "ждёт"; "queued", "running" -> "выполняется"; "fired" -> "выполнено"; "fired_elsewhere" -> "выполнено на ПК"
    "cancelled" -> "отменено"; "failed" -> "ошибка"; "fired_here" -> "выполнено на ПК"; else -> s
}

/** The list of scheduled items (from the clock icon in the chat input bar), with Cancel for the ones still waiting. */
@Composable
fun SchedulesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<SItem>?>(null) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(reload) { items = runCatching { RouterHub.list(context) }.getOrDefault(emptyList()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Запланировано") },
        text = {
            val list = items
            when {
                list == null -> Text("Загружаю…", color = pu.textSub)
                list.isEmpty() -> Text("Пока ничего не запланировано. Удерживайте стрелку отправки или напишите, например: через час проверь почту.", color = pu.textSub, fontSize = 14.sp)
                else -> {
                    val shown = list.filter { it.status == "pending" } + list.filter { it.status != "pending" }.sortedByDescending { it.at }.take(15)
                    LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(shown, key = { it.id }) { s ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(formatWhen(s.at * 1000) + " · " + statusRu(s.status) + (if (s.kind == "reminder") " · напоминание" else ""), fontSize = 12.5.sp, color = pu.textSub)
                                    Text(s.text, fontSize = 14.5.sp, color = pu.text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                                if (s.status == "pending") TextButton(onClick = {
                                    scope.launch {
                                        val ok = RouterHub.cancel(context, s)
                                        Toast.makeText(context, if (ok) "Отменено" else "Не удалось отменить", Toast.LENGTH_SHORT).show()
                                        reload++
                                    }
                                }) { Text("Отменить") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
    )
}

/** Settings > Computer use: pair this phone with the Terhon router once (code from the server), and turn routing on/off. */
@Composable
fun RouterSettingsPanel() {
    val c = pu
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val paired by RouterStore.pairedFlow.collectAsState()
    LaunchedEffect(Unit) { RouterStore.load(context) }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(RouterStore.enabled(context)) }
    var health by remember { mutableStateOf("Проверяю связь…") }
    LaunchedEffect(paired) {
        health = withContext(Dispatchers.IO) {
            RouterEndpoints.token = RouterStore.token(context)
            val s = RouterEndpoints.healthy(RouterEndpoints.HTTPS)
            val v = RouterEndpoints.healthy(RouterEndpoints.VPS); val p = RouterEndpoints.healthy(RouterEndpoints.PC)
            val u = if (!s && !v && !p) RouterEndpoints.healthy(RouterEndpoints.USB) else false
            "Сервер: " + (if (s) "на связи (HTTPS)" else if (v) "на связи (Tailscale)" else "нет связи") + " · ПК: " + (if (p) "на связи" else if (u) "через USB" else "нет связи") +
                (if (!s && !v && !p) ". Нет интернета или сервер недоступен." else "")
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Один чат: сервер и ПК", fontSize = 15.sp, color = c.text)
        Text("Сообщения основного чата идут через роутер Terhon: он сам выбирает чат, рассылку и CRM, рой, ПК, сборку, картинки и агентов мессенджеров. Отправки и управление ПК ждут вашего подтверждения.",
            fontSize = 12.5.sp, lineHeight = 18.sp, color = c.textSub)
        Text(health, fontSize = 12.5.sp, color = c.textSub)
        if (paired) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Направлять чат через роутер", Modifier.weight(1f), fontSize = 14.sp, color = c.text)
                Switch(checked = enabled, onCheckedChange = { enabled = it; RouterStore.setEnabled(context, it); if (it) RouterHub.ensureWorker(context) })
            }
            TextButton(onClick = { RouterStore.clear(context); enabled = false }) { Text("Отвязать телефон") }
        } else {
            Text("Код привязки: на сервере выполните router.py pair-code, код действует 10 минут.", fontSize = 12.5.sp, color = c.textSub)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = code, onValueChange = { v -> code = v.filter { it.isDigit() }.take(6) }, singleLine = true,
                    label = { Text("6 цифр") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Button(enabled = code.length == 6 && !busy, onClick = {
                    busy = true
                    scope.launch {
                        val device = RouterStore.deviceName(context)
                        val msg = withContext(Dispatchers.IO) {
                            val base = RouterEndpoints.pick(fresh = true) ?: return@withContext "Роутер недоступен. Проверьте интернет."
                            try {
                                val tok = RouterClient(base, null).pair(code, device) ?: return@withContext "Неверный или просроченный код"
                                RouterStore.saveToken(context, tok, device); "Телефон привязан"
                            } catch (e: Exception) { "Ошибка связи: " + e.javaClass.simpleName }
                        }
                        busy = false; code = ""
                        if (RouterStore.paired(context)) { enabled = true; RouterStore.setEnabled(context, true); RouterHub.ensureWorker(context) }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }) { Text(if (busy) "…" else "Привязать") }
            }
        }
    }
}
