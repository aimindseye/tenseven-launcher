package io.github.aimindseye.tenseven.features.calendar

import android.content.Context
import io.github.aimindseye.tenseven.design.agenda.AgendaProvider
import io.github.aimindseye.tenseven.design.agenda.AgendaRow
import io.github.aimindseye.tenseven.design.agenda.AgendaWindow
import io.github.aimindseye.tenseven.design.agenda.WorkAgendaService

/** This copy's events in a window: the calendars it shows (the ones picked in Calendars & accounts). */
internal fun calendarRows(
    context: Context,
    window: AgendaWindow,
): List<AgendaRow> {
    val repository = D5CalendarRepository(context)
    val visible = repository.sources().map { it.id }.toSet()
    val selected =
        context
            .getSharedPreferences(CalendarMonthRings.PREFS, Context.MODE_PRIVATE)
            .getStringSet(CalendarMonthRings.SELECTED_IDS, null)
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
    return repository
        .between(window.from, window.to, selected, visible)
        .map { AgendaRow(it.title, it.startMillis, it.endMillis, it.allDay) }
}

/** The Work copy's events, for its Personal copy only (not exported). */
class CalendarWorkAgendaService : WorkAgendaService() {
    override fun rows(window: AgendaWindow): List<AgendaRow> = calendarRows(this, window)
}

/**
 * Personal and Work events for other TenSeven apps such as Cosgrove:
 * `content://io.github.aimindseye.tenseven.calendar.agenda/events?from=&to=` (docs/2.0/TENSEVEN_AGENDA.md).
 */
class CalendarAgendaProvider : AgendaProvider() {
    override val path = "events"
    override val columns = arrayOf("title", "begin", "end", "all_day", SPACE)
    override val workService = CalendarWorkAgendaService::class.java

    override fun ownRows(window: AgendaWindow): List<AgendaRow> = context?.let { calendarRows(it, window) }.orEmpty()

    override fun values(row: AgendaRow): List<Any?> = listOf(row.title, row.begin, row.end, if (row.allDay) 1 else 0)
}
