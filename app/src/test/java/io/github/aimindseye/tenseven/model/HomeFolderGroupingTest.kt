package io.github.aimindseye.tenseven.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeFolderGroupingTest {
    private val bounds =
        mapOf(
            "notes" to Rect(0f, 0f, 100f, 100f),
            "calendar" to Rect(100f, 0f, 200f, 100f),
        )

    @Test
    fun targetIsTheOtherShortcutUnderTheFinger() {
        assertEquals("calendar", HomeFolderGrouping.target(bounds, "notes", Offset(150f, 50f)))
        assertNull(HomeFolderGrouping.target(bounds, "notes", Offset(50f, 50f)))
        assertNull(HomeFolderGrouping.target(bounds, "notes", Offset(500f, 50f)))
    }

    @Test
    fun groupingOpensTheFolderThatHoldsBothShortcuts() {
        val id = "folder:new"
        val start = LauncherWorkspace(listOf(listOf("notes", "calendar", "tasks")))
        val grouped = start.group(0, "notes", "calendar", id)
        assertEquals(id, HomeFolderGrouping.opened(grouped, "calendar", id))
        assertEquals(listOf("calendar", "notes"), grouped.folders.getValue(id).members)

        val added = grouped.group(0, "tasks", id, "folder:unused")
        assertEquals(id, HomeFolderGrouping.opened(added, id, "folder:unused"))
        assertNull(HomeFolderGrouping.opened(start, "calendar", id))
    }

    @Test
    fun groupedWorkspaceSurvivesStorage() {
        val grouped = LauncherWorkspace(listOf(listOf("0:a/.A", "0:b/.B"), emptyList())).group(0, "0:a/.A", "0:b/.B", "folder:x")
        assertEquals(grouped, LauncherWorkspace.decode(LauncherWorkspace.encode(grouped)))
    }
}
