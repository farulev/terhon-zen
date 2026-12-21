package com.phoneuse.organism

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

class LocalWorkspaceTest {
    private val item = WorkspaceItem("test","Summarize supplied facts","Test fixture",1)
    @Test fun resumePreservesCheckpointAndInvalidatesOldWorker() {
        val planned=item.copy(plan="Outline")
        val resumed=planned.restart()
        assertEquals("Outline",resumed.plan)
        assertFalse(resumed.accepts(0))
        assertTrue(resumed.accepts(1))
        assertFalse(resumed.pause().accepts(1))
        assertFalse(resumed.pause().accepts(2))
    }
    @Test fun completedJobCannotBeExecutedAgain() {
        val completed=item.copy(answer="Final draft")
        assertTrue(completed.complete)
        assertFalse(completed.accepts(0))
    }
    @Test fun durableCheckpointRoundTrip() {
        val checkpoint=item.copy(plan="Outline",generation=2,error="Test stop")
        assertEquals(checkpoint,Json.decodeFromString<WorkspaceItem>(Json.encodeToString(checkpoint)))
    }
    @Test fun promptsFitExistingLocalModel() {
        val maximum=item.copy(goal="x".repeat(400),source="y".repeat(550),plan="z".repeat(300))
        assertTrue(WorkspacePrompts.plan(maximum).length<=1600)
        assertTrue(WorkspacePrompts.answer(maximum).length<=1600)
        assertTrue(WorkspacePrompts.answer(maximum).contains("Never claim any external action happened"))
    }
}
