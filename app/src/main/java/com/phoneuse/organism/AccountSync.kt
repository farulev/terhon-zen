package com.phoneuse.organism

import android.content.Context
import android.util.Base64
import com.phoneuse.agent.AnswerLength
import com.phoneuse.agent.Personalization
import com.phoneuse.app.AppGraph
import com.phoneuse.app.FontSize
import com.phoneuse.app.ThemeMode
import com.phoneuse.security.KeystoreSecretBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object AccountSync {
    private val lock=Mutex()
    private val secret=KeystoreSecretBox("terhon_account_sync_v1")
    private fun prefs(c:Context)=c.getSharedPreferences("terhon_account_sync",Context.MODE_PRIVATE)
    val status=MutableStateFlow("Waiting for sign-in")
    private fun hash(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)}
    fun account():String?=TerhonAccount.status.value.accountId?.takeIf{TerhonAccount.status.value.signedIn}?.let{hash(("terhon-sync-v1:"+it).toByteArray())}
    @Synchronized fun device(c:Context):String{
        val p=prefs(c)
        return p.getString("device",null) ?: UUID.randomUUID().toString().replace("-","").also{check(p.edit().putString("device",it).commit())}
    }
    private fun config(c:Context):Pair<String,ByteArray>?=runCatching{
        val account=account() ?: return@runCatching null
        val s=secret.open(prefs(c).getString("enrollment",null) ?: return@runCatching null) ?: return@runCatching null
        val o=JSONObject(s)
        if(o.getString("account")!=account)return@runCatching null
        account to Base64.decode(o.getString("key"),Base64.NO_WRAP)
    }.getOrNull()
    fun enabled(c:Context):Boolean{
        val cfg=config(c) ?: return false
        cfg.second.fill(0)
        return true
    }
    /** Trust boundary: both devices must use the same private paired server.
     * Legacy passphrase-encrypted history is never replaced with an incompatible key.
     */
    suspend fun automatic(c:Context):Boolean=withContext(Dispatchers.IO){
        try {
            TerhonAccount.refresh(c)
            val a=account() ?: return@withContext false
            if(!enabled(c)){
                lock.withLock{
                    if(enabled(c))return@withLock
                    val owner=prefs(c).getString("owner",null)
                    require(owner==null || owner==a){"Local history belongs to another account"}
                    val paired=BotConnection.config(c) ?: return@withLock
                    val key=AccountSyncKey.derive(paired.token,a)
                    try{
                        val devices=BotConnection.syncRequest(c,"/sync/$a").getJSONArray("devices")
                        for(i in 0 until devices.length()){
                            val dev=devices.getJSONObject(i).getString("device")
                            val existing=BotConnection.syncRequest(c,"/sync/$a/$dev")
                            try{decrypt(key,"$a/$dev",existing.getString("blob"))}
                            catch(e:Exception){throw IllegalStateException("Existing encrypted history needs its original recovery key")}
                        }
                        check(account()==a)
                        val body=JSONObject().put("account",a).put("key",Base64.encodeToString(key,Base64.NO_WRAP))
                        check(prefs(c).edit().putString("enrollment",secret.seal(body.toString())).putString("owner",a).remove("digest").commit())
                    }finally{key.fill(0)}
                }
            }
            if(!enabled(c))return@withContext false
            sync(c)
        }catch(e:CancellationException){throw e}
        catch(e:Exception){
            status.value="Sync paused: "+(e.message?.take(100) ?: "unavailable")
            false
        }
    }
    suspend fun enable(c:Context,passphrase:String)=withContext(Dispatchers.IO){
        lock.withLock{
            require(passphrase.length in 16..256){"Use a separate sync passphrase of at least 16 characters."}
            TerhonAccount.refresh(c)
            val a=account() ?: error("Sign in to your Terhon account first.")
            val owner=prefs(c).getString("owner",null)
            require(owner==null || owner==a){"This local profile belongs to another sync account."}
            require(BotConnection.config(c)!=null){"Pair your private server first."}
            val spec=PBEKeySpec(passphrase.toCharArray(),("terhon-sync-v1:"+a).toByteArray(),210000,256)
            val key=try{SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}finally{spec.clearPassword()}
            try{
                val devices=BotConnection.syncRequest(c,"/sync/$a").getJSONArray("devices")
                if(devices.length()>0){
                    val dev=devices.getJSONObject(0).getString("device")
                    val existing=BotConnection.syncRequest(c,"/sync/$a/$dev")
                    decrypt(key,"$a/$dev",existing.getString("blob"))
                }
                check(account()==a)
                val body=JSONObject().put("account",a).put("key",Base64.encodeToString(key,Base64.NO_WRAP))
                check(prefs(c).edit().putString("enrollment",secret.seal(body.toString())).putString("owner",a).remove("digest").commit())
                status.value="Enabled"
            }finally{key.fill(0)}
        }
    }
    fun disable(c:Context){
        prefs(c).edit().remove("enrollment").remove("digest").commit()
        status.value="Not enabled"
    }
    private fun encrypt(key:ByteArray,aad:String,raw:ByteArray):String{
        val iv=ByteArray(12).also{SecureRandom().nextBytes(it)}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,iv))
        cipher.updateAAD(aad.toByteArray())
        return Base64.encodeToString(byteArrayOf(1)+iv+cipher.doFinal(raw),Base64.NO_WRAP)
    }
    private fun decrypt(key:ByteArray,aad:String,blob:String):JSONObject{
        require(blob.length in 40..5400000)
        val raw=Base64.decode(blob,Base64.NO_WRAP)
        require(raw.size>=29 && raw[0].toInt()==1)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,raw.copyOfRange(1,13)))
        cipher.updateAAD(aad.toByteArray())
        val result=JSONObject(String(cipher.doFinal(raw.copyOfRange(13,raw.size)),Charsets.UTF_8))
        require(result.getInt("schema")==1)
        return result
    }
    private suspend fun snapshot(c:Context,a:String,d:String):JSONObject{
        val p=AppGraph.settings.personalization.first()
        val settings=JSONObject().put("callName",p.callName).put("polite",p.polite).put("length",p.length.name).put("about",p.about)
            .put("theme",AppGraph.settings.themeMode.first().name).put("font",AppGraph.settings.fontSize.first().name)
            .put("memoryEnabled",AppGraph.settings.memoryEnabled.first()).put("autoRemember",AppGraph.settings.autoRemember.first())
        val (chats,memories)=SharedHistory.export(c,a,d)
        return JSONObject().put("schema",1).put("settings",settings).put("chats",chats).put("memories",memories)
    }
    suspend fun sync(c:Context,force:Boolean=false):Boolean=withContext(Dispatchers.IO){
        lock.withLock{
            val (account,key)=config(c) ?: return@withLock false
            try{
                if(AppGraph.runner.running.value){status.value="Waiting for current task";return@withLock false}
                val dev=device(c);val path="/sync/$account/$dev"
                TerhonAccount.refresh(c)
                check(account()==account && enabled(c)){"Account changed or verification unavailable"}
                // Map local records first, before importing any remote copy of them.
                snapshot(c,account,dev)
                val peers=BotConnection.syncRequest(c,"/sync/$account").getJSONArray("devices")
                var imported=0
                for(i in 0 until peers.length()){
                    val peer=peers.getJSONObject(i);val id=peer.getString("device")
                    if(id==dev)continue
                    val revision=peer.getInt("revision")
                    val revisionKey="peer_"+account+"_"+id
                    if(!force && prefs(c).getInt(revisionKey,0)>=revision)continue
                    val remote=BotConnection.syncRequest(c,"/sync/$account/$id")
                    val data=decrypt(key,"$account/$id",remote.getString("blob"))
                    check(account()==account && enabled(c) && !AppGraph.runner.running.value){"Sync paused; task or account changed"}
                    val result=SharedHistory.merge(c,account,id,data)
                    imported+=result.chats+result.messages+result.memories
                    (AppGraph.chats as? com.phoneuse.chat.SqliteChatRepository)?.refreshExternal()
                    AppGraph.memories.refreshExternal()
                    check(prefs(c).edit().putInt(revisionKey,remote.getInt("revision")).commit())
                }
                val raw=snapshot(c,account,dev).toString().toByteArray(Charsets.UTF_8)
                require(raw.size<=3900000){"Snapshot too large; no data was truncated."}
                val digest=hash(raw)
                if(!force && prefs(c).getString("digest",null)==digest){
                    status.value="History up to date"
                    return@withLock true
                }
                val old=BotConnection.syncRequest(c,path)
                val revision=old.getInt("revision")
                if(revision>0)decrypt(key,"$account/$dev",old.getString("blob"))
                check(account()==account && enabled(c))
                val body=JSONObject().put("revision",revision).put("blob",encrypt(key,"$account/$dev",raw))
                val reply=BotConnection.syncRequest(c,path,body)
                check(reply.getInt("revision")>=revision)
                prefs(c).edit().putString("digest",digest).commit()
                status.value="Synced history | New records: "+imported
                true
            }catch(e:CancellationException){throw e}
            catch(e:Exception){status.value="Sync paused: "+(e.message?.take(100) ?: "unavailable");false}
            finally{key.fill(0)}
        }
    }
    suspend fun devices(c:Context):JSONArray=withContext(Dispatchers.IO){
        val (a,key)=config(c) ?: error("Enable account sync first")
        key.fill(0)
        TerhonAccount.refresh(c)
        check(account()==a && enabled(c)){"Account verification unavailable"}
        BotConnection.syncRequest(c,"/sync/$a").getJSONArray("devices")
    }
    suspend fun read(c:Context,device:String):JSONObject=withContext(Dispatchers.IO){
        require(Regex("[0-9a-f]{32}").matches(device))
        val (a,key)=config(c) ?: error("Enable account sync first")
        try{
            TerhonAccount.refresh(c)
            check(account()==a && enabled(c))
            val response=BotConnection.syncRequest(c,"/sync/$a/$device")
            val result=decrypt(key,"$a/$device",response.getString("blob"))
            check(account()==a && enabled(c))
            result
        }finally{key.fill(0)}
    }
    suspend fun applySettings(c:Context,device:String){
        val s=read(c,device).getJSONObject("settings")
        val personalization=Personalization(s.getString("callName").take(100),s.getBoolean("polite"),AnswerLength.valueOf(s.getString("length")),s.getString("about").take(Personalization.ABOUT_MAX))
        val theme=ThemeMode.valueOf(s.getString("theme"));val font=FontSize.valueOf(s.getString("font"))
        AppGraph.settings.setPersonalization(personalization)
        AppGraph.settings.setThemeMode(theme)
        AppGraph.settings.setFontSize(font)
        AppGraph.settings.setMemoryEnabled(s.getBoolean("memoryEnabled"))
        AppGraph.settings.setAutoRemember(s.getBoolean("autoRemember"))
    }
}
