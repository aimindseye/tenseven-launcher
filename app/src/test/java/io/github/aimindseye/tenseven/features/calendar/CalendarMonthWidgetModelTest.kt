package io.github.aimindseye.tenseven.features.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale

class CalendarMonthWidgetModelTest {
    private val zone = ZoneOffset.UTC
    private val december = YearMonth.of(2026, 12) // 1 December 2026 is a Tuesday.

    @Test
    fun weeksStartOnTheChosenWeekdayAndPadToWholeWeeks() {
        val sunday = CalendarMonthWidgetModel.weeks(december, false, LocalDate.of(2026, 12, 1), emptyList(), zone)
        assertEquals(5, sunday.size)
        assertTrue(sunday.all { it.size == 7 })
        assertNull(sunday[0][1].date)
        assertEquals(LocalDate.of(2026, 12, 1), sunday[0][2].date)
        assertTrue(sunday[0][2].today)
        assertNull(sunday.last().last().date)
        val monday = CalendarMonthWidgetModel.weeks(december, true, LocalDate.of(2026, 1, 1), emptyList(), zone)
        assertEquals(LocalDate.of(2026, 12, 1), monday[0][1].date)
        assertTrue(monday.flatten().none { it.today })
        assertEquals(31, monday.flatten().count { it.date != null })
        assertEquals(listOf("S", "M", "T", "W", "T", "F", "S"), CalendarMonthWidgetModel.weekdayLabels(false, Locale.US))
        assertEquals("M", CalendarMonthWidgetModel.weekdayLabels(true, Locale.US).first())
    }

    @Test
    fun ringsMatchTheAppsMonthView() {
        val day = LocalDate.of(2026, 12, 3)

        fun at(hour: Int) = day.atTime(hour, 0).toInstant(zone).toEpochMilli()
        val events =
            listOf(
                // 06:00 to 12:00: a quarter of the day, starting a quarter past midnight at the top.
                D5R2Event(1, 7, "Early", at(6), at(12), false),
                // An all-day event and an evening one still mark the day, as in the app.
                D5R2Event(
                    2,
                    8,
                    "Holiday",
                    at(0),
                    day
                        .plusDays(1)
                        .atStartOfDay(zone)
                        .toInstant()
                        .toEpochMilli(),
                    true,
                ),
                D5R2Event(3, 7, "Dinner", at(21), at(22), false),
            )
        val weeks = CalendarMonthWidgetModel.weeks(december, true, day, events, zone)
        val arcs = weeks.flatten().first { it.date == day }.arcs
        assertEquals(arcs, CalendarMonthRings.arcs(day, events, zone))
        assertEquals(3, arcs.size)
        assertEquals(DayArc(7, 0f, 90f, 0), arcs[0])
        assertEquals(360f, arcs[1].sweep, 0.01f)
        assertEquals(8L, arcs[1].calendarId)
        assertEquals(2, arcs[2].layer)
        assertTrue(
            weeks
                .flatten()
                .first { it.date == day.plusDays(1) }
                .arcs
                .isEmpty(),
        )
        val busy = weeks.flatten().first { it.date == day }
        assertEquals("Open agenda for Thursday 3 December, today, has events", CalendarMonthWidgetModel.description(busy, Locale.UK))
        assertEquals("", CalendarMonthWidgetModel.description(MonthWidgetCell(null, false, emptyList())))
    }

    @Test
    fun titleAndAgendaDatesRoundTrip() {
        assertEquals("December 2026", CalendarMonthWidgetModel.title(december, Locale.US))
        assertEquals(LocalDate.of(2026, 12, 3), CalendarMonthWidgetModel.date("2026-12-03"))
        assertNull(CalendarMonthWidgetModel.date("3 December"))
        assertNull(CalendarMonthWidgetModel.date(null))
    }
}
