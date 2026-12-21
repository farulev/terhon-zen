package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ToolSpec
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class PhoneAgentRecoveryTest {
    private val tools = listOf("get_screen","tap","finish").map { ToolSpec(it,it,buildJsonObject {}) }
    private val screen = "OK\n# Screen\napp: com.example.app | screen 720x1600\n[1] Button \"Send message\" clickable"
    private val send = """{"tool":"tap","args":{"index":1}}"""
    @Test fun sendLabelRequiresSendGate() {
        val step = GeneralPhoneClient.decode(send,setOf("com.example.app"),screen,"Send message")
        assertTrue(step!!.second.toString().contains("\"risk\":\"send\""))
    }
    @Test fun sameScreenAfterSendStopsWithoutRetry() = runBlocking {
        var requests = 0
        val client = GeneralPhoneClient("Send message",setOf("com.example.app")) { requests++; send }
        val a = client.next("",emptyList(),tools).calls.single()
        val b = client.next("",listOf(InputItem.FunctionOutput(a.callId,screen)),tools).calls.single()
        assertEquals("tap",b.name)
        val c = client.next("",listOf(InputItem.FunctionOutput(b.callId,"OK: dispatched")),tools).calls.single()
        assertEquals("get_screen",c.name)
        val e = client.next("",listOf(InputItem.FunctionOutput(c.callId,screen)),tools).calls.single()
        assertEquals("finish",e.name)
        assertTrue(e.argumentsJson.contains("uncertain"))
        assertEquals(1,requests)
    }
    @Test fun sendErrorIsNotRetried() = runBlocking {
        var requests = 0
        val client = GeneralPhoneClient("Send message",setOf("com.example.app")) { requests++; send }
        val a = client.next("",emptyList(),tools).calls.single()
        val b = client.next("",listOf(InputItem.FunctionOutput(a.callId,screen)),tools).calls.single()
        val c = client.next("",listOf(InputItem.FunctionOutput(b.callId,"ERROR: network timeout")),tools).calls.single()
        assertEquals("finish",c.name)
        assertEquals(1,requests)
    }
    @Test fun stableFingerprintIgnoresToolAnnotations() {
        assertEquals(GeneralPhoneClient.screenFingerprint(screen),GeneralPhoneClient.screenFingerprint("ERROR: stale\n"+screen+"\nLoop: revisited"))
        assertNotEquals(GeneralPhoneClient.screenFingerprint(screen),GeneralPhoneClient.screenFingerprint(screen.replace("Send message","Sent")))
    }
    @Test fun repeatedNavigationIsBounded() = runBlocking {
        val nav = screen.replace("Send message","Search")
        val client = GeneralPhoneClient("Search",setOf("com.example.app")) { send }
        val a = client.next("",emptyList(),tools).calls.single()
        val b = client.next("",listOf(InputItem.FunctionOutput(a.callId,nav)),tools).calls.single()
        val c = client.next("",listOf(InputItem.FunctionOutput(b.callId,"OK: dispatched")),tools).calls.single()
        val d = client.next("",listOf(InputItem.FunctionOutput(c.callId,nav)),tools).calls.single()
        assertEquals("tap",d.name)
        val e = client.next("",listOf(InputItem.FunctionOutput(d.callId,"OK: dispatched")),tools).calls.single()
        val f = client.next("",listOf(InputItem.FunctionOutput(e.callId,nav)),tools).calls.single()
        assertEquals("get_screen",f.name)
    }
}
