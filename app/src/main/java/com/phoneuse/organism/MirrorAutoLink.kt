package com.phoneuse.organism

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Local device consent is distinct from account login and cannot be granted remotely. */
object MirrorConsent{
    private fun prefs(c:Context)=c.getSharedPreferences("terhon_mirror_consent",Context.MODE_PRIVATE)
    fun account(c:Context):String?=prefs(c).getString("account",null)
    fun allow(c:Context,account:String){prefs(c).edit().putString("account",account).apply()}
    fun clear(c:Context){prefs(c).edit().remove("account").apply()}
}
@Composable
fun MirrorAutoLink(account:TerhonAccount.State){
    val c=LocalContext.current.applicationContext
    val current=account.accountId.takeIf{account.signedIn}
    LaunchedEffect(current){
        var attempted=false
        while(true){
            val allowed=MirrorConsent.account(c)
            try{
                if(allowed!=null&&current==allowed){
                    val status=MirrorConnection.request(c)
                    if(!status.optBoolean("enabled")&&MirrorConsent.account(c)==current){
                        MirrorConnection.request(c,"start")
                    }
                    attempted=true
                }else if(allowed!=null&&current!=null&&current!=allowed&&!attempted){
                    MirrorConnection.request(c,"stop")
                    attempted=true
                }
            }catch(e:CancellationException){throw e}
            catch(_:Exception){/* private host may be unavailable; try only with existing consent */}
            delay(6000)
        }
    }
    // Explicit account change or logout stops an existing automatic session.
    var previous by remember{mutableStateOf<String?>(null)}
    LaunchedEffect(current){
        val old=previous
        previous=current
        if(old!=null&&current!=old&&MirrorConsent.account(c)==old){
            try{MirrorConnection.request(c,"stop")}catch(e:CancellationException){throw e}catch(_:Exception){}
        }
    }
}
