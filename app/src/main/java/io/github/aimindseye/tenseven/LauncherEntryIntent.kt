package io.github.aimindseye.tenseven

/** Tells the launcher's own app-list icon apart from the Home key. Pure Kotlin, so it is unit tested. */
internal object LauncherEntryIntent {
    private const val ACTION_MAIN = "android.intent.action.MAIN"
    private const val CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER"
    private const val CATEGORY_HOME = "android.intent.category.HOME"

    fun opensSettings(
        action: String?,
        categories: Set<String>?,
    ): Boolean =
        action == ACTION_MAIN &&
            categories.orEmpty().contains(CATEGORY_LAUNCHER) &&
            !categories.orEmpty().contains(CATEGORY_HOME)
}
