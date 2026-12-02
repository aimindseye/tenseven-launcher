package io.github.aimindseye.tenseven.media

import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PlayableUriResolveTest {
    @get:Rule
    val compose = createComposeRule()

    private val playable = PlayableUri(RuntimeEnvironment.getApplication())

    private fun document(id: String): Uri = DocumentsContract.buildDocumentUri(PlayableUri.EXTERNAL_STORAGE, id)

    @Test
    fun addressesOutsideTheFilePickerAreLeftAsTheyAre() {
        val web = Uri.parse("https://radio.example/live")
        assertEquals(web, playable.resolve(web))
        val odd = Uri.parse("content://${PlayableUri.EXTERNAL_STORAGE}/nothing")
        assertEquals(odd, playable.resolve(odd))
    }

    @Test
    fun aSongWithoutAPermissionKeepsItsAddressWhenTheLibraryHasNoCopy() {
        listOf("primary:Music/song.mp3", "primary:song.mp3", "primary:Music/", "1234-ABCD:Music/song.mp3").forEach { id ->
            val uri = document(id)
            assertEquals(uri, playable.resolve(uri))
        }
    }

    @Test
    fun theMiniPlayerShowsWhatIsPlayingAndHidesWhenIdle() {
        assertNull(PlaybackUiState().miniPlayerModel())
        assertNull(PlaybackUiState(title = "Song", stopped = true).miniPlayerModel())
        assertNotNull(PlaybackUiState(title = "Song", isPlaying = true).miniPlayerModel())
        val queue = List(3) { QueueItemUiState(it, "Song $it", "Artist") }
        val paused = PlaybackUiState(title = "Song", source = "Artist", queue = queue, hasPrevious = true, hasNext = true)
        compose.setContent {
            MediaPinnedMiniPlayer(paused, true, {}, {}, {}, {}, {})
            MediaPinnedMiniPlayer(paused, false, {}, {}, {}, {}, {})
        }
        assertTrue(compose.onAllNodesWithText("Song").fetchSemanticsNodes().isNotEmpty())
    }
}
