package io.github.aimindseye.tenseven.tasks.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import io.github.aimindseye.tenseven.design.WidgetRestyleReceiver
import io.github.aimindseye.tenseven.design.WidgetStyle
import io.github.aimindseye.tenseven.design.WidgetStyleStore
import io.github.aimindseye.tenseven.design.WidgetTheme
import io.github.aimindseye.tenseven.tasks.MainActivity
import io.github.aimindseye.tenseven.tasks.R
import io.github.aimindseye.tenseven.tasks.core.TaskGroup
import io.github.aimindseye.tenseven.tasks.core.TaskRecord
import io.github.aimindseye.tenseven.tasks.core.TaskSchedule
import io.github.aimindseye.tenseven.tasks.core.TasksText
import io.github.aimindseye.tenseven.tasks.platform.taskRepository
import java.text.DateFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Date

/** One row of the Tasks today widget. */
internal data class TodayRow(
    val task: TaskRecord,
    val overdue: Boolean,
)

/** What the widget lists: overdue tasks, then today's, in the app's order; nothing done and nothing later. */
internal object TasksTodayModel {
    fun rows(
        tasks: List<TaskRecord>,
        now: Instant,
        zone: ZoneId,
    ): List<TodayRow> =
        TaskSchedule
            .sections(tasks, withDone = false, now = now, zone = zone)
            .filter { (group, _) -> group == TaskGroup.Overdue || group == TaskGroup.Today }
            .flatMap { (group, list) -> list.map { TodayRow(it, group == TaskGroup.Overdue) } }

    /** Rows that fit a widget [heightDp] tall, keeping a line for "N more" when some are left out. */
    fun fit(
        heightDp: Int,
        count: Int,
    ): Int {
        val all = ((heightDp - HEADER_DP) / ROW_DP).coerceAtLeast(1)
        return if (count <= all) count else (all - 1).coerceAtLeast(1)
    }

    private const val HEADER_DP = 48
    private const val ROW_DP = 40
}

/**
 * Tasks today: overdue and today's tasks with a box to tick each off on Home, and + for a new task. Tapping a
 * task opens it in Tasks. Only the system (BIND_APPWIDGET) sends it updates; ticks go to [TasksWidgetActions].
 */
class TasksTodayWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
    ) = render(context, manager, ids)

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        options: Bundle,
    ) = render(context, manager, intArrayOf(id))

    override fun onDeleted(
        context: Context,
        appWidgetIds: IntArray,
    ) = WidgetStyleStore(context).remove(appWidgetIds)

    companion object {
        const val ACTION_NEW = "io.github.aimindseye.tenseven.tasks.action.NEW"
        private const val DEFAULT_HEIGHT_DP = 180

        /** Redraws every Tasks today widget, after any change to tasks. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, TasksTodayWidget::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids)
        }

        private fun render(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
        ) {
            val app = context.applicationContext
            TasksText.t.bindTo(app)
            val tasks = runCatching { taskRepository(app).list() }.getOrDefault(emptyList())
            val rows = TasksTodayModel.rows(tasks, Instant.now(), ZoneId.systemDefault())
            ids.forEach { id ->
                manager.updateAppWidget(
                    id,
                    views(
                        app,
                        manager.getAppWidgetOptions(id),
                        rows,
                        WidgetStyleStore(app).get(id),
                    ),
                )
            }
        }

        internal fun views(
            context: Context,
            options: Bundle,
            rows: List<TodayRow>,
            style: WidgetStyle = WidgetStyle(),
        ): RemoteViews {
            val theme = WidgetTheme.of(context, style)
            val views = RemoteViews(context.packageName, R.layout.tasks_widget)
            theme.surface(views, R.id.tasks_root)
            theme.text(views, R.id.tasks_title) { it.fg }
            theme.text(views, R.id.tasks_add) { it.accent }
            theme.text(views, R.id.tasks_empty) { it.muted }
            theme.text(views, R.id.tasks_more) { it.muted }
            views.setOnClickPendingIntent(R.id.tasks_title, openApp(context, null))
            views.setOnClickPendingIntent(R.id.tasks_add, newTask(context))
            views.setViewVisibility(R.id.tasks_empty, if (rows.isEmpty()) View.VISIBLE else View.GONE)
            views.removeAllViews(R.id.tasks_rows)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: DEFAULT_HEIGHT_DP
            val shown = TasksTodayModel.fit(height, rows.size)
            val time = DateFormat.getTimeInstance(DateFormat.SHORT)
            val date = DateFormat.getDateInstance(DateFormat.SHORT)
            rows.take(shown).forEach { row ->
                val task = row.task
                val line = RemoteViews(context.packageName, R.layout.tasks_widget_row)
                line.setTextViewText(R.id.task_title, task.title)
                theme.text(line, R.id.task_title) { it.fg }
                val at = task.dueAtEpochMs ?: task.remindAtEpochMs
                val whenText =
                    when {
                        at == null -> ""
                        row.overdue -> context.getString(R.string.tasks_widget_overdue) + " · " + date.format(Date(at))
                        else -> time.format(Date(at))
                    }
                line.setTextViewText(R.id.task_when, whenText)
                line.setViewVisibility(R.id.task_when, if (whenText.isEmpty()) View.GONE else View.VISIBLE)
                theme.text(line, R.id.task_when) { if (row.overdue) OVERDUE_RED else it.muted }
                line.setCompoundButtonChecked(R.id.task_check, false)
                line.setColorStateList(R.id.task_check, "setButtonTintList", ColorStateList.valueOf(theme.accent))
                line.setContentDescription(R.id.task_check, task.title)
                line.setOnCheckedChangeResponse(
                    R.id.task_check,
                    RemoteViews.RemoteResponse.fromPendingIntent(TasksWidgetActions.done(context, task.id)),
                )
                line.setOnClickPendingIntent(R.id.task_open, openApp(context, task.id))
                views.addView(R.id.tasks_rows, line)
            }
            val more = rows.size - shown
            views.setViewVisibility(R.id.tasks_more, if (more > 0) View.VISIBLE else View.GONE)
            if (more > 0) {
                views.setTextViewText(R.id.tasks_more, context.getString(R.string.tasks_widget_more, more))
                views.setOnClickPendingIntent(R.id.tasks_more, openApp(context, null))
            }
            return views
        }

        private fun openApp(
            context: Context,
            taskId: String?,
        ): PendingIntent {
            val intent =
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .setData(Uri.parse("sable-task://widget/" + (taskId ?: "list")))
            taskId?.let { intent.putExtra(MainActivity.EXTRA_TASK_ID, it) }
            return PendingIntent.getActivity(context, 0, intent, PENDING_FLAGS)
        }

        private fun newTask(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java)
                    .setAction(ACTION_NEW)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PENDING_FLAGS,
            )

        private const val OVERDUE_RED = 0xFFE5534B.toInt()
        internal const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}

/** A tick on the widget: the task is done (a repeating one moves to its next date). Not exported. */
class TasksWidgetActions : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION_DONE) return
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val pending = goAsync()
        Thread {
            try {
                TasksText.t.bindTo(context.applicationContext)
                val repository = taskRepository(context)
                repository.find(id)?.takeIf { !it.completed }?.let(repository::complete)
                TasksTodayWidget.refresh(context)
            } finally {
                pending.finish()
            }
        }.start()
    }

    companion object {
        const val ACTION_DONE = "io.github.aimindseye.tenseven.tasks.action.WIDGET_DONE"
        const val EXTRA_ID = "id"

        fun done(
            context: Context,
            id: String,
        ): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, TasksWidgetActions::class.java)
                    .setAction(ACTION_DONE)
                    .setData(Uri.parse("sable-task://widget-done/$id"))
                    .putExtra(EXTRA_ID, id),
                TasksTodayWidget.PENDING_FLAGS,
            )
    }
}

/** Redraws the Today widget after the theme or accent changed in Launcher Settings. */
class TasksWidgetRestyle : WidgetRestyleReceiver({ TasksTodayWidget.refresh(it) })
