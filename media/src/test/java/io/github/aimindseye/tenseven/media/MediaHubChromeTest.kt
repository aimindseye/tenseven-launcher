package io.github.aimindseye.tenseven.media

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Media's Hub chrome: the now-playing line, board rows, the action bar with its menus, and the title bar. */
@RunWith(RobolectricTestRunner::class)
class MediaHubChromeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tabsFollowTheDestination() {
        assertEquals(MediaHubTab.Radio, MediaHubTab.of(MediaDestination.AddStation, LibraryPivot.Songs))
        assertEquals(MediaHubTab.Fm, MediaHubTab.of(MediaDestination.Fm, LibraryPivot.Songs))
        assertEquals(MediaHubTab.Podcasts, MediaHubTab.of(MediaDestination.Podcasts, LibraryPivot.Songs))
        assertNull(MediaHubTab.of(MediaDestination.Settings, LibraryPivot.Songs))
    }

    @Test
    fun rowsBarsAndTheNowLineAnswerTaps() {
        val taps = mutableListOf<String>()
        compose.setContent {
            Column {
                MediaHubTitleBar(
                    title = "Radio",
                    onBack = { taps += "back" },
                    note = "3 stations",
                    noteDot = true,
                    onSearch = { taps += "search" },
                    menu = listOf(MediaMenuItem("Refresh") { taps += "refresh" }),
                )
                MediaNowLine(PlaybackUiState(title = "Song", source = "Artist", isPlaying = true, currentIndex = 0), null) { taps += "now" }
                MediaNowLine(PlaybackUiState(title = "Paused song", source = "", currentIndex = 1), null) {}
                MediaNowLine(PlaybackUiState(title = "Hidden", stopped = true, currentIndex = 0), null) {}
                MediaBoardRow("Jazz FM", "Live", "FM", "LIVE", { taps += "row" }, { taps += "more" }, starred = true)
                MediaBoardRow("Talk", "", "", "", {}, {})
                MediaActionBar(
                    actions =
                        listOf(
                            MediaBarAction(MediaIcons.Add, "Add", { taps += "add" }),
                            MediaBarAction(MediaIcons.Settings, "Off", {}, enabled = false),
                            MediaBarAction(MediaIcons.UpNext, "Rec", {}, tint = Color.Red, active = true),
                            MediaBarAction(MediaIcons.More, "Sort", {}, menu = listOf(MediaMenuItem("By name") { taps += "sort" })),
                        ),
                    hint = "Hold a row for more",
                )
                MediaActionBar(actions = emptyList())
            }
        }
        compose.onNodeWithText("Song · Artist").performClick()
        compose.onNodeWithText("Jazz FM", substring = true).performClick()
        compose.onNodeWithText("Jazz FM", substring = true).performTouchInput { longClick() }
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText("Sort").performClick()
        compose.onNodeWithText("By name").performClick()
        compose.onNodeWithText("Hold a row for more").assertExists()
        compose.onNodeWithText("Hidden").assertDoesNotExist()
        assertEquals(listOf("now", "row", "more", "add", "sort"), taps)
    }
}
