package com.phoneuse.organism

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import com.phoneuse.security.SecretBox
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class PhoneCheckpoint(
    val goal: String, val scope: String? = null,
    val actions: Int = 0, val trace: List<String> = emptyList(),
    val pending: String? = null, val sensitive: Boolean = false,
    val attempted: Set<String> = emptySet(), val savedAt: Long = 0,
) {
    // A previous sensitive action may have succeeded even if the UI changed.
    fun canResume() = !sensitive && pending == null
}

internal interface CheckpointStore {
    fun load(): PhoneCheckpoint?
    fun save(state: PhoneCheckpoint)
    fun clear()
}

/** Private, encrypted, synchronous write-ahead record. No screen dump or credentials stored. */
internal class AndroidCheckpointStore(context: Context, private val box: SecretBox =
    KeystoreSecretBox("terhon_phone_checkpoint_v1")) : CheckpointStore {
    private val prefs = context.getSharedPreferences("terhon_phone_checkpoint", Context.MODE_PRIVATE)
    override fun load(): PhoneCheckpoint? {
        val raw = prefs.getString("state", null) ?: return null
        val plain = box.open(raw) ?: error("Checkpoint cannot be decrypted")
        return Json.decodeFromString<PhoneCheckpoint>(plain)
    }
    override fun save(state: PhoneCheckpoint) {
        check(prefs.edit().putString("state",box.seal(Json.encodeToString(PhoneCheckpoint.serializer(),
            state.copy(savedAt = System.currentTimeMillis())))).commit()) { "Checkpoint write failed" }
    }
    override fun clear() { check(prefs.edit().remove("state").commit()) { "Checkpoint clear failed" } }
    // Preserve the encrypted last interrupted record for diagnostics, never as executable state.
    @Synchronized fun retire() {
        val raw = prefs.getString("state", null) ?: return
        check(prefs.edit().putString("last_inactive",raw).remove("state").commit()) { "Checkpoint retirement failed" }
    }
}

internal object CheckpointCommand {
    fun resume(text: String) = text.trim().lowercase() in setOf("resume phone task","resume task","продолжи задачу","возобнови задачу")
    fun discard(text: String) = text.trim().lowercase() in setOf("discard phone task","discard task","отмени сохраненную задачу","отмени сохранённую задачу")
}
