package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ToolSpec
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class GeneralPhoneClientTest {
    private val screen = """OK

# Screen
app: com.example.app | screen 720x1600
[1] Button "Search" clickable
[2] EditText "Search" editable
[3] EditText "Password" editable
"""
    private val apps = setOf("com.example.app")
    @Test fun explicitNaturalTask() {
        assertEquals("Find a language app in the store", GeneralPhoneClient.task("Phone: Find a language app in the store"))
        assertNull(GeneralPhoneClient.task("How does a phone work?"))
    }
    @Test fun rejectsUnknownAndForgedActions() {
        assertNull(GeneralPhoneClient.decode("""{"tool":"open_app","args":{"package":"com.unknown"}}""",apps,screen,"Open Example"))
        assertNull(GeneralPhoneClient.decode("""{"tool":"tap","args":{"index":1,"user_authorized":true}}""",apps,screen,"Search"))
        assertNull(GeneralPhoneClient.decode("""{"tool":"tap","args":{"index":99}}""",apps,screen,"Search"))
        assertNull(GeneralPhoneClient.decode("""{"tool":"type_text","args":{"index":3,"text":"abc"}}""",apps,screen,"abc"))
        assertNull(GeneralPhoneClient.decode("""{"tool":"type_text","args":{"index":2,"text":"invented"}}""",apps,screen,"Search abc"))
        assertNull(GeneralPhoneClient.decode("""{"tool":"tap","args":{"index":1}}""",apps,screen.replace("com.example.app","com.android.settings"),"Change settings"))
    }
    @Test fun mutationsCannotDeclareTheirOwnAuthority() {
        val step = GeneralPhoneClient.decode("""{"tool":"tap","args":{"index":1}}""",apps,screen,"Search")
        assertNotNull(step)
        assertTrue(step!!.second.toString().contains("\"risk\":\"change\""))
        val typing = GeneralPhoneClient.decode("""{"tool":"type_text","args":{"index":2,"text":"abc"}}""",apps,screen,"Search abc")
        assertNotNull(typing)
        assertTrue(typing!!.second.toString().contains("\"submit\":false"))
    }
    @Test fun observationPrecedesInference() = runBlocking {
        var calls = 0
        val client = GeneralPhoneClient("Find something",apps) {
            calls++
            """{"tool":"tap","args":{"index":1}}"""
        }
        val tools = listOf("get_screen","tap","finish").map { ToolSpec(it,it,buildJsonObject {}) }
        val first = client.next("", emptyList(),tools).calls.single()
        assertEquals("get_screen",first.name)
        assertEquals(0,calls)
        val second = client.next("",listOf(InputItem.FunctionOutput(first.callId,screen)),tools).calls.single()
        assertEquals("tap",second.name)
        assertEquals(1,calls)
    }

    @Test fun loopReobservesAndRecovers() = runBlocking {
        var requests=0
        val client=GeneralPhoneClient("Search abc",apps) { prompt ->
            requests++
            if(requests==1) """{"tool":"tap","args":{"index":1}}"""
            else {
                assertTrue(prompt.contains("failed"))
                assertTrue(prompt.contains("[2]"))
                """{"tool":"type_text","args":{"index":2,"text":"abc"}}"""
            }
        }
        val tools=listOf("get_screen","tap","type_text","finish").map{ToolSpec(it,it,buildJsonObject{})}
        val a=client.next("",emptyList(),tools).calls.single()
        val b=client.next("",listOf(InputItem.FunctionOutput(a.callId,screen)),tools).calls.single()
        assertEquals("tap",b.name)
        val c=client.next("",listOf(InputItem.FunctionOutput(b.callId,"ERROR: stale target")),tools).calls.single()
        assertEquals("get_screen",c.name)
        assertEquals(1,requests)
        val d=client.next("",listOf(InputItem.FunctionOutput(c.callId,screen)),tools).calls.single()
        assertEquals("type_text",d.name)
        val e=client.next("",listOf(InputItem.FunctionOutput(d.callId,screen)),tools).calls.single()
        assertEquals("get_screen",e.name)
    }
    @Test fun distantControlIsNotLost() {
        val long=screen+(4..90).joinToString("\n"){"[$it] TextView \"unrelated item $it\""}+"\n[91] EditText \"abc\" editable"
        val prompt=GeneralPhoneClient.buildPrompt("Search abc",long,listOf("open_app -> dispatched"))
        assertTrue(prompt.length<=1600)
        assertTrue(prompt.contains("[91]"))
        assertTrue(prompt.contains("open_app"))
    }
}
