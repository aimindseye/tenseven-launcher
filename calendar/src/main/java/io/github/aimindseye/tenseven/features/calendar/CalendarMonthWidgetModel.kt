package io.github.aimindseye.tenseven.features.calendar

import io.github.aimindseye.tenseven.model.D5CalendarBusy
import io.github.aimindseye.tenseven.model.D5TimeSpan
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** One day square of the month widget. [date] is null for the padding before the 1st and after the last day. */
internal data class MonthWidgetCell(
    val date: LocalDate?,
    val today: Boolean,
    val busySweep: Float,
)

/** The month widget's content: the same busy rings as the Calendar app's month view, as plain data. */
internal object CalendarMonthWidgetModel {
    /** ISO date (yyyy-MM-dd) the Calendar app opens as that day's agenda. */
    const val EXTRA_DATE = "io.github.aimindseye.tenseven.calendar.extra.DATE"

    private const val DAYS_PER_WEEK = 7

    fun weekdayLabels(
        mondayStart: Boolean,
        locale: Locale = Locale.getDefault(),
    ): List<String> {
        val first = if (mondayStart) java.time.DayOfWeek.MONDAY else java.time.DayOfWeek.SUNDAY
        return (0 until DAYS_PER_WEEK).map { first.plus(it.toLong()).getDisplayName(TextStyle.NARROW, locale) }
    }

    /** Weeks of seven cells; [spans] colour each day's ring by booked time between 08:00 and 20:00. */
    fun weeks(
        month: YearMonth,
        mondayStart: Boolean,
        today: LocalDate,
        spans: List<D5TimeSpan>,
        zone: ZoneId,
    ): List<List<MonthWidgetCell>> {
        val firstWeekday = month.atDay(1).dayOfWeek.value
        val before = if (mondayStart) firstWeekday - 1 else firstWeekday % DAYS_PER_WEEK
        val days =
            (1..month.lengthOfMonth()).map { day ->
                val date = month.atDay(day)
                MonthWidgetCell(date, date == today, D5CalendarBusy.sweep(date, spans, zone))
            }
        val blank = MonthWidgetCell(null, today = false, busySweep = 0f)
        val cells = List(before) { blank } + days
        val padded = cells + List((DAYS_PER_WEEK - cells.size % DAYS_PER_WEEK) % DAYS_PER_WEEK) { blank }
        return padded.chunked(DAYS_PER_WEEK)
    }

    fun title(
        month: YearMonth,
        locale: Locale = Locale.getDefault(),
    ): String = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))

    /** Spoken label for a day square, for TalkBack and keyboard focus. */
    fun description(
        cell: MonthWidgetCell,
        locale: Locale = Locale.getDefault(),
    ): String {
        val date = cell.date ?: return ""
        val name = date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale))
        val busy = if (cell.busySweep > 0f) ", has events" else ""
        val today = if (cell.today) ", today" else ""
        return "Open agenda for $name$today$busy"
    }

    /** The date an agenda link asks for, or null when it is missing or malformed. */
    fun date(value: String?): LocalDate? = value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
}
