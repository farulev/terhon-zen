package com.phoneuse.organism
import org.junit.Assert.*
import org.junit.Test
class SessionCleanupTest {
    @Test fun startupDoesNotReplayOldSessions() {
        val tasks=listOf(QueuedPhoneTask("a","old","queued"),QueuedPhoneTask("b","old","running"),QueuedPhoneTask("bot_c","handoff","queued"))
        assertTrue(PhoneTaskQueue.retireOld(tasks).all { it.state=="review" })
    }
    @Test fun freshManualTaskDoesNotReplayPreviousManualQueue() {
        val tasks=listOf(QueuedPhoneTask("a","old","queued"),QueuedPhoneTask("bot_b","handoff","queued"),QueuedPhoneTask("c","old","review"))
        assertEquals(listOf("review","queued","review"),PhoneTaskQueue.retireManual(tasks).map{it.state})
    }
}
