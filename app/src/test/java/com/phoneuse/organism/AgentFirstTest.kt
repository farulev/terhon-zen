package com.phoneuse.organism

import org.junit.Assert.*
import org.junit.Test

class AgentFirstTest {
    @Test fun explicitTaskAndConversationAreSeparate(){
        assertEquals("Open Telegram",AgentFirst.task("Task: Open Telegram"))
        assertEquals("What is a cello?",AgentFirst.chat("Chat: What is a cello?"))
        assertNull(AgentFirst.task("What is a cello?"))
        assertNull(AgentFirst.chat("Find cello clients and write them in WhatsApp"))
        assertNull(AgentFirst.task("Task: "))
    }
    @Test fun chainedIntentDoesNotRequireThen(){
        assertTrue(DeviceIntent.compound("Find cello clients and write them in WhatsApp"))
        assertTrue(DeviceIntent.compound("Open Telegram and read the chat"))
        assertFalse(DeviceIntent.compound("Find cello and violin music"))
        assertFalse(DeviceIntent.compound("Write a poem and a story"))
    }
}
