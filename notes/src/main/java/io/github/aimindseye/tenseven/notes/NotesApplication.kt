package io.github.aimindseye.tenseven.notes

import android.app.Application
import io.github.aimindseye.tenseven.design.DesignText
import io.github.aimindseye.tenseven.notes.core.NotesText

/**
 * Binds this app's text and the shared design library's to the string resources once per process, so the
 * phone's language is used.
 */
class NotesApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DesignText.t.bindTo(this)
        NotesText.t.bindTo(this)
    }
}
