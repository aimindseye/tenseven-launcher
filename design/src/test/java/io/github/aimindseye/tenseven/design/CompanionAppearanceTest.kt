package io.github.aimindseye.tenseven.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionAppearanceTest {
    @Test
    fun companionsPairWithTheirLauncherBuild() {
        assertEquals("io.github.aimindseye.tenseven", CompanionAppearance.launcherPackage("io.github.aimindseye.tenseven.notes"))
        assertEquals(
            "io.github.aimindseye.tenseven.debug.l0",
            CompanionAppearance.launcherPackage("io.github.aimindseye.tenseven.notes.debug"),
        )
        assertEquals("io.github.aimindseye.tenseven.appearance", CompanionAppearance.authority("io.github.aimindseye.tenseven"))
        assertEquals(
            "io.github.aimindseye.tenseven.permission.READ_APPEARANCE",
            CompanionAppearance.permission("io.github.aimindseye.tenseven"),
        )
    }

    @Test
    fun decodeKeepsLauncherDefaultsForMissingOrBadValues() {
        assertEquals(CompanionStyle.DEFAULT, CompanionAppearance.decode(null, null, null))
        assertEquals(1.6f, CompanionAppearance.decode(null, null, 9f).textScale)
        assertEquals(CompanionAppearance.DEFAULT_TEXT_SCALE, CompanionAppearance.decode(null, null, Float.NaN).textScale)
        val chosen = CompanionAppearance.decode("light", "green", 1.3f, 0x112233)
        assertEquals(AppearanceMode.Light, chosen.mode)
        assertEquals(AccentPreset.Green, chosen.accent)
        assertEquals(1.3f, chosen.textScale)
        assertEquals(0x112233, chosen.customAccent)
        assertEquals(SableAppearance(mode = AppearanceMode.Light, accent = AccentPreset.Green), chosen.appearance)
    }

    @Test
    fun nightFollowsTheLauncherChoiceOrAndroid() {
        val style = CompanionStyle.DEFAULT
        assertTrue(CompanionAppearance.night(style, systemNight = false))
        assertFalse(CompanionAppearance.night(style.copy(mode = AppearanceMode.Light), systemNight = true))
        assertTrue(CompanionAppearance.night(style.copy(mode = AppearanceMode.FollowSystem), systemNight = true))
        assertFalse(CompanionAppearance.night(style.copy(mode = AppearanceMode.FollowSystem), systemNight = false))
    }
}
