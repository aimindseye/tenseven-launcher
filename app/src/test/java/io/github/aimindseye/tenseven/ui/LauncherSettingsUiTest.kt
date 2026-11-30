package io.github.aimindseye.tenseven.ui

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.aimindseye.tenseven.LauncherSettingsActivity
import io.github.aimindseye.tenseven.platform.StartStateRepository
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LauncherSettingsUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun newSettingsExposeAppearanceAndCompanionInformation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = StartStateRepository(context)
        ActivityScenario.launch(LauncherSettingsActivity::class.java).use {
            compose.onNodeWithText("Launcher Settings").assertExists()
            compose.onNodeWithText("2. Appearance & Home").performScrollTo().performClick()
            compose.onNodeWithText("Weather on Home").assertExists()
            compose.onNodeWithText("Show Android wallpaper").performScrollTo().performClick()
            assertFalse(settings.loadHomeWallpaper())
            compose.onNodeWithText("Other Themes, Wallpapers").performScrollTo().performClick()
            compose.onNodeWithText("Additional themes").assertExists()
        }
        val extras =
            Intent(context, LauncherSettingsActivity::class.java)
                .putExtra("tenseven.settings.category", "optional_apps")
        ActivityScenario.launch<LauncherSettingsActivity>(extras).use {
            compose.onNodeWithText("Optional apps").assertExists()
            compose.onNodeWithText("Phone and Calendar are planned for the next deliverable.").assertExists()
        }
    }
}
