package io.github.aimindseye.tenseven.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import io.github.aimindseye.tenseven.model.AppEntry

/**
 * Opens the Favourites list of TenSeven Media or Sable Media (shortcuts to songs, FM and online stations, lists),
 * whichever is installed.
 */
internal object MediaFavourites {
    const val TILE_PACKAGE = "org.sableos.favourites"

    /** Package and Favourites action: TenSeven Media (debug, then release) before SableOS's Sable Media. */
    private val APPS =
        listOf(
            "io.github.aimindseye.tenseven.media.debug" to "io.github.aimindseye.tenseven.media.action.FAVOURITES",
            "io.github.aimindseye.tenseven.media" to "io.github.aimindseye.tenseven.media.action.FAVOURITES",
            "org.sableos.media" to "org.sableos.media.action.FAVOURITES",
        )

    private fun intent(context: Context): Intent? =
        APPS
            .map { (pkg, action) -> Intent(action).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            .firstOrNull { candidate ->
                runCatching {
                    context.packageManager.resolveActivity(candidate, PackageManager.MATCH_DEFAULT_ONLY) != null
                }.getOrDefault(false)
            }

    /** A Media app with Favourites is installed. */
    fun available(context: Context): Boolean = intent(context) != null

    /** The Favourites home tile: a pseudo app that opens the list; null when Sable Media is not installed. */
    fun tile(context: Context): AppEntry? =
        if (available(context)) {
            AppEntry("Favourites", ComponentName(TILE_PACKAGE, "Favourites"), Process.myUserHandle())
        } else {
            null
        }

    fun isTile(entry: AppEntry): Boolean = entry.component.packageName == TILE_PACKAGE

    fun open(context: Context) {
        intent(context)?.let { runCatching { context.startActivity(it) } }
    }
}
