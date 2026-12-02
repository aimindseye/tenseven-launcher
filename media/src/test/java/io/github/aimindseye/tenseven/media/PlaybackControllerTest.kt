package io.github.aimindseye.tenseven.media

import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/** The playback controller driving a real (unprepared) ExoPlayer: queue edits, shuffle and the published state. */
@RunWith(RobolectricTestRunner::class)
class PlaybackControllerTest {
    private val app = RuntimeEnvironment.getApplication()
    private val player = ExoPlayer.Builder(app).build()
    private var state = PlaybackUiState()
    private val controller = PlaybackController(app, { state = it }) { _, connected -> connected(player) }

    @After
    fun tearDown() {
        controller.close()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    private fun song(n: Int): MediaItem =
        MediaItem
            .Builder()
            .setUri("content://songs/$n")
            .setMediaId("content://songs/$n")
            .setMediaMetadata(
                MediaMetadata
                    .Builder()
                    .setTitle(if (n == 0) "" else "Song $n")
                    .setArtist(if (n == 1) null else "Artist")
                    .setAlbumTitle("Album")
                    .build(),
            ).build()

    @Test
    fun theQueueIsEditedShuffledAndPublished() {
        idle()
        assertTrue(state.connected)
        player.setMediaItems(List(5) { song(it) })
        idle()
        assertEquals(5, state.queue.size)
        assertEquals(t("untitled_audio"), state.queue[0].title)
        assertEquals(t("local_audio"), state.queue[1].source)
        assertTrue(state.stopped)

        assertTrue(controller.addToQueue("https://pod.example/ep.mp3", "Episode", "Show"))
        idle()
        assertEquals(6, state.queue.size)

        controller.moveQueueItem(5, 1)
        controller.moveQueueItem(1, 1)
        controller.moveQueueItem(-1, 2)
        assertEquals("https://pod.example/ep.mp3", player.getMediaItemAt(1).mediaId)
        controller.removeQueueItem(1)
        controller.removeQueueItem(99)
        assertEquals(5, player.mediaItemCount)

        val before = List(5) { player.getMediaItemAt(it).mediaId }
        controller.toggleShuffle()
        assertTrue(state.shuffle)
        controller.toggleShuffle()
        assertFalse(state.shuffle)
        assertEquals(before, List(5) { player.getMediaItemAt(it).mediaId })

        controller.playQueueIndex(3)
        controller.playQueueIndex(42)
        assertEquals(3, player.currentMediaItemIndex)
        controller.skip(PlaybackSkip.Next)
        controller.skip(PlaybackSkip.Previous)
        controller.seekTo(-5)
        controller.setPlaying(true)
        controller.setPlaying(false)
        controller.stop()

        controller.setProgressUpdatesEnabled(true)
        controller.setProgressUpdatesEnabled(true)
        idle()
        controller.setProgressUpdatesEnabled(false)
        idle()
        assertTrue(state.hasPrevious)
    }

    @Test
    fun shufflingTheLastSongDoesNothingAndAClosedControllerReleasesALatePlayer() {
        idle()
        player.setMediaItems(listOf(song(1), song(2)))
        controller.playQueueIndex(1)
        controller.toggleShuffle()
        idle()
        assertFalse(state.shuffle)
        controller.close()
        controller.setProgressUpdatesEnabled(true)
        assertFalse(controller.addToQueue("u", "t", "s"))

        val late = ExoPlayer.Builder(app).build()
        PlaybackController(app, {}) { _, connected -> connected(late) }.close()
        idle()
    }

    private fun t(key: String) = MediaText.t(key)
}
