package io.github.aimindseye.tenseven.features.calendar

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import io.github.aimindseye.tenseven.features.AndroidViewFixtures as Views

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CalendarMonthWidgetBehaviorTest {
    @Test
    fun aWidgetDayOpensThatDaysAgenda() {
        Views.permission(Manifest.permission.READ_CALENDAR, false)
        val context = RuntimeEnvironment.getApplication()
        val link =
            Intent(context, TenSevenCalendarActivity::class.java)
                .putExtra(CalendarMonthWidgetModel.EXTRA_DATE, "2026-12-03")
        Robolectric.buildActivity(TenSevenCalendarActivity::class.java, link).setup().use { controller ->
            val activity = controller.get()
            assertEquals(LocalDate.parse("2026-12-03"), activity.selected)
            assertEquals(YearMonth.of(2026, 12), activity.month)
            controller.newIntent(
                Intent(context, TenSevenCalendarActivity::class.java)
                    .putExtra(CalendarMonthWidgetModel.EXTRA_DATE, "2027-01-15"),
            )
            assertEquals(LocalDate.parse("2027-01-15"), activity.selected)
            controller.newIntent(Intent(context, TenSevenCalendarActivity::class.java))
            assertEquals(LocalDate.parse("2027-01-15"), activity.selected)
        }
    }

    @Test
    fun theWidgetLaysOutTheMonthAndBusyDays() {
        val context = RuntimeEnvironment.getApplication()
        val december = YearMonth.of(2026, 12)
        val zone = java.time.ZoneId.systemDefault()
        val start =
            LocalDate
                .of(2026, 12, 3)
                .atTime(9, 0)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        val busy = listOf(D5R2Event(1, 7, "Meeting", start, start + HOUR_MS * 3, false))
        val remote = CalendarMonthWidgetReceiver.views(context, android.os.Bundle(), december, busy, mapOf(7L to 0xFF3366CC.toInt()))
        val view = remote.apply(context, android.widget.FrameLayout(context))
        assertNotNull(view)
        val title = view.findViewById<android.widget.TextView>(io.github.aimindseye.tenseven.calendar.R.id.month_title)
        assertEquals("December 2026", title.text.toString())
        val rows = view.findViewById<android.view.ViewGroup>(io.github.aimindseye.tenseven.calendar.R.id.month_rows)
        assertEquals(5, rows.childCount)
        assertEquals(7, (rows.getChildAt(0) as android.view.ViewGroup).childCount)
        val weekdays = view.findViewById<android.view.ViewGroup>(io.github.aimindseye.tenseven.calendar.R.id.month_weekdays)
        assertEquals(7, weekdays.childCount)
        val days =
            (0 until rows.childCount)
                .map { rows.getChildAt(it) as android.view.ViewGroup }
                .flatMap { week -> (0 until week.childCount).map(week::getChildAt) }
                .mapNotNull { it.contentDescription?.toString() }
        assertEquals(31, days.size)
        assertEquals(1, days.count { it.endsWith("has events") })
        // No month widget is placed in this test, so a refresh has nothing to redraw.
        CalendarMonthWidgetReceiver.refresh(context)
        assertEquals(
            0,
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, CalendarMonthWidgetReceiver::class.java)).size,
        )
    }

    private companion object {
        const val HOUR_MS = 3_600_000L
    }
}
