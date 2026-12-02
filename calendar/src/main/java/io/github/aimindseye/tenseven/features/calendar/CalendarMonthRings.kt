package io.github.aimindseye.tenseven.features.calendar

import android.content.ContentResolver
import android.content.Context
import android.provider.CalendarContract
import java.time.LocalDate
import java.time.ZoneId

/** One coloured arc of a day's ring: the part of the 24-hour clock an event fills, in its calendar's colour. */
internal data class DayArc(
    val calendarId: Long,
    val startDegrees: Float,
    val sweep: Float,
    val layer: Int,
)

/**
 * The month view's busy rings, shared by the Calendar app and its month widget so both show the same thing: each
 * event of the selected calendars is an arc over the whole day (midnight at the top), in its calendar's colour,
 * with overlapping events stepped inward.
 */
internal object CalendarMonthRings {
    const val ARC_EVENT_LIMIT = 24
    const val ARC_LAYER_COUNT = 3
    private const val FULL_DEGREES = 360f
    private const val START_DEGREES = -90f
    private const val MIN_DEGREES = 3f

    fun arcs(
        day: LocalDate,
        events: List<D5R2Event>,
        zone: ZoneId,
    ): List<DayArc> {
        val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd =
            day
                .plusDays(1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val period = (dayEnd - dayStart).coerceAtLeast(1L).toFloat()
        return events
            .filter { it.start < dayEnd && it.end > dayStart }
            .take(ARC_EVENT_LIMIT)
            .mapIndexed { order, event ->
                val first = ((maxOf(event.start, dayStart) - dayStart) / period).coerceIn(0f, 1f)
                val last = ((minOf(event.end, dayEnd) - dayStart) / period).coerceIn(0f, 1f)
                DayArc(
                    event.calendarId,
                    START_DEGREES + first * FULL_DEGREES,
                    maxOf(MIN_DEGREES, (last - first) * FULL_DEGREES),
                    order % ARC_LAYER_COUNT,
                )
            }
    }

    /** The calendars shown: those chosen in the app, or all of them before any choice was made. */
    fun selectedIds(
        context: Context,
        calendars: List<D5R2Calendar>,
    ): Set<Long> {
        val saved =
            context
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getStringSet(SELECTED_IDS, null)
        return if (saved == null) calendars.map { it.id }.toSet() else saved.mapNotNull { it.toLongOrNull() }.toSet()
    }

    const val PREFS = "tenseven_calendars"
    const val SELECTED_IDS = "selected_ids"
}

/** Reads calendars and event instances from Android's calendar provider; empty when it refuses or fails. */
internal object CalendarProviderQueries {
    private const val COL_3 = 3
    private const val COL_4 = 4
    private const val COL_5 = 5
    private const val MAX_EVENTS = 3000

    fun calendars(resolver: ContentResolver): List<D5R2Calendar> {
        val found = mutableListOf<D5R2Calendar>()
        try {
            val cols =
                arrayOf(
                    CalendarContract.Calendars._ID,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                    CalendarContract.Calendars.CALENDAR_COLOR,
                    CalendarContract.Calendars.ACCOUNT_NAME,
                )
            resolver
                .query(
                    CalendarContract.Calendars.CONTENT_URI,
                    cols,
                    null,
                    null,
                    "${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} COLLATE LOCALIZED ASC",
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        found.add(
                            D5R2Calendar(
                                cursor.getLong(0),
                                cursor.getString(1) ?: "Calendar",
                                cursor.getInt(2),
                                cursor.getString(COL_3).orEmpty(),
                            ),
                        )
                    }
                }
        } catch (_: Exception) {
            // Permission or provider change.
        }
        return found
    }

    /** Instances between [fromMillis] and [untilMillis], recurrences expanded. Blocks: never on the main thread. */
    fun events(
        resolver: ContentResolver,
        fromMillis: Long,
        untilMillis: Long,
    ): List<D5R2Event> {
        val loaded = mutableListOf<D5R2Event>()
        try {
            val columns =
                arrayOf(
                    CalendarContract.Instances.EVENT_ID,
                    CalendarContract.Instances.CALENDAR_ID,
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END,
                    CalendarContract.Instances.ALL_DAY,
                )
            CalendarContract.Instances
                .query(resolver, columns, fromMillis, untilMillis)
                ?.use { cursor ->
                    while (cursor.moveToNext() && loaded.size < MAX_EVENTS) {
                        loaded.add(
                            D5R2Event(
                                cursor.getLong(0),
                                cursor.getLong(1),
                                cursor.getString(2) ?: "(untitled)",
                                cursor.getLong(COL_3),
                                cursor.getLong(COL_4),
                                cursor.getInt(COL_5) != 0,
                            ),
                        )
                    }
                }
        } catch (_: Exception) {
            // Do not invent events when the provider fails.
        }
        return loaded
    }
}
