package com.phoneuse.vipassana

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * 100% offline cryptographic license verification for Terhon Zen Pro.
 *
 * Uses ECDSA P-256 (SHA256withECDSA) with ONLY the public key embedded in the app.
 * The private signing key never leaves the maintainer's private environment.
 *
 * Token format: "TZEN-" + Base64URL(10-byte payload || 64-byte raw ECDSA r||s signature)
 * Payload (big-endian): magic 'TZ' (2B) | version=1 (1B) | tier (1B: 1=Pro, 2=Lifetime) | issuedDay (2B) | serial (4B)
 */
object TerhonProLicense {
    private const val PUBLIC_KEY_SPKI_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEHd+qGYR9lyoUaiAuGSB7xf+54buxavDVHwSODgEkdsOON04lpIGRs+wqhVD+MLs/H1gdtTyXxvGCHZKUxniDNg=="

    const val CHECKOUT_URL =
        "https://terhon.com/pricing?product=terhon-zen-pro&return=terhonzen://activate"

    enum class Tier(val code: Int, val labelEn: String, val labelRu: String) {
        PRO(1, "Pro", "Pro"),
        LIFETIME(2, "Pro Lifetime", "Pro Навсегда");

        companion object {
            fun fromCode(code: Int): Tier? = entries.firstOrNull { it.code == code }
        }
    }

    data class LicenseInfo(
        val code: String,
        val tier: Tier,
        val issuedDay: Int,
        val serial: Long,
    )

    private val publicKey: PublicKey by lazy {
        val der = Base64.getDecoder().decode(PUBLIC_KEY_SPKI_B64)
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(der))
    }

    /** Verifies a license code 100% offline. Returns [LicenseInfo] if valid, null otherwise. */
    fun verifyCode(rawInput: String?): LicenseInfo? {
        if (rawInput.isNullOrBlank()) return null
        val cleaned = rawInput.trim().replace("\\s+".toRegex(), "")
        val body = when {
            cleaned.startsWith("TZEN-", ignoreCase = true) -> cleaned.substring(5)
            cleaned.startsWith("TZEN_", ignoreCase = true) -> cleaned.substring(5)
            else -> return null
        }
        val bytes = runCatching { Base64.getUrlDecoder().decode(body) }.getOrNull() ?: return null
        if (bytes.size != 74) return null
        if (Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) != body) return null

        val payload = bytes.copyOfRange(0, 10)
        if (payload[0] != 'T'.code.toByte() || payload[1] != 'Z'.code.toByte()) return null
        val version = payload[2].toInt() and 0xFF
        if (version != 1) return null
        val tier = Tier.fromCode(payload[3].toInt() and 0xFF) ?: return null

        val bb = ByteBuffer.wrap(payload, 4, 6)
        val issuedDay = bb.short.toInt() and 0xFFFF
        val serial = bb.int.toLong() and 0xFFFFFFFFL

        val rawSig = bytes.copyOfRange(10, 74)
        val derSig = rawRsToDer(rawSig) ?: return null

        val ok = runCatching {
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initVerify(publicKey)
            sig.update(payload)
            sig.verify(derSig)
        }.getOrDefault(false)

        if (!ok) return null
        return LicenseInfo(
            code = "TZEN-" + body,
            tier = tier,
            issuedDay = issuedDay,
            serial = serial,
        )
    }

    /** Converts IEEE P1363 64-byte (r || s) ECDSA signature into ASN.1 DER sequence. */
    private fun rawRsToDer(raw: ByteArray): ByteArray? {
        if (raw.size != 64) return null
        val r = toDerInt(raw.copyOfRange(0, 32))
        val s = toDerInt(raw.copyOfRange(32, 64))
        val totalLen = r.size + s.size
        val out = ByteArrayOutputStream(totalLen + 2)
        out.write(0x30)
        out.write(totalLen)
        out.write(r)
        out.write(s)
        return out.toByteArray()
    }

    private fun toDerInt(unsigned: ByteArray): ByteArray {
        var first = 0
        while (first < unsigned.size - 1 && unsigned[first] == 0.toByte()) first++
        val needPad = (unsigned[first].toInt() and 0x80) != 0
        val len = (unsigned.size - first) + if (needPad) 1 else 0
        val out = ByteArray(len + 2)
        out[0] = 0x02
        out[1] = len.toByte()
        var pos = 2
        if (needPad) out[pos++] = 0x00
        System.arraycopy(unsigned, first, out, pos, unsigned.size - first)
        return out
    }
}

/**
 * Persistent Pro state manager + deep-link activation handler.
 */
object TerhonProManager {
    private const val PREFS_NAME = "terhon_zen_pro"
    private const val KEY_CODE = "license_code"
    private const val KEY_ACTIVATED_AT = "activated_at"

    val isPro = mutableStateOf(false)
    val activeInfo = mutableStateOf<TerhonProLicense.LicenseInfo?>(null)
    val activationBanner = mutableStateOf<String?>(null)
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_CODE, null)
        val info = TerhonProLicense.verifyCode(saved)
        activeInfo.value = info
        isPro.value = info != null
        loaded = true
    }

    fun activate(context: Context, rawCode: String): TerhonProLicense.LicenseInfo? {
        val info = TerhonProLicense.verifyCode(rawCode) ?: return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_CODE, info.code)
            .putLong(KEY_ACTIVATED_AT, System.currentTimeMillis())
            .apply()
        activeInfo.value = info
        isPro.value = true
        loaded = true
        val ru = com.phoneuse.i18n.Lang.tag == "ru"
        activationBanner.value = if (ru) {
            "Terhon Zen " + info.tier.labelRu + " активирован!"
        } else {
            "Terhon Zen " + info.tier.labelEn + " activated!"
        }
        return info
    }

    /** Handles terhonzen://activate?code=... and https://terhon.com/zen/activate?code=... */
    fun activateFromUri(context: Context, uri: Uri?): Boolean {
        if (uri == null) return false
        val isCustom = uri.scheme.equals("terhonzen", ignoreCase = true) && uri.host.equals("activate", ignoreCase = true)
        val isWeb = (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) &&
            uri.host.equals("terhon.com", ignoreCase = true) &&
            (uri.path?.startsWith("/zen/activate") == true)
        if (!isCustom && !isWeb) return false
        val code = uri.getQueryParameter("code") ?: uri.getQueryParameter("license") ?: return false
        return activate(context, code) != null
    }

    fun clearBanner() {
        activationBanner.value = null
    }
}
