package io.github.aimindseye.tenseven.features.calendar

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.CalendarContract
import android.view.View
import android.widget.RemoteViews
import io.github.aimindseye.tenseven.calendar.R
import io.github.aimindseye.tenseven.design.WidgetRestyleReceiver
import io.github.aimindseye.tenseven.design.WidgetStyle
import io.github.aimindseye.tenseven.design.WidgetStyleStore
import io.github.aimindseye.tenseven.design.WidgetTheme
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

/** A line of the agenda widget: a day's heading, or an event under it. */
internal sealed interface AgendaLine {
    data class Day(
        val date: LocalDate,
    ) : AgendaLine

    data class Event(
        val event: D5R2Event,
        val date: LocalDate,
    ) : AgendaLine
}

/** The agenda widget's content as plain data: events not yet over, under the day they show on. */
internal object CalendarAgendaModel {
    const val DAYS = 14
    const val DAY_DP = 24
    const val EVENT_DP = 30

    /**
     * Events from [now] for [DAYS] days, each under the day it starts on (today for one already under way), days
     * in order and events by start time, all-day ones first.
     */
    fun lines(
        events: List<D5R2Event>,
        now: Long,
        zone: ZoneId,
    ): List<AgendaLine> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val last = today.plusDays(DAYS.toLong())

        // All-day events are stored from midnight to midnight UTC: they run through their dates wherever the phone is.
        fun date(
            millis: Long,
            allDay: Boolean,
        ) = Instant.ofEpochMilli(millis).atZone(if (allDay) ZoneOffset.UTC else zone).toLocalDate()
        return events
            .filter { if (it.allDay) date(it.end, true).isAfter(today) else it.end > now }
            .map { event -> event to maxOf(date(event.start, event.allDay), today) }
            .filter { (_, date) -> date.isBefore(last) }
            .sortedWith(compareBy({ it.second }, { !it.first.allDay }, { it.first.start }, { it.first.title }))
            .groupBy({ it.second }, { it.first })
            .flatMap { (date, list) -> listOf(AgendaLine.Day(date)) + list.map { AgendaLine.Event(it, date) } }
    }

    /** The lines that fit [heightDp] (less the header), never a day heading without an event under it. */
    fun fit(
        lines: List<AgendaLine>,
        heightDp: Int,
    ): List<AgendaLine> {
        var room = heightDp - HEADER_DP
        val shown = mutableListOf<AgendaLine>()
        for (line in lines) {
            val need = if (line is AgendaLine.Day) DAY_DP + EVENT_DP else EVENT_DP
            if (need > room) break
            shown += line
            room -= if (line is AgendaLine.Day) DAY_DP else EVENT_DP
        }
        return shown
    }

    fun dayLabel(
        date: LocalDate,
        today: LocalDate,
        todayLabel: String,
        tomorrowLabel: String,
        locale: Locale = Locale.getDefault(),
    ): String =
        when (date) {
            today -> todayLabel
            today.plusDays(1) -> tomorrowLabel
            else -> date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale))
        }

    private const val HEADER_DP = 54
}

/**
 * Calendar agenda: the next events of the calendars chosen in Calendar, day by day. Tapping an event opens that
 * day's agenda; + starts a new event in the phone's calendar editor. Only the system (BIND_APPWIDGET) sends it
 * updates.
 */
class CalendarAgendaWidget : AppWidgetProvider() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onEnabled(context: Context) = CalendarWidgetSync.watch(context)

    override fun onDeleted(
        context: Context,
        ids: IntArray,
    ) = WidgetStyleStore(context).remove(ids)

    override fun onDisabled(context: Context) {
        // Keep watching while the other calendar widget is still on Home.
        val manager = AppWidgetManager.getInstance(context)
        if (manager
                .getAppWidgetIds(
                    ComponentName(context, CalendarMonthWidgetReceiver::class.java),
                ).isEmpty()
        ) {
            CalendarWidgetSync.stop(context)
        }
    }

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
    ) {
        CalendarWidgetSync.watch(context)
        val pending: PendingResult? = goAsync()
        draw(context.applicationContext, manager, ids) { pending?.finish() }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        options: Bundle,
    ) {
        val pending: PendingResult? = goAsync()
        draw(context.applicationContext, manager, intArrayOf(id)) { pending?.finish() }
    }

    companion object {
        private const val DEFAULT_HEIGHT_DP = 180

        /** Redraws every agenda widget, for example after Calendar's calendar selection changed. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, CalendarAgendaWidget::class.java))
            if (ids.isNotEmpty()) draw(context.applicationContext, manager, ids) {}
        }

        // The calendar provider expands recurrences and can block; never on the main thread.
        private fun draw(
            app: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            done: () -> Unit,
        ) {
            CalendarWidgetSync.worker.execute {
                try {
                    val permitted = D5CalendarRepository(app).permitted()
                    val now = System.currentTimeMillis()
                    val (events, colors) = if (permitted) upcoming(app) else emptyList<D5R2Event>() to emptyMap()
                    val lines = CalendarAgendaModel.lines(events, now, ZoneId.systemDefault())
                    ids.forEach { id ->
                        manager.updateAppWidget(
                            id,
                            views(app, manager.getAppWidgetOptions(id), lines, colors, permitted, WidgetStyleStore(app).get(id)),
                        )
                    }
                } finally {
                    done()
                }
            }
        }

        private fun upcoming(context: Context): Pair<List<D5R2Event>, Map<Long, Int>> {
            val zone = ZoneId.systemDefault()
            val calendars = CalendarProviderQueries.calendars(context.contentResolver)
            val selected = CalendarMonthRings.selectedIds(context, calendars)
            val from =
                LocalDate
                    .now(zone)
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli()
            val until =
                LocalDate
                    .now(zone)
                    .plusDays(CalendarAgendaModel.DAYS.toLong() + 1)
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli()
            val events = CalendarProviderQueries.events(context.contentResolver, from, until).filter { it.calendarId in selected }
            return events to calendars.associate { it.id to it.color }
        }

        internal fun views(
            context: Context,
            options: Bundle,
            lines: List<AgendaLine>,
            colors: Map<Long, Int>,
            permitted: Boolean,
            style: WidgetStyle = WidgetStyle(),
        ): RemoteViews {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val theme = WidgetTheme.of(context, style)
            val views = RemoteViews(context.packageName, R.layout.calendar_agenda_widget)
            theme.surface(views, R.id.agenda_root)
            theme.text(views, R.id.agenda_title) { it.fg }
            theme.text(views, R.id.agenda_add) { it.accent }
            theme.text(views, R.id.agenda_message) { it.muted }
            theme.text(views, R.id.agenda_more) { it.muted }
            views.setOnClickPendingIntent(R.id.agenda_title, dayIntent(context, null))
            views.setOnClickPendingIntent(R.id.agenda_add, newEvent(context))
            val message =
                when {
                    !permitted -> context.getString(R.string.calendar_widget_permission)
                    lines.isEmpty() -> context.getString(R.string.agenda_widget_empty)
                    else -> null
                }
            views.setViewVisibility(R.id.agenda_message, if (message != null) View.VISIBLE else View.GONE)
            message?.let {
                views.setTextViewText(R.id.agenda_message, it)
                views.setOnClickPendingIntent(R.id.agenda_message, dayIntent(context, null))
            }
            views.removeAllViews(R.id.agenda_rows)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: DEFAULT_HEIGHT_DP
            val shown = CalendarAgendaModel.fit(lines, height)
            val time = DateFormat.getTimeInstance(DateFormat.SHORT)
            shown.forEach { line ->
                when (line) {
                    is AgendaLine.Day -> {
                        val day = RemoteViews(context.packageName, R.layout.calendar_agenda_day)
                        val label =
                            CalendarAgendaModel.dayLabel(
                                line.date,
                                today,
                                context.getString(R.string.agenda_widget_today),
                                context.getString(R.string.agenda_widget_tomorrow),
                            )
                        day.setTextViewText(R.id.agenda_day, label)
                        theme.text(day, R.id.agenda_day) { if (line.date == today) it.accent else it.muted }
                        day.setOnClickPendingIntent(R.id.agenda_day, dayIntent(context, line.date))
                        views.addView(R.id.agenda_rows, day)
                    }

                    is AgendaLine.Event -> {
                        val row = RemoteViews(context.packageName, R.layout.calendar_agenda_event)
                        val event = line.event
                        row.setInt(R.id.agenda_colour, "setBackgroundColor", colors[event.calendarId] ?: theme.accent)
                        val whenText =
                            if (event.allDay) {
                                context.getString(
                                    R.string.agenda_widget_all_day,
                                )
                            } else {
                                time.format(Date(maxOf(event.start, 0L)))
                            }
                        row.setTextViewText(R.id.agenda_time, whenText)
                        theme.text(row, R.id.agenda_time) { it.muted }
                        row.setTextViewText(R.id.agenda_name, event.title)
                        theme.text(row, R.id.agenda_name) { it.fg }
                        row.setOnClickPendingIntent(R.id.agenda_event, dayIntent(context, line.date))
                        views.addView(R.id.agenda_rows, row)
                    }
                }
            }
            val more = lines.count { it is AgendaLine.Event } - shown.count { it is AgendaLine.Event }
            views.setViewVisibility(R.id.agenda_more, if (more > 0) View.VISIBLE else View.GONE)
            if (more > 0) {
                views.setTextViewText(R.id.agenda_more, context.getString(R.string.agenda_widget_more, more))
                views.setOnClickPendingIntent(R.id.agenda_more, dayIntent(context, null))
            }
            return views
        }

        /** Opens Calendar on [date]'s agenda, or on its default view when [date] is null. */
        private fun dayIntent(
            context: Context,
            date: LocalDate?,
        ): PendingIntent {
            val intent =
                Intent(context, TenSevenCalendarActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .setData(android.net.Uri.parse("tenseven-calendar://agenda/" + (date?.toString() ?: "open")))
            date?.let { intent.putExtra(CalendarMonthWidgetModel.EXTRA_DATE, it.toString()) }
            return PendingIntent.getActivity(context, 0, intent, PENDING_FLAGS)
        }

        /** The phone's own calendar editor, as Calendar's New event uses. */
        private fun newEvent(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PENDING_FLAGS,
            )

        private const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}

/** Redraws the calendar widgets after the theme or accent changed in Launcher Settings. */
class CalendarWidgetRestyle :
    WidgetRestyleReceiver({
        CalendarMonthWidgetReceiver.refresh(it)
        CalendarAgendaWidget.refresh(it)
    })
