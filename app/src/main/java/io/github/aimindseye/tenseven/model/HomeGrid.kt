package io.github.aimindseye.tenseven.model

import androidx.compose.ui.geometry.Offset
import kotlin.math.floor

/**
 * Where a widget sits on a Home page: its top-left [cell] (row * columns + column) and how many columns and rows it
 * covers, as on Android's launcher grid.
 */
data class HomeWidgetSpot(
    val cell: Int,
    val spanX: Int,
    val spanY: Int,
) {
    fun column(columns: Int): Int = cell % columns

    fun row(columns: Int): Int = cell / columns

    /** Every cell this widget covers on a grid of [columns]. */
    fun cells(columns: Int): Set<Int> {
        val left = column(columns)
        val top = row(columns)
        return buildSet {
            for (r in top until top + spanY) for (c in left until left + spanX) add(r * columns + c)
        }
    }

    fun overlaps(
        other: HomeWidgetSpot,
        columns: Int,
    ): Boolean = cells(columns).any { it in other.cells(columns) }
}

/** The rules of Home's cell grid, kept free of Android so they can be tested on their own. */
internal object HomeGrid {
    /** Rows a page can hold at [columns]. */
    fun maxRows(columns: Int): Int = LauncherWorkspace.MAX_CELLS / columns.coerceAtLeast(1)

    /** Keeps [spot] on the grid: no wider than the page, never past its right edge or below its last row. */
    fun clamp(
        spot: HomeWidgetSpot,
        columns: Int,
    ): HomeWidgetSpot {
        val rows = maxRows(columns)
        val spanX = spot.spanX.coerceIn(1, columns)
        val spanY = spot.spanY.coerceIn(1, rows)
        val column = (spot.cell.coerceAtLeast(0) % columns).coerceAtMost(columns - spanX)
        val row = (spot.cell.coerceAtLeast(0) / columns).coerceAtMost(rows - spanY)
        return HomeWidgetSpot(row * columns + column, spanX, spanY)
    }

    /** True when [spot] is on the grid and covers no other widget. */
    fun fits(
        spot: HomeWidgetSpot,
        columns: Int,
        others: Collection<HomeWidgetSpot>,
    ): Boolean = clamp(spot, columns) == spot && others.none { it.overlaps(spot, columns) }

    /**
     * The first place, row by row, where a widget of [spanX] by [spanY] covers no widget and no shortcut; failing
     * that, the first place free of widgets after the last shortcut. Null when the page is full.
     */
    fun firstFree(
        spanX: Int,
        spanY: Int,
        columns: Int,
        others: Collection<HomeWidgetSpot>,
        shortcuts: Set<Int>,
    ): HomeWidgetSpot? {
        val width = spanX.coerceIn(1, columns)
        val rows = maxRows(columns)
        val candidates =
            (0..rows - spanY).flatMap { row -> (0..columns - width).map { column -> HomeWidgetSpot(row * columns + column, width, spanY) } }
        return candidates.firstOrNull { spot -> fits(spot, columns, others) && spot.cells(columns).none { it in shortcuts } }
            ?: candidates.firstOrNull { spot ->
                fits(spot, columns, others) && spot.cell >= (shortcuts.maxOrNull()?.let { (it / columns + 1) * columns } ?: 0)
            }
    }

    /** Rows in use: down to the last shortcut or widget. */
    fun usedRows(
        shortcuts: Set<Int>,
        widgets: Collection<HomeWidgetSpot>,
        columns: Int,
    ): Int {
        val icons = shortcuts.maxOrNull()?.let { it / columns + 1 } ?: 0
        val tiles = widgets.maxOfOrNull { it.row(columns) + it.spanY } ?: 0
        return maxOf(icons, tiles)
    }

    /** The cell under [point], given the grid's top-left [origin] and cell size; clamped to the grid. */
    fun cellAt(
        point: Offset,
        origin: Offset,
        cellWidth: Float,
        cellHeight: Float,
        columns: Int,
    ): Int {
        if (cellWidth <= 0f || cellHeight <= 0f) return 0
        val column = floor((point.x - origin.x) / cellWidth).toInt().coerceIn(0, columns - 1)
        val row = floor((point.y - origin.y) / cellHeight).toInt().coerceIn(0, maxRows(columns) - 1)
        return row * columns + column
    }

    /**
     * Where a lifted widget would land: the cell under the finger, less the cell of the widget the finger holds
     * ([grabColumn], [grabRow]), kept on the grid.
     */
    @Suppress("LongParameterList")
    fun widgetDrop(
        finger: Offset,
        origin: Offset,
        cellWidth: Float,
        cellHeight: Float,
        columns: Int,
        spanX: Int,
        spanY: Int,
        grabColumn: Int,
        grabRow: Int,
    ): HomeWidgetSpot {
        val under = cellAt(finger, origin, cellWidth, cellHeight, columns)
        val column = under % columns - grabColumn
        val row = under / columns - grabRow
        val width = spanX.coerceIn(1, columns)
        return clamp(
            HomeWidgetSpot(row.coerceAtLeast(0) * columns + column.coerceIn(0, columns - width), width, spanY),
            columns,
        )
    }

    /** The span a widget asks for: [dp] at [cellDp] per cell, at least one. */
    fun span(
        dp: Float,
        cellDp: Float,
    ): Int =
        if (dp <= 0f || cellDp <= 0f) {
            1
        } else {
            kotlin.math
                .ceil(dp / cellDp - SPAN_SLACK)
                .toInt()
                .coerceAtLeast(1)
        }

    /** A widget a little over a cell's size still fits in that cell, as Android rounds. */
    private const val SPAN_SLACK = 0.15f
}

/** The side of a widget whose resize handle is dragged. */
internal enum class HomeResizeEdge { Left, Right, Top, Bottom }

/** Resizing a widget by its handles, in whole cells, within what the widget allows. */
internal object HomeResize {
    /**
     * [spot] with [edge] moved by [cells] (negative: left or up), kept between [minX] by [minY] and [maxX] by [maxY]
     * cells and on a grid of [columns]. The opposite edge stays where it is.
     */
    @Suppress("LongParameterList")
    fun resize(
        spot: HomeWidgetSpot,
        edge: HomeResizeEdge,
        cells: Int,
        columns: Int,
        minX: Int = 1,
        minY: Int = 1,
        maxX: Int = columns,
        maxY: Int = HomeGrid.maxRows(columns),
    ): HomeWidgetSpot {
        val left = spot.column(columns)
        val top = spot.row(columns)
        val right = left + spot.spanX
        val bottom = top + spot.spanY
        val loX = minX.coerceIn(1, columns)
        val hiX = maxX.coerceIn(loX, columns)
        val loY = minY.coerceAtLeast(1)
        val hiY = maxY.coerceAtLeast(loY)
        return when (edge) {
            HomeResizeEdge.Right -> {
                spot.copy(spanX = (spot.spanX + cells).coerceIn(loX, minOf(hiX, columns - left)))
            }

            HomeResizeEdge.Left -> {
                val width = (spot.spanX - cells).coerceIn(loX, minOf(hiX, right))
                HomeWidgetSpot(top * columns + (right - width), width, spot.spanY)
            }

            HomeResizeEdge.Bottom -> {
                spot.copy(spanY = (spot.spanY + cells).coerceIn(loY, minOf(hiY, HomeGrid.maxRows(columns) - top)))
            }

            HomeResizeEdge.Top -> {
                val height = (spot.spanY - cells).coerceIn(loY, minOf(hiY, bottom))
                HomeWidgetSpot((bottom - height) * columns + left, spot.spanX, height)
            }
        }
    }
}
