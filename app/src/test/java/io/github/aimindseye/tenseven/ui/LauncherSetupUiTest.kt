package io.github.aimindseye.tenseven.ui

import android.Manifest
import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.aimindseye.tenseven.EXTRA_SETTINGS_SETUP
import io.github.aimindseye.tenseven.HubSettingsActivity
import io.github.aimindseye.tenseven.LauncherSettingsActivity
import io.github.aimindseye.tenseven.OnboardingActivity
import io.github.aimindseye.tenseven.SableStartActivity
import io.github.aimindseye.tenseven.launcherSetupIntent
import io.github.aimindseye.tenseven.model.Bb7IconSize
import io.github.aimindseye.tenseven.platform.StartStateRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LauncherSetupUiTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun setupEntryOpensLauncherSettingsInSetupMode() {
        ActivityScenario.launch(OnboardingActivity::class.java).use {
            val intent = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
            assertEquals(LauncherSettingsActivity::class.java.name, intent.component?.className)
            assertTrue(intent.getBooleanExtra(EXTRA_SETTINGS_SETUP, false))
        }
    }

    @Test
    fun setupWalksTheSettingsPagesWithBackAndNext() {
        val state = StartStateRepository(context)
        ActivityScenario.launch<LauncherSettingsActivity>(launcherSetupIntent(context)).use { scenario ->
            compose.onNodeWithContentDescription("Step 1 of 5").assertExists()
            compose.onNodeWithText("Permissions").assertExists()
            compose.onAllNodesWithText("Notifications", substring = true).onFirst().assertExists()
            compose.onNodeWithText("Set up later").assertExists()
            compose.onNodeWithText("Next").performClick()

            compose.onNodeWithContentDescription("Step 2 of 5").assertExists()
            compose.onNodeWithText("Appearance & Home").assertExists()
            compose.onNodeWithText("Launcher text size").performScrollTo().assertExists()
            compose.onNodeWithText("Largest").performScrollTo().performClick()
            assertEquals(Bb7IconSize.Largest, state.loadBb7IconSize())
            compose.onNodeWithText("Back").performClick()
            compose.onNodeWithContentDescription("Step 1 of 5").assertExists()
            compose.onNodeWithText("Next").performClick()
            scenario.recreate()
            compose.onNodeWithContentDescription("Step 2 of 5").assertExists()
            compose.onNodeWithText("Next").performClick()

            compose.onNodeWithContentDescription("Step 3 of 5").assertExists()
            compose.onNodeWithText("Hub & Peek").assertExists()
            compose.onNodeWithText("Open Hub & Peek settings").performScrollTo().performClick()
            scenario.onActivity { activity ->
                val intent = shadowOf(activity).nextStartedActivity
                assertEquals(HubSettingsActivity::class.java.name, intent.component?.className)
                assertTrue(intent.getBooleanExtra(HubSettingsActivity.EXTRA_FROM_LAUNCHER_SETTINGS, false))
            }
            compose.onNodeWithText("Next").performClick()

            compose.onNodeWithContentDescription("Step 4 of 5").assertExists()
            compose.onAllNodesWithText("Lock screen").onFirst().assertExists()
            compose.onNodeWithText("Next").performClick()

            compose.onNodeWithContentDescription("Step 5 of 5").assertExists()
            compose.onNodeWithText("Optional apps").assertExists()
            compose.onNodeWithText("Next").assertDoesNotExist()
            assertFalse(state.loadOnboardingDone())
            lateinit var settings: LauncherSettingsActivity
            scenario.onActivity { settings = it }
            compose.onNodeWithText("Open Home").performClick()
            compose.runOnIdle {
                assertEquals(SableStartActivity::class.java.name, shadowOf(settings).nextStartedActivity.component?.className)
                assertTrue(settings.isFinishing)
            }
        }
        assertTrue(state.loadOnboardingDone())
    }

    @Test
    fun setUpLaterFinishesSetupAndOpensHome() {
        val state = StartStateRepository(context)
        ActivityScenario.launch<LauncherSettingsActivity>(launcherSetupIntent(context)).use { scenario ->
            lateinit var settings: LauncherSettingsActivity
            scenario.onActivity { settings = it }
            compose.onNodeWithText("Set up later").performClick()
            compose.runOnIdle {
                assertEquals(SableStartActivity::class.java.name, shadowOf(settings).nextStartedActivity.component?.className)
            }
        }
        assertTrue(state.loadOnboardingDone())
    }

    @Test
    fun approximateWeatherChoiceUsesForegroundGrantAndCanBeUndone() {
        val state = StartStateRepository(context)
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        ActivityScenario.launch<LauncherSettingsActivity>(launcherSetupIntent(context)).use {
            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithText("Use my approximate location").performScrollTo().performClick()
            assertTrue(state.loadHomeWeatherUseDeviceLocation())
            assertTrue(state.loadHomeWeatherEnabled())
            compose.onNodeWithText("Turn weather off").performScrollTo().performClick()
            assertFalse(state.loadHomeWeatherUseDeviceLocation())
            assertFalse(state.loadHomeWeatherEnabled())
        }
    }
}
