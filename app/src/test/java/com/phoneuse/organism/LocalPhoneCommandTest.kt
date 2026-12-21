package com.phoneuse.organism

import org.junit.Assert.*
import org.junit.Test

class LocalPhoneCommandTest {
    @Test fun explicitLaunch() {
        assertEquals(LocalPhoneCommand.Command.Open("Telegram"), LocalPhoneCommand.parse("open Telegram"))
        assertEquals(LocalPhoneCommand.Command.Open("Kiwix"), LocalPhoneCommand.parse("открой Kiwix"))
        assertNull(LocalPhoneCommand.parse("How do I open Telegram?"))
        assertNull(LocalPhoneCommand.parse("open WhatsApp and delete chats"))
    }
    @Test fun exactDraft() {
        assertEquals(LocalPhoneCommand.Command.Draft("WhatsApp", "маме", "Привет"),
            LocalPhoneCommand.parse("Открой WhatsApp и напиши маме: Привет"))
        assertEquals(LocalPhoneCommand.Command.Draft("Telegram", "Alex", "Hi: test"),
            LocalPhoneCommand.parse("Open Telegram and message Alex: Hi: test"))
    }
    @Test fun politeCommandsAndNormalizedLauncherNames() {
        assertEquals(LocalPhoneCommand.Command.Open("Telegram"), LocalPhoneCommand.parse("Could you open Telegram?"))
        assertEquals(LocalPhoneCommand.Command.Open("Calculator"), LocalPhoneCommand.parse("Please open Calculator"))
        assertNull(LocalPhoneCommand.parse("How can I open Calculator?"))
        assertEquals(listOf("com.example.app"), LocalPhoneCommand.matchingPackages("My App", listOf("com.example.app" to "My-App")))
    }
    @Test fun playStoreAliases() {
        val installed = listOf("com.android.vending" to "Play Store", "com.other" to "Google Play")
        for (alias in listOf("Google Play", "Google Play Store", "Play Store", "Goofle Play", "com.android.vending", "\u043f\u043b\u0435\u0439 \u043c\u0430\u0440\u043a\u0435\u0442"))
            assertEquals(listOf("com.android.vending"), LocalPhoneCommand.matchingPackages(alias, installed))
        assertTrue(LocalPhoneCommand.matchingPackages("Google Play", emptyList()).isEmpty())
    }
    @Test fun ambiguityIsNotGuessed() {
        val installed = listOf("com.whatsapp" to "WhatsApp", "com.whatsapp.w4b" to "WA Business")
        assertEquals(2, LocalPhoneCommand.matchingPackages("WhatsApp", installed).size)
        assertEquals(listOf("com.whatsapp.w4b"), LocalPhoneCommand.matchingPackages("WhatsApp Business", installed))
        assertTrue(LocalPhoneCommand.matchingPackages("Unknown", installed).isEmpty())
    }
}
