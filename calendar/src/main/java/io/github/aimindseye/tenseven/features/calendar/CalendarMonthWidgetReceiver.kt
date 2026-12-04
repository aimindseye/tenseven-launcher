package io.github.aimindseye.tenseven.features.calendar

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import io.github.aimindseye.tenseven.calendar.R
import io.github.aimindseye.tenseven.design.WidgetStyle
import io.github.aimindseye.tenseven.design.WidgetStyleStore
import io.github.aimindseye.tenseven.design.WidgetTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * WID-02: a standard Android month widget with the Calendar app's busy rings, drawn as the app draws them. Any launcher hosts it through
 * Android's widget picker. Tapping a day opens that day's agenda; tapping the month opens Calendar.
 * Calendar owns the permission and the data; the widget reads them in this app's own process.
 */
class CalendarMonthWidgetReceiver : AppWidgetProvider() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED -> {
                refresh(context)
            }

            else -> {
                super.onReceive(context, intent)
            }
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
        if (manager.getAppWidgetIds(ComponentName(context, CalendarAgendaWidget::class.java)).isEmpty()) CalendarWidgetSync.stop(context)
    }

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
    ) {
        CalendarWidgetSync.watch(context)
        render(context, manager, ids)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        options: Bundle,
    ) {
        render(context, manager, intArrayOf(id))
    }

    private fun render(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
    ) {
        // Null outside a broadcast (for example when a host calls onUpdate directly).
        val pending: PendingResult? = goAsync()
        drawInBackground(context.applicationContext, manager, ids) { pending?.finish() }
    }

    companion object {
        private const val TITLE_DP = 30
        private const val WEEKDAY_DP = 18
        private const val PADDING_DP = 8
        private const val DEFAULT_WIDTH_DP = 250
        private const val DEFAULT_HEIGHT_DP = 180
        private const val MAX_SIDE_PX = 1400

        // RemoteViews bitmaps travel over Binder: keep the grid near 1 MB and let fitXY scale it up.
        private const val MAX_GRID_PIXELS = 160_000f

        // The Calendar app's month view: ring size, strokes and today's filled disc.
        private const val RING_WIDTH_SHARE = 0.36f
        private const val RING_HEIGHT_SHARE = 0.38f
        private const val RING_STROKE_DP = 1.1f
        private const val ARC_STROKE_DP = 2.7f
        private const val TODAY_DISC_SHARE = 0.8f
        private const val DAY_TEXT_SHARE = 0.36f

        /**
         * Redraws every month widget, for example after the Calendar app changed its calendar selection. Draws
         * directly rather than broadcasting, because the receiver accepts broadcasts only from the system.
         */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, CalendarMonthWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            drawInBackground(context.applicationContext, manager, ids) {}
        }

        // CalendarContract.Instances expands recurrences and can block; never on the main thread.
        private fun drawInBackground(
            app: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            done: () -> Unit,
        ) {
            CalendarWidgetSync.worker.execute {
                try {
                    val month = YearMonth.now()
                    val data = monthData(app, month)
                    ids.forEach { id ->
                        manager.updateAppWidget(
                            id,
                            views(app, manager.getAppWidgetOptions(id), month, data.first, data.second, WidgetStyleStore(app).get(id)),
                        )
                    }
                } finally {
                    done()
                }
            }
        }

        /**
         * This month's events of the calendars chosen in the Calendar app, and each calendar's colour: the same
         * calendars and events the app's month view draws.
         */
        private fun monthData(
            context: Context,
            month: YearMonth,
        ): Pair<List<D5R2Event>, Map<Long, Int>> {
            if (!D5CalendarRepository(context).permitted()) return emptyList<D5R2Event>() to emptyMap()
            val zone = ZoneId.systemDefault()
            val calendars = CalendarProviderQueries.calendars(context.contentResolver)
            val selected = CalendarMonthRings.selectedIds(context, calendars)
            val from =
                month
                    .atDay(1)
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli()
            val until =
                month
                    .plusMonths(1)
                    .atDay(1)
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli()
            val events = CalendarProviderQueries.events(context.contentResolver, from, until).filter { it.calendarId in selected }
            return events to calendars.associate { it.id to it.color }
        }

        private fun mondayStart(context: Context): Boolean =
            context.getSharedPreferences("tenseven_calendar_view", Context.MODE_PRIVATE).getBoolean("monday_start", false)

        internal fun views(
            context: Context,
            options: Bundle,
            month: YearMonth,
            events: List<D5R2Event>,
            colors: Map<Long, Int>,
            style: WidgetStyle = WidgetStyle(),
        ): RemoteViews {
            val zone = ZoneId.systemDefault()
            val monday = mondayStart(context)
            val weeks = CalendarMonthWidgetModel.weeks(month, monday, LocalDate.now(zone), events, zone)
            // Light or dark follows the home screen like other Android widgets (or Launcher Settings when it fixes one).
            val theme = WidgetTheme.of(context, style)
            val views = RemoteViews(context.packageName, R.layout.calendar_month_widget)
            views.setTextViewText(R.id.month_title, CalendarMonthWidgetModel.title(month))
            theme.text(views, R.id.month_title) { it.fg }
            theme.surface(views, R.id.month_root)
            views.setOnClickPendingIntent(R.id.month_title, agendaIntent(context, null))
            val permitted = D5CalendarRepository(context).permitted()
            views.setViewVisibility(R.id.month_permission, if (permitted) View.GONE else View.VISIBLE)
            theme.text(views, R.id.month_permission) { it.muted }
            views.setOnClickPendingIntent(R.id.month_permission, agendaIntent(context, null))
            views.removeAllViews(R.id.month_weekdays)
            CalendarMonthWidgetModel.weekdayLabels(monday).forEach { label ->
                val cell = RemoteViews(context.packageName, R.layout.calendar_month_widget_weekday)
                cell.setTextViewText(R.id.weekday_label, label)
                theme.text(cell, R.id.weekday_label) { it.muted }
                views.addView(R.id.month_weekdays, cell)
            }
            val size = gridSize(context, options)
            val grid = drawGrid(weeks, size, theme.accent, colors)
            // Rings and day numbers are drawn white and tinted here, so they turn with light and dark too.
            views.setImageViewBitmap(R.id.month_grid, grid.rings)
            theme.tint(views, R.id.month_grid) { it.line }
            views.setImageViewBitmap(R.id.month_busy, grid.busy)
            views.setImageViewBitmap(R.id.month_numbers, grid.numbers)
            theme.tint(views, R.id.month_numbers) { it.fg }
            views.removeAllViews(R.id.month_rows)
            weeks.forEach { week ->
                val row = RemoteViews(context.packageName, R.layout.calendar_month_widget_row)
                week.forEach { day ->
                    val cell = RemoteViews(context.packageName, R.layout.calendar_month_widget_cell)
                    day.date?.let { date ->
                        cell.setOnClickPendingIntent(R.id.day_cell, agendaIntent(context, date))
                        cell.setContentDescription(R.id.day_cell, CalendarMonthWidgetModel.description(day))
                    }
                    row.addView(R.id.week_row, cell)
                }
                views.addView(R.id.month_rows, row)
            }
            return views
        }

        /** The day grid in pixels and the pixels per dp used to draw it: the widget's size less title and weekdays. */
        private fun gridSize(
            context: Context,
            options: Bundle,
        ): Triple<Int, Int, Float> {
            val density = context.resources.displayMetrics.density
            val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: DEFAULT_WIDTH_DP
            val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: DEFAULT_HEIGHT_DP
            val fullWidth = (widthDp - 2 * PADDING_DP).coerceAtLeast(1) * density
            val fullHeight = (heightDp - TITLE_DP - WEEKDAY_DP - 2 * PADDING_DP).coerceAtLeast(1) * density
            val scale = minOf(1f, kotlin.math.sqrt(MAX_GRID_PIXELS / (fullWidth * fullHeight)))
            return Triple(
                (fullWidth * scale).toInt().coerceIn(1, MAX_SIDE_PX),
                (fullHeight * scale).toInt().coerceIn(1, MAX_SIDE_PX),
                density * scale,
            )
        }

        /** The day grid as three layers: grey rings, the coloured busy arcs and today, and the other day numbers. */
        internal class GridLayers(
            val rings: Bitmap,
            val busy: Bitmap,
            val numbers: Bitmap,
        )

        private fun drawGrid(
            weeks: List<List<MonthWidgetCell>>,
            size: Triple<Int, Int, Float>,
            accent: Int,
            colors: Map<Long, Int>,
        ): GridLayers {
            val (width, height, density) = size
            val layers = GridLayers(layer(width, height), layer(width, height), layer(width, height))
            val rings = Canvas(layers.rings)
            val busy = Canvas(layers.busy)
            val numbers = Canvas(layers.numbers)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val cellWidth = width.toFloat() / weeks.first().size
            val cellHeight = height.toFloat() / weeks.size
            val radius = minOf(cellWidth * RING_WIDTH_SHARE, cellHeight * RING_HEIGHT_SHARE)
            val bounds = RectF()
            weeks.forEachIndexed { row, week ->
                week.forEachIndexed { column, cell ->
                    val date = cell.date ?: return@forEachIndexed
                    val x = cellWidth * (column + 0.5f)
                    val y = cellHeight * (row + 0.5f)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = RING_STROKE_DP * density
                    paint.color = android.graphics.Color.WHITE
                    rings.drawCircle(x, y, radius, paint)
                    cell.arcs.forEach { arc ->
                        val layer = radius - arc.layer * ARC_STROKE_DP * density
                        paint.strokeWidth = ARC_STROKE_DP * density
                        paint.color = colors[arc.calendarId] ?: accent
                        bounds.set(x - layer, y - layer, x + layer, y + layer)
                        busy.drawArc(bounds, arc.startDegrees, arc.sweep, false, paint)
                    }
                    if (cell.today) {
                        paint.style = Paint.Style.FILL
                        paint.color = accent
                        busy.drawCircle(x, y, radius * TODAY_DISC_SHARE, paint)
                    }
                    paint.style = Paint.Style.FILL
                    paint.color = android.graphics.Color.WHITE
                    paint.textAlign = Paint.Align.CENTER
                    paint.typeface = if (cell.today) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    paint.textSize = radius * 2 * DAY_TEXT_SHARE + density
                    val baseline = y - (paint.descent() + paint.ascent()) / 2
                    (if (cell.today) busy else numbers).drawText(date.dayOfMonth.toString(), x, baseline, paint)
                }
            }
            return layers
        }

        private fun layer(
            width: Int,
            height: Int,
        ): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        /** Opens Calendar on [date]'s agenda, or on its default view when [date] is null. */
        private fun agendaIntent(
            context: Context,
            date: LocalDate?,
        ): PendingIntent {
            val intent =
                Intent(context, TenSevenCalendarActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            date?.let { intent.putExtra(CalendarMonthWidgetModel.EXTRA_DATE, it.toString()) }
            return PendingIntent.getActivity(
                context,
                date?.toEpochDay()?.toInt() ?: 0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
