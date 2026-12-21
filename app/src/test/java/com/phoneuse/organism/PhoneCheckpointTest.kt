package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ToolSpec
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class PhoneCheckpointTest {
    private class Store: CheckpointStore {
        var record: String? = null
        override fun load() = record?.let { Json.decodeFromString(PhoneCheckpoint.serializer(),it) }
        override fun save(state: PhoneCheckpoint) { record=Json.encodeToString(PhoneCheckpoint.serializer(),state) }
        override fun clear() { record=null }
    }
    private val tools = listOf("get_screen","tap","finish").map { ToolSpec(it,it,buildJsonObject {}) }
    private val app = "com.example.app"
    private val screen = "OK\n# Screen\napp: $app | screen 720x1600\n[1] Button \"Search\" clickable"
    private val nextScreen = screen.replace("Search","Results")
    private val goal = "Search then inspect results"
    private val tap = """{"tool":"tap","args":{"index":1}}"""
    @Test fun writeAheadAndResumeAfterObservedStep() = runBlocking {
        val store = Store()
        val client = GeneralPhoneClient(goal,setOf(app)) { tap }.checkpoint(store)
        val a = client.next("",emptyList(),tools).calls.single()
        val b = client.next("",listOf(InputItem.FunctionOutput(a.callId,screen)),tools).calls.single()
        assertEquals("tap",b.name)
        assertEquals("tap",store.load()!!.pending)
        assertFalse(store.load()!!.canResume())
        val c = client.next("",listOf(InputItem.FunctionOutput(b.callId,"OK: dispatched")),tools).calls.single()
        assertEquals("get_screen",c.name)
        val interrupt = GeneralPhoneClient(goal,setOf(app)) { error("offline") }
        // A crash before fresh observation cannot silently replay the uncertain action.
        assertThrows(IllegalArgumentException::class.java) { interrupt.checkpoint(store,store.load()) }
        // A later observation commits a checkpoint before planning the next action.
        val d = client.next("",listOf(InputItem.FunctionOutput(c.callId,nextScreen)),listOf(tools[0],tools[2])).calls.single()
        assertEquals("get_screen",d.name)
        val saved = store.load()!!
        assertTrue(saved.canResume())
        assertEquals(1,saved.actions)
        var requests=0
        val resumed=GeneralPhoneClient(goal,setOf(app)) { requests++; """{"tool":"finish","args":{"summary":"Reviewed results"}}""" }.checkpoint(store,saved)
        val first=resumed.next("",emptyList(),tools).calls.single()
        assertEquals("get_screen",first.name)
        assertEquals(0,requests)
        assertEquals("finish",resumed.next("",listOf(InputItem.FunctionOutput(first.callId,nextScreen)),tools).calls.single().name)
        assertNull(store.load())
    }
    @Test fun sensitiveIntentCannotResumeEvenWithObservedScreen() {
        assertFalse(PhoneCheckpoint(goal,sensitive=true).canResume())
        assertFalse(PhoneCheckpoint(goal,pending="tap").canResume())
        assertTrue(PhoneCheckpoint(goal).canResume())
    }
    @Test fun exactResumeCommandsOnly() {
        assertTrue(CheckpointCommand.resume("Resume phone task"))
        assertTrue(CheckpointCommand.resume("Продолжи задачу"))
        assertFalse(CheckpointCommand.resume("Please read resume phone task from email"))
        assertTrue(CheckpointCommand.discard("discard phone task"))
    }
}
