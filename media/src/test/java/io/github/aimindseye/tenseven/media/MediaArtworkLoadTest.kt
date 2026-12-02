package io.github.aimindseye.tenseven.media

import android.util.Base64
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Pictures are fetched once over HTTPS, kept on disk and in memory, and a source without one is remembered. */
@RunWith(RobolectricTestRunner::class)
class MediaArtworkLoadTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = RuntimeEnvironment.getApplication()
    private val picture = Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAIAAAAlC+aJAAAAeklEQVR4nO3PUQkAIBTAwBfNaEYzmiH8OITBAtxm7fN1wwUNaEEDWtCAFjSgBQ1oQQNa0IAWNKAFDWhBA1rQgBY0oAUNaEEDWtCAFjSgBQ1oQQNa0IAWNKAFDWhBA1rQgBY0oAUNaEEDWtCAFjSgBQ1oQQNa0IAWPHYBHsYBafyS08sAAAAASUVORK5CYII=", Base64.DEFAULT)
    private val requests = mutableListOf<String>()
    private var answer: (String) -> FixedConnection = { url -> FixedConnection(url, 200, picture) }

    @Before
    fun setUp() {
        MediaArtwork.clearMemory()
        MediaArtwork.open = { url ->
            requests += url
            answer(url)
        }
    }

    @After
    fun tearDown() {
        MediaArtwork.clearMemory()
    }

    @Test
    fun aCoverIsDownloadedOnceAndThenReadFromTheCache() {
        val cover = ArtworkSource.Remote("https://example.com/cover.png")
        val first = runBlocking { MediaArtwork.load(app, cover, 64) }
        assertNotNull(first)
        assertEquals(first, MediaArtwork.cached(cover, 64))
        MediaArtwork.clearMemory()
        assertNotNull(runBlocking { MediaArtwork.load(app, cover, 400) })
        assertEquals(listOf("https://example.com/cover.png"), requests)
    }

    @Test
    fun aStationWithoutALogoIsNotAskedAgain() {
        answer = { url -> FixedConnection(url, 404, ByteArray(0)) }
        val station = ArtworkSource.StationLogo("https://stream.example.com/live")
        assertNull(runBlocking { MediaArtwork.load(app, station, 64) })
        val asked = requests.size
        assertEquals(4, asked)
        assertNull(runBlocking { MediaArtwork.load(app, station, 64) })
        MediaArtwork.clearMemory()
        assertNull(runBlocking { MediaArtwork.load(app, station, 64) })
        assertEquals(asked, requests.size)
    }

    @Test
    fun insecureAddressesAndUnreadableFilesGiveNoPicture() {
        assertNull(runBlocking { MediaArtwork.load(app, ArtworkSource.Remote("http://example.com/cover.png"), 64) })
        assertNull(runBlocking { MediaArtwork.load(app, ArtworkSource.Embedded("content://missing/song"), 64) })
    }

    @Test
    fun aTileShowsTheFirstLetterWhenThereIsNoPicture() {
        compose.setContent {
            MediaArt(source = null, name = "  jazz", fallback = Color.Blue, size = 40.dp)
            MediaArt(source = ArtworkSource.Remote("https://example.com/cover.png"), name = "Cover", fallback = Color.Red, size = 64.dp)
            MediaArt(source = null, name = "tiny", fallback = Color.Red, size = 12.dp)
        }
        compose.onNodeWithText("J").assertExists()
    }
}
