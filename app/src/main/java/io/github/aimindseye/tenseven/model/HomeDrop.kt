package io.github.aimindseye.tenseven.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** Where a shortcut or folder lifted on Home would land if it were let go now. */
internal sealed interface HomeDropTarget {
    /** Onto another shortcut or folder: make a folder, or join that folder. */
    data class Folder(
        val key: String,
    ) : HomeDropTarget

    /** Into a cell of this page: empty, or occupied (the others shift to make room). */
    data class Cell(
        val index: Int,
    ) : HomeDropTarget

    /** Into position [index] of the open folder, for a drag inside it. */
    data class FolderSlot(
        val index: Int,
    ) : HomeDropTarget

    /** The Remove target at the top. */
    data object Remove : HomeDropTarget

    /** Held at a side edge: to the page before or after. */
    data class Page(
        val forward: Boolean,
    ) : HomeDropTarget
}

/** The rules for a drag on Home, kept free of Compose so they can be tested on their own. */
internal object HomeDrop {
    /** The middle share of a cell that means "onto this shortcut"; nearer the cell's edge means "into this cell". */
    const val FOLDER_ZONE = 0.6f

    /**
     * The target under [finger]: Remove, a side edge, a shortcut's middle (a folder, when [dragged] is an app), or
     * the nearest cell. [cells] are this page's cells by index in root coordinates; [occupant] names what sits in a
     * cell, null when empty.
     */
    @Suppress("LongParameterList")
    fun target(
        dragged: String,
        draggedIsApp: Boolean,
        finger: Offset,
        cells: Map<Int, Rect>,
        occupant: (Int) -> String?,
        remove: Rect?,
        area: Rect,
        edge: Float,
        hasPageBefore: Boolean,
    ): HomeDropTarget? {
        if (remove != null && remove.contains(finger)) return HomeDropTarget.Remove
        if (!area.isEmpty && finger.x <= area.left + edge && hasPageBefore) return HomeDropTarget.Page(forward = false)
        if (!area.isEmpty && finger.x >= area.right - edge) return HomeDropTarget.Page(forward = true)
        if (cells.isEmpty()) return null
        val (index, rect) =
            cells.entries.firstOrNull { it.value.contains(finger) }?.toPair()
                ?: cells.entries.minBy { (it.value.center - finger).getDistanceSquared() }.toPair()
        val key = occupant(index)
        if (draggedIsApp && key != null && key != dragged && rect.contains(finger) && middle(rect).contains(finger)) {
            return HomeDropTarget.Folder(key)
        }
        return if (key == dragged) null else HomeDropTarget.Cell(index)
    }

    private fun middle(rect: Rect): Rect {
        val inset = (1f - FOLDER_ZONE) / 2f
        return Rect(
            rect.left + rect.width * inset,
            rect.top + rect.height * inset,
            rect.right - rect.width * inset,
            rect.bottom - rect.height * inset,
        )
    }
}
