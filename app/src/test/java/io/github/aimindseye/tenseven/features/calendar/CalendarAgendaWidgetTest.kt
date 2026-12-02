package io.github.aimindseye.tenseven.features.calendar

import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import io.github.aimindseye.tenseven.calendar.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CalendarAgendaWidgetTest {
    private val zone: ZoneId = ZoneId.of("America/New_York")
    private val today = LocalDate.of(2026, 12, 2)
    private val now =
        today
            .atTime(18, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    private fun at(
        day: LocalDate,
        hour: Int,
    ) = day
        .atTime(hour, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    private fun allDay(day: LocalDate) =
        D5R2Event(
            9,
            1,
            "Holiday",
            day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            day
                .plusDays(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
            true,
        )

    @Test
    fun groupsUpcomingEventsUnderTheirDays() {
        val events =
            listOf(
                D5R2Event(1, 1, "Lunch", at(today, 12), at(today, 13), false), // over
                D5R2Event(2, 1, "Dinner", at(today, 19), at(today, 21), false),
                D5R2Event(3, 2, "Standup", at(today.plusDays(1), 9), at(today.plusDays(1), 10), false),
                allDay(today), // ends at 19:00 here, but it is still today's holiday
                D5R2Event(4, 1, "Far off", at(today.plusDays(20), 9), at(today.plusDays(20), 10), false),
            )
        val lines = CalendarAgendaModel.lines(events, now, zone)
        assertEquals(
            listOf("day $today", "Holiday", "Dinner", "day ${today.plusDays(1)}", "Standup"),
            lines.map {
                when (it) {
                    is AgendaLine.Day -> "day ${it.date}"
                    is AgendaLine.Event -> it.event.title
                }
            },
        )
        // Room for a heading and one event: never a heading left alone at the bottom.
        assertEquals(2, CalendarAgendaModel.fit(lines, 110).size)
        assertTrue(CalendarAgendaModel.fit(lines, 60).isEmpty())
        assertEquals("Today", CalendarAgendaModel.dayLabel(today, today, "Today", "Tomorrow"))
        assertEquals("Friday 4 December", CalendarAgendaModel.dayLabel(today.plusDays(2), today, "Today", "Tomorrow", Locale.UK))
    }

    @Test
    fun drawsDaysAndEvents() {
        val context = RuntimeEnvironment.getApplication()
        val lines =
            CalendarAgendaModel.lines(
                listOf(D5R2Event(2, 1, "Dinner", now + 3_600_000, now + 7_200_000, false)),
                now,
                ZoneId.systemDefault(),
            )
        val view =
            CalendarAgendaWidget
                .views(
                    context,
                    Bundle(),
                    lines,
                    mapOf(1L to 0xFF3366CC.toInt()),
                    permitted = true,
                ).apply(context, FrameLayout(context))
        val rows = view.findViewById<ViewGroup>(R.id.agenda_rows)
        assertEquals(2, rows.childCount)
        assertEquals(
            "Dinner",
            rows
                .getChildAt(1)
                .findViewById<TextView>(R.id.agenda_name)
                .text
                .toString(),
        )
        val denied =
            CalendarAgendaWidget
                .views(
                    context,
                    Bundle(),
                    emptyList(),
                    emptyMap(),
                    permitted = false,
                ).apply(context, FrameLayout(context))
        assertEquals(
            context.getString(R.string.calendar_widget_permission),
            denied.findViewById<TextView>(R.id.agenda_message).text.toString(),
        )
    }
}
