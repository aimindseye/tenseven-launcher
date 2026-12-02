package io.github.aimindseye.tenseven.ui

import android.content.ComponentName
import android.content.Intent
import android.os.Process
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.HomeFolderGrouping
import io.github.aimindseye.tenseven.model.LauncherWorkspace
import io.github.aimindseye.tenseven.model.stableKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LauncherHomeUiTest {
    @get:Rule val compose = createComposeRule()

    private val calendar = app("Calendar")
    private val notes = app("Notes")
    private val tasks = app("Tasks")
    private val camera = app("Camera")
    private val apps = listOf(calendar, notes, tasks, camera)
    private val folderId = "folder:test"

    @Test
    fun folderPickerOmitsMembersAndAppendsSelectionThenAllowsEditing() {
        var workspace by mutableStateOf(
            LauncherWorkspace(listOf(listOf(calendar.stableKey(), notes.stableKey())))
                .group(0, notes.stableKey(), calendar.stableKey(), folderId)
                .rename(folderId, "Organize"),
        )
        compose.setContent {
            MaterialTheme {
                LauncherHome(
                    workspace = workspace,
                    page = 0,
                    apps = apps,
                    focusedKey = null,
                    rememberFocus = {},
                    columns = 4,
                    iconSize = 30,
                    labels = true,
                    refreshGeneration = 0,
                    editRequest = 0,
                    initialEditing = false,
                    widgets = LauncherHomeWidgets(null, emptyList(), emptyList()),
                    actions = actions(change = { workspace = it }),
                )
            }
        }
        compose.onNodeWithContentDescription("Organize").performClick()
        compose.onNodeWithText("Add apps").performClick()
        compose.onNodeWithText("Calendar").assertDoesNotExist()
        compose.onNodeWithText("Notes").assertDoesNotExist()
        compose.onNodeWithText("Search apps").performTextInput("tas")
        compose.onNodeWithText("Camera").assertDoesNotExist()
        compose.onNodeWithText("Tasks").performClick()
        compose.onNodeWithText("Add (1)").performClick()

        compose.onNodeWithText("Edit").performClick()
        compose.onNodeWithText("Tasks").performClick()
        compose.onNodeWithText("Move earlier").performClick()
        compose.onNodeWithText("Notes").performClick()
        compose.onNodeWithText("Remove from folder").performClick()
        compose.onNodeWithText("Rename folder").performClick()
        compose.onNodeWithText("Folder name").performTextReplacement("Organize 2")
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle {
            assertEquals(listOf(calendar.stableKey(), tasks.stableKey()), workspace.folders.getValue(folderId).members)
            assertEquals("Organize 2", workspace.folders.getValue(folderId).name)
        }
    }

    @Test
    fun launcherHomeSwipesAndDockUseTheRealPageCount() {
        val workspace = LauncherWorkspace(listOf(emptyList(), emptyList()))
        var page by mutableStateOf(0)
        var peeks = 0
        var drawer = 0
        var intentAction: String? = null
        compose.setContent {
            MaterialTheme {
                LauncherHome(
                    workspace,
                    page,
                    apps,
                    null,
                    {},
                    4,
                    30,
                    true,
                    0,
                    0,
                    false,
                    LauncherHomeWidgets(null, emptyList(), emptyList()),
                    actions(
                        selectPage = { page = it },
                        allApps = { drawer++ },
                        peek = { peeks++ },
                        startIntent = { intentAction = it.action },
                    ),
                )
            }
        }
        compose.onNodeWithTag("launcher-home").performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription("All apps, Home page 2 of 2").assertExists()
        compose.onNodeWithTag("launcher-home").performTouchInput { swipeRight() }
        compose.onNodeWithTag("launcher-home").performTouchInput { swipeRight() }
        compose.onNodeWithTag("launcher-dock").performTouchInput { swipeUp() }
        compose.onNodeWithContentDescription("All apps, Home page 1 of 2").performClick()
        compose.onNodeWithContentDescription("Phone").performClick()
        compose.onNodeWithContentDescription("End call").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(0, page)
            assertEquals(1, peeks)
            assertEquals(2, drawer)
            assertEquals(Intent.ACTION_DIAL, intentAction)
        }
    }

    @Test
    fun editHomeAddsAPageAndShortcutsWithoutDuplicatingAppsOnThatPage() {
        var workspace by mutableStateOf(LauncherWorkspace(listOf(listOf(calendar.stableKey()))))
        var page by mutableStateOf(0)
        compose.setContent {
            MaterialTheme {
                LauncherHome(
                    workspace,
                    page,
                    apps,
                    null,
                    {},
                    4,
                    30,
                    true,
                    0,
                    1,
                    true,
                    LauncherHomeWidgets(null, emptyList(), emptyList()),
                    actions(selectPage = { page = it }, change = { workspace = it }),
                )
            }
        }
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText("New page").performClick()
        compose.onNodeWithContentDescription("All apps, Home page 2 of 2").assertExists()
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText("App shortcuts").performClick()
        compose.onNodeWithText("Calendar").performClick()
        compose.onNodeWithText("Notes").performClick()
        compose.onNodeWithText("Add (2)").performClick()
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText("App shortcuts").performClick()
        compose.onNodeWithText("Camera").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Done").performClick()
        compose.runOnIdle {
            assertEquals(listOf(calendar.stableKey(), notes.stableKey()), workspace.pages[1])
        }
    }

    @Test
    fun draggingANotesShortcutOntoCalendarCreatesAFolderInTheTargetSlot() {
        var workspace by mutableStateOf(LauncherWorkspace(listOf(listOf(calendar.stableKey(), notes.stableKey()))))
        compose.setContent {
            MaterialTheme {
                LauncherHome(
                    workspace,
                    0,
                    apps,
                    null,
                    {},
                    4,
                    30,
                    true,
                    0,
                    0,
                    false,
                    LauncherHomeWidgets(null, emptyList(), emptyList()),
                    actions(change = { workspace = it }),
                )
            }
        }
        val source = compose.onNodeWithContentDescription("Notes")
        val target = compose.onNodeWithContentDescription("Calendar")
        val delta = target.fetchSemanticsNode().boundsInRoot.center - source.fetchSemanticsNode().boundsInRoot.center
        source.performTouchInput {
            down(center)
            advanceEventTime(700)
            moveTo(center + delta)
            up()
        }
        compose.runOnIdle {
            val id = workspace.pages.single().single()
            assertEquals(listOf(calendar.stableKey(), notes.stableKey()), workspace.folders.getValue(id).members)
        }
        compose.onNodeWithText("Add apps").assertExists()
    }

    @Test
    fun draggingAShortcutToTheEdgeOfAnotherOrAnEmptyCellMovesIt() {
        var workspace by mutableStateOf(LauncherWorkspace(listOf(listOf(calendar.stableKey(), notes.stableKey()))))
        compose.setContent {
            MaterialTheme {
                LauncherHome(
                    workspace,
                    0,
                    apps,
                    null,
                    {},
                    4,
                    30,
                    true,
                    0,
                    0,
                    false,
                    LauncherHomeWidgets(null, emptyList(), emptyList()),
                    actions(change = { workspace = it }),
                )
            }
        }
        val source = compose.onNodeWithContentDescription("Notes")
        val step =
            source.fetchSemanticsNode().boundsInRoot.center -
                compose.onNodeWithContentDescription("Calendar").fetchSemanticsNode().boundsInRoot.center
        // One cell to the right of Notes is empty: Notes moves there and its own cell stays empty.
        source.performTouchInput {
            down(center)
            advanceEventTime(700)
            moveBy(step / 2f)
            moveBy(step / 2f)
            up()
        }
        compose.runOnIdle {
            assertEquals(listOf(calendar.stableKey(), LauncherWorkspace.GAP, notes.stableKey()), workspace.pages.single())
            assertTrue(workspace.folders.isEmpty())
        }
    }

    @Test
    fun inEditModeATapOffersCreateFolderAndOpensTheNewFolder() {
        var workspace by mutableStateOf(LauncherWorkspace(listOf(listOf(calendar.stableKey(), notes.stableKey()))))
        compose.setContent {
            MaterialTheme {
                LauncherHome(
                    workspace,
                    0,
                    apps,
                    null,
                    {},
                    4,
                    30,
                    false,
                    0,
                    1,
                    true,
                    LauncherHomeWidgets(null, emptyList(), emptyList()),
                    actions(change = { workspace = it }),
                )
            }
        }
        compose.onNodeWithText(HomeFolderGrouping.EDIT_HINT).assertExists()
        compose.onNodeWithContentDescription("Notes").performClick()
        compose.onNodeWithText(HomeFolderGrouping.CREATE_ACTION).performClick()
        compose.onNodeWithText(HomeFolderGrouping.PICK_TITLE).assertExists()
        compose.onNodeWithText("Calendar").performClick()
        compose.runOnIdle {
            val id = workspace.pages.first().single()
            assertEquals(listOf(calendar.stableKey(), notes.stableKey()), workspace.folders.getValue(id).members)
        }
        compose.onNodeWithText("Add apps").assertExists()
    }

    private fun actions(
        selectPage: (Int) -> Unit = {},
        change: (LauncherWorkspace) -> Unit = {},
        allApps: () -> Unit = {},
        peek: () -> Unit = {},
        startIntent: (Intent) -> Unit = {},
    ) = LauncherHomeActions(selectPage, change, {}, allApps, peek, {}, {}, {}, startIntent)

    private fun app(name: String) = AppEntry(name, ComponentName("io.github.fixture." + name.lowercase(), "Main"), Process.myUserHandle())
}
