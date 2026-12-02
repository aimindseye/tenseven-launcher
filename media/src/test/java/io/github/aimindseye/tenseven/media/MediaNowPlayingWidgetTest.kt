package io.github.aimindseye.tenseven.media

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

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
}
