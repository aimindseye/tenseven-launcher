package io.github.aimindseye.tenseven.media

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import io.github.aimindseye.tenseven.design.WidgetRestyleReceiver
import io.github.aimindseye.tenseven.design.WidgetStyle
import io.github.aimindseye.tenseven.design.WidgetStyleStore
import io.github.aimindseye.tenseven.design.WidgetTheme

/** What the Now playing widget shows; kept so a redraw by Android shows the same thing. */
internal data class NowPlaying(
    val title: String,
    val artist: String,
    val playing: Boolean,
    val mediaId: String,
) {
    val idle: Boolean get() = mediaId.isEmpty()

    companion object {
        val NOTHING = NowPlaying("", "", playing = false, mediaId = "")
    }
}

/** Where the cover of [mediaId] comes from: a file's embedded picture, or a stream's station logo. */
internal object NowPlayingArt {
    fun source(mediaId: String): ArtworkSource? {
        val scheme = Uri.parse(mediaId).scheme?.lowercase()
        return when (scheme) {
            "content", "file" -> ArtworkSource.Embedded(mediaId)
            "https", "http" -> ArtworkSource.StationLogo(mediaId)
            else -> null
        }
    }

    /** Stations to offer: the Favourite ones, in the station list's order. */
    fun favouriteStations(
        stations: List<RadioStation>,
        favourites: Set<String>,
    ): List<RadioStation> = stations.filter { it.id in favourites }
}

/**
 * Now playing: the song or station playing in Media with previous, play or pause and next, and the Favourite
 * stations one tap away. Tapping the title opens Media. Only the system (BIND_APPWIDGET) sends it updates; the
 * buttons go to [MediaWidgetActions].
 */
class MediaNowPlayingWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
    ) = ids.forEach { id ->
        manager.updateAppWidget(
            id,
            views(
                context,
                manager.getAppWidgetOptions(id),
                load(context),
                art,
                WidgetStyleStore(context).get(id),
            ),
        )
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        options: Bundle,
    ) = manager.updateAppWidget(id, views(context, options, load(context), art, WidgetStyleStore(context).get(id)))

    override fun onDeleted(
        context: Context,
        appWidgetIds: IntArray,
    ) = WidgetStyleStore(context).remove(appWidgetIds)

    companion object {
        private const val PREFS = "now_playing_widget"
        private const val STATIONS_MIN_HEIGHT_DP = 110
        private const val MAX_STATIONS = 4
        const val ART_PX = 192

        /** The cover last loaded for what is playing; kept in memory only. */
        @Volatile
        internal var art: Bitmap? = null

        /** Shows [now] on every Now playing widget, with [cover] when it has one. */
        internal fun publish(
            context: Context,
            now: NowPlaying,
            cover: Bitmap?,
        ) {
            val app = context.applicationContext
            art = cover
            app
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString("title", now.title)
                .putString("artist", now.artist)
                .putBoolean("playing", now.playing)
                .putString("id", now.mediaId)
                .apply()
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, MediaNowPlayingWidget::class.java))
            ids.forEach { id ->
                manager.updateAppWidget(
                    id,
                    views(
                        app,
                        manager.getAppWidgetOptions(id),
                        now,
                        cover,
                        WidgetStyleStore(app).get(id),
                    ),
                )
            }
        }

        /** Redraws with what was last shown, for example after the Favourite stations changed. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, MediaNowPlayingWidget::class.java))
            ids.forEach { id ->
                manager.updateAppWidget(
                    id,
                    views(
                        app,
                        manager.getAppWidgetOptions(id),
                        load(app),
                        art,
                        WidgetStyleStore(app).get(id),
                    ),
                )
            }
        }

        private fun load(context: Context): NowPlaying {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return NowPlaying(
                prefs.getString("title", "").orEmpty(),
                prefs.getString("artist", "").orEmpty(),
                prefs.getBoolean("playing", false),
                prefs.getString("id", "").orEmpty(),
            )
        }

        internal fun views(
            context: Context,
            options: Bundle,
            now: NowPlaying,
            cover: Bitmap?,
            style: WidgetStyle = WidgetStyle(),
        ): RemoteViews {
            val theme = WidgetTheme.of(context, style)
            val views = RemoteViews(context.packageName, R.layout.media_widget)
            theme.surface(views, R.id.media_root)
            theme.fill(views, R.id.media_art) { it.panel }
            if (cover != null && !now.idle) {
                views.setImageViewBitmap(R.id.media_art, cover)
            } else {
                views.setImageViewResource(R.id.media_art, R.mipmap.ic_sable_media)
            }
            views.setTextViewText(R.id.media_title, if (now.idle) context.getString(R.string.media_widget_idle) else now.title)
            views.setTextViewText(R.id.media_artist, if (now.idle) context.getString(R.string.media_widget_idle_hint) else now.artist)
            theme.text(views, R.id.media_title) { it.fg }
            theme.text(views, R.id.media_artist) { it.muted }
            views.setOnClickPendingIntent(R.id.media_open, openMedia(context))
            views.setOnClickPendingIntent(R.id.media_art, openMedia(context))
            val controls = if (now.idle) View.GONE else View.VISIBLE
            listOf(R.id.media_previous, R.id.media_play, R.id.media_next).forEach { id ->
                views.setViewVisibility(id, controls)
                theme.tint(views, id) { it.fg }
            }
            theme.tint(views, R.id.media_play) { it.accent }
            views.setImageViewResource(
                R.id.media_play,
                if (now.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            )
            views.setContentDescription(
                R.id.media_play,
                context.getString(if (now.playing) R.string.media_widget_pause else R.string.media_widget_play),
            )
            views.setOnClickPendingIntent(R.id.media_previous, MediaWidgetActions.command(context, MediaWidgetActions.ACTION_PREVIOUS))
            views.setOnClickPendingIntent(R.id.media_play, MediaWidgetActions.command(context, MediaWidgetActions.ACTION_TOGGLE))
            views.setOnClickPendingIntent(R.id.media_next, MediaWidgetActions.command(context, MediaWidgetActions.ACTION_NEXT))
            views.removeAllViews(R.id.media_stations)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            val stations =
                if (height == 0 || height >= STATIONS_MIN_HEIGHT_DP) {
                    val library = MediaLibraryStateRepository(context)
                    NowPlayingArt.favouriteStations(RadioStationRepository(context).loadStations(), library.loadFavoriteStationIds())
                } else {
                    emptyList()
                }
            views.setViewVisibility(R.id.media_stations, if (stations.isEmpty()) View.GONE else View.VISIBLE)
            stations.take(MAX_STATIONS).forEach { station ->
                val chip = RemoteViews(context.packageName, R.layout.media_widget_station)
                chip.setTextViewText(R.id.station, station.name)
                theme.text(chip, R.id.station) { if (station.url == now.mediaId) it.accent else it.fg }
                theme.fill(chip, R.id.station) { it.panel }
                chip.setContentDescription(R.id.station, context.getString(R.string.media_widget_station, station.name))
                chip.setOnClickPendingIntent(R.id.station, MediaWidgetActions.station(context, station))
                views.addView(R.id.media_stations, chip)
            }
            return views
        }

        private fun openMedia(context: Context): PendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java)
                    .setAction(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
                PENDING_FLAGS,
            )

        internal const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}

/**
 * The widget's buttons. They reach the player through a controller of [PlaybackService]'s session, as Media's own
 * screen does, so Android starts and keeps the playback service as usual. Not exported.
 */
class MediaWidgetActions : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val action = intent.action ?: return
        val app = context.applicationContext
        val pending = goAsync()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener(
            {
                try {
                    runCatching { future.get() }.getOrNull()?.let { controller ->
                        perform(app, controller, action, intent)
                        controller.release()
                    }
                } finally {
                    pending.finish()
                }
            },
            app.mainExecutor,
        )
    }

    internal fun perform(
        context: Context,
        player: Player,
        action: String,
        intent: Intent,
    ) {
        when (action) {
            ACTION_PREVIOUS -> {
                player.seekToPreviousMediaItem()
            }

            ACTION_NEXT -> {
                player.seekToNextMediaItem()
            }

            ACTION_TOGGLE -> {
                if (player.isPlaying) {
                    player.pause()
                } else {
                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                    player.play()
                }
            }

            ACTION_STATION -> {
                val url = intent.data?.toString() ?: return
                val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
                val item =
                    MediaItem
                        .Builder()
                        .setUri(PlayableUri(context).resolve(Uri.parse(url)))
                        .setMediaId(url)
                        .setMediaMetadata(
                            MediaMetadata
                                .Builder()
                                .setTitle(name)
                                .setArtist(MediaText.t("live_radio"))
                                .build(),
                        ).build()
                player.setMediaItem(item)
                player.prepare()
                player.play()
            }
        }
    }

    companion object {
        const val ACTION_PREVIOUS = "io.github.aimindseye.tenseven.media.action.WIDGET_PREVIOUS"
        const val ACTION_NEXT = "io.github.aimindseye.tenseven.media.action.WIDGET_NEXT"
        const val ACTION_TOGGLE = "io.github.aimindseye.tenseven.media.action.WIDGET_TOGGLE"
        const val ACTION_STATION = "io.github.aimindseye.tenseven.media.action.WIDGET_STATION"
        private const val EXTRA_NAME = "name"

        fun command(
            context: Context,
            action: String,
        ): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, MediaWidgetActions::class.java).setAction(action),
                MediaNowPlayingWidget.PENDING_FLAGS,
            )

        internal fun station(
            context: Context,
            station: RadioStation,
        ): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, MediaWidgetActions::class.java)
                    .setAction(ACTION_STATION)
                    .setData(Uri.parse(station.url))
                    .putExtra(EXTRA_NAME, station.name),
                MediaNowPlayingWidget.PENDING_FLAGS,
            )
    }
}

/** Redraws the Now playing widget after the theme or accent changed in Launcher Settings. */
class MediaWidgetRestyle : WidgetRestyleReceiver({ MediaNowPlayingWidget.refresh(it) })
