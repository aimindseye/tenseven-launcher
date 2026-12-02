package io.github.aimindseye.tenseven.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeDropTest {
    private val cells = mapOf(0 to Rect(0f, 100f, 100f, 200f), 1 to Rect(100f, 100f, 200f, 200f), 2 to Rect(200f, 100f, 300f, 200f))
    private val keys = mapOf(0 to "notes", 1 to "calendar")
    private val area = Rect(0f, 0f, 300f, 400f)
    private val remove = Rect(0f, 0f, 300f, 40f)

    private fun at(
        x: Float,
        y: Float,
        app: Boolean = true,
        before: Boolean = true,
    ) = HomeDrop.target("notes", app, Offset(x, y), cells, keys::get, remove, area, 12f, before)

    @Test
    fun middleOfAShortcutMakesAFolderItsEdgeMovesIntoTheCell() {
        assertEquals(HomeDropTarget.Folder("calendar"), at(150f, 150f))
        assertEquals(HomeDropTarget.Cell(1), at(105f, 150f))
        // A folder being dragged never makes a folder.
        assertEquals(HomeDropTarget.Cell(1), at(150f, 150f, app = false))
    }

    @Test
    fun emptyCellsTheNearestCellRemoveAndEdges() {
        assertEquals(HomeDropTarget.Cell(2), at(250f, 150f))
        assertEquals(HomeDropTarget.Cell(2), at(250f, 300f))
        assertEquals(HomeDropTarget.Remove, at(150f, 20f))
        assertEquals(HomeDropTarget.Page(forward = true), at(295f, 150f))
        assertEquals(HomeDropTarget.Page(forward = false), at(5f, 150f))
        // No page before: the left edge is just the first cell, which holds the dragged shortcut itself.
        assertNull(at(5f, 150f, before = false))
    }
}
