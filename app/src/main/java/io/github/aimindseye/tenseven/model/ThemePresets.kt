package io.github.aimindseye.tenseven.model

import io.github.aimindseye.tenseven.design.AccentPreset
import io.github.aimindseye.tenseven.design.AppearanceMode

/** A named look for the launcher: light or dark, an accent colour. */
data class ThemePreset(
    val id: String,
    val title: String,
    val mode: AppearanceMode,
    val accent: AccentPreset,
)

/**
 * The themes on offer in Launcher Settings. "BlackBerry" is the default: it stores no choice of its own, and is pure
 * black with the BlackBerry blue. "Phone colours" follows the phone's wallpaper colours and light or dark setting;
 * the rest set the mode and accent for the launcher's own screens and keep working on an ordinary install.
 */
object ThemePresets {
    const val DEFAULT_ID = "blackberry"
    const val PHONE_ID = "phone"

    val ALL: List<ThemePreset> =
        listOf(
            ThemePreset(DEFAULT_ID, "BlackBerry", AppearanceMode.Dark, AccentPreset.Blue),
            ThemePreset(PHONE_ID, "Phone colours", AppearanceMode.FollowSystem, AccentPreset.Phone),
            ThemePreset("midnight", "Midnight", AppearanceMode.Dark, AccentPreset.Purple),
            ThemePreset("daylight", "Daylight", AppearanceMode.Light, AccentPreset.Blue),
            ThemePreset("forest", "Forest", AppearanceMode.Dark, AccentPreset.Green),
            ThemePreset("dusk", "Dusk", AppearanceMode.Dark, AccentPreset.Orange),
            ThemePreset("amber", "Amber", AppearanceMode.Light, AccentPreset.Orange),
            ThemePreset("slate", "Slate", AppearanceMode.Dark, AccentPreset.Slate),
        )

    fun byId(id: String?): ThemePreset = ALL.firstOrNull { it.id == id } ?: ALL.first()

    /** The preset whose stored mode and accent these are; null values mean no choice made, which is the default. */
    fun matching(
        mode: String?,
        accent: String?,
    ): ThemePreset {
        if (mode == null && accent == null) return ALL.first()
        val chosenMode = AppearanceMode.fromStableValue(mode)
        val chosenAccent = AccentPreset.fromStableValue(accent)
        return ALL.drop(1).firstOrNull { it.mode == chosenMode && it.accent == chosenAccent } ?: ALL.first()
    }
}
