package io.github.aimindseye.tenseven.tasks.platform

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import io.github.aimindseye.tenseven.tasks.MainActivity
import io.github.aimindseye.tenseven.tasks.R
import io.github.aimindseye.tenseven.tasks.core.TaskRecord
import io.github.aimindseye.tenseven.tasks.core.TaskRepository
import io.github.aimindseye.tenseven.tasks.core.TaskScheduler
import io.github.aimindseye.tenseven.tasks.core.TaskStore
import io.github.aimindseye.tenseven.tasks.core.TasksText
import io.github.aimindseye.tenseven.tasks.core.TasksText.t
import io.github.aimindseye.tenseven.tasks.widget.TasksTodayWidget

/** The app's one repository over its private files, with Android alarms as the scheduler. */
fun taskRepository(context: Context): TaskRepository {
    val app = context.applicationContext
    return TaskRepository(
        TaskStore(app.filesDir.resolve("tasks-v1")),
        object : TaskScheduler {
            override fun cancel(id: String) = TaskAlarms.cancel(app, id)

            override fun schedule(task: TaskRecord) = TaskAlarms.schedule(app, task)
        },
    )
}

/**
 * Inexact, idle-allowed wake-ups (setAndAllowWhileIdle): no SCHEDULE_EXACT_ALARM grant, so a reminder
 * may come a few minutes late in deep sleep. Overdue reminders always show in the app.
 */
object TaskAlarms {
    const val ACTION_DUE = "io.github.aimindseye.tenseven.tasks.action.DUE"
    const val ACTION_DONE = "io.github.aimindseye.tenseven.tasks.action.DONE"
    const val ACTION_SNOOZE = "io.github.aimindseye.tenseven.tasks.action.SNOOZE"
    const val EXTRA_ID = "id"
    const val CHANNEL = "reminders"

    fun broadcast(
        context: Context,
        action: String,
        id: String,
    ): PendingIntent {
        val intent =
            Intent(context, TaskAlarmReceiver::class.java).apply {
                this.action = action
                data = Uri.parse("sable-task://" + action.substringAfterLast('.').lowercase() + "/" + id)
                putExtra(EXTRA_ID, id)
            }
        return PendingIntent.getBroadcast(context, 0, intent, PENDING_FLAGS)
    }

    fun cancel(
        context: Context,
        id: String,
    ) {
        context.getSystemService(AlarmManager::class.java)?.cancel(broadcast(context, ACTION_DUE, id))
        context.getSystemService(NotificationManager::class.java)?.cancel(id, NOTIFICATION_ID)
    }

    fun schedule(
        context: Context,
        task: TaskRecord,
    ) {
        val at = task.remindAtEpochMs
        if (task.completed || at == null || at <= System.currentTimeMillis()) return
        context
            .getSystemService(AlarmManager::class.java)
            ?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, broadcast(context, ACTION_DUE, task.id))
    }

    fun notificationsAllowed(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /**
     * The reminder as a notification, so it also shows in Hub, whose row menu offers the two actions
     * here (Done, Snooze 1 hour) under the app's own names. The lock screen sees only "Task reminder".
     */
    fun notify(
        context: Context,
        task: TaskRecord,
    ) {
        if (!notificationsAllowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, t("reminders"), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val icon = Icon.createWithResource(context, R.drawable.ic_sable_tasks_monochrome)
        val open =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java)
                    .setData(Uri.parse("sable-task://open/" + task.id))
                    .putExtra(MainActivity.EXTRA_TASK_ID, task.id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PENDING_FLAGS,
            )
        val public =
            Notification
                .Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_sable_tasks_monochrome)
                .setContentTitle(t("task_reminder"))
                .build()
        val notification =
            Notification
                .Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_sable_tasks_monochrome)
                .setContentTitle(task.title)
                .setContentText(firstLine(task.details))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(public)
                .setContentIntent(open)
                .setAutoCancel(true)
                .addAction(action(context, icon, t("done"), ACTION_DONE, task.id))
                .addAction(action(context, icon, t("snooze_1_hour"), ACTION_SNOOZE, task.id))
                .build()
        manager.notify(task.id, NOTIFICATION_ID, notification)
    }

    private fun action(
        context: Context,
        icon: Icon,
        title: String,
        action: String,
        id: String,
    ): Notification.Action = Notification.Action.Builder(icon, title, broadcast(context, action, id)).build()

    private fun firstLine(text: String): String = text.lineSequence().firstOrNull().orEmpty()

    private const val NOTIFICATION_ID = 1
    private const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
}

/** Due reminders and the notification's Done and Snooze 1 hour; not exported. */
class TaskAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        TasksText.t.bindTo(context)
        val repository = taskRepository(context)
        val task = intent.getStringExtra(TaskAlarms.EXTRA_ID)?.let(repository::find) ?: return
        when (intent.action) {
            TaskAlarms.ACTION_DUE -> {
                val at = task.remindAtEpochMs
                when {
                    task.completed || at == null -> Unit
                    at > System.currentTimeMillis() -> TaskAlarms.schedule(context, task)
                    else -> TaskAlarms.notify(context, task)
                }
            }

            TaskAlarms.ACTION_DONE -> {
                // Saving cancels this notification and sets the next reminder of a repeating task.
                if (!task.completed) repository.complete(task)
            }

            TaskAlarms.ACTION_SNOOZE -> {
                repository.snooze(task)
            }
        }
        // A task done or snoozed from its notification, or one that just fell due, changes the widget's list.
        TasksTodayWidget.refresh(context)
    }
}

/** After a restart or a clock or time zone change, every pending reminder is set again. */
class TaskBootReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                taskRepository(context).rescheduleAll()
                TasksTodayWidget.refresh(context)
            }
        }
    }
}
