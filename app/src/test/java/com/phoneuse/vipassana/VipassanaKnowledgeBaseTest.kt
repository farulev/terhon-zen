package com.phoneuse.vipassana

import org.junit.Assert.*
import org.junit.Test

class VipassanaKnowledgeBaseTest {

    @Test
    fun kb_loadsAll24EntriesWithCompleteFields() {
        assertEquals(24, VipassanaKnowledgeBase.ENTRIES.size)
        val ids = VipassanaKnowledgeBase.ENTRIES.map { it.id }.toSet()
        assertEquals("All 24 KB entry IDs must be unique", 24, ids.size)
        for (e in VipassanaKnowledgeBase.ENTRIES) {
            assertTrue("id non-blank", e.id.isNotBlank())
            assertTrue("tradition non-blank for ${e.id}", e.tradition.isNotBlank())
            assertTrue("titleRu non-blank for ${e.id}", e.titleRu.isNotBlank())
            assertTrue("titleEn non-blank for ${e.id}", e.titleEn.isNotBlank())
            assertTrue("ru non-blank for ${e.id}", e.ru.length >= 80)
            assertTrue("en non-blank for ${e.id}", e.en.length >= 80)
            assertTrue("tags non-empty for ${e.id}", e.tags.isNotEmpty())
        }
    }

    @Test
    fun bm25_retrievesExpectedTopicEntries() {
        val cases = listOf(
            "Как делать сканирование тела в випассане?" to "vipassana_body_scan",
            "Как начать практику анапаны и наблюдения дыхания у ноздрей?" to "anapana",
            "Что такое Четыре благородные истины в буддизме?" to "four_noble_truths",
            "Расскажи про Дзен, дзадзэн и коаны" to "zen_chan_seon",
            "Что такое Ваджраяна и тибетский буддизм?" to "vajrayana_tibetan",
            "Как практиковать метта-бхавану и любящую доброту?" to "brahma_viharas_metta",
            "Как правильно сидеть если болят колени и спина?" to "posture_pain",
            "Какие бинауральные ритмы и звуки есть в Terhon Zen?" to "sound_binaural_terhon",
        )
        for ((query, expectedId) in cases) {
            val hits = VipassanaKnowledgeBase.search(query, maxResults = 3)
            assertTrue(
                "Expected $expectedId in top hits for '$query', got ${hits.map { it.id }}",
                hits.any { it.id == expectedId },
            )
            assertEquals(
                "Expected $expectedId as top-1 hit for '$query', got ${hits.map { it.id }}",
                expectedId,
                hits.first().id,
            )
        }
    }

    @Test
    fun greetingIsolation_returnsZeroRagHitsAndCleanReply() {
        val greetings = listOf(
            "Привет, как дела?",
            "Привет",
            "Здравствуйте",
            "Добрый день!",
            "Hi",
            "Hello, how are you?",
        )
        for (g in greetings) {
            val hits = VipassanaKnowledgeBase.search(g, maxResults = 2)
            assertTrue("Plain greeting '$g' must return 0 RAG hits, got ${hits.map { it.id }}", hits.isEmpty())
            assertTrue("Plain greeting '$g' must be detected by isSimpleGreeting", VipassanaKnowledgeBase.isSimpleGreeting(g))
        }

        val ruReply = VipassanaKnowledgeBase.greetingReply(ru = true)
        assertFalse("Russian greeting must not contain broken grammar", ruReply.contains("рада"))
        assertFalse("Russian greeting must not hallucinate training", ruReply.contains("обучение"))
    }

    @Test
    fun greetingWithRealQuestion_stillRetrievesKnowledge() {
        val q = "Привет, расскажи про випассану"
        val hits = VipassanaKnowledgeBase.search(q, maxResults = 2)
        assertTrue("Greeting + topic question must retrieve KB", hits.isNotEmpty())
        assertEquals("vipassana_body_scan", hits.first().id)
        assertFalse("Greeting + topic question must NOT be treated as pure greeting", VipassanaKnowledgeBase.isSimpleGreeting(q))
    }

    @Test
    fun systemPrompt_preservesBrandingAndOmitsReferenceOnEmptyHits() {
        val emptyPrompt = VipassanaKnowledgeBase.buildSystemPrompt(ru = true, kbHits = emptyList())
        assertTrue(emptyPrompt.contains("встроенный ИИ-помощник по медитации"))
        assertFalse("Must never use forbidden branding", emptyPrompt.contains("ИИ-проводник"))
        assertFalse("Must not inject Reference block when kbHits is empty", emptyPrompt.contains("Reference:"))

        val hits = VipassanaKnowledgeBase.search("Четыре благородные истины", maxResults = 1)
        val groundedPrompt = VipassanaKnowledgeBase.buildSystemPrompt(ru = true, kbHits = hits)
        assertTrue("Grounded prompt must include Reference block", groundedPrompt.contains("Reference:"))
        assertTrue("Grounded prompt must include entry content", groundedPrompt.contains("Четыре благородные истины"))
    }
}
