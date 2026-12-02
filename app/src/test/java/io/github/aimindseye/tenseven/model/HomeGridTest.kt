package io.github.aimindseye.tenseven.model

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGridTest {
    private val columns = 4

    @Test
    fun widgetsCoverTheirCellsAndStayOnTheGrid() {
        val spot = HomeWidgetSpot(cell = 5, spanX = 2, spanY = 2)
        assertEquals(setOf(5, 6, 9, 10), spot.cells(columns))
        // Too wide for its column: moved left; too wide for the page: as wide as the page.
        assertEquals(HomeWidgetSpot(2, 2, 1), HomeGrid.clamp(HomeWidgetSpot(3, 2, 1), columns))
        assertEquals(HomeWidgetSpot(0, 4, 1), HomeGrid.clamp(HomeWidgetSpot(1, 9, 1), columns))
        assertTrue(HomeGrid.fits(spot, columns, listOf(HomeWidgetSpot(0, 1, 1))))
        assertFalse(HomeGrid.fits(spot, columns, listOf(HomeWidgetSpot(6, 1, 1))))
    }

    @Test
    fun aNewWidgetTakesTheFirstPlaceFreeOfWidgetsAndShortcuts() {
        val others = listOf(HomeWidgetSpot(0, 4, 1))
        assertEquals(HomeWidgetSpot(6, 2, 2), HomeGrid.firstFree(2, 2, columns, others, setOf(4, 5)))
        assertEquals(HomeWidgetSpot(8, 3, 1), HomeGrid.firstFree(3, 1, columns, others, setOf(4, 5)))
        assertEquals(HomeWidgetSpot(6, 2, 1), HomeGrid.firstFree(2, 1, columns, others, setOf(4, 5)))
        // A page with no room at all has no place.
        assertNull(HomeGrid.firstFree(1, 1, columns, listOf(HomeWidgetSpot(0, 4, HomeGrid.maxRows(columns))), emptySet()))
        assertEquals(3, HomeGrid.usedRows(setOf(1), listOf(HomeWidgetSpot(4, 2, 2)), columns))
    }

    @Test
    fun aLiftedWidgetLandsWhereTheHeldCellIs() {
        // Cells 100 x 50 from (0, 0); the widget is held by its second column.
        val spot = HomeGrid.widgetDrop(Offset(250f, 120f), Offset.Zero, 100f, 50f, columns, 2, 1, grabColumn = 1, grabRow = 0)
        assertEquals(HomeWidgetSpot(9, 2, 1), spot)
        // Pulled past the right edge it stays on the page.
        assertEquals(HomeWidgetSpot(2, 2, 1), HomeGrid.widgetDrop(Offset(999f, 0f), Offset.Zero, 100f, 50f, columns, 2, 1, 0, 0))
        assertEquals(2, HomeGrid.span(150f, 80f))
        assertEquals(1, HomeGrid.span(85f, 80f))
    }

    @Test
    fun resizeHandlesMoveOneEdgeByWholeCells() {
        val spot = HomeWidgetSpot(5, 2, 2)
        assertEquals(HomeWidgetSpot(5, 3, 2), HomeResize.resize(spot, HomeResizeEdge.Right, 1, columns))
        assertEquals(HomeWidgetSpot(5, 3, 2), HomeResize.resize(spot, HomeResizeEdge.Right, 5, columns))
        assertEquals(HomeWidgetSpot(4, 3, 2), HomeResize.resize(spot, HomeResizeEdge.Left, -1, columns))
        assertEquals(HomeWidgetSpot(1, 2, 3), HomeResize.resize(spot, HomeResizeEdge.Top, -1, columns))
        assertEquals(HomeWidgetSpot(5, 2, 1), HomeResize.resize(spot, HomeResizeEdge.Bottom, -3, columns))
        // Never smaller than the widget allows.
        assertEquals(HomeWidgetSpot(5, 2, 2), HomeResize.resize(spot, HomeResizeEdge.Right, -1, columns, minX = 2))
    }

    @Test
    fun shortcutKeysKeepTheirAppAndId() {
        val key = ShortcutKeys.key(10, "com.example.chat", "thread:42")
        assertEquals(ShortcutKeys.Parts(10, "com.example.chat", "thread:42"), ShortcutKeys.parse(key))
        assertNull(ShortcutKeys.parse("0:com.example/.Main"))
        assertNull(ShortcutKeys.parse("shortcut:x:pkg:id"))
        assertEquals(
            mapOf((10 to "com.example.chat") to setOf("thread:42", "a")),
            ShortcutKeys.byApp(listOf(key, ShortcutKeys.key(10, "com.example.chat", "a"), "calendar")),
        )
    }
}
