package io.github.aimindseye.tenseven.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** A connection that serves a fixed answer, so feeds are tested without the network. */
internal class FixedConnection(
    url: String,
    private val code: Int,
    private val body: ByteArray,
    private val finalUrl: String = url,
) : HttpURLConnection(URL(url)) {
    override fun getResponseCode(): Int = code

    override fun getURL(): URL = URL(finalUrl)

    override fun getInputStream(): InputStream = ByteArrayInputStream(body)

    override fun connect() = Unit

    override fun disconnect() = Unit

    override fun usingProxy(): Boolean = false
}

internal const val RSS_FEED =
    """<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd">
  <channel>
    <title>Keyboard Phones</title>
    <itunes:author>TenSeven</itunes:author>
    <description><![CDATA[<p>Shows about <b>keyboards</b> &amp; phones.</p>]]></description>
    <itunes:image href="https://example.com/cover.jpg"/>
    <image><url>https://example.com/rss-cover.jpg</url></image>
    <item>
      <title>Episode two</title>
      <guid>ep-2</guid>
      <description>Second &lt;i&gt;one&lt;/i&gt;</description>
      <pubDate>Tue, 01 Dec 2026 10:00:00 GMT</pubDate>
      <itunes:duration>1:02:03</itunes:duration>
      <enclosure url="https://example.com/two.mp3" type="audio/mpeg" length="1"/>
    </item>
    <item>
      <title>Episode one</title>
      <pubDate>Mon, 30 Nov 2026 10:00:00 +0000</pubDate>
      <itunes:duration>754</itunes:duration>
      <enclosure url="https://example.com/one.m4a" type="audio/mp4"/>
    </item>
    <item>
      <title>Video only</title>
      <enclosure url="https://example.com/v.mp4" type="video/mp4"/>
    </item>
    <item>
      <title>No media</title>
    </item>
  </channel>
</rss>"""

internal const val ATOM_FEED =
    """<?xml version="1.0" encoding="utf-8"?>
<feed xmlns="http://www.w3.org/2005/Atom">
  <title>Atom Show</title>
  <author><name>Writer</name></author>
  <subtitle>Atom subtitle</subtitle>
  <entry>
    <title>Atom episode</title>
    <id>urn:a1</id>
    <updated>2026-11-29T08:00:00Z</updated>
    <summary>Atom summary</summary>
    <link rel="enclosure" type="audio/mpeg" href="https://example.com/a.mp3"/>
    <link rel="alternate" href="https://example.com/page"/>
  </entry>
  <entry>
    <title>Media content</title>
    <published>2026-11-28T08:00:00+01:00</published>
    <content url="https://example.com/c.ogg" type="audio/ogg"/>
  </entry>
</feed>"""

@RunWith(RobolectricTestRunner::class)
class PodcastRepositoryTest {
    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun rssFeedBecomesASubscriptionWithAudioEpisodesOnly() {
        val show = PodcastFeedParser.parse("https://example.com/feed.xml", RSS_FEED.toByteArray())
        assertEquals("Keyboard Phones", show.title)
        assertEquals("TenSeven", show.author)
        assertTrue(show.description.contains("keyboards"))
        assertFalse(show.description.contains("<b>"))
        assertEquals("https://example.com/cover.jpg", show.imageUrl)
        assertEquals(listOf("Episode two", "Episode one"), show.episodes.map { it.title })
        val two = show.episodes.first()
        assertEquals("https://example.com/two.mp3", two.mediaUrl)
        assertEquals((3600 + 120 + 3) * 1000L, two.durationMs)
        assertTrue(two.publishedAt > 0)
        assertEquals(754_000L, show.episodes[1].durationMs)
    }

    @Test
    fun atomFeedReadsEnclosureLinksAndMediaContent() {
        val show = PodcastFeedParser.parse("https://example.com/atom", ATOM_FEED.toByteArray())
        assertEquals("Atom Show", show.title)
        assertEquals(listOf("https://example.com/a.mp3", "https://example.com/c.ogg"), show.episodes.map { it.mediaUrl })
        assertTrue(show.episodes.all { it.publishedAt > 0 })
    }

    @Test(expected = IllegalArgumentException::class)
    fun documentTypesAreRefused() {
        PodcastFeedParser.parse("https://example.com/x", "<?xml version=\"1.0\"?><!DOCTYPE rss [<!ENTITY x \"y\">]><rss/>".toByteArray())
    }

    @Test
    fun onlyHttpsFeedsAreAccepted() {
        assertTrue(PodcastRepository.isSupportedFeedUrl("https://example.com/feed"))
        assertFalse(PodcastRepository.isSupportedFeedUrl("http://example.com/feed"))
        assertFalse(PodcastRepository.isSupportedFeedUrl("not a url"))
    }

    @Test
    fun subscribeRefreshAndRemoveAreStored() {
        var code = 200
        val repository = PodcastRepository(app) { url -> FixedConnection(url, code, RSS_FEED.toByteArray()) }
        val subscribed = repository.subscribe(emptyList(), " https://example.com/feed.xml ")
        assertEquals(1, subscribed.size)
        val reloaded = PodcastRepository(app).loadSubscriptions()
        assertEquals(subscribed.single().title, reloaded.single().title)
        assertEquals(subscribed.single().episodes.size, reloaded.single().episodes.size)

        code = 500
        val refreshed = repository.refreshAll(reloaded)
        assertEquals(1, refreshed.failedFeeds)
        assertEquals(reloaded, refreshed.subscriptions)
        assertEquals(0, repository.refreshAll(emptyList()).failedFeeds)

        assertTrue(repository.remove(reloaded, reloaded.single().id).isEmpty())
        assertTrue(PodcastRepository(app).loadSubscriptions().isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun aRedirectAwayFromHttpsIsRefused() {
        PodcastRepository(app) { url -> FixedConnection(url, 200, RSS_FEED.toByteArray(), "http://example.com/feed") }
            .subscribe(emptyList(), "https://example.com/feed")
    }

    @Test(expected = IllegalArgumentException::class)
    fun plainHttpFeedsAreRefused() {
        PodcastRepository(app).subscribe(emptyList(), "http://example.com/feed")
    }

    @Test
    fun savedAndPlayedEpisodesAreRemembered() {
        val state = PodcastStateRepository(app)
        val saved = state.toggleSaved(emptySet(), "e1")
        assertEquals(setOf("e1"), state.loadSavedEpisodeIds())
        assertTrue(state.toggleSaved(saved, "e1").isEmpty())
        val played = state.markPlayed(emptySet(), "e2")
        assertEquals(played, state.markPlayed(played, "e2"))
        assertEquals(setOf("e2"), state.loadPlayedEpisodeIds())
    }
}
