package io.github.aimindseye.tenseven.media

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class MediaStoresTest {
    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun stationsAreSavedRenamedEditedDeletedAndRestored() {
        val repository = RadioStationRepository(app)
        assertTrue(repository.loadStations().isEmpty())
        var stations = repository.saveStation(emptyList(), "  Jazz  ", " https://radio.example/jazz ")
        assertEquals("Jazz", stations.single().name)
        stations = repository.saveStation(stations, "Jazz FM", "HTTPS://radio.example/jazz")
        assertEquals("Jazz FM", stations.single().name)
        stations = repository.saveStation(stations, "", "http://news.example/live")
        assertEquals("news.example", stations.last().name)
        val news = stations.last()
        stations = repository.updateStation(stations, news.id, "News", "https://news.example/hd")
        assertEquals("https://news.example/hd", stations.last().url)
        assertEquals(stations, RadioStationRepository(app).loadStations())
        val removed = repository.deleteStation(stations, news.id)
        assertEquals(1, removed.size)
        val restored = repository.restoreStation(removed, stations.last(), 0)
        assertEquals("News", restored.first().name)
        assertTrue(RadioStationRepository.isSupportedUrl("https://a"))
        assertTrue(!RadioStationRepository.isSupportedUrl("ftp://a"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun stationsNeedAWebStream() {
        RadioStationRepository(app).saveStation(emptyList(), "x", "rtsp://cam")
    }

    @Test(expected = IllegalArgumentException::class)
    fun editedStationsNeedAWebStream() {
        RadioStationRepository(app).updateStation(emptyList(), "id", "x", "file:///a")
    }

    @Test
    fun favouritesToggleAndPersist() {
        val repository = MediaLibraryStateRepository(app)
        val audio = repository.toggleFavoriteAudio(emptySet(), "content://a")
        assertEquals(setOf("content://a"), repository.loadFavoriteAudioUris())
        assertTrue(repository.toggleFavoriteAudio(audio, "content://a").isEmpty())
        repository.toggleFavoriteStation(emptySet(), "s1")
        assertEquals(setOf("s1"), repository.loadFavoriteStationIds())
        repository.toggleFavoritePlaylist(emptySet(), "p1")
        assertEquals(setOf("p1"), repository.loadFavoritePlaylistIds())
        repository.toggleFavoriteAlbum(emptySet(), "Blue")
        assertEquals(setOf("Blue"), repository.loadFavoriteAlbums())
    }

    @Test
    fun playlistsAreSavedEditedPrunedAndRestored() {
        val repository = MediaLibraryStateRepository(app)
        var lists = repository.savePlaylist(emptyList(), null, "  ", setOf("content://a", "radio:s1", "content://gone"))
        assertEquals("Playlist", lists.single().name)
        val id = lists.single().id
        lists = repository.savePlaylist(lists, id, "Road", setOf("content://a", "radio:s1", "content://gone"))
        lists = repository.savePlaylist(lists, null, "Alpha", setOf("content://a"))
        assertEquals(listOf("Alpha", "Road"), lists.map { it.name })
        assertEquals(lists, MediaLibraryStateRepository(app).loadPlaylists())
        val pruned = repository.pruneMissingAudio(lists, setOf("content://a"))
        assertEquals(listOf("content://a", "radio:s1"), pruned.last().itemUris)
        assertEquals(pruned, repository.pruneMissingAudio(pruned, setOf("content://a")))
        val road = pruned.last()
        val deleted = repository.deletePlaylist(pruned, road.id)
        assertEquals(listOf("Alpha"), deleted.map { it.name })
        assertEquals(listOf("Alpha", "Road"), repository.restorePlaylist(deleted, road).map { it.name })
    }

    @Test
    fun settingsRoundTrip() {
        val repository = MediaSettingsRepository(app)
        assertEquals(MediaSettings(), repository.load())
        val chosen = MediaSettings(startPage = MediaStartPage.Radio, showMiniPlayer = false, keepScreenAwakeWhilePlaying = true)
        repository.save(chosen)
        assertEquals(chosen, MediaSettingsRepository(app).load())
    }

    @Test
    fun aQueueRequestIsHandedOverOnce() {
        val item = LocalAudioItem("content://a", "k", "A", "B", "C", 1L)
        val token = PlaybackQueueRequestStore.publish(listOf(item), 9)
        assertNull(PlaybackQueueRequestStore.consume("other"))
        val request = PlaybackQueueRequestStore.consume(token)
        assertEquals(0, request?.startIndex)
        assertNull(PlaybackQueueRequestStore.consume(token))
    }

    @Test
    fun localAudioIsAddedOnceAndRemoved() {
        val repository = LocalAudioRepository(app)
        val song = File(app.filesDir, "Night Drive.mp3").apply { writeBytes(ByteArray(64)) }
        val uri = Uri.fromFile(song)
        val added = repository.addUris(emptyList(), listOf(uri, uri))
        assertEquals(1, added.size)
        assertTrue(added.single().title.isNotBlank())
        assertEquals(added, LocalAudioRepository(app).loadItems())
        val recording = repository.addUris(added, listOf(Uri.fromFile(File(app.filesDir, "rec.aac").apply { writeBytes(ByteArray(8)) })), "FM recordings")
        assertEquals(2, recording.size)
        assertTrue(repository.newFmRecordings(recording).isEmpty())
        assertEquals(1, repository.remove(recording, uri.toString()).size)
    }
}
