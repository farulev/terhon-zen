package com.phoneuse.organism

import com.phoneuse.model.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class ActionIntentTest {
    @Test fun explicitActionsAndMissingTargets(){
        for(s in listOf("Open unknown app","Find SpaceX","Turn off WiFi","Check","Check battery","Write an email"))
            assertTrue(s,ActionIntent.explicit(s))
        assertTrue(ActionIntent.missingTarget("Check"))
        assertTrue(ActionIntent.missingTarget("Turn off"))
        assertFalse(ActionIntent.missingTarget("Check email"))
        assertFalse(ActionIntent.explicit("Don't open Google"))
        assertFalse(ActionIntent.explicit("How do I turn on WiFi?"))
        assertFalse(ActionIntent.explicit("Write an essay about my phone"))
    }
    @Test fun findResolvesInstalledAppsFirst(){
        val apps=listOf("org.telegram.messenger" to "Telegram","example.vpn" to "Red Shield VPN")
        assertEquals(AppLaunchRequest("Telegram"),ActionIntent.installedTarget("Find Telegram",apps))
        assertEquals(AppLaunchRequest("Red Shield","turn off"),ActionIntent.installedTarget("Turn off Red Shield",apps))
        assertEquals("SpaceX",ActionIntent.publicQuery("Find SpaceX"))
        assertNull(ActionIntent.publicQuery("Find my mother's number"))
        assertNull(ActionIntent.publicQuery("Find clients and send them messages"))
    }
    @Test fun explicitEmailDraftPreservesLiteralBody(){
        val d=EmailDraftRequest.parse("Hi open gmail wtrite test@example.com \"hi\"")!!
        assertEquals("test@example.com",d.recipient)
        assertEquals("hi",d.body)
        assertTrue(d.gmailOnly)
        assertTrue(d.uri("com.google.android.gm").contains("?body=hi#Intent"))
        val special=EmailDraftRequest.parse("write an email to test@example.com: Hello & goodbye; #1")!!
        assertTrue(special.uri("com.google.android.gm").contains("Hello%20%26%20goodbye%3B%20%231"))
        assertNull(EmailDraftRequest.parse("send an email to test@example.com: hi"))
        assertNull(EmailDraftRequest.parse("how to write an email to test@example.com: hi"))
    }
    @Test fun mailComposeOpensEditorAndNeverSends()=runBlocking{
        assertTrue(ActionIntent.composeMail("Write an email"))
        assertTrue(ActionIntent.composeMail("Hi, please compose a new email"))
        assertFalse(ActionIntent.composeMail("How do I write an email?"))
        val client=EmailComposeClient(listOf("com.google.android.gm" to "Gmail"))
        val tools=listOf("open_uri","get_screen","finish","ask_user").map{ToolSpec(it,it,buildJsonObject{})}
        val start=client.next("",emptyList(),tools).calls.single()
        assertEquals("open_uri",start.name)
        assertTrue(start.argumentsJson.contains("android.intent.action.SENDTO"))
        assertTrue(start.argumentsJson.contains("package=com.google.android.gm"))
        val end=client.next("",listOf(InputItem.FunctionOutput(start.callId,"app: com.google.android.gm | screen\n[1] EditText Subject editable")),tools).calls.single()
        assertEquals("finish",end.name)
        assertTrue(end.argumentsJson.contains("No email sent"))
    }
}
