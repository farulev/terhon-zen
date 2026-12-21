package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ToolSpec
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class DeviceIntentTest {
    @Test fun flashlightIntent() {
        assertEquals(true,DeviceIntent.flashlight("turn on the light on my phone"))
        assertEquals(true,DeviceIntent.flashlight("Hi, please turn on the flashlight"))
        assertEquals(false,DeviceIntent.flashlight("turn the torch off"))
        assertEquals(true,DeviceIntent.flashlight("\u0412\u043a\u043b\u044e\u0447\u0438 \u0444\u043e\u043d\u0430\u0440\u0438\u043a"))
        assertEquals(false,DeviceIntent.flashlight("\u0412\u044b\u043a\u043b\u044e\u0447\u0438 \u0444\u043e\u043d\u0430\u0440\u0438\u043a"))
        assertNull(DeviceIntent.flashlight("Don't turn on the light"))
        assertNull(DeviceIntent.flashlight("How do I turn on the light?"))
    }
    @Test fun nativeTorchToolExactlyOnce()=runBlocking{
        val client=FlashlightClient(true)
        val tools=listOf("flashlight","finish").map{ToolSpec(it,it,buildJsonObject{})}
        val first=client.next("",emptyList(),tools).calls.single()
        assertEquals("flashlight",first.name)
        assertTrue(first.argumentsJson.contains("\"on\":true"))
        val end=client.next("",listOf(InputItem.FunctionOutput(first.callId,"OK: requested")),tools).calls.single()
        assertEquals("finish",end.name)
    }
    @Test fun deviceRoutingAndOrdinaryChat() {
        val installed=listOf("com.redshieldvpn.app" to "Red Shield VPN")
        assertNotNull(DeviceIntent.task("Hi, please turn on VPN Redshield",installed))
        assertNotNull(DeviceIntent.task("Turn on WiFi",installed))
        assertNotNull(DeviceIntent.task("Start calculator",installed))
        assertNull(DeviceIntent.task("How does Android work?",installed))
        assertNull(DeviceIntent.task("Write an essay about my phone",installed))
        assertNull(DeviceIntent.task("Do not open WhatsApp",installed))
        assertEquals(listOf("com.redshieldvpn.app"),LocalPhoneCommand.matchingPackages("Redshield",installed))
    }
    @Test fun multilingualMomAndExactMessage() {
        for(role in listOf("mom","mother","omoni","omaga","eomma","\u043c\u0430\u043c\u0430","\uc5c4\ub9c8","\uc5b4\uba38\ub2c8")){
            assertEquals("mom",ContactRoles.key(role))
            val draft=WhatsAppDraftClient.parse("Write my $role hello")!!
            assertEquals("mom",draft.recipient)
            assertEquals("hello",draft.message)
        }
    }
    @Test fun vpnLaunchAndMissingAppChoice()=runBlocking{
        val p="com.redshieldvpn.app"
        val apps=listOf(p to "Red Shield VPN")
        val tools=listOf("ask_user","open_app","finish","get_screen").map{ToolSpec(it,it,buildJsonObject{})}
        assertEquals("Redshield",VpnLaunchClient.parse("Hi, please turn on VPN Redshield"))
        assertNull(VpnLaunchClient.parse("Don't turn on VPN Redshield"))
        val found=VpnLaunchClient("Redshield",apps).next("",emptyList(),tools).calls.single()
        assertEquals("open_app",found.name)
        assertTrue(found.argumentsJson.contains(p))
        val missing=VpnLaunchClient("Unknown",apps)
        val choice=missing.next("",emptyList(),tools).calls.single()
        assertEquals("ask_user",choice.name)
        val end=missing.next("",listOf(InputItem.FunctionOutput(choice.callId,"User answered: Cancel")),tools).calls.single()
        assertEquals("finish",end.name)
    }
}
