package io.github.aimindseye.tenseven.notes.widget

import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.TextView
import io.github.aimindseye.tenseven.notes.R
import io.github.aimindseye.tenseven.notes.core.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PinnedNoteWidgetTest {
    private val body = "Shopping\n\n# Dairy\n- [ ] milk\n- [x] eggs\nfrom the corner shop"
    private val note = Note("0123abcd-0000-4000-8000-00000000abcd", body, 1L, 2L)

    @Test
    fun showsEveryLineAfterTheTitleWithItemsStillItems() {
        val lines = PinnedNoteModel.lines(body)
        assertEquals(
            listOf(
                PinnedLine.Text("Dairy", heading = true),
                PinnedLine.Item(3, "milk", done = false),
                PinnedLine.Item(4, "eggs", done = true),
                PinnedLine.Text("from the corner shop", heading = false),
            ),
            lines,
        )
        // A note that starts with an item keeps that item in its list.
        assertEquals(PinnedLine.Item(0, "bread", false), PinnedNoteModel.lines("- [ ] bread").single())
        assertEquals(2, PinnedNoteModel.fit(180, 9))
    }

    @Test
    fun drawsTheNoteWithTickableItems() {
        val context = RuntimeEnvironment.getApplication()
        val tall = Bundle().apply { putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 300) }
        val view = PinnedNoteWidget.views(context, tall, note).apply(context, FrameLayout(context))
        assertEquals("Shopping", view.findViewById<TextView>(R.id.note_title).text.toString())
        val lines = view.findViewById<ViewGroup>(R.id.note_lines)
        assertEquals(4, lines.childCount)
        assertTrue(lines.getChildAt(2).findViewById<CheckBox>(R.id.item_check).isChecked)
        // A short widget shows what fits and says how much is left.
        val short = PinnedNoteWidget.views(context, Bundle(), note).apply(context, FrameLayout(context))
        assertEquals(2, short.findViewById<ViewGroup>(R.id.note_lines).childCount)
        assertEquals(context.getString(R.string.notes_widget_more, 2), short.findViewById<TextView>(R.id.note_more).text.toString())
        val missing = PinnedNoteWidget.views(context, Bundle(), null).apply(context, FrameLayout(context))
        assertEquals(context.getString(R.string.notes_widget_missing), missing.findViewById<TextView>(R.id.note_title).text.toString())
    }

    @Test
    fun aTickOnTheWidgetTicksTheLineInTheNote() {
        val context = RuntimeEnvironment.getApplication()
        val store = PinnedNotes.store(context)
        store.save(note)
        val tick = shadowOf(PinnedNoteActions.toggle(context, note.id, 3)).savedIntent
        PinnedNoteActions().onReceive(context, Intent(tick))
        repeat(20) {
            if (store
                    .list()
                    .single()
                    .body
                    .contains("- [x] milk")
            ) {
                return@repeat
            }
            Thread.sleep(50)
        }
        assertTrue(
            store
                .list()
                .single()
                .body
                .contains("- [x] milk"),
        )
    }
}
