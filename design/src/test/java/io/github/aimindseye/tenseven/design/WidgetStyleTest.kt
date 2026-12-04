package io.github.aimindseye.tenseven.design

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetStyleTest {
    @Test
    fun aNewWidgetFollowsTheLauncherAndHasASolidSurface() {
        val style = WidgetStyle()
        assertEquals(WidgetLook.FollowLauncher, style.look)
        assertEquals(WidgetBackground.Solid, style.background)
    }

    @Test
    fun surfacesGoFromOpaqueToHalfToNothing() {
        assertEquals(listOf(255, 128, 0), WidgetBackground.entries.map { it.alpha })
    }
}
