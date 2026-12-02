package io.github.aimindseye.tenseven.notes

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.aimindseye.tenseven.design.CompanionActivity
import io.github.aimindseye.tenseven.design.CompanionTheme
import io.github.aimindseye.tenseven.notes.ui.NotesApp

/**
 * TenSeven Notes (from Sable Notes): local notes and checklists, typed on the keyboard. Notes stay in app storage; share,
 * export and import happen only when asked. Text shared from another app opens as a new note.
 */
class MainActivity : CompanionActivity() {
    private lateinit var controller: NotesController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        controller = NotesController(this)
        controller.load()
        setContent {
            CompanionTheme(window = window) {
                NotesApp(controller.state, controller.actions)
            }
        }
        if (savedInstanceState == null) controller.handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        controller.handleIntent(intent)
    }

    /** List and Tasks keys arrive here only when no focused view used them, so typing always wins. */
    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean = (event.repeatCount == 0 && controller.onKey(keyCode, event)) || super.onKeyDown(keyCode, event)

    override fun onPause() {
        controller.flushAll()
        super.onPause()
    }

    override fun onRestart() {
        super.onRestart()
        // A checklist item may have been ticked on the Pinned note widget while Notes was away.
        controller.load()
    }

    companion object {
        /** Opens this note, from the Pinned note widget. */
        const val EXTRA_NOTE_ID = "io.github.aimindseye.tenseven.notes.extra.NOTE_ID"
    }
}
