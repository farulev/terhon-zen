package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ToolSpec
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class LexilizeClientTest {
    private val tools=listOf("open_uri","get_screen","finish").map{ToolSpec(it,it,buildJsonObject{})}
    @Test fun explicitVocabularyCommands(){
        assertEquals("evidence",LexilizeClient.parse("Add evidence to Lexilize"))
        assertEquals("make progress",LexilizeClient.parse("Save make progress in Lexilize Flashcards"))
        assertEquals("inevitable",LexilizeClient.parse("\u0414\u043e\u0431\u0430\u0432\u044c \u0441\u043b\u043e\u0432\u043e inevitable \u0432 Lexilize"))
        assertNull(LexilizeClient.parse("How do I add words to Lexilize?"))
    }
    @Test fun encodedTextCannotChangeTarget(){
        val uri=LexilizeClient.handoff("a;package=evil;end")
        assertTrue(uri.contains("package=com.lexilize.fc;"))
        assertTrue(uri.contains("a%3Bpackage%3Devil%3Bend"))
    }
    @Test fun draftNotClaimedAsSaved()=runBlocking{
        val client=LexilizeClient("evidence",true)
        val first=client.next("",emptyList(),tools).calls.single()
        assertEquals("open_uri",first.name)
        val last=client.next("",listOf(InputItem.FunctionOutput(first.callId,"app: com.lexilize.fc | screen 720x1600\n[1] EditText evidence")),tools).calls.single()
        assertEquals("finish",last.name)
        assertTrue(last.argumentsJson.contains("\"success\":false"))
        assertTrue(last.argumentsJson.contains("\"stay_in_app\":true"))
    }
}
