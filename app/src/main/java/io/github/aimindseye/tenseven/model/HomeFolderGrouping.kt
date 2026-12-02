package io.github.aimindseye.tenseven.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** How Home makes folders: the words it shows and the rules for a drag that drops one shortcut onto another. */
internal object HomeFolderGrouping {
    const val EDIT_HINT =
        "Hold and drag to move. Drop on another shortcut for a folder, on Remove to take it off, or rest at a side for " +
            "another page."
    const val CREATE_ACTION = "Create folder or add to folder…"
    const val PICK_TITLE = "Put in a folder with…"

    /** The shortcut under the finger, never the one being dragged. */
    fun target(
        bounds: Map<String, Rect>,
        dragged: String,
        position: Offset,
    ): String? = bounds.entries.firstOrNull { (key, rect) -> key != dragged && rect.contains(position) }?.key

    /**
     * The folder to open after grouping: the existing folder that received the shortcut, or the new one. Null when
     * nothing was grouped.
     */
    fun opened(
        grouped: LauncherWorkspace,
        target: String,
        newId: String,
    ): String? =
        when {
            target in grouped.folders -> target
            newId in grouped.folders -> newId
            else -> null
        }
}
