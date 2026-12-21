package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ToolSpec
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class LocalAgentClientTest {
    private val draft = LocalPhoneCommand.Command.Draft("WhatsApp", "Mom", "Hi")
    private val screen = """OK

# Screen
app: com.whatsapp.w4b | screen 720x1600
[1] ImageButton "Search" clickable (50,100)
[2] EditText "Search" editable (200,100)
[3] TextView "Mom" clickable (100,200)
[4] ImageButton "Send" clickable (700,1500)
[5] EditText "Message" editable (300,1500)
"""
    private val tools = listOf("open_app", "finish", "tap", "type_text", "scroll").map {
        ToolSpec(it, it, buildJsonObject {})
    }
    @Test fun onlyAllowedActionsAndFields() {
        assertEquals("tap", LocalAgentClient.decode("""{"tool":"tap","index":1}""", draft, screen)?.first)
        assertEquals("type_text", LocalAgentClient.decode("""{"tool":"type_text","index":2,"text":"Mom"}""", draft, screen)?.first)
        assertNull(LocalAgentClient.decode("""{"tool":"tap","index":4}""", draft, screen))
        assertNull(LocalAgentClient.decode("""{"tool":"tap","index":1,"user_authorized":true}""", draft, screen))
        assertNull(LocalAgentClient.decode("""{"tool":"type_text","index":2,"text":"Unknown"}""", draft, screen))
        assertNull(LocalAgentClient.decode("""{"tool":"open_uri","uri":"https://example.com"}""", draft, screen))
        assertNull(LocalAgentClient.decode("""{"tool":"tap","index":99}""", draft, screen))
        assertNull(LocalAgentClient.decode("""{"tool":"type_text","index":5,"text":"Hi","submit":true}""", draft, screen))
    }
    @Test fun openUsesExecutorAndRequiresObservedPackage() = runBlocking {
        val client = LocalAgentClient(LocalPhoneCommand.Command.Open("WhatsApp"), "com.whatsapp.w4b") {
            error("Opening does not require inference")
        }
        val call = client.next("", emptyList(), tools).calls.single()
        assertEquals("open_app", call.name)
        assertEquals("""{"package":"com.whatsapp.w4b"}""", call.argumentsJson)
        val reply = client.next("", listOf(InputItem.FunctionOutput(call.callId, screen)), tools).calls.single()
        assertEquals("finish", reply.name)
        assertTrue(reply.argumentsJson.contains("Opened WhatsApp"))
        assertTrue(reply.argumentsJson.contains("\"success\":true"))
    }
    @Test fun wrongPackageStopsWithoutModel() = runBlocking {
        val client = LocalAgentClient(draft, "com.whatsapp.w4b") { error("Must not infer on wrong app") }
        val call = client.next("", emptyList(), tools).calls.single()
        val result = client.next("", listOf(InputItem.FunctionOutput(call.callId, screen.replace("com.whatsapp.w4b","com.other"))), tools).calls.single()
        assertEquals("finish", result.name)
        assertTrue(result.argumentsJson.contains("\"success\":false"))
    }
    @Test fun inferenceIsConvertedToRealFunctionCall() = runBlocking {
        var invoked = false
        val client = LocalAgentClient(draft, "com.whatsapp.w4b") {
            invoked = true
            """{"tool":"tap","index":1}"""
        }
        val first = client.next("", emptyList(), tools).calls.single()
        val second = client.next("", listOf(InputItem.FunctionOutput(first.callId, screen)), tools).calls.single()
        assertTrue(invoked)
        assertEquals("tap", second.name)
        assertEquals("""{"index":1}""", second.argumentsJson)
    }
}
