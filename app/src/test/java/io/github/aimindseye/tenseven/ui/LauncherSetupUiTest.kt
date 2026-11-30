package io.github.aimindseye.tenseven.ui

import android.Manifest
import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.aimindseye.tenseven.OnboardingActivity
import io.github.aimindseye.tenseven.platform.StartStateRepository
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
            compose.onNodeWithText("Step 1 of 4 · Set your Home app").assertExists()
            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithText("Step 2 of 4 · Your Home screen").assertExists()
            compose.onNodeWithText("Choose a city").performClick()
            compose.onNodeWithText("Search cities").assertExists()
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithText("Set up later").performClick()
            compose.onNodeWithText("Next").performClick()
            scenario.recreate()
            compose.onNodeWithText("Step 3 of 4 · Permissions").assertExists()
            compose.onNodeWithText("Next").performClick()
            compose.onNodeWithText("Step 4 of 4 · Review setup").assertExists()
            compose.onNodeWithText("Hub & Peek").assertExists()
            compose.onNodeWithText("Lock screen").assertExists()
            compose.onNodeWithText("Optional apps").assertExists()
            compose.onNodeWithText("Open Home").assertExists()
        }
        assertFalse(state.loadHomeWeatherEnabled())
        assertFalse(state.loadOnboardingDone())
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
