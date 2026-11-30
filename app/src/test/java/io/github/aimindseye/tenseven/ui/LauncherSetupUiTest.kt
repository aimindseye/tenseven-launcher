package io.github.aimindseye.tenseven.ui

import android.Manifest
import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.aimindseye.tenseven.EXTRA_SETTINGS_CATEGORY
import io.github.aimindseye.tenseven.EXTRA_SETTINGS_FROM_SETUP
import io.github.aimindseye.tenseven.HubSettingsActivity
import io.github.aimindseye.tenseven.LauncherSettingsActivity
import io.github.aimindseye.tenseven.OnboardingActivity
import io.github.aimindseye.tenseven.R
import io.github.aimindseye.tenseven.SableStartActivity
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

    @Test
    fun wizardKeepsWeatherAndPermissionsOptionalAndRestoresTheCurrentStep() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val state = StartStateRepository(context)
        ActivityScenario.launch(OnboardingActivity::class.java).use { scenario ->
            compose.onNodeWithContentDescription("Step 1 of 4").assertExists()
            compose.onNodeWithText("Set your Home app").assertExists()
            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithContentDescription("Step 2 of 4").assertExists()
            compose.onNodeWithText("Your Home screen").assertExists()
            compose.onNodeWithText("Medium").performScrollTo().performClick()
            assertEquals(Bb7IconSize.Medium, state.loadBb7IconSize())
            compose.onNodeWithText("Add widget").performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.widgets_picker_title)).assertExists()
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithText("Choose a city").performScrollTo().performClick()
            compose.onNodeWithText("Search cities").assertExists()
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithText("Set up later").performScrollTo().performClick()
            compose.onNodeWithText("Next").performClick()
            scenario.recreate()
            compose.onNodeWithContentDescription("Step 3 of 4").assertExists()
            compose.onNodeWithText("Permissions").assertExists()
            compose.onNodeWithText("Notification access").assertExists()
            compose.onNodeWithText("Names and one phone number", substring = true).assertExists()
            compose.onNodeWithText("Pictures stay on your device", substring = true).assertExists()
            compose.onNodeWithText("Display over other apps").assertExists()
            compose.onNodeWithText("Android still controls unlocking", substring = true).assertExists()
            compose.onNodeWithText("Lets Search rank", substring = true).assertExists()
            compose.onNodeWithText("Lock settings").performScrollTo().performClick()
            scenario.onActivity { activity ->
                val intent = shadowOf(activity).nextStartedActivity
                assertEquals(LauncherSettingsActivity::class.java.name, intent.component?.className)
                assertEquals("lock", intent.getStringExtra(EXTRA_SETTINGS_CATEGORY))
            }
            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithContentDescription("Step 4 of 4").assertExists()
            compose.onNodeWithText("Review setup").assertExists()
            compose.onNodeWithText("Hub & Peek").assertExists()
            compose.onNodeWithText("Lock screen").assertExists()
            listOf("Optional apps" to "optional_apps", "Lock screen" to "lock").forEach { (label, category) ->
                compose.onNodeWithText(label).performScrollTo().performClick()
                scenario.onActivity { activity ->
                    val intent = shadowOf(activity).nextStartedActivity
                    assertEquals(LauncherSettingsActivity::class.java.name, intent.component?.className)
                    assertEquals(category, intent.getStringExtra(EXTRA_SETTINGS_CATEGORY))
                    assertTrue(intent.getBooleanExtra(EXTRA_SETTINGS_FROM_SETUP, false))
                }
            }
            compose.onNodeWithText("Hub & Peek").performScrollTo().performClick()
            scenario.onActivity { activity ->
                val intent = shadowOf(activity).nextStartedActivity
                assertEquals(HubSettingsActivity::class.java.name, intent.component?.className)
                assertTrue(intent.getBooleanExtra(HubSettingsActivity.EXTRA_FROM_LAUNCHER_SETTINGS, false))
            }
            assertFalse(state.loadOnboardingDone())
            lateinit var setupActivity: OnboardingActivity
            scenario.onActivity { setupActivity = it }
            compose.onNodeWithText("Open Home").performClick()
            compose.runOnIdle {
                assertEquals(SableStartActivity::class.java.name, shadowOf(setupActivity).nextStartedActivity.component?.className)
            }
        }
        assertFalse(state.loadHomeWeatherEnabled())
        assertTrue(state.loadOnboardingDone())
    }

    @Test
    fun approximateWeatherChoiceUsesForegroundGrantAndCanBeUndone() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val state = StartStateRepository(context)
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        ActivityScenario.launch(OnboardingActivity::class.java).use {
            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithText("Use my approximate location").performScrollTo().performClick()
            assertTrue(state.loadHomeWeatherUseDeviceLocation())
            assertTrue(state.loadHomeWeatherEnabled())
            compose.onNodeWithText("Set up later").performScrollTo().performClick()
            assertFalse(state.loadHomeWeatherUseDeviceLocation())
            assertFalse(state.loadHomeWeatherEnabled())
        }
    }
}
