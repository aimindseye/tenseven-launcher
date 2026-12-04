package io.github.aimindseye.tenseven.media

import android.content.ContentResolver
import android.net.Uri
import android.view.KeyEvent
import android.view.Window
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.aimindseye.tenseven.design.CompanionTheme
import io.github.aimindseye.tenseven.design.SableUndoBar
import io.github.aimindseye.tenseven.media.MediaText.t

internal data class MediaRepositories(
    val localAudio: LocalAudioRepository,
    val audioFolderScanner: AudioFolderScanner,
    val stations: RadioStationRepository,
    val libraryState: MediaLibraryStateRepository,
    val podcasts: PodcastRepository,
    val podcastState: PodcastStateRepository,
    val settings: MediaSettingsRepository,
    val fmPresets: FmPresetStore,
)

internal data class MediaHostServices(
    val contentResolver: ContentResolver,
    val window: Window,
    val playbackController: PlaybackController,
    val playUri: (Uri, String, String) -> Unit,
    val playLocalQueue: (List<LocalAudioItem>, Int) -> Unit,
    val adjustVolume: (raise: Boolean) -> Unit,
    val setKeyHandler: (((KeyEvent) -> Boolean)?) -> Unit,
    val fm: FmController,
)

@Composable
internal fun MediaApp(
    repositories: MediaRepositories,
    host: MediaHostServices,
    playbackState: PlaybackUiState,
    fmState: FmUiState = FmUiState(),
    /** Bumped by MainActivity for each io.github.aimindseye.tenseven.media.action.FM_RADIO intent. */
    openFmToken: Int = 0,
    /** Bumped by MainActivity for each io.github.aimindseye.tenseven.media.action.FAVOURITES intent. */
    openFavouritesToken: Int = 0,
) {
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    val latestPlayback by rememberUpdatedState(playbackState)
    val latestFm by rememberUpdatedState(fmState)
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val latestBackDispatcher by rememberUpdatedState(backDispatcher)

    val state =
        remember {
            MediaAppState(
                repositories = repositories,
                initialSettings = repositories.settings.load(),
            )
        }
    val controllers =
        remember {
            MediaControllers(
                state = state,
                repositories = repositories,
                host = host,
                scope = uiScope,
                environment =
                    MediaUiEnvironment(
                        toast = { text -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show() },
                        playback = { latestPlayback },
                        backDispatcher = { latestBackDispatcher },
                    ),
            )
        }

    // Reloads when a recording ends, so the new file shows under Recordings.
    LaunchedEffect(repositories.localAudio, repositories.libraryState, fmState.recording) {
        controllers.library.load()
    }

    // The "Saved" toast when a recording ends.
    var wasRecording by remember { mutableStateOf(false) }
    LaunchedEffect(fmState.recording) {
        if (wasRecording && !fmState.recording) state.message = t("fm_recording_saved")
        wasRecording = fmState.recording
    }

    // A song Android will not let Sable Media read says so, instead of sitting on Paused.
    LaunchedEffect(playbackState.failed, playbackState.currentIndex) {
        if (playbackState.failed) state.message = t("cant_read_song")
    }

    LaunchedEffect(openFmToken) {
        if (openFmToken > 0) state.navigate(MediaDestination.Fm)
    }

    LaunchedEffect(openFavouritesToken) {
        if (openFavouritesToken > 0) state.openCollection(LibraryPivot.Favorites)
    }

    // The FM bridge is bound the first time the FM screen opens, not on every launch.
    LaunchedEffect(state.destination, host.fm) {
        if (state.destination == MediaDestination.Fm) host.fm.connect()
    }

    // The FM screen's online side: the place, the country's station directory and, while a station is tuned, what
    // its internet stream is playing. All of it is optional; FM works without it.
    val refreshOnline: suspend () -> Unit = {
        withContext(Dispatchers.IO) {
            FmOnline.region = FmRegion.place(context)
            FmOnline.directory = FmDirectoryRepository(context).load(FmRegion.country(context), FmRegion.state(context))
        }
    }
    val askLocation =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) uiScope.launch { refreshOnline() }
        }
    LaunchedEffect(state.destination == MediaDestination.Fm) {
        if (state.destination != MediaDestination.Fm) return@LaunchedEffect
        if (context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            askLocation.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        refreshOnline()
    }
    LaunchedEffect(fmState.station, fmState.powered, FmOnline.directory) {
        FmOnline.song = ""
        val stream = FmOnline.directory[fmState.station]?.streamUrl.orEmpty()
        if (!fmState.powered || stream.isEmpty()) return@LaunchedEffect
        while (true) {
            FmOnline.song = withContext(Dispatchers.IO) { IcyMetadata.fetch(stream) }.orEmpty()
            delay(SONG_REFRESH_MS)
        }
    }

    // Bind the bridge at launch too, so Now playing knows the radio is on without the FM screen being opened.
    LaunchedEffect(host.fm) { host.fm.connect() }

    LaunchedEffect(state.destination, host.playbackController) {
        host.playbackController.setProgressUpdatesEnabled(
            state.destination == MediaDestination.NowPlaying,
        )
    }

    KeepScreenAwakeEffect(
        window = host.window,
        keepAwake = state.settings.keepScreenAwakeWhilePlaying && playbackState.isPlaying,
    )

    DisposableEffect(host) {
        host.setKeyHandler(controllers.keys::handle)
        onDispose { host.setKeyHandler(null) }
    }

    // BACK_RETURNS_ONE_LOGICAL_LAYER: hardware Back and Esc leave a sub-screen or search, not the app.
    BackHandler(enabled = state.backStep() != null) {
        state.goBack()
    }

    val localAudioPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments(),
            controllers.library::importAudio,
        )
    val localAudioFolderPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocumentTree(),
            controllers.library::importFolder,
        )

    val radioOnNowPlaying = fmState.showsOnNowPlaying(playbackState)
    val shownPlayback = if (radioOnNowPlaying) playbackState.withFm(fmState, state.fmNames) else playbackState

    CompanionTheme(window = host.window) {
        MediaKeyDialogs(
            playback = shownPlayback,
            showInfo = state.showInfo,
            pendingRemoval = state.pendingRemoval,
            onDismissInfo = { state.showInfo = false },
            onConfirmRemoval = controllers.library::confirmRemoval,
            onDismissRemoval = { state.pendingRemoval = null },
        )
        CompositionLocalProvider(
            LocalMediaTextInputFocus provides state.textInputFocus,
            LocalFmAvailable provides fmState.available,
        ) {
            Box(Modifier.fillMaxSize()) {
                MediaScreen(
                    state = state.screenState(shownPlayback, fmState),
                    actions =
                        mediaScreenActions(
                            state = state,
                            controllers = controllers,
                            host = host,
                            radioOn = { latestFm.showsOnNowPlaying(latestPlayback) },
                            pickers =
                                MediaPickers(
                                    audioFiles = { localAudioPicker.launch(arrayOf(AUDIO_MIME_FILTER)) },
                                    audioFolder = { localAudioFolderPicker.launch(null) },
                                ),
                        ),
                )
                state.deletedStation?.let {
                    SableUndoBar(
                        message = MediaText.t("station_removed"),
                        onUndo = controllers.stations::undoDelete,
                        onExpire = controllers.stations::endUndo,
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .background(MaterialTheme.colorScheme.background),
                    )
                }
                state.deletedPlaylist?.let {
                    SableUndoBar(
                        message = MediaText.t("playlist_removed"),
                        onUndo = controllers.playlists::undoDelete,
                        onExpire = controllers.playlists::endUndo,
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .background(MaterialTheme.colorScheme.background),
                    )
                }
            }
        }
    }
}

/** FLAG_KEEP_SCREEN_ON while [keepAwake], cleared when it turns false or the app leaves composition. */
@Composable
private fun KeepScreenAwakeEffect(
    window: Window,
    keepAwake: Boolean,
) {
    DisposableEffect(window, keepAwake) {
        if (keepAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

private class MediaPickers(
    val audioFiles: () -> Unit,
    val audioFolder: () -> Unit,
)

private fun mediaScreenActions(
    state: MediaAppState,
    controllers: MediaControllers,
    host: MediaHostServices,
    pickers: MediaPickers,
    radioOn: () -> Boolean,
): MediaScreenActions {
    val library = controllers.library
    val playlists = controllers.playlists
    val podcasts = controllers.podcasts
    val stations = controllers.stations
    val playback = host.playbackController
    return MediaScreenActions(
        onDestinationChange = state::navigate,
        onLibraryPivotChange = { state.libraryPivot = it },
        onAddLocalAudio = { library.whenLoaded(pickers.audioFiles) },
        onAddLocalFolder = { library.whenLoaded(pickers.audioFolder) },
        onPlayLocal = library::playLocal,
        onRemoveLocal = library::removeLocal,
        onToggleFavoriteAudio = library::toggleFavorite,
        onPodcastFeedUrlChange = podcasts::changeFeedUrl,
        onAddPodcastFeed = podcasts::addFeed,
        onRefreshPodcasts = podcasts::refresh,
        onRemovePodcastSubscription = podcasts::remove,
        onPlayPodcastEpisode = podcasts::play,
        onQueuePodcastEpisode = podcasts::queue,
        onToggleSavedPodcastEpisode = podcasts::toggleSaved,
        onPlayStation = stations::play,
        onToggleFavoriteStation = stations::toggleFavorite,
        onRadioFavoritesOnlyChange = { state.showFavoriteStationsOnly = it },
        onAddStation = { stations.openForm(MediaDestination.AddStation) },
        onManageStations = { stations.openForm(MediaDestination.ManageStations) },
        onEditStation = stations::edit,
        onDeleteStation = stations::delete,
        onStationNameChange = {
            state.stationName = it
            state.message = null
        },
        onStationUrlChange = {
            state.stationUrl = it
            state.message = null
        },
        onSaveNewStation = stations::saveNew,
        onSaveEditedStation = stations::saveEdited,
        onCancelStationFlow = stations::cancel,
        onCreatePlaylist = { library.whenLoaded(playlists::create) },
        onEditPlaylist = playlists::edit,
        onDeletePlaylist = playlists::delete,
        onPlayPlaylist = playlists::play,
        onToggleFavoritePlaylist = playlists::toggleFavorite,
        onToggleFavoriteAlbum = library::toggleFavoriteAlbum,
        onPlaylistNameChange = { state.playlistName = it },
        onTogglePlaylistItem = playlists::toggleItem,
        onSavePlaylist = playlists::save,
        onCancelPlaylistEditor = playlists::cancel,
        onSettingsChange = controllers::changeSettings,
        onPlayQueueIndex = playback::playQueueIndex,
        onMoveQueueItem = playback::moveQueueItem,
        onRemoveQueueItem = playback::removeQueueItem,
        // While the radio shows on Now playing the transport buttons drive the tuner: play/pause is mute, stop is off.
        onPlayPause = { controllers.keys.run(MediaKeyCommand.PlayPause) },
        onPrevious = { if (radioOn()) host.fm.seek(false) else playback.skip(PlaybackSkip.Previous) },
        onNext = { if (radioOn()) host.fm.seek(true) else playback.skip(PlaybackSkip.Next) },
        onStop = { if (radioOn()) controllers.fm.togglePower() else playback.stop() },
        onToggleShuffle = playback::toggleShuffle,
        onSeek = playback::seekTo,
        onOpenSearch = state::openSearch,
        onSearchQueryChange = { state.searchQuery = it },
        onCloseSearch = { state.searchQuery = null },
        onTrackFocusChange = state::changeTrackFocus,
        onPlayFmFavorite = controllers.fm::play,
        fm =
            FmScreenActions(
                onPower = controllers.fm::togglePower,
                onSeek = host.fm::seek,
                onStep = host.fm::step,
                onTune = host.fm::tune,
                onToggleFavorite = controllers.fm::toggleFavorite,
                onRename = controllers.fm::rename,
                onToggleSpeaker = host.fm::toggleSpeaker,
                onToggleMute = host.fm::toggleMute,
                onScan = host.fm::toggleScan,
                onToggleRecording = host.fm::toggleRecording,
                onOpenStockApp = host.fm::openStockApp,
            ),
    )
}

private const val AUDIO_MIME_FILTER = "audio/*"

private const val SONG_REFRESH_MS = 20_000L
