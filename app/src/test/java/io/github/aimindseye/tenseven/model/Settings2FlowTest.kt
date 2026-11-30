package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Settings2FlowTest {
    @Test
    fun categoryRoutesOldReviewLinkToAdvancedAndUnknownLinksToRoot() {
        assertEquals("advanced", Settings2Flow.category("review"))
        assertEquals("root", Settings2Flow.category("unknown"))
        assertEquals("root", Settings2Flow.category(null))
        listOf("permissions", "appearance_home", "themes", "lock", "optional_apps", "advanced").forEach { page ->
            assertEquals(page, Settings2Flow.category(page))
            assertEquals(if (page == "themes") "appearance_home" else "root", Settings2Flow.parent(page))
        }
        assertNull(Settings2Flow.parent("root"))
    }

    @Test
    fun backLabelNamesTheActualDestination() {
        assertEquals("Appearance & Home", Settings2Flow.backLabel("themes"))
        assertEquals("All settings", Settings2Flow.backLabel("lock"))
    }
}
