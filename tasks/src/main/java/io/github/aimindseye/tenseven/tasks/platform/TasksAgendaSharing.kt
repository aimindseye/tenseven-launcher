package io.github.aimindseye.tenseven.tasks.platform

import android.content.Context
import io.github.aimindseye.tenseven.design.agenda.AgendaProvider
import io.github.aimindseye.tenseven.design.agenda.AgendaRow
import io.github.aimindseye.tenseven.design.agenda.AgendaWindow
import io.github.aimindseye.tenseven.design.agenda.WorkAgendaService
import io.github.aimindseye.tenseven.tasks.core.TaskRecord

/** This copy's open tasks due in a window. A task's due time is its begin and end. */
internal fun taskRows(
    context: Context,
    window: AgendaWindow,
): List<AgendaRow> = dueRows(taskRepository(context).list(), window)

/** Open tasks with a due time inside [window] (pure, for tests). */
internal fun dueRows(
    tasks: List<TaskRecord>,
    window: AgendaWindow,
): List<AgendaRow> =
    tasks
        .filter { !it.completed }
        .mapNotNull { task -> task.dueAtEpochMs?.let { AgendaRow(task.title, it, it, allDay = false) } }
        .filter(window::holds)

/** The Work copy's tasks, for its Personal copy only (not exported). */
class TasksWorkAgendaService : WorkAgendaService() {
    override fun rows(window: AgendaWindow): List<AgendaRow> = taskRows(this, window)
}

/**
 * Personal and Work tasks due, for other TenSeven apps such as Cosgrove:
 * `content://io.github.aimindseye.tenseven.tasks.agenda/tasks?from=&to=` (docs/2.0/TENSEVEN_AGENDA.md).
 * Every task here has a time, so `has_time` is always 1.
 */
class TasksAgendaProvider : AgendaProvider() {
    override val path = "tasks"
    override val columns = arrayOf("title", "due", "has_time", SPACE)
    override val workService = TasksWorkAgendaService::class.java

    override fun ownRows(window: AgendaWindow): List<AgendaRow> = context?.let { taskRows(it, window) }.orEmpty()

    override fun values(row: AgendaRow): List<Any?> = listOf(row.title, row.begin, if (row.allDay) 0 else 1)
}
