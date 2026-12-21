package com.phoneuse.organism

import org.junit.Assert.*
import org.junit.Test

class BotHandoffTest {
    private val id="0123456789abcdef0123456789abcdef"
    @Test fun roundTripPublicSearch(){
        val a=BotHandoff(id,"search_public","Moscow cello events")
        assertTrue(a.valid())
        assertEquals(a,BotHandoff.parse(a.encode()))
        assertEquals("bot_"+id+"_search_public",a.queueId())
    }
    @Test fun noArbitraryCommandsOrSend(){
        assertFalse(BotHandoff(id,"send",recipient="+12345678901",message="test").valid())
        assertFalse(BotHandoff(id,"search_public","test",message="send").valid())
        assertNull(BotHandoff.parse("Bot handoff: {\"jobId\":\""+id+"\",\"kind\":\"shell\"}"))
    }
    @Test fun draftRequiresExplicitNumberAndBody(){
        val a=BotHandoff(id,"whatsapp_draft",recipient="+12345678901",message="Test draft")
        assertEquals(a,BotHandoff.parse(a.encode()))
        assertFalse(a.copy(recipient="unknown").valid())
        assertFalse(a.copy(message="").valid())
    }
    @Test fun privateEndpointsOnly(){
        assertEquals("http://127.0.0.1:18341",BotConnection.endpoint("http://127.0.0.1:18341"))
        assertNull(BotConnection.endpoint("http://192.168.1.1:18341"))
        assertNull(BotConnection.endpoint("https://example.com"))
        assertNull(BotConnection.endpoint("https://a.ts.net/other"))
        assertEquals("https://a.ts.net",BotConnection.endpoint("https://a.ts.net"))
    }
}
