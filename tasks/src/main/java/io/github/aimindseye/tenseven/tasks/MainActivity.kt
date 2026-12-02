package io.github.aimindseye.tenseven.tasks

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import io.github.aimindseye.tenseven.design.CompanionActivity
import io.github.aimindseye.tenseven.design.CompanionTheme
import io.github.aimindseye.tenseven.tasks.core.ReminderPreset
import io.github.aimindseye.tenseven.tasks.core.ScreenKey
import io.github.aimindseye.tenseven.tasks.core.TaskRecord
import io.github.aimindseye.tenseven.tasks.core.TaskSchedule
import io.github.aimindseye.tenseven.tasks.core.TasksKeys
import io.github.aimindseye.tenseven.tasks.core.TasksText.t
import io.github.aimindseye.tenseven.tasks.platform.TaskAlarms
import io.github.aimindseye.tenseven.tasks.platform.taskRepository
import io.github.aimindseye.tenseven.tasks.ui.TasksApp
import io.github.aimindseye.tenseven.tasks.ui.TasksState
import io.github.aimindseye.tenseven.tasks.ui.undoDelete
import io.github.aimindseye.tenseven.tasks.widget.TasksTodayWidget
import java.time.Instant
import java.time.ZoneId

/**
 * TenSeven Tasks (from Sable Tasks): tasks and reminders kept on the phone (ported from TenSeven Tasks). Text shared from
 * another app becomes a new task; a reminder notification opens its task.
 */
class MainActivity : CompanionActivity() {
    private val repository by lazy { taskRepository(this) }
    private val state = TasksState()
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refresh()
        setContent {
            CompanionTheme(window = window) {
                TasksApp(state, repository, onChanged = ::refresh, onAllowNotifications = ::allowNotifications)
            }
        }
        if (savedInstanceState == null) handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        state.tasks = repository.list()
        // The Tasks today widget shows the same tasks; keep it in step with every change made here.
        TasksTodayWidget.refresh(this)
        state.notificationsAllowed = TaskAlarms.notificationsAllowed(this)
    }

    private fun allowNotifications() {
        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        when {
            intent.action == Intent.ACTION_SEND -> {
                intent
                    .getStringExtra(Intent.EXTRA_TEXT)
                    ?.let(TaskRecord::fromSharedText)
                    ?.let { state.openEditor(it, isNew = true) }
            }

            intent.action == TasksTodayWidget.ACTION_NEW -> {
                state.openEditor(TaskRecord(title = TasksState.NEW_PLACEHOLDER), isNew = true)
            }

            intent.action == ACTION_FOLLOW_UP -> {
                followUp(intent)
            }

            else -> {
                intent
                    .getStringExtra(EXTRA_TASK_ID)
                    ?.let(repository::find)
                    ?.let { state.openEditor(it, isNew = false) }
            }
        }
    }

    /** Hub's "follow up": a task named after the app, reminding tomorrow morning; no notification text. */
    private fun followUp(intent: Intent) {
        val pkg = intent.getStringExtra(EXTRA_SOURCE_PACKAGE) ?: return
        val key = intent.getStringExtra(EXTRA_SOURCE_KEY) ?: return
        val app = intent.getStringExtra(EXTRA_SOURCE_APP)?.take(APP_NAME_MAX)?.ifBlank { null } ?: pkg
        val remind = TaskSchedule.preset(ReminderPreset.TomorrowMorning, Instant.now(), ZoneId.systemDefault())
        val task = repository.followUp(pkg, key, t("follow_up_in", app), remind)
        refresh()
        state.openEditor(task, isNew = false)
    }

    /** List keys arrive here only when no focused view used them, so typing in a field always wins. */
    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        val modified = event.isAltPressed || event.isCtrlPressed || event.isMetaPressed
        val key = TasksKeys.screen(keyCode, modified)
        val undo = state.editing == null && state.undoTask != null
        if (key == ScreenKey.Undo && event.repeatCount == 0 && undo) {
            undoDelete(state, repository)
            refresh()
            return true
        }
        return (key != null && event.repeatCount == 0 && state.onScreenKey(key)) || super.onKeyDown(keyCode, event)
    }

    companion object {
        const val EXTRA_TASK_ID = "io.github.aimindseye.tenseven.tasks.extra.TASK_ID"
        const val ACTION_FOLLOW_UP = "io.github.aimindseye.tenseven.tasks.action.FOLLOW_UP"
        const val EXTRA_SOURCE_PACKAGE = "io.github.aimindseye.tenseven.tasks.extra.SOURCE_PACKAGE"
        const val EXTRA_SOURCE_KEY = "io.github.aimindseye.tenseven.tasks.extra.SOURCE_KEY"
        const val EXTRA_SOURCE_APP = "io.github.aimindseye.tenseven.tasks.extra.SOURCE_APP"
        private const val APP_NAME_MAX = 100
    }
}
