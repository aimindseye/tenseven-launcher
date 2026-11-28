package io.github.aimindseye.tenseven

/**
 * Tells the launcher's own app-list icon apart from the Home key and from direct starts of the Home
 * activity. Only the LauncherEntry alias, started as MAIN + LAUNCHER without CATEGORY_HOME, counts.
 * Pure Kotlin, so it is unit tested.
 */
internal object LauncherEntryIntent {
    private const val ACTION_MAIN = "android.intent.action.MAIN"
    private const val CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER"
    private const val CATEGORY_HOME = "android.intent.category.HOME"
    private const val ENTRY_ALIAS = ".LauncherEntry"

    fun opensSettings(
        action: String?,
        categories: Set<String>?,
        componentClass: String?,
    ): Boolean =
        action == ACTION_MAIN &&
            componentClass.orEmpty().endsWith(ENTRY_ALIAS) &&
            categories.orEmpty().contains(CATEGORY_LAUNCHER) &&
            !categories.orEmpty().contains(CATEGORY_HOME)
}
