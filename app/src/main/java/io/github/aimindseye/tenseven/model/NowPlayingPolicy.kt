package io.github.aimindseye.tenseven.model

/**
 * When the Home "Now playing" strip and the lock screen card show a media session. A stopped, idle or failed
 * session is not shown at all, even when its app keeps the session open. On Home, a paused session stays for
 * [PAUSED_GRACE_MS] so it can be resumed, then the strip closes. Pure Kotlin, so it is unit tested.
 */
object NowPlayingPolicy {
    /** PlaybackState.STATE_NONE, STATE_STOPPED and STATE_ERROR. */
    private val ENDED_STATES = setOf(0, 1, 7)
    const val PAUSED_GRACE_MS = 60_000L

    fun sessionShown(state: Int?): Boolean = state != null && state !in ENDED_STATES

    fun stripShown(
        playing: Boolean,
        pausedSinceMs: Long?,
        nowMs: Long,
    ): Boolean = playing || pausedSinceMs == null || nowMs - pausedSinceMs < PAUSED_GRACE_MS
}
