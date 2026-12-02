package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeShortcutPlacementTest {
    @Test
    fun shortcutsSitAboveTheBottomBarOnlyWhenNoWidgetIsShown() {
        assertTrue(HomeShortcutPlacement.atBottom(widgets = 0, emptyPagePrompt = false))
        assertFalse(HomeShortcutPlacement.atBottom(widgets = 1, emptyPagePrompt = false))
        assertFalse(HomeShortcutPlacement.atBottom(widgets = 0, emptyPagePrompt = true))
    }
}
