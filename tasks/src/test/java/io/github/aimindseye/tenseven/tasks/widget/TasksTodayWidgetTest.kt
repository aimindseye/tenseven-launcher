package io.github.aimindseye.tenseven.tasks.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import io.github.aimindseye.tenseven.tasks.R
import io.github.aimindseye.tenseven.tasks.core.TaskRecord
import io.github.aimindseye.tenseven.tasks.platform.taskRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class TasksTodayWidgetTest {
    private val zone = ZoneOffset.UTC
    private val now = Instant.parse("2026-12-02T12:00:00Z")

    private fun task(
        title: String,
        due: String?,
        done: Boolean = false,
    ) = TaskRecord(title = title, dueAtEpochMs = due?.let { Instant.parse(it).toEpochMilli() }, completed = done, zoneId = "UTC")

    @Test
    fun listsOverdueThenTodayAndLeavesOutTheRest() {
        val tasks =
            listOf(
                task("Later today", "2026-12-02T18:00:00Z"),
                task("Yesterday", "2026-12-01T09:00:00Z"),
                task("Tomorrow", "2026-12-03T09:00:00Z"),
                task("Undated", null),
                task("Done today", "2026-12-02T15:00:00Z", done = true),
            )
        val rows = TasksTodayModel.rows(tasks, now, zone)
        assertEquals(listOf("Yesterday", "Later today"), rows.map { it.task.title })
        assertEquals(listOf(true, false), rows.map { it.overdue })
    }

    @Test
    fun keepsALineForTheRestWhenTasksDoNotFit() {
        assertEquals(3, TasksTodayModel.fit(180, 3))
        assertEquals(2, TasksTodayModel.fit(180, 10))
        assertEquals(1, TasksTodayModel.fit(60, 5))
    }

    @Test
    fun drawsOneRowPerTaskAndSaysWhenNothingIsDue() {
        val context = RuntimeEnvironment.getApplication()
        val rows = TasksTodayModel.rows(listOf(task("Call the bank", "2026-12-02T16:00:00Z")), now, zone)
        val view = TasksTodayWidget.views(context, Bundle(), rows).apply(context, FrameLayout(context))
        val list = view.findViewById<ViewGroup>(R.id.tasks_rows)
        assertEquals(1, list.childCount)
        assertEquals(
            "Call the bank",
            list
                .getChildAt(0)
                .findViewById<TextView>(R.id.task_title)
                .text
                .toString(),
        )
        assertEquals(View.GONE, view.findViewById<View>(R.id.tasks_empty).visibility)
        val empty = TasksTodayWidget.views(context, Bundle(), emptyList()).apply(context, FrameLayout(context))
        assertEquals(View.VISIBLE, empty.findViewById<View>(R.id.tasks_empty).visibility)
    }

    @Test
    fun aTickOnTheWidgetCompletesTheTask() {
        val context = RuntimeEnvironment.getApplication()
        val repository = taskRepository(context)
        val saved = task("Water plants", "2026-12-02T08:00:00Z")
        repository.save(saved)
        val tick = shadowOf(TasksWidgetActions.done(context, saved.id)).savedIntent
        TasksWidgetActions().onReceive(context, Intent(tick))
        repeat(20) {
            if (repository.find(saved.id)?.completed == true) return@repeat
            Thread.sleep(50)
        }
        assertTrue(repository.find(saved.id)?.completed == true)
    }

    @Test
    fun aPlacedWidgetListsTheSavedTasksAndRefreshesAfterChanges() {
        val context = RuntimeEnvironment.getApplication()
        val manager = shadowOf(AppWidgetManager.getInstance(context))
        val id = manager.createWidget(TasksTodayWidget::class.java, R.layout.tasks_widget)
        assertEquals(View.VISIBLE, manager.getViewFor(id).findViewById<View>(R.id.tasks_empty).visibility)
        val many = (1..9).map { TaskRecord(title = "Task $it", dueAtEpochMs = System.currentTimeMillis() - 60_000L * it) }
        many.forEach(taskRepository(context)::save)
        TasksTodayWidget.refresh(context)
        val view = manager.getViewFor(id)
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.tasks_more).visibility)
        TasksTodayWidget().onAppWidgetOptionsChanged(context, AppWidgetManager.getInstance(context), id, Bundle())
    }
}
