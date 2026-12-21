package com.phoneuse.voice

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import android.os.SystemClock
import kotlinx.coroutines.runBlocking

/** Synthetic fixtures only. Does not open the microphone or submit commands. */
class WhisperSmoke : Instrumentation() {
    private var gateway=false
    private var languages = listOf("ru","en","ko","zh")
    override fun onCreate(arguments:Bundle?) {
        super.onCreate(arguments)
        arguments?.getString("lang")?.let { l -> if(l in languages) languages=listOf(l) }
        gateway=arguments?.getString("gateway")=="1"
        start()
    }
    override fun onStart() {
        val result=Bundle()
        if(gateway){
            try{
                runBlocking {
                    val cfg=com.phoneuse.organism.BotConnection.config(targetContext)
                    check(cfg!=null){"App gateway not paired"}
                    result.putString("configured","yes")
                    val health=com.phoneuse.organism.BotConnection.request(targetContext,"/health")
                    check(health.optString("status")=="ok")
                    result.putString("health","ok")
                    val id="e0b61888975d4886b064155a437fe134"
                    val j=com.phoneuse.organism.BotConnection.request(targetContext,"/jobs/$id")
                    check(j.optString("status")=="done")
                    val f=com.phoneuse.organism.GeneratedImages.download(targetContext,id,j.getJSONObject("result").getJSONObject("image"))
                    check(android.graphics.BitmapFactory.decodeFile(f.path)!=null)
                    result.putString("image","PASS bytes="+f.length())
                }
                finish(Activity.RESULT_OK,result)
            }catch(e:Throwable){
                result.putString("error",e.javaClass.simpleName+": "+(e.message?.take(160) ?: ""))
                finish(Activity.RESULT_CANCELED,result)
            }
            return
        }
        var failed=0
        for(lang in languages) {
            val started=SystemClock.elapsedRealtime()
            try {
                val wav=context.assets.open("whisper-smoke/$lang.wav").use{it.readBytes()}
                val text=runBlocking { LocalWhisper.transcribe(targetContext,wav) }
                val semantic=when(lang) {
                    "ru"->text.contains("позвон",true) && text.contains("мам",true)
                    "en"->text.contains("call",true) && (text.contains("mother",true)||text.contains("mom",true))
                    "ko"->text.contains("엄마") && text.contains("전화")
                    "zh"->text.contains("打电话") || text.contains("打電話")
                    else->false
                }
                if(!semantic)failed++
                result.putString(lang, "semantic=$semantic elapsedMs=${SystemClock.elapsedRealtime()-started} text=$text")
            }catch(e:Throwable){
                failed++
                result.putString(lang,"FAILED ${e.javaClass.simpleName}: ${e.message}")
            }
        }
        result.putInt("failures",failed)
        finish(if(failed==0)Activity.RESULT_OK else Activity.RESULT_CANCELED,result)
    }
}
