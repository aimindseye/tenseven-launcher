package io.github.aimindseye.tenseven.model

/**
 * First-run setup is Launcher Settings walked in order, with Back and Next. Each step is the same Settings page the
 * person reaches later from the app icon, so setup and Settings never drift apart. "themes" is a sub-page of
 * Appearance & Home and counts as that step.
 */
internal object SettingsSetupFlow {
    val steps: List<String> = listOf("permissions", "appearance_home", "hub", "lock", "optional_apps")

    private const val THEMES = "themes"
    private const val APPEARANCE = "appearance_home"

    /** The page to show for [requested]: a step or the themes sub-page, else the first step. */
    fun page(requested: String?): String =
        if (requested == THEMES || requested in steps) requested.orEmpty() else steps.first()

    /** The step [page] belongs to. */
    fun step(page: String): String = if (page == THEMES) APPEARANCE else page(page)

    /** 1-based position of [page] among [steps]. */
    fun position(page: String): Int = steps.indexOf(step(page)) + 1

    val count: Int get() = steps.size

    /** The page Next opens, or null on the last step (Next then finishes setup). */
    fun next(page: String): String? = steps.getOrNull(steps.indexOf(step(page)) + 1)

    /** The page Back opens, or null on the first step. The themes sub-page goes back to its own step. */
    fun previous(page: String): String? = if (page == THEMES) APPEARANCE else steps.getOrNull(steps.indexOf(step(page)) - 1)
}
