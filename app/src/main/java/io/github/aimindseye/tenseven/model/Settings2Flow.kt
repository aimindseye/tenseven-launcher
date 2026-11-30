package io.github.aimindseye.tenseven.model

/** Launcher Settings is a directory of pages. Setup may open one directly. */
internal object Settings2Flow {
    fun category(requested: String?): String =
        when (requested) {
            "review" -> "advanced"
            "permissions", "appearance_home", "themes", "lock", "optional_apps", "advanced" -> requested
            else -> "root"
        }

    fun parent(
        page: String,
        fromSetup: Boolean,
    ): String? =
        when {
            page == "root" || fromSetup -> null
            page == "themes" -> "appearance_home"
            else -> "root"
        }

    fun backLabel(
        page: String,
        fromSetup: Boolean,
    ): String =
        when {
            fromSetup -> "Back to setup"
            page == "themes" -> "Appearance & Home"
            else -> "All settings"
        }
}
