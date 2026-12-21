package com.phoneuse.organism
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal object AccountSyncKey {
    fun derive(pairingToken:String,account:String):ByteArray {
        require(pairingToken.length in 24..256)
        require(Regex("[0-9a-f]{64}").matches(account))
        val mac=Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(pairingToken.toByteArray(Charsets.UTF_8),"HmacSHA256"))
        return mac.doFinal(("terhon-auto-sync-v1:"+account).toByteArray(Charsets.UTF_8))
    }
}
