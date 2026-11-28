package io.github.aimindseye.tenseven.platform

import io.github.aimindseye.tenseven.LauncherEntryIntent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherEntryIntentTest {
    private val main = "android.intent.action.MAIN"
    private val launcher = "android.intent.category.LAUNCHER"
    private val home = "android.intent.category.HOME"
    private val entry = "io.github.aimindseye.tenseven.LauncherEntry"
    private val activity = "io.github.aimindseye.tenseven.SableStartActivity"

    @Test fun ownIconOpensSettings() {
        assertTrue(LauncherEntryIntent.opensSettings(main, setOf(launcher), entry))
    }

    @Test fun homeKeyStaysOnHome() {
        assertFalse(LauncherEntryIntent.opensSettings(main, setOf(home), entry))
        assertFalse(LauncherEntryIntent.opensSettings(main, setOf(home, launcher), entry))
        assertFalse(LauncherEntryIntent.opensSettings(main, setOf(home), null))
    }

    @Test fun directStartsOfHomeStayOnHome() {
        assertFalse(LauncherEntryIntent.opensSettings(main, setOf(launcher), activity))
        assertFalse(LauncherEntryIntent.opensSettings(main, null, entry))
        assertFalse(LauncherEntryIntent.opensSettings("io.github.aimindseye.tenseven.SHOW_HUB", setOf(launcher), entry))
        assertFalse(LauncherEntryIntent.opensSettings(null, setOf(launcher), entry))
    }
}
