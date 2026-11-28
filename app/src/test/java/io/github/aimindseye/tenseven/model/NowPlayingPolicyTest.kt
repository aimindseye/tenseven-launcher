package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingPolicyTest {
    @Test fun endedSessionsAreNotShown() {
        assertFalse(NowPlayingPolicy.sessionShown(null))
        assertFalse(NowPlayingPolicy.sessionShown(0)) // none
        assertFalse(NowPlayingPolicy.sessionShown(1)) // stopped
        assertFalse(NowPlayingPolicy.sessionShown(7)) // error
    }

    @Test fun liveSessionsAreShown() {
        assertTrue(NowPlayingPolicy.sessionShown(3)) // playing
        assertTrue(NowPlayingPolicy.sessionShown(2)) // paused
        assertTrue(NowPlayingPolicy.sessionShown(6)) // buffering
    }

    @Test fun pausedStripClosesAfterTheGracePeriod() {
        assertTrue(NowPlayingPolicy.stripShown(playing = true, pausedSinceMs = 0L, nowMs = 10_000_000L))
        assertTrue(NowPlayingPolicy.stripShown(playing = false, pausedSinceMs = null, nowMs = 5L))
        assertTrue(NowPlayingPolicy.stripShown(playing = false, pausedSinceMs = 1_000L, nowMs = 60_999L))
        assertFalse(NowPlayingPolicy.stripShown(playing = false, pausedSinceMs = 1_000L, nowMs = 61_000L))
    }
}
