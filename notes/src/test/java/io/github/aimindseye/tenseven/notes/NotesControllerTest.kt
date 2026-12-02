package io.github.aimindseye.tenseven.notes

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import io.github.aimindseye.tenseven.notes.core.Tasks
import io.github.aimindseye.tenseven.notes.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.Duration

/** The Notes controller on a real activity: notes are typed, saved, labelled, deleted, shared, exported and imported. */
@RunWith(RobolectricTestRunner::class)
class NotesControllerTest {
    private val launch = Robolectric.buildActivity(ComponentActivity::class.java).create()
    private val activity = launch.get()
    private val controller = NotesController(activity).also { launch.start().resume() }
    private val state = controller.state
    private val actions = controller.actions

    private fun settle() {
        repeat(3) {
            Thread.sleep(50)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        }
    }

    private fun key(
        code: Int,
        meta: Int = 0,
    ) = controller.onKey(code, KeyEvent(0, 0, KeyEvent.ACTION_DOWN, code, 0, meta))

    private fun editorId() = (state.screen as Screen.Editor).id

    @Test
    fun notesAreWrittenSavedReloadedAndDeletedWithUndo() {
        controller.load()
        settle()
        assertTrue(state.loaded)

        actions.newNote()
        val id = editorId()
        actions.edit(id, "Groceries\n- [ ] milk\n- [ ] eggs")
        actions.cycleLabel(id)
        assertTrue(actions.back())
        assertEquals(Screen.List, state.screen)
        settle()

        val reloaded = NotesController(Robolectric.buildActivity(ComponentActivity::class.java).create().get())
        reloaded.load()
        settle()
        assertEquals("Groceries", reloaded.state.notes.single().title)

        actions.newNote()
        actions.back()
        assertEquals(1, state.notes.size)

        val note = state.notes.single()
        actions.toggleTask(Tasks.Task(note.id, note.title, 1, "milk", false))
        assertTrue(state.notes.single().body.contains("- [x] milk"))
        actions.toggleTask(Tasks.Task("missing", "", 0, "x", false))

        actions.open(note.id)
        actions.delete(state.notes.single())
        assertEquals(Screen.List, state.screen)
        assertTrue(state.notes.isEmpty())
        assertTrue(key(KeyEvent.KEYCODE_U))
        assertEquals(1, state.notes.size)
        actions.undoDelete()
        actions.delete(state.notes.single())
        actions.endUndo()
        assertNull(state.undoNote)
        controller.flushAll()
        settle()
    }

    @Test
    fun listAndTaskKeysActOnTheFocusedRow() {
        controller.handleIntent(null)
        controller.handleIntent(Intent(Intent.ACTION_SEND))
        controller.handleIntent(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_SUBJECT, "Shared").putExtra(Intent.EXTRA_TEXT, "- [ ] call"))
        assertTrue(state.screen is Screen.Editor)
        assertFalse(controller.onKey(KeyEvent.KEYCODE_L, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_L)))
        assertTrue(key(KeyEvent.KEYCODE_ESCAPE))
        assertEquals(state.notes.first().id, state.focusedId)

        actions.focusNote(null)
        assertFalse(key(KeyEvent.KEYCODE_L))
        state.focusedId = state.notes.first().id
        assertTrue(key(KeyEvent.KEYCODE_L))
        assertTrue(key(KeyEvent.KEYCODE_S))
        assertTrue(state.searching)
        actions.setQuery("call")
        assertTrue(key(KeyEvent.KEYCODE_ESCAPE))
        assertEquals("", state.query)
        assertFalse(key(KeyEvent.KEYCODE_ESCAPE))
        assertFalse(key(KeyEvent.KEYCODE_Q))

        assertTrue(key(KeyEvent.KEYCODE_K))
        assertEquals(Screen.Tasks, state.screen)
        assertTrue(key(KeyEvent.KEYCODE_H))
        assertTrue(state.showDone)
        assertFalse(key(KeyEvent.KEYCODE_O))
        assertFalse(key(KeyEvent.KEYCODE_R))
        val note = state.notes.first()
        actions.focusTask(Tasks.Task(note.id, note.title, 1, "call", false))
        key(KeyEvent.KEYCODE_R)
        assertTrue(key(KeyEvent.KEYCODE_O))
        assertEquals(Screen.Editor(note.id), state.screen)
        actions.showTasks()
        assertTrue(key(KeyEvent.KEYCODE_ESCAPE))
        assertTrue(key(KeyEvent.KEYCODE_D))
        assertNotNull(state.undoNote)
        assertTrue(key(KeyEvent.KEYCODE_C))
        actions.back()
        assertTrue(key(KeyEvent.KEYCODE_N, KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON))
        actions.back()
        actions.setSearching(true)
        actions.setShowDone(false)
        actions.focusNote(null)
        actions.dismissNotice()
    }

    @Test
    fun notesAreSharedExportedAndImported() {
        actions.newNote()
        actions.edit(editorId(), "Trip: plan / list")
        val note = state.notes.single()

        actions.share(note)
        assertEquals(Intent.ACTION_CHOOSER, shadowOf(activity).nextStartedActivity.action)

        val shadow = shadowOf(activity)
        val target = File(activity.filesDir, "export.txt").apply { writeText("") }
        actions.export(note)
        val exportRequest = shadow.nextStartedActivityForResult
        shadow.receiveResult(exportRequest.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(target)))
        settle()
        assertEquals("Trip: plan / list", target.readText())
        assertNotNull(state.notice)

        actions.export(note)
        shadow.receiveResult(shadow.nextStartedActivityForResult.intent, Activity.RESULT_CANCELED, null)

        val source = File(activity.filesDir, "in.txt").apply { writeText("Imported\nbody") }
        actions.import()
        shadow.receiveResult(shadow.nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(source)))
        settle()
        assertEquals("Imported", state.notes.first().title)

        actions.back()
        key(KeyEvent.KEYCODE_I)
        shadow.receiveResult(
            shadow.nextStartedActivityForResult.intent,
            Activity.RESULT_OK,
            Intent().setData(Uri.fromFile(File(activity.filesDir, "missing.txt"))),
        )
        settle()
        assertNotNull(state.notice)
    }
}
