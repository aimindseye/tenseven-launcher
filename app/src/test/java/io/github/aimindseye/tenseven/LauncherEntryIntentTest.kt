package io.github.aimindseye.tenseven

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherEntryIntentTest {
    private val main = "android.intent.action.MAIN"
    private val launcher = "android.intent.category.LAUNCHER"
    private val home = "android.intent.category.HOME"

    @Test fun ownIconOpensSettings() {
        assertTrue(LauncherEntryIntent.opensSettings(main, setOf(launcher)))
    }

    @Test fun homeKeyStaysOnHome() {
        assertFalse(LauncherEntryIntent.opensSettings(main, setOf(home)))
        assertFalse(LauncherEntryIntent.opensSettings(main, setOf(home, launcher)))
    }

    @Test fun otherRequestsStayOnHome() {
        assertFalse(LauncherEntryIntent.opensSettings(main, null))
        assertFalse(LauncherEntryIntent.opensSettings("io.github.aimindseye.tenseven.SHOW_HUB", setOf(launcher)))
        assertFalse(LauncherEntryIntent.opensSettings(null, setOf(launcher)))
    }
}
