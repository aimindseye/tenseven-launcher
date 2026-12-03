package io.github.aimindseye.tenseven.media

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
class MediaNowPlayingWidgetTest {
    @Test
    fun coversComeFromFilesAndStationSites() {
        assertEquals(
            ArtworkSource.Embedded("content://media/external/audio/media/7"),
            NowPlayingArt.source("content://media/external/audio/media/7"),
        )
        assertEquals(ArtworkSource.StationLogo("https://radio.example/live"), NowPlayingArt.source("https://radio.example/live"))
        assertNull(NowPlayingArt.source(""))
        val stations = listOf(RadioStation("a", "Alpha", "https://a.example"), RadioStation("b", "Beta", "https://b.example"))
        assertEquals(listOf("Beta"), NowPlayingArt.favouriteStations(stations, setOf("b")).map { it.name })
    }

    @Test
    fun showsWhatIsPlayingAndHidesControlsWhenNothingIs() {
        val context = RuntimeEnvironment.getApplication()
        val playing = NowPlaying("Song", "Artist", playing = true, mediaId = "content://media/external/audio/media/7")
        val view = MediaNowPlayingWidget.views(context, Bundle(), playing, null).apply(context, FrameLayout(context))
        assertEquals("Song", view.findViewById<TextView>(R.id.media_title).text.toString())
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.media_play).visibility)
        assertEquals(context.getString(R.string.media_widget_pause), view.findViewById<View>(R.id.media_play).contentDescription)
        val idle = MediaNowPlayingWidget.views(context, Bundle(), NowPlaying.NOTHING, null).apply(context, FrameLayout(context))
        assertEquals(context.getString(R.string.media_widget_idle), idle.findViewById<TextView>(R.id.media_title).text.toString())
        assertEquals(View.GONE, idle.findViewById<View>(R.id.media_play).visibility)
        assertEquals(0, idle.findViewById<ViewGroup>(R.id.media_stations).childCount)
    }

    /** A player that records the calls made on it. */
    private class Recorder(
        val playing: Boolean,
        val state: Int,
    ) {
        val calls = mutableListOf<String>()
        var item: MediaItem? = null
        val player =
            Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, method, args ->
                calls += method.name
                if (method.name == "setMediaItem") item = args?.get(0) as MediaItem
                when (method.name) {
                    "isPlaying" -> playing
                    "getPlaybackState" -> state
                    "hashCode" -> 0
                    "equals" -> false
                    else -> null
                }
            } as Player
    }

    @Test
    fun buttonsDriveThePlayer() {
        val context = RuntimeEnvironment.getApplication()
        val actions = MediaWidgetActions()

        fun run(
            action: String,
            recorder: Recorder,
            intent: Intent = Intent(action),
        ) = recorder.also { actions.perform(context, it.player, action, intent) }.calls

        assertEquals(listOf("seekToPreviousMediaItem"), run(MediaWidgetActions.ACTION_PREVIOUS, Recorder(true, Player.STATE_READY)))
        assertEquals(listOf("seekToNextMediaItem"), run(MediaWidgetActions.ACTION_NEXT, Recorder(true, Player.STATE_READY)))
        assertEquals(listOf("isPlaying", "pause"), run(MediaWidgetActions.ACTION_TOGGLE, Recorder(true, Player.STATE_READY)))
        assertEquals(
            listOf("isPlaying", "getPlaybackState", "prepare", "play"),
            run(MediaWidgetActions.ACTION_TOGGLE, Recorder(false, Player.STATE_IDLE)),
        )
        val station = RadioStation("b", "Beta", "https://b.example/live")
        val sent = shadowOf(MediaWidgetActions.station(context, station)).savedIntent
        val recorder = Recorder(false, Player.STATE_IDLE)
        run(MediaWidgetActions.ACTION_STATION, recorder, Intent(sent))
        assertEquals(listOf("setMediaItem", "prepare", "play"), recorder.calls)
        assertEquals("https://b.example/live", recorder.item?.mediaId)
        assertEquals(
            "Beta",
            recorder.item
                ?.mediaMetadata
                ?.title
                .toString(),
        )
    }

    @Test
    fun aPlacedWidgetShowsWhatWasLastPublishedAndTheFavouriteStations() {
        val context = RuntimeEnvironment.getApplication()
        val stations = RadioStationRepository(context)
        val saved = stations.saveStation(emptyList(), "Beta FM", "https://b.example/live")
        MediaLibraryStateRepository(context).toggleFavoriteStation(emptySet(), saved.single().id)
        val manager = shadowOf(AppWidgetManager.getInstance(context))
        val id = manager.createWidget(MediaNowPlayingWidget::class.java, R.layout.media_widget)
        val cover = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        MediaNowPlayingWidget.publish(context, NowPlaying("Live", "live radio", playing = false, mediaId = "https://b.example/live"), cover)
        MediaNowPlayingWidget.refresh(context)
        val view = manager.getViewFor(id)
        assertEquals("Live", view.findViewById<TextView>(R.id.media_title).text.toString())
        val chips = view.findViewById<ViewGroup>(R.id.media_stations)
        assertEquals(1, chips.childCount)
        assertEquals("Beta FM", (chips.getChildAt(0) as TextView).text.toString())
        MediaNowPlayingWidget().onAppWidgetOptionsChanged(context, AppWidgetManager.getInstance(context), id, Bundle())
        MediaNowPlayingWidget.publish(context, NowPlaying.NOTHING, null)
        assertEquals(
            context.getString(R.string.media_widget_idle),
            manager
                .getViewFor(id)
                .findViewById<TextView>(R.id.media_title)
                .text
                .toString(),
        )
    }
}
