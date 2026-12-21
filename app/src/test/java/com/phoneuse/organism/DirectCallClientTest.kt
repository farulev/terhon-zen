package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ToolSpec
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class DirectCallClientTest {
    private val tools = listOf("call","finish").map { ToolSpec(it,it,buildJsonObject {}) }
    @Test fun greetingBeforeExplicitCall() {
        assertEquals("mom",DirectCallClient.recipient("Hi, call my mom"))
        assertEquals("\u043c\u0430\u043c\u0430",DirectCallClient.recipient("\u041f\u0440\u0438\u0432\u0435\u0442, \u043f\u043e\u0437\u0432\u043e\u043d\u0438 \u043c\u0430\u043c\u0435"))
        assertNull(DirectCallClient.recipient("Hi, don't call mom"))
        assertNull(DirectCallClient.recipient("\u041f\u0440\u0438\u0432\u0435\u0442, \u043d\u0435 \u0437\u0432\u043e\u043d\u0438 \u043c\u0430\u043c\u0435"))
        assertNull(DirectCallClient.recipient("Previous volume"))
    }
    @Test fun explicitRequestOnly() {
        assertEquals("mom",DirectCallClient.recipient("Call my mom"))
        assertEquals("mom",DirectCallClient.recipient("Open phone call mom"))
        assertEquals("mom",DirectCallClient.recipient("Could you call my mom?"))
        assertEquals("\u043c\u0430\u043c\u0430",DirectCallClient.recipient("\u041f\u043e\u0437\u0432\u043e\u043d\u0438 \u043c\u0430\u043c\u0435"))
        assertNull(DirectCallClient.recipient("How do I call my mom?"))
        assertNull(DirectCallClient.recipient("Don't call mom"))
        assertNull(DirectCallClient.recipient("Call mom or dad"))
    }
    @Test fun issuesOneCallAndDoesNotRetry() = runBlocking {
        val c = DirectCallClient("mom")
        val first = c.next("",emptyList(),tools).calls.single()
        assertEquals("call",first.name)
        assertEquals("""{"to":"mom"}""",first.argumentsJson)
        val second = c.next("",listOf(InputItem.FunctionOutput(first.callId,"Permission needed")),tools).calls.single()
        assertEquals("finish",second.name)
        assertTrue(second.argumentsJson.contains("\"success\":false"))
    }
    @Test fun verifiedCallFinishesInApp() = runBlocking {
        val c = DirectCallClient("mom")
        val first = c.next("",emptyList(),tools).calls.single()
        val second = c.next("",listOf(InputItem.FunctionOutput(first.callId,"OK: call started")),tools).calls.single()
        assertTrue(second.argumentsJson.contains("\"stay_in_app\":true"))
        assertTrue(second.argumentsJson.contains("\"success\":true"))
    }
}
