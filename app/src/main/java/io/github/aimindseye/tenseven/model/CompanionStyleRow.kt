package io.github.aimindseye.tenseven.model

import io.github.aimindseye.tenseven.design.AccentPreset
import io.github.aimindseye.tenseven.design.AppearanceMode
import io.github.aimindseye.tenseven.design.CompanionAppearance

/** The row the launcher publishes to its companions: the same choices its own screens draw with. */
internal data class CompanionStyleRow(
    val mode: String,
    val accent: String,
    val accentArgb: Int?,
    val textScale: Float,
) {
    fun values(): Array<Any?> = arrayOf(mode, accent, accentArgb, textScale)

    companion object {
        val COLUMNS =
            arrayOf(
                CompanionAppearance.COLUMN_MODE,
                CompanionAppearance.COLUMN_ACCENT,
                CompanionAppearance.COLUMN_ACCENT_ARGB,
                CompanionAppearance.COLUMN_TEXT_SCALE,
            )

        /** No choice yet is the BlackBerry look, like the launcher; an imported theme passes its accent colour. */
        fun of(
            mode: String?,
            accent: String?,
            customAccent: Int?,
            textSize: LauncherTextSize,
        ): CompanionStyleRow {
            val unset = mode == null && accent == null
            val custom = accent == CustomThemes.ACCENT_VALUE
            return CompanionStyleRow(
                mode = if (unset) AppearanceMode.Dark.stableValue else AppearanceMode.fromStableValue(mode).stableValue,
                accent = if (unset || custom) AccentPreset.Blue.stableValue else AccentPreset.fromStableValue(accent).stableValue,
                accentArgb = customAccent.takeIf { custom },
                textScale = textSize.multiplier,
            )
        }
    }
}
