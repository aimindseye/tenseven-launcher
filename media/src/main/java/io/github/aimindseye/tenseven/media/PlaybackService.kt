package io.github.aimindseye.tenseven.media

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import io.github.aimindseye.tenseven.media.MediaText.t
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PlaybackService : MediaSessionService() {
    private var player: ExoPlayer? = null
    private var session: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var queueBuildJob: Job? = null
    private var queueGeneration = 0L

    override fun onCreate() {
        super.onCreate()
        val exoPlayer =
            ExoPlayer
                .Builder(this)
                // Background playback: own the audio focus, pause when headphones are pulled, and
                // keep the CPU awake while the screen is off.
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    true,
                ).setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build()
                .also { resolvedPlayer ->
                    resolvedPlayer.addListener(
                        object : Player.Listener {
                            override fun onIsPlayingChanged(isPlaying: Boolean) {
                                mainHandler.removeCallbacks(idleRelease)
                                if (!isPlaying) {
                                    mainHandler.postDelayed(idleRelease, IDLE_RELEASE_MS)
                                }
                            }

                            override fun onEvents(
                                player: Player,
                                events: Player.Events,
                            ) {
                                publishWidget()
                            }

                            override fun onPlaybackStateChanged(playbackState: Int) {
                                // A finished queue has nothing left to show.
                                if (playbackState == Player.STATE_ENDED) {
                                    releaseIdle()
                                }
                                // Stop from the app: the player goes idle with its queue kept, so nothing should be shown.
                                if (playbackState == Player.STATE_IDLE && resolvedPlayer.mediaItemCount > 0) {
                                    mainHandler.removeCallbacks(idleRelease)
                                }
                            }
                        },
                    )
                }

        player = exoPlayer
        session =
            MediaSession
                .Builder(this, exoPlayer)
                .build()
    }

    private val idleRelease = Runnable { releaseIdle() }

    private var widgetArtFor: String? = null
    private var widgetArt: android.graphics.Bitmap? = null
    private var widgetShown: Pair<NowPlaying, android.graphics.Bitmap?>? = null

    /** Redraws the widget only when what it shows changed; the player reports many events while playing. */
    private fun show(
        now: NowPlaying,
        cover: android.graphics.Bitmap?,
    ) {
        val next = now to cover
        if (widgetShown == next) return
        widgetShown = next
        MediaNowPlayingWidget.publish(this, now, cover)
    }

    /** Shows what is playing on the Now playing widget; the cover follows once it is loaded. */
    private fun publishWidget() {
        val current = player ?: return
        val item = current.currentMediaItem
        if (item == null || current.playbackState == Player.STATE_IDLE) {
            widgetArtFor = null
            widgetArt = null
            show(NowPlaying.NOTHING, null)
            return
        }
        val metadata = item.mediaMetadata
        val now =
            NowPlaying(
                title =
                    metadata.title
                        ?.toString()
                        .orEmpty()
                        .ifBlank { t("sable_media") },
                artist = metadata.artist?.toString().orEmpty(),
                playing = current.isPlaying || (current.playWhenReady && current.playbackState == Player.STATE_BUFFERING),
                mediaId = item.mediaId,
            )
        if (widgetArtFor != item.mediaId) {
            widgetArtFor = item.mediaId
            widgetArt = null
            NowPlayingArt.source(item.mediaId)?.let { source ->
                serviceScope.launch {
                    val cover = MediaArtwork.load(this@PlaybackService, source, MediaNowPlayingWidget.ART_PX)
                    mainHandler.post {
                        if (cover != null && widgetArtFor == item.mediaId) {
                            widgetArt = cover
                            publishWidget()
                        }
                    }
                }
            }
        }
        show(now, widgetArt)
    }

    /** Stops the player and clears what the launcher and lock screen show, so a finished or forgotten song does not linger. */
    private fun releaseIdle() {
        mainHandler.removeCallbacks(idleRelease)
        val current = player ?: return
        if (current.isPlaying) return
        current.stop()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_PLAY_URI -> {
                intent.data?.let { uri ->
                    play(
                        uri = uri,
                        title = intent.getStringExtra(EXTRA_TITLE),
                        source = intent.getStringExtra(EXTRA_SOURCE),
                    )
                }
            }

            ACTION_PLAY_QUEUE -> {
                val request =
                    intent
                        .getStringExtra(EXTRA_QUEUE_TOKEN)
                        ?.let(PlaybackQueueRequestStore::consume)
                if (request != null) {
                    playQueue(request)
                }
            }

            ACTION_PAUSE -> {
                player?.pause()
            }

            ACTION_RESUME -> {
                player?.play()
            }

            ACTION_STOP -> {
                cancelPendingQueueBuild()
                player?.stop()
            }

            ACTION_PREVIOUS -> {
                player?.seekToPreviousMediaItem()
            }

            ACTION_NEXT -> {
                player?.seekToNextMediaItem()
            }
        }

        return super.onStartCommand(intent, flags, startId)
    }

    private fun play(
        uri: Uri,
        title: String?,
        source: String?,
    ) {
        cancelPendingQueueBuild()
        val playable = PlayableUri(this).resolve(uri)
        val metadata =
            MediaMetadata
                .Builder()
                .setTitle(title?.takeIf { it.isNotBlank() } ?: t("sable_media"))
                .setArtist(source?.takeIf { it.isNotBlank() })
                .build()

        val mediaItem =
            MediaItem
                .Builder()
                .setUri(playable)
                .setMediaId(uri.toString())
                .setMediaMetadata(metadata)
                .build()

        player?.apply {
            setMediaItem(mediaItem)
            prepare()
            play()
        }
    }

    private fun playQueue(request: PlaybackQueueRequest) {
        cancelPendingQueueBuild()
        val generation = ++queueGeneration
        queueBuildJob =
            serviceScope.launch {
                val playable = PlayableUri(this@PlaybackService)
                val mediaItems =
                    request.items.map { item ->
                        mediaItem(
                            uri = item.uri,
                            playable = playable.resolve(Uri.parse(item.uri)),
                            title = item.title,
                            artist = item.artist,
                            album = item.album,
                        )
                    }

                if (mediaItems.isEmpty()) {
                    return@launch
                }

                mainHandler.post {
                    if (generation != queueGeneration) {
                        return@post
                    }
                    player?.apply {
                        setMediaItems(
                            mediaItems,
                            request.startIndex.coerceIn(0, mediaItems.lastIndex),
                            0L,
                        )
                        prepare()
                        play()
                    }
                }
            }
    }

    private fun cancelPendingQueueBuild() {
        queueGeneration++
        queueBuildJob?.cancel()
        queueBuildJob = null
    }

    private fun mediaItem(
        uri: String,
        playable: Uri,
        title: String?,
        artist: String?,
        album: String? = null,
    ): MediaItem {
        val metadata =
            MediaMetadata
                .Builder()
                .setTitle(title?.takeIf { it.isNotBlank() } ?: t("local_audio"))
                .setArtist(artist?.takeIf { it.isNotBlank() } ?: t("unknown_artist"))
                .setAlbumTitle(album?.takeIf { it.isNotBlank() })
                .build()

        return MediaItem
            .Builder()
            .setUri(playable)
            .setMediaId(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    override fun onDestroy() {
        MediaNowPlayingWidget.publish(this, NowPlaying.NOTHING, null)
        cancelPendingQueueBuild()
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        session?.release()
        session = null
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY_URI = "io.github.aimindseye.tenseven.media.PLAY_URI"
        const val ACTION_PAUSE = "io.github.aimindseye.tenseven.media.PAUSE"
        const val ACTION_RESUME = "io.github.aimindseye.tenseven.media.RESUME"
        const val ACTION_STOP = "io.github.aimindseye.tenseven.media.STOP"
        const val ACTION_PREVIOUS = "io.github.aimindseye.tenseven.media.PREVIOUS"
        const val ACTION_NEXT = "io.github.aimindseye.tenseven.media.NEXT"
        const val ACTION_PLAY_QUEUE = "io.github.aimindseye.tenseven.media.PLAY_QUEUE"

        /** How long a paused song stays on the lock screen and launcher before it is cleared. */
        const val IDLE_RELEASE_MS = 10 * 60 * 1000L

        const val EXTRA_TITLE = "io.github.aimindseye.tenseven.media.TITLE"
        const val EXTRA_SOURCE = "io.github.aimindseye.tenseven.media.SOURCE"
        const val EXTRA_QUEUE_TOKEN = "io.github.aimindseye.tenseven.media.QUEUE_TOKEN"
    }
}
