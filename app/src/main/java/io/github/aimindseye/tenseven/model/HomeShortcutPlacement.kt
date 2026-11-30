package io.github.aimindseye.tenseven.model

/** Where a Home page's shortcuts sit between the date header and the bottom bar. */
internal object HomeShortcutPlacement {
    /**
     * Shortcuts sit at the bottom, next to the bottom bar, unless the page shows widgets above them or is an empty
     * page offering "Add widget" and "Add app shortcuts".
     */
    fun atBottom(
        widgets: Int,
        emptyPagePrompt: Boolean,
    ): Boolean = widgets == 0 && !emptyPagePrompt
}
