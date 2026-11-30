package io.github.aimindseye.tenseven.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import io.github.aimindseye.tenseven.LauncherSettingsActivity
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.HomeFolder
import io.github.aimindseye.tenseven.model.LauncherWorkspace
import io.github.aimindseye.tenseven.model.stableKey
import io.github.aimindseye.tenseven.platform.LiveSurfaceRepository
import io.github.aimindseye.tenseven.platform.StartStateRepository
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LauncherNavigationUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun keyboardSearchAndAllAppsReturnToTheFocusedHomePage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = StartStateRepository(context)
        val app = AppEntry("Yellow Notes", ComponentName("fixture.notes", "Main"), Process.myUserHandle())
        val folder = "folder:fixture"
        val own =
            AppEntry(
                "TenSeven",
                ComponentName(context.packageName, "io.github.aimindseye.tenseven.LauncherEntry"),
                Process.myUserHandle(),
            )
        settings.saveWorkspace(
            LauncherWorkspace(
                listOf(listOf(own.stableKey()), listOf(folder)),
                mapOf(folder to HomeFolder("Planner", listOf(app.stableKey()))),
            ),
        )
        var back by mutableIntStateOf(0)
        var settingsIntent: Intent? = null
        val live = LiveSurfaceRepository(context)
        compose.setContent {
            SableStartScreen(
                apps = listOf(app, own),
                liveSurfaceRepository = live,
                backGeneration = back,
                launcherWorkspace = settings,
                onLaunchApp = { true },
                onOpenSystemSettings = {},
                onOpenAppInfo = {},
                onRequestLivePermissions = {},
                onRefreshLive = {},
                onStartIntent = { settingsIntent = it },
            )
        }
        compose.onNodeWithContentDescription("TenSeven").performClick()
        compose.runOnIdle { assertEquals(LauncherSettingsActivity::class.java.name, settingsIntent?.component?.className) }
        compose.onNodeWithTag("launcher-home").performTouchInput { swipeLeft() }
        val focused = compose.onNodeWithContentDescription("Planner")
        focused.performSemanticsAction(SemanticsActions.RequestFocus)
        focused.performKeyInput { pressKey(Key.Y) }
        compose.onNodeWithText("search").assertExists()
        compose.onNodeWithText("Yellow Notes").assertExists()
        compose.runOnIdle { back++ }
        focused.assertIsFocused()

        val drawer = compose.onNodeWithContentDescription("All apps, Home page 2 of 2")
        drawer.performSemanticsAction(SemanticsActions.RequestFocus)
        drawer.performKeyInput { pressKey(Key.Enter) }
        val drawerApp = compose.onNodeWithText("Yellow Notes")
        drawerApp.assertExists()
        compose.onNodeWithText("search + command").assertDoesNotExist()
        compose.onNodeWithText("search").assertDoesNotExist()
        drawerApp.performSemanticsAction(SemanticsActions.RequestFocus)
        drawerApp.performKeyInput { pressKey(Key.Y) }
        compose.onNodeWithText("search").assertExists()
        compose.onNodeWithText("Yellow Notes").assertExists()
        compose.runOnIdle { back++ }
        drawerApp.assertIsFocused()
        compose.runOnIdle { back++ }
        drawer.assertIsFocused()

        compose.onNodeWithTag("launcher-home").performTouchInput { swipeRight() }
        compose.onNodeWithTag("launcher-home").performTouchInput { swipeRight() }
        compose.onNodeWithTag("hub-peek-panel", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("hub-peek-panel", useUnmergedTree = true).performTouchInput { swipeRight() }
        compose.onNodeWithTag("hub-peek-panel", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("launcher-home").assertDoesNotExist()
        compose.runOnIdle { back++ }
        compose.onNodeWithTag("launcher-home").assertExists()
    }

    @Test
    fun previouslySinglePageLayoutOpensTheEmptySecondPage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = StartStateRepository(context)
        val app = AppEntry("Notes", ComponentName("fixture.notes", "Main"), Process.myUserHandle())
        settings.saveWorkspace(LauncherWorkspace(listOf(listOf(app.stableKey()))))
        val live = LiveSurfaceRepository(context)
        compose.setContent {
            SableStartScreen(
                apps = listOf(app),
                liveSurfaceRepository = live,
                launcherWorkspace = settings,
                onLaunchApp = { true },
                onOpenSystemSettings = {},
                onOpenAppInfo = {},
                onRequestLivePermissions = {},
                onRefreshLive = {},
            )
        }
        compose.onNodeWithContentDescription("All apps, Home page 1 of 2").assertExists()
        compose.onNodeWithTag("launcher-home").performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription("All apps, Home page 2 of 2").assertExists()
        compose.onNodeWithText("Add app shortcuts").assertExists()
        assertEquals(listOf(listOf(app.stableKey()), emptyList()), settings.loadWorkspace()?.pages)
    }
}
