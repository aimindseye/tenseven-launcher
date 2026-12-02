package io.github.aimindseye.tenseven.media

import android.content.ComponentName
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Walks every Media destination on a phone with no audio, stations or podcasts yet. */
@RunWith(RobolectricTestRunner::class)
class MediaAppTour {
    @get:Rule
    val compose = createEmptyComposeRule()

    private fun click(text: String): Boolean {
        val nodes = compose.onAllNodesWithText(text)
        if (nodes.fetchSemanticsNodes().isEmpty()) return false
        nodes.onFirst().performClick()
        compose.waitForIdle()
        return true
    }

    private fun menu(entry: String) {
        compose.onAllNodesWithContentDescription("More options").onFirst().performClick()
        compose.waitForIdle()
        click(entry)
    }

    private fun dump(tag: String) = println("TREE $tag>>" + compose.onAllNodes(isRoot()).onLast().printToString(maxDepth = 40))

    @Test
    fun everyDestinationOpensOnAnEmptyPhone() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).declareComponentUnbindable(ComponentName(app, PlaybackService::class.java))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitForIdle()
            for (tab in listOf("Albums", "Radio", "Podcasts", "Songs")) {
                click(tab)
                dump(tab)
            }
            for (entry in listOf("Search", "now playing", "Artists", "Lists", "Favourites", "Recordings", "Settings")) {
                menu(entry)
                dump(entry)
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                compose.waitForIdle()
            }
        }
    }
}
