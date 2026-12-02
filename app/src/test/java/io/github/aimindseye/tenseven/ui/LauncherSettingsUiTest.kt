package io.github.aimindseye.tenseven.ui

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.aimindseye.tenseven.EXTRA_SETTINGS_CATEGORY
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
            compose.onNodeWithText("Next").assertDoesNotExist()
            compose.onNodeWithText("Appearance & Home").performScrollTo().performClick()
            compose.onNodeWithText("Next").assertDoesNotExist()
            compose.onNodeWithText("WEATHER ON HOME").assertExists()
            compose.onNodeWithText("Show Android wallpaper").performScrollTo().performClick()
            assertFalse(settings.loadHomeWallpaper())
            compose.onNodeWithText("Other Themes, Wallpapers").performScrollTo().performClick()
            compose.onNodeWithText("ADDITIONAL THEMES").assertExists()
            compose.onNodeWithText("← Appearance & Home").performClick()
            compose.onNodeWithText("← All settings").performClick()
            compose.onNodeWithText("Launcher Settings").assertExists()
            compose.onNodeWithText("Advanced").performScrollTo().performClick()
            compose.onNodeWithText("Next").assertDoesNotExist()
        }
        val extras =
            Intent(context, LauncherSettingsActivity::class.java)
                .putExtra(EXTRA_SETTINGS_CATEGORY, "optional_apps")
        ActivityScenario.launch<LauncherSettingsActivity>(extras).use { scenario ->
            scenario.recreate()
            compose.onNodeWithText("Optional apps").assertExists()
            compose.onNodeWithText("Not installed. Green Phone opens your default phone app.").performScrollTo().assertExists()
            compose.onNodeWithText("Next").assertDoesNotExist()
            compose.onNodeWithText("← All settings").performClick()
            compose.onNodeWithText("Launcher Settings").assertExists()
        }
        ActivityScenario.launch<LauncherSettingsActivity>(extras).use {
            compose.onNodeWithText("TENSEVEN COMPASS").performScrollTo().assertExists()
            compose.onNodeWithText("Not installed. A compass that needs no permissions.").performScrollTo().assertExists()
        }
    }
}
