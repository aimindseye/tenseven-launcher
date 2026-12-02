package io.github.aimindseye.tenseven.model

import io.github.aimindseye.tenseven.design.AccentPreset
import io.github.aimindseye.tenseven.design.AppearanceMode
import io.github.aimindseye.tenseven.design.CompanionAppearance
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class CompanionStyleRowTest {
    @Test
    fun noChoiceIsTheBlackBerryLookWithDefaultText() {
        val row = CompanionStyleRow.of(null, null, 0x123456, LauncherTextSize.Default)
        assertEquals(CompanionStyleRow("dark", "blue", null, 1.15f), row)
        val style = CompanionAppearance.decode(row.mode, row.accent, row.textScale, row.accentArgb)
        assertEquals(AppearanceMode.Dark, style.mode)
        assertEquals(AccentPreset.Blue, style.accent)
    }

    @Test
    fun chosenThemeAndTextSizeReachCompanions() {
        val row = CompanionStyleRow.of("light", "green", null, LauncherTextSize.Large)
        assertEquals(CompanionStyleRow("light", "green", null, 1.3f), row)
        assertArrayEquals(arrayOf<Any?>("light", "green", null, 1.3f), row.values())
        assertEquals(4, CompanionStyleRow.COLUMNS.size)
    }

    @Test
    fun importedThemePassesItsAccentColour() {
        val row = CompanionStyleRow.of("dark", CustomThemes.ACCENT_VALUE, 0x445566, LauncherTextSize.Small)
        assertEquals(CompanionStyleRow("dark", "blue", 0x445566, 1.0f), row)
    }
}
