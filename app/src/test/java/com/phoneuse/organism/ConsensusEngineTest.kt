package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ModelClient
import com.phoneuse.model.ModelTurn
import com.phoneuse.model.ToolSpec
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ConsensusEngineTest {
    private class Stub(vararg values: String?) : ModelClient {
        private val responses = values.toMutableList()
        var calls = 0
        override suspend fun next(instructions: String, input: List<InputItem>, tools: List<ToolSpec>,
                                  onTextDelta: (String) -> Unit): ModelTurn {
            assertTrue(tools.isEmpty())
            calls++
            return ModelTurn(responses.removeAt(0), emptyList(), null)
        }
    }
    private val kind = ReasoningPolicy.Kind.VERIFIABLE_REASONING
    private val normal = Homeostasis.Mode.NORMAL
    private val verify: (String) -> String? = { it.toIntOrNull()?.toString() }

    @Test fun majorityUsesOriginalAnswerAndSkipsJudge() = runBlocking {
        val c = Stub("04", "4", "5")
        val judge = Stub("1")
        val result = ConsensusEngine().solve("2+2", kind, normal, 4, c, judge, verify)
        assertEquals(ConsensusEngine.Decision.MAJORITY, result.decision)
        assertEquals("04", result.answer)
        assertEquals(3, c.calls)
        assertEquals(0, judge.calls)
    }

    @Test fun judgeSelectsWithoutRewriting() = runBlocking {
        val c = Stub("4", "5", "6")
        val result = ConsensusEngine().solve("test", kind, normal, 4, c, Stub("2"), verify)
        assertEquals(ConsensusEngine.Decision.JUDGE, result.decision)
        assertEquals("5", result.answer)
        assertEquals(4, result.attempted)
    }

    @Test fun rejectsJudgeFreeTextAndMissingVotes() = runBlocking {
        val result = ConsensusEngine().solve("test", kind, normal, 4, Stub("4", "5", null), Stub("The answer is 4"), verify)
        assertEquals(ConsensusEngine.Decision.NEEDS_ESCALATION, result.decision)
        assertNull(result.answer)
        val missing = ConsensusEngine().solve("test", kind, normal, 3, Stub("4", null, null), null, verify)
        assertEquals(ConsensusEngine.Decision.NEEDS_ESCALATION, missing.decision)
    }

    @Test fun deviceActionsNeverRunCandidates() = runBlocking {
        val c = Stub("4")
        val result = ConsensusEngine().solve("send a message", ReasoningPolicy.Kind.DEVICE_ACTION, normal, 6, c, null, verify)
        assertEquals(ConsensusEngine.Decision.NOT_APPLICABLE, result.decision)
        assertEquals(0, c.calls)
    }

    @Test fun conservationReducesCalls() = runBlocking {
        val c = Stub("4")
        val result = ConsensusEngine().solve("test", kind, Homeostasis.Mode.CONSERVE, 6, c, null, verify)
        assertEquals(ConsensusEngine.Decision.SINGLE, result.decision)
        assertEquals(1, c.calls)
    }
}
