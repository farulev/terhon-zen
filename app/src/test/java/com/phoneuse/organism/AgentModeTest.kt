package com.phoneuse.organism

import org.junit.Assert.*
import org.junit.Test

class AgentModeTest {
    @Test fun chatModeDoesNotInterpretEmbeddedTaskPrefix(){
        val text=AgentFirst.routed("Task: Open WhatsApp",false)
        assertEquals("Task: Open WhatsApp",AgentFirst.chat(text))
        assertNull(AgentFirst.task(text))
    }
    @Test fun agentModeDoesNotInterpretEmbeddedChatPrefix(){
        val text=AgentFirst.routed("Chat: Find clients",true)
        assertEquals("Chat: Find clients",AgentFirst.task(text))
        assertNull(AgentFirst.chat(text))
    }
    @Test fun taskCommandRemainsIntact(){
        val text="Open WhatsApp find sister and say hello"
        assertEquals(text,AgentFirst.task(AgentFirst.routed(text,true)))
    }
}
