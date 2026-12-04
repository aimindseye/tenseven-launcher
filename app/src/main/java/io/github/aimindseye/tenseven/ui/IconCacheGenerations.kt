package io.github.aimindseye.tenseven.ui

import androidx.compose.runtime.mutableStateMapOf

/**
 * Per-package generation counter folded into the launcher icon cache key.
 *
 * The cache is process-wide and otherwise keyed only by component, size, density and style, so
 * an app that updates its icon (or ships one for the first time) would keep showing the stale
 * artwork until the process restarts. Bumping a package's generation changes its keys, which
 * makes the next bind miss the cache and reload. The map is Compose state, so icons already on
 * screen recompose and reload too.
 */
internal object IconCacheGenerations {
    private val generations = mutableStateMapOf<String, Int>()

    /** The current generation of [packageName] in the user identified by [userId]. */
    fun of(
        userId: Int,
        packageName: String,
    ): Int = generations[keyOf(userId, packageName)] ?: 0

    /** Invalidates every cached icon of [packageName] in the user identified by [userId]. */
    fun invalidate(
        userId: Int,
        packageName: String,
    ) {
        val key = keyOf(userId, packageName)
        generations[key] = (generations[key] ?: 0) + 1
    }

    private fun keyOf(
        userId: Int,
        packageName: String,
    ) = "$userId:$packageName"
}
