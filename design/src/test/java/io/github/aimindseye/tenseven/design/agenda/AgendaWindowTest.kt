package io.github.aimindseye.tenseven.design.agenda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgendaWindowTest {
    @Test
    fun parsesOnlySensibleWindows() {
        assertEquals(AgendaWindow(HOUR, 2 * HOUR), AgendaWindow.parse("$HOUR", "${2 * HOUR}"))
        assertNull(AgendaWindow.parse(null, "1"))
        assertNull(AgendaWindow.parse("5", "5"))
        assertNull(AgendaWindow.parse("-1", "5"))
        assertNull(AgendaWindow.parse("x", "5"))
        assertNull(AgendaWindow.parse("0", "${AgendaWindow.MAX_SPAN_MS + 1}"))
    }

    @Test
    fun holdsOverlappingEventsAndTasksDueInside() {
        val window = AgendaWindow(10 * HOUR, 12 * HOUR)
        assertTrue(window.holds(AgendaRow("Overlaps start", 9 * HOUR, 11 * HOUR, allDay = false)))
        assertFalse(window.holds(AgendaRow("Ends at start", 9 * HOUR, 10 * HOUR, allDay = false)))
        assertTrue(window.holds(AgendaRow("Task", 10 * HOUR, 10 * HOUR, allDay = false)))
        assertFalse(window.holds(AgendaRow("Task at end", 12 * HOUR, 12 * HOUR, allDay = false)))
    }

    private companion object {
        const val HOUR = 3_600_000L
    }
}
