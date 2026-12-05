package io.github.aimindseye.tenseven.tasks.core

import io.github.aimindseye.tenseven.design.agenda.AgendaWindow
import io.github.aimindseye.tenseven.tasks.platform.dueRows
import org.junit.Assert.assertEquals
import org.junit.Test

class TasksAgendaTest {
    @Test
    fun sharesOpenTasksDueInTheWindowOnly() {
        val tasks =
            listOf(
                TaskRecord(title = "Send deck", dueAtEpochMs = 18 * HOUR),
                TaskRecord(title = "Done already", dueAtEpochMs = 18 * HOUR, completed = true),
                TaskRecord(title = "Tomorrow", dueAtEpochMs = 30 * HOUR),
                TaskRecord(title = "No date"),
            )
        val rows = dueRows(tasks, AgendaWindow(17 * HOUR, 24 * HOUR))
        assertEquals(listOf("Send deck"), rows.map { it.title })
        assertEquals(18 * HOUR, rows.single().begin)
    }

    private companion object {
        const val HOUR = 3_600_000L
    }
}
