package com.phoneuse.organism

import org.junit.Assert.*
import org.junit.Test

class FocusCommandTest {
    @Test fun russianWithKind() {
        val r = FocusCommand.parse("фокус 25 минут математика")!!
        assertEquals(25, r.minutes); assertEquals(FocusCommand.Kind.ANALYTIC, r.kind)
    }
    @Test fun creative() { assertEquals(FocusCommand.Kind.CREATIVE, FocusCommand.parse("Запусти режим фокус на 40 мин: придумать идеи для дизайна")!!.kind) }
    @Test fun hours() { assertEquals(60, FocusCommand.parse("focus 1 hour")!!.minutes) }
    @Test fun english() { assertEquals(30, FocusCommand.parse("start focus session for 30 minutes study")!!.minutes) }
    @Test fun adhd() { assertEquals(FocusCommand.Kind.ADHD, FocusCommand.parse("фокус 20 минут сдвг")!!.kind) }
    @Test fun silent() { assertEquals(FocusCommand.Kind.SILENT, FocusCommand.parse("фокус 20 минут без звука")!!.kind) }
    @Test fun stop() {
        assertTrue(FocusCommand.parse("фокус стоп")!!.stop)
        assertTrue(FocusCommand.parse("останови фокус")!!.stop)
        assertTrue(FocusCommand.parse("stop focus")!!.stop)
    }
    @Test fun notCommands() {
        assertNull(FocusCommand.parse("фокус"))
        assertNull(FocusCommand.parse("что такое фокус 5 минут назад"))
        assertNull(FocusCommand.parse("фокус 1 минут"))
        assertNull(FocusCommand.parse("фокус 500 минут"))
        assertNull(FocusCommand.parse("открой камеру"))
    }
}
