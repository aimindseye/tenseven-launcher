package io.github.aimindseye.tenseven.features.calendar

import android.app.AlarmManager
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
import io.github.aimindseye.tenseven.design.SableViewPalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * WID-02: a standard Android month widget with the Calendar app's busy rings. Any launcher hosts it through
 * Android's widget picker. Tapping a day opens that day's agenda; tapping the month opens Calendar.
 * Calendar owns the permission and the data; the widget reads them in this app's own process.
 */
class CalendarMonthWidgetReceiver : AppWidgetProvider() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED, ACTION_MIDNIGHT -> {
                refresh(context)
            }

            else -> {
                super.onReceive(context, intent)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
    ) {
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

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(midnightIntent(context))
    }

    private fun render(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
    ) {
        // Null outside a broadcast (for example when a host calls onUpdate directly).
        val pending: PendingResult? = goAsync()
        val app = context.applicationContext
        // CalendarContract.Instances expands recurrences and can block; never on the main thread.
        Thread {
            try {
                val month = YearMonth.now()
                val spans = monthSpans(app, month)
                ids.forEach { id -> manager.updateAppWidget(id, views(app, manager.getAppWidgetOptions(id), month, spans)) }
                scheduleMidnight(app)
            } finally {
                pending?.finish()
            }
        }.start()
    }

    companion object {
        private const val ACTION_MIDNIGHT = "io.github.aimindseye.tenseven.calendar.action.MONTH_WIDGET_MIDNIGHT"
        private const val TITLE_DP = 30
        private const val WEEKDAY_DP = 18
        private const val PADDING_DP = 8
        private const val DEFAULT_WIDTH_DP = 250
        private const val DEFAULT_HEIGHT_DP = 180
        private const val MAX_SIDE_PX = 1400

        // RemoteViews bitmaps travel over Binder: keep the grid near 1 MB and let fitXY scale it up.
        private const val MAX_GRID_PIXELS = 250_000f
        private const val RING_SHARE = 0.38f
        private const val RING_STROKE_DP = 1.2f
        private const val ARC_STROKE_DP = 2.6f
        private const val DAY_TEXT_SHARE = 0.36f
        private const val ARC_TOP_DEGREES = -90f
        private const val TODAY_FILL_ALPHA = 0x55

        /** Redraws every month widget, for example after the Calendar app changed its calendar selection. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, CalendarMonthWidgetReceiver::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, CalendarMonthWidgetReceiver::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }

        private fun monthSpans(
            context: Context,
            month: YearMonth,
        ): List<io.github.aimindseye.tenseven.model.D5TimeSpan> {
            val repository = D5CalendarRepository(context)
            if (!repository.permitted()) return emptyList()
            val visible = repository.sources().map { it.id }.toSet()
            val saved =
                context
                    .getSharedPreferences("tenseven_calendars", Context.MODE_PRIVATE)
                    .getStringSet("selected_ids", null)
                    ?.mapNotNull { it.toLongOrNull() }
                    ?.toSet()
            return repository.events(month, saved, visible).map { it.timeSpan() }
        }

        private fun mondayStart(context: Context): Boolean =
            context.getSharedPreferences("tenseven_calendar_view", Context.MODE_PRIVATE).getBoolean("monday_start", false)

        internal fun views(
            context: Context,
            options: Bundle,
            month: YearMonth,
            spans: List<io.github.aimindseye.tenseven.model.D5TimeSpan>,
        ): RemoteViews {
            val zone = ZoneId.systemDefault()
            val monday = mondayStart(context)
            val weeks = CalendarMonthWidgetModel.weeks(month, monday, LocalDate.now(zone), spans, zone)
            val palette = SableViewPalette.forContext(context)
            val views = RemoteViews(context.packageName, R.layout.calendar_month_widget)
            views.setTextViewText(R.id.month_title, CalendarMonthWidgetModel.title(month))
            views.setTextColor(R.id.month_title, palette.fg)
            views.setInt(R.id.month_root, "setBackgroundColor", palette.bg)
            views.setOnClickPendingIntent(R.id.month_title, agendaIntent(context, null))
            val permitted = D5CalendarRepository(context).permitted()
            views.setViewVisibility(R.id.month_permission, if (permitted) View.GONE else View.VISIBLE)
            views.setTextColor(R.id.month_permission, palette.muted)
            views.setOnClickPendingIntent(R.id.month_permission, agendaIntent(context, null))
            views.removeAllViews(R.id.month_weekdays)
            CalendarMonthWidgetModel.weekdayLabels(monday).forEach { label ->
                val cell = RemoteViews(context.packageName, R.layout.calendar_month_widget_weekday)
                cell.setTextViewText(R.id.weekday_label, label)
                cell.setTextColor(R.id.weekday_label, palette.muted)
                views.addView(R.id.month_weekdays, cell)
            }
            val size = gridSize(context, options)
            views.setImageViewBitmap(R.id.month_grid, drawGrid(weeks, size, palette))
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

        private fun drawGrid(
            weeks: List<List<MonthWidgetCell>>,
            size: Triple<Int, Int, Float>,
            palette: SableViewPalette,
        ): Bitmap {
            val (width, height, density) = size
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val cellWidth = width.toFloat() / weeks.first().size
            val cellHeight = height.toFloat() / weeks.size
            val radius = minOf(cellWidth, cellHeight) * RING_SHARE
            val arc = RectF()
            weeks.forEachIndexed { row, week ->
                week.forEachIndexed { column, cell ->
                    val date = cell.date ?: return@forEachIndexed
                    val x = cellWidth * (column + 0.5f)
                    val y = cellHeight * (row + 0.5f)
                    if (cell.today) {
                        paint.style = Paint.Style.FILL
                        paint.color = (palette.accent and 0x00FFFFFF) or (TODAY_FILL_ALPHA shl 24)
                        canvas.drawCircle(x, y, radius, paint)
                    }
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = RING_STROKE_DP * density
                    paint.color = palette.line
                    canvas.drawCircle(x, y, radius, paint)
                    if (cell.busySweep > 0f) {
                        paint.strokeWidth = ARC_STROKE_DP * density
                        paint.color = palette.accent
                        arc.set(x - radius, y - radius, x + radius, y + radius)
                        canvas.drawArc(arc, ARC_TOP_DEGREES, cell.busySweep, false, paint)
                    }
                    paint.style = Paint.Style.FILL
                    paint.color = palette.fg
                    paint.textAlign = Paint.Align.CENTER
                    paint.typeface = if (cell.today) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    paint.textSize = radius * 2 * DAY_TEXT_SHARE + density
                    canvas.drawText(date.dayOfMonth.toString(), x, y - (paint.descent() + paint.ascent()) / 2, paint)
                }
            }
            return bitmap
        }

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

        private fun midnightIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, CalendarMonthWidgetReceiver::class.java).setAction(ACTION_MIDNIGHT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        /** Moves "today" at midnight. Inexact, so no alarm permission is needed. */
        private fun scheduleMidnight(context: Context) {
            val next =
                LocalDate
                    .now()
                    .plusDays(1)
                    .atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, next, midnightIntent(context))
        }
    }
}
