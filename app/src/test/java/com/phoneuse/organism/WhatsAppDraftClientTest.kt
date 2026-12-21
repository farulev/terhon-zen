package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ToolSpec
import com.phoneuse.phone.Recipient
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class WhatsAppDraftClientTest {
    private val tools=listOf("ask_user","open_uri","get_screen","finish").map{ToolSpec(it,it,buildJsonObject{})}
    private val n=Recipient.Found("+12025550123","Test Mom",requiresConfirmation=true)
    @Test fun spokenRequestPreservesTheActualMessage(){
        val r=WhatsAppDraftClient.parse("Open whatsapp and say my mom hello")!!
        assertEquals("mom",r.recipient)
        assertEquals("hello",r.message)
        assertEquals("hello",WhatsAppDraftClient.parse("Hello, say hello to my mom on WhatsApp")!!.message)
        assertNull(WhatsAppDraftClient.parse("Don't open WhatsApp and say my mom hello"))
        assertNull(WhatsAppDraftClient.parse("How can I open WhatsApp and say my mom hello"))
    }
    @Test fun chosenRecipientAndDraftOnly()=runBlocking{
        val r=WhatsAppDraftClient.Request("WhatsApp Business","mom","hello")
        val client=WhatsAppDraftClient(r,listOf("com.whatsapp.w4b")){n}
        val choose=client.next("",emptyList(),tools).calls.single()
        assertEquals("ask_user",choose.name)
        val open=client.next("",listOf(InputItem.FunctionOutput(choose.callId,"User answered: "+n.shown)),tools).calls.single()
        assertEquals("open_uri",open.name)
        assertTrue(open.argumentsJson.contains("phone=12025550123&text=hello"))
        assertTrue(open.argumentsJson.contains("package=com.whatsapp.w4b"))
        val end=client.next("",listOf(InputItem.FunctionOutput(open.callId,"app: com.whatsapp.w4b | screen 720x1600\n[1] EditText hello editable")),tools).calls.single()
        assertEquals("finish",end.name)
        assertTrue(end.argumentsJson.contains("No message sent"))
    }
    @Test fun unrecognizedSelectionNeverOpensDraft()=runBlocking{
        val client=WhatsAppDraftClient(WhatsAppDraftClient.Request("WhatsApp","mom","hello"),listOf("com.whatsapp.w4b")){n}
        val first=client.next("",emptyList(),tools).calls.single()
        val end=client.next("",listOf(InputItem.FunctionOutput(first.callId,"User answered: someone else")),tools).calls.single()
        assertEquals("finish",end.name)
    }
    @Test fun unsafeOrLocalNumbersAreNotGuessed(){
        assertNull(WhatsAppDraftClient.draftUri("evil.app",n.number,"hello"))
        assertNull(WhatsAppDraftClient.draftUri("com.whatsapp.w4b","89123456789","hello"))
        val uri=WhatsAppDraftClient.draftUri("com.whatsapp.w4b",n.number,"A&B#Intent;package=evil;end")!!
        assertTrue(uri.contains("A%26B%23Intent%3Bpackage%3Devil%3Bend"))
    }

    @Test fun explicitSendRequiresVerifiedDraftAndOneConfirmedTap()=runBlocking{
        val r=WhatsAppDraftClient.parse("send mom in WhatsApp: hello")!!
        assertTrue(r.sendRequested)
        val client=WhatsAppDraftClient(r,listOf("com.whatsapp")){n}
        val ts=tools+ToolSpec("tap","tap",buildJsonObject{})
        val first=client.next("",emptyList(),ts).calls.single()
        val open=client.next("",listOf(InputItem.FunctionOutput(first.callId,"User answered: "+n.shown)),ts).calls.single()
        val before="app: com.whatsapp | screen 720x1600\n[1] EditText \"hello\" editable\n[2] ImageButton \"Send\" clickable"
        val tap=client.next("",listOf(InputItem.FunctionOutput(open.callId,before)),ts).calls.single()
        assertEquals("tap",tap.name)
        assertTrue(tap.argumentsJson.contains("\"risk\":\"send\""))
        val read=client.next("",listOf(InputItem.FunctionOutput(tap.callId,"OK")),ts).calls.single()
        assertEquals("get_screen",read.name)
        val after="app: com.whatsapp | screen 720x1600\n[1] TextView \"hello\"\n[2] EditText \"Message\" editable"
        val done=client.next("",listOf(InputItem.FunctionOutput(read.callId,after)),ts).calls.single()
        assertEquals("finish",done.name)
        assertTrue(done.argumentsJson.contains("new matching message"))
    }
    @Test fun complexTaskIsNotSwallowedAsMessage(){
        assertNull(WhatsAppDraftClient.parse("Open whatsapp and say my mom hello then open Telegram"))
        assertTrue(DeviceIntent.compound("Write mom then open Telegram"))
    }
}
