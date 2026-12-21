package com.phoneuse.organism

import android.content.Context
import com.phoneuse.security.KeystoreSecretBox
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

/** Explicit task mode uses the executor; conversation remains a separate route. */
object AgentFirst {
    fun task(text:String):String? {
        val t=text.trim()
        val p=listOf("task:", "agent:", "phone:", "\u0437\u0430\u0434\u0430\u0447\u0430:").firstOrNull{t.startsWith(it,true)} ?: return null
        return t.drop(p.length).trim().takeIf{it.length in 1..380}
    }
    fun chat(text:String):String? {
        val t=text.trim()
        val p=listOf("chat:","\u0447\u0430\u0442:").firstOrNull{t.startsWith(it,true)} ?: return null
        return t.drop(p.length).trim().takeIf{it.isNotBlank()}
    }
    fun routed(text:String,agent:Boolean):String {
        val raw=text.trim()
        if(raw.isBlank()) return raw
        return (if(agent) "Task: " else "Chat: ") + raw
    }
    fun chain(text:String):Boolean = Regex("""\b(?:and|then)\s+(?:write|send|open|find|search|check|read|draft|message|call|collect|save|compare|inspect)\b""",RegexOption.IGNORE_CASE).containsMatchIn(text)
}

@Serializable
internal data class QueuedPhoneTask(val id:String,val goal:String,val state:String="queued",val created:Long=0)
internal object PhoneTaskQueue {
    internal fun retireOld(items:List<QueuedPhoneTask>):List<QueuedPhoneTask> =
        items.map { if(it.state in setOf("queued","running")) it.copy(state="review") else it }
    internal fun retireManual(items:List<QueuedPhoneTask>):List<QueuedPhoneTask> =
        items.map { if(it.state=="queued" && !it.id.startsWith("bot_")) it.copy(state="review") else it }
    @Synchronized fun retireManual(c:Context) {
        val items=list(c);val next=retireManual(items)
        if(next!=items)save(c,next)
    }
    private val secret=KeystoreSecretBox("terhon_phone_queue_v1")
    private val codec=ListSerializer(QueuedPhoneTask.serializer())
    private fun prefs(c:Context)=c.getSharedPreferences("terhon_phone_queue",Context.MODE_PRIVATE)
    @Synchronized fun list(c:Context):List<QueuedPhoneTask> {
        val raw=prefs(c).getString("items",null) ?: return emptyList()
        return Json.decodeFromString(codec,checkNotNull(secret.open(raw)))
    }
    private fun save(c:Context,items:List<QueuedPhoneTask>){
        check(prefs(c).edit().putString("items",secret.seal(Json.encodeToString(codec,items))).commit())
    }
    @Synchronized fun add(c:Context,goal:String) {
        require(goal.trim().length in 1..380)
        val items=list(c)
        require(items.size<100){"Queue full"}
        if(items.any{it.goal==goal.trim() && it.state=="queued"}) return
        save(c,items+QueuedPhoneTask(UUID.randomUUID().toString(),goal.trim(),state="review",created=System.currentTimeMillis()))
    }
    @Synchronized fun addBot(c:Context,action:BotHandoff){
        val goal=action.encode()
        val items=list(c)
        val id=action.queueId()
        if(items.any{it.id==id})return
        require(items.size<100){"Queue full"}
        save(c,items+QueuedPhoneTask(id,goal,created=System.currentTimeMillis()))
    }
    @Synchronized fun claim(c:Context):QueuedPhoneTask? {
        val items=list(c)
        if(items.any{it.state=="running"})return null
        val task=items.firstOrNull{it.state=="queued" && it.id.startsWith("bot_")} ?: return null
        save(c,items.map{if(it.id==task.id)it.copy(state="running") else it})
        return task
    }
    @Synchronized fun transition(c:Context,id:String,from:String,to:String){
        val items=list(c)
        save(c,items.map{if(it.id==id && it.state==from)it.copy(state=to) else it})
    }
    @Synchronized fun recover(c:Context){
        val items=list(c)
        val next=retireOld(items)
        if(next!=items)save(c,next)
    }
    @Synchronized fun remove(c:Context,id:String){
        save(c,list(c).filterNot{it.id==id && it.state!="running"})
    }
    fun enabled(c:Context)=prefs(c).getBoolean("enabled",true)
    fun enable(c:Context,on:Boolean){check(prefs(c).edit().putBoolean("enabled",on).commit())}
}
