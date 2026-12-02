package io.github.aimindseye.tenseven.platform

import android.content.Context
import android.content.Intent

/** User-initiated app opening only. Package presence is not signer verification or an install request. */
object CompanionLaunches {
    private val APPS = setOf("phone", "calendar", "notes", "tasks", "media", "compass", "calculator", "profiles")

    fun intent(
        context: Context,
        id: String,
    ): Intent? {
        val suffix = id.removePrefix("tenseven_").removePrefix("local:")
        if (suffix !in APPS) return null
        val root = "io.github.aimindseye.tenseven.$suffix"
        return listOf(root + ".debug", root).firstNotNullOfOrNull {
            context.packageManager.getLaunchIntentForPackage(it)
        }
    }
}
