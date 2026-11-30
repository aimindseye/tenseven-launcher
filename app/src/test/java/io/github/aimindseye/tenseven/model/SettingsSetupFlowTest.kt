package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsSetupFlowTest {
    @Test
    fun setupWalksTheSettingsPagesInOrder() {
        assertEquals(listOf("permissions", "appearance_home", "hub", "lock", "optional_apps"), SettingsSetupFlow.steps)
        assertEquals(5, SettingsSetupFlow.count)
        var page: String? = SettingsSetupFlow.page(null)
        val walked = mutableListOf<String>()
        while (page != null) {
            walked += page
            assertEquals(walked.size, SettingsSetupFlow.position(page))
            page = SettingsSetupFlow.next(page)
        }
        assertEquals(SettingsSetupFlow.steps, walked)
        assertNull(SettingsSetupFlow.previous("permissions"))
        assertEquals("lock", SettingsSetupFlow.previous("optional_apps"))
    }

    @Test
    fun unknownPagesStartAtPermissionsAndThemesBelongsToAppearance() {
        assertEquals("permissions", SettingsSetupFlow.page("advanced"))
        assertEquals("permissions", SettingsSetupFlow.page("root"))
        assertEquals("lock", SettingsSetupFlow.page("lock"))
        assertEquals("themes", SettingsSetupFlow.page("themes"))
        assertEquals("appearance_home", SettingsSetupFlow.step("themes"))
        assertEquals(2, SettingsSetupFlow.position("themes"))
        assertEquals("hub", SettingsSetupFlow.next("themes"))
        assertEquals("appearance_home", SettingsSetupFlow.previous("themes"))
    }
}
