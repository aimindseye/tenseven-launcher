package io.github.aimindseye.tenseven.media

import android.content.ComponentName
import android.net.Uri
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File

/** The Media event handlers, driven directly with real stores and a player that never connects. */
@RunWith(RobolectricTestRunner::class)
class MediaControllersTest {
    private val app = RuntimeEnvironment.getApplication()
    private val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
    private val toasts = mutableListOf<String>()
    private val played = mutableListOf<String>()
    private val queued = mutableListOf<Pair<Int, Int>>()
    private val volume = mutableListOf<Boolean>()
    private var playback = PlaybackUiState()
    private var dispatcher: OnBackPressedDispatcher? = null
    private var feed = RSS_FEED
    private lateinit var repositories: MediaRepositories
    private lateinit var state: MediaAppState
    private lateinit var controllers: MediaControllers

    @Before
    fun setUp() {
        shadowOf(app).declareComponentUnbindable(ComponentName(app, PlaybackService::class.java))
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        repositories =
            MediaRepositories(
                localAudio = LocalAudioRepository(app),
                audioFolderScanner = AudioFolderScanner(app),
                stations = RadioStationRepository(app),
                libraryState = MediaLibraryStateRepository(app),
                podcasts = PodcastRepository(app) { url -> FixedConnection(url, 200, feed.toByteArray()) },
                podcastState = PodcastStateRepository(app),
                settings = MediaSettingsRepository(app),
                fmPresets = FmPresetStore(app),
            )
        val host =
            MediaHostServices(
                contentResolver = app.contentResolver,
                window = activity.window,
                playbackController = PlaybackController(app, {}),
                playUri = { uri, _, _ -> played += uri.toString() },
                playLocalQueue = { items, index -> queued += items.size to index },
                adjustVolume = { raise -> volume += raise },
                setKeyHandler = {},
                fm = FmController(app) {},
            )
        state = MediaAppState(repositories, repositories.settings.load())
        controllers =
            MediaControllers(
                state = state,
                repositories = repositories,
                host = host,
                scope = scope,
                environment = MediaUiEnvironment({ toasts += it }, { playback }, { dispatcher }),
            )
    }

    private fun settle() = runBlocking { scope.coroutineContext.job.children.toList().joinAll() }

    private fun song(name: String): Uri = Uri.fromFile(File(app.filesDir, name).apply { writeBytes(ByteArray(32)) })

    @Test
    fun theLibraryLoadsImportsFavouritesAndRemoves() {
        val library = controllers.library
        var ran = false
        library.whenLoaded { ran = true }
        assertFalse(ran)
        assertNotNull(state.message)
        runBlocking { library.load() }
        assertFalse(state.localLibraryLoading)
        library.whenLoaded { ran = true }
        assertTrue(ran)

        library.importAudio(emptyList())
        library.importAudio(listOf(song("one.mp3")))
        settle()
        assertEquals(1, state.localItems.size)
        library.importAudio(listOf(song("two.mp3"), song("three.mp3")))
        settle()
        assertEquals(3, state.localItems.size)
        assertEquals(LibraryPivot.Songs, state.libraryPivot)
        library.importFolder(null)
        library.importFolder(Uri.parse("content://nowhere/tree/x"))
        settle()
        assertNotNull(state.message)

        val first = state.localItems.first()
        library.toggleFocusedFavorite()
        state.focusedTrack = first
        library.toggleFocusedFavorite()
        assertTrue(first.uri in state.favoriteAudioUris)
        library.toggleFavoriteAlbum("Blue")
        library.toggleFavoriteAlbum("Blue")
        assertTrue(state.favoriteAlbums.isEmpty())

        library.playLocal(1)
        assertEquals(listOf(3 to 1), queued)
        assertEquals(MediaDestination.NowPlaying, state.destination)

        library.confirmRemoval(first)
        assertEquals(2, state.localItems.size)
        assertFalse(first.uri in state.favoriteAudioUris)
        assertNull(state.focusedTrack)
        assertTrue(toasts.isNotEmpty())
    }

    @Test
    fun playlistsAreCreatedEditedPlayedDeletedAndRestored() {
        runBlocking { controllers.library.load() }
        controllers.library.importAudio(listOf(song("a.mp3")))
        settle()
        val songUri = state.localItems.single().uri
        val station = repositories.stations.saveStation(emptyList(), "Jazz", "https://radio.example/jazz").single()
        state.stations = listOf(station)
        val lists = controllers.playlists

        lists.create()
        assertEquals(MediaDestination.PlaylistEditor, state.destination)
        state.playlistName = "Road"
        lists.toggleItem(songUri)
        lists.toggleItem(RADIO_ITEM_PREFIX + station.id)
        lists.toggleItem("content://gone")
        lists.toggleItem("content://gone")
        lists.save()
        val road = state.playlists.single()
        assertEquals(2, road.itemUris.size)
        assertEquals(LibraryPivot.Playlists, state.libraryPivot)

        lists.edit(road)
        assertEquals("Road", state.playlistName)
        lists.cancel()
        assertEquals(MediaDestination.Collection, state.destination)

        lists.play(road)
        settle()
        assertEquals(listOf(2 to 0), queued)
        lists.play(MediaPlaylist("empty", "Empty", listOf("content://gone")))
        settle()
        assertNotNull(state.message)

        lists.toggleFavorite(road)
        lists.delete(road)
        assertTrue(state.playlists.isEmpty())
        assertFalse(road.id in state.favoritePlaylistIds)
        lists.undoDelete()
        assertEquals(listOf(road.id), state.playlists.map { it.id })
        lists.undoDelete()
        lists.delete(road)
        lists.endUndo()
        assertNull(state.deletedPlaylist)
    }

    @Test
    fun podcastsSubscribeRefreshPlayQueueSaveAndRemove() {
        val podcasts = controllers.podcasts
        podcasts.changeFeedUrl("http://insecure.example/feed")
        podcasts.addFeed()
        assertTrue(state.podcastSubscriptions.isEmpty())
        podcasts.refresh()
        assertFalse(state.podcastBusy)

        podcasts.changeFeedUrl("https://example.com/feed.xml")
        podcasts.addFeed()
        settle()
        val show = state.podcastSubscriptions.single()
        assertEquals("", state.podcastFeedUrl)
        assertFalse(state.podcastBusy)

        podcasts.refresh()
        settle()
        assertFalse(state.podcastRefreshing)
        feed = "not a feed"
        podcasts.refresh()
        settle()
        assertNotNull(state.podcastMessage)
        podcasts.changeFeedUrl("https://example.com/other.xml")
        podcasts.addFeed()
        settle()
        assertEquals(1, state.podcastSubscriptions.size)

        val episode = show.episodes.first()
        podcasts.toggleSaved(episode)
        assertTrue(episode.id in state.savedPodcastEpisodeIds)
        podcasts.play(episode)
        assertTrue(episode.id in state.playedPodcastEpisodeIds)
        assertEquals(listOf(episode.mediaUrl), played)
        podcasts.queue(episode)
        assertNotNull(state.podcastMessage)
        podcasts.remove(show)
        assertTrue(state.podcastSubscriptions.isEmpty())
    }

    @Test
    fun stationsAreAddedEditedPlayedDeletedAndRestored() {
        val stations = controllers.stations
        stations.openForm(MediaDestination.AddStation)
        state.stationName = "Jazz"
        state.stationUrl = "ftp://bad"
        stations.saveNew()
        assertTrue(state.stations.isEmpty())
        state.stationUrl = "https://radio.example/jazz"
        stations.saveNew()
        assertEquals(MediaDestination.Radio, state.destination)
        val jazz = state.stations.single()

        stations.saveEdited()
        stations.edit(jazz)
        state.stationUrl = "rtsp://bad"
        stations.saveEdited()
        state.stationName = "Jazz FM"
        state.stationUrl = "https://radio.example/jazzfm"
        stations.saveEdited()
        assertEquals("Jazz FM", state.stations.single().name)

        val renamed = state.stations.single()
        stations.play(renamed)
        assertEquals(listOf(renamed.url), played)
        stations.toggleFavorite(renamed)
        stations.edit(renamed)
        stations.delete(renamed)
        assertTrue(state.stations.isEmpty())
        assertNull(state.editingStation)
        stations.undoDelete()
        assertTrue(renamed.id in state.favoriteStationIds)
        stations.undoDelete()
        stations.delete(renamed)
        stations.endUndo()
        assertNull(state.deletedStation)

        stations.openForm(MediaDestination.AddStation)
        stations.cancel()
        assertEquals(MediaDestination.Radio, state.destination)
        controllers.changeSettings(MediaSettings(showMiniPlayer = false))
        assertFalse(repositories.settings.load().showMiniPlayer)
    }

    @Test
    fun fmKeysTuneStarRenameAndToggle() {
        val fm = controllers.fm
        fm.toggleFavorite(985)
        assertEquals(setOf(985), state.fmFavorites)
        fm.toggleFavorite(1)
        fm.rename(985, "Classic")
        fm.rename(985, "Classic")
        assertEquals("Classic", repositories.fmPresets.loadNames()[985])
        assertTrue(fm.run(FmKeyAction.Preset(1)))
        assertFalse(fm.run(FmKeyAction.Preset(9)))
        FmKeyCommand.entries.forEach { command -> assertTrue(fm.run(FmKeyAction.Command(command))) }
        fm.togglePower()
        fm.play(985)
        assertEquals(MediaDestination.Fm, state.destination)
    }

    @Test
    fun keyCommandsPlayNavigateAndGoBack() {
        val keys = controllers.keys
        playback = PlaybackUiState(isPlaying = true, positionMs = 5_000L, durationMs = 60_000L)
        listOf(
            MediaKeyCommand.PlayPause,
            MediaKeyCommand.Previous,
            MediaKeyCommand.Next,
            MediaKeyCommand.SeekBack,
            MediaKeyCommand.SeekForward,
            MediaKeyCommand.VolumeUp,
            MediaKeyCommand.VolumeDown,
            MediaKeyCommand.Search,
            MediaKeyCommand.Favorite,
            MediaKeyCommand.Info,
            MediaKeyCommand.Queue,
            MediaKeyCommand.Latest,
            MediaKeyCommand.Albums,
        ).forEach { command -> assertTrue(command.name, keys.run(command)) }
        assertEquals(listOf(true, false), volume)
        assertTrue(state.showInfo)
        assertEquals(LibraryPivot.Albums, state.libraryPivot)

        val pivot = state.libraryPivot
        assertTrue(keys.run(MediaKeyCommand.ViewMode))
        assertTrue(pivot != state.libraryPivot)
        state.destination = MediaDestination.Radio
        assertTrue(keys.run(MediaKeyCommand.ViewMode))
        assertEquals(MediaDestination.Collection, state.destination)

        assertFalse(keys.run(MediaKeyCommand.Delete))
        state.focusedTrack = LocalAudioItem("content://a", "k", "A", "B", "C", 1L)
        assertTrue(keys.run(MediaKeyCommand.Delete))
        assertNotNull(state.pendingRemoval)

        assertFalse(keys.run(MediaKeyCommand.Back))
        dispatcher = OnBackPressedDispatcher()
        assertTrue(keys.run(MediaKeyCommand.Back))

        keys.handle(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SPACE))
        state.destination = MediaDestination.Fm
        keys.handle(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SPACE))
        keys.handle(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Q))
        state.destination = MediaDestination.NowPlaying
        keys.handle(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
    }
}
