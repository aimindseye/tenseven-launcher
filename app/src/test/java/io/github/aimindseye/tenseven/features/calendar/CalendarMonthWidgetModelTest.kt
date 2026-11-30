package io.github.aimindseye.tenseven.features.calendar

import io.github.aimindseye.tenseven.model.D5TimeSpan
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
    fun busyRingsFollowBookedDaytimeHours() {
        val day = LocalDate.of(2026, 12, 3)
        val start = day.atTime(9, 0).toInstant(zone).toEpochMilli()
        val end = day.atTime(15, 0).toInstant(zone).toEpochMilli()
        val weeks = CalendarMonthWidgetModel.weeks(december, true, day, listOf(D5TimeSpan(start, end, false)), zone)
        val cells = weeks.flatten()
        assertEquals(180f, cells.first { it.date == day }.busySweep, 0.01f)
        assertEquals(0f, cells.first { it.date == day.plusDays(1) }.busySweep, 0f)
        val busy = cells.first { it.date == day }
        assertEquals("Open agenda for Thursday 3 December, today, has events", CalendarMonthWidgetModel.description(busy, Locale.UK))
        assertEquals("", CalendarMonthWidgetModel.description(MonthWidgetCell(null, false, 0f)))
    }

    @Test
    fun titleAndAgendaDatesRoundTrip() {
        assertEquals("December 2026", CalendarMonthWidgetModel.title(december, Locale.US))
        assertEquals(LocalDate.of(2026, 12, 3), CalendarMonthWidgetModel.date("2026-12-03"))
        assertNull(CalendarMonthWidgetModel.date("3 December"))
        assertNull(CalendarMonthWidgetModel.date(null))
    }
}
