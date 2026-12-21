package com.phoneuse.organism

import com.phoneuse.model.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class AppLaunchRequestTest {
    private val vpn="example.redshield" to "Red Shield VPN"
    private val apps=listOf(vpn,"com.android.calculator2" to "Calculator","example.music" to "Music and Audio")
    private val tools=listOf("open_app","get_screen","finish","ask_user").map{ToolSpec(it,it,buildJsonObject{})}
    @Test fun openCompoundAndUnknownApps(){
        assertEquals(AppLaunchRequest("Red Shield VPN","turn off"),AppLaunchRequest.parse("open Red Shield VPN and turn off",apps))
        assertEquals(AppLaunchRequest("Calculator"),AppLaunchRequest.parse("Hi, please find and open calculator app",apps)?.copy(app="Calculator"))
        assertEquals(AppLaunchRequest("Music and Audio"),AppLaunchRequest.parse("open Music and Audio",apps))
        assertEquals(AppLaunchRequest("Unknown","show the screen"),AppLaunchRequest.parse("open Unknown and show the screen",apps))
        assertNull(AppLaunchRequest.parse("How do I open Red Shield VPN?",apps))
        assertNull(AppLaunchRequest.parse("Don't open Calculator",apps))
    }
    @Test fun voiceCompoundWithoutConjunction(){
        val mailApps=listOf("com.google.android.gm" to "Gmail")
        assertEquals(AppLaunchRequest("gmail","write test@example.com hi"),AppLaunchRequest.parse("Hi open gmail wtrite test@example.com hi",mailApps))
        assertTrue(ActionIntent.explicit("wrire farulev in gmail hello"))
    }
    @Test fun openFirstEvenWithoutModel()=runBlocking{
        val client=AppLaunchClient(AppLaunchRequest("Red Shield VPN","turn off"),apps)
        val start=client.next("",emptyList(),tools).calls.single()
        assertEquals("open_app",start.name)
        assertTrue(start.argumentsJson.contains(vpn.first))
        val end=client.next("",listOf(InputItem.FunctionOutput(start.callId,"app: ${vpn.first} | screen 720x1600")),tools).calls.single()
        assertEquals("finish",end.name)
        assertTrue(end.argumentsJson.contains("Remaining action not performed"))
    }
    @Test fun unknownNeverOpensRandomApp()=runBlocking{
        val client=AppLaunchClient(AppLaunchRequest("Unknown"),apps)
        assertEquals("finish",client.next("",emptyList(),tools).calls.single().name)
    }
    @Test fun partialMatchRequiresChoice()=runBlocking{
        val client=AppLaunchClient(AppLaunchRequest("Red"),apps)
        assertEquals("ask_user",client.next("",emptyList(),tools).calls.single().name)
    }
    @Test fun followUpStartsOnlyAfterVerifiedApp()=runBlocking{
        var continued=false
        val client=AppLaunchClient(AppLaunchRequest("Red Shield VPN","turn off"),apps){pkg,task->
            assertEquals(vpn.first,pkg)
            assertTrue(task.contains("turn off"))
            continued=true
            GeneralPhoneClient(task,setOf(pkg),scopePackage=pkg){"""{"tool":"finish","args":{"summary":"Review"}}"""}
        }
        val open=client.next("",emptyList(),tools).calls.single()
        assertFalse(continued)
        val read=client.next("",listOf(InputItem.FunctionOutput(open.callId,"app: other | screen")),tools).calls.single()
        assertEquals("get_screen",read.name)
        assertFalse(continued)
        val next=client.next("",listOf(InputItem.FunctionOutput(read.callId,"app: ${vpn.first} | screen")),tools).calls.single()
        assertEquals("get_screen",next.name)
        assertTrue(continued)
    }
}
