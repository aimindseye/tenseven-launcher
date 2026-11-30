package io.github.aimindseye.tenseven.model

/** Launcher Settings is a directory of pages. A link may open one directly. */
internal object Settings2Flow {
    fun category(requested: String?): String =
        when (requested) {
            "review" -> "advanced"
            "permissions", "appearance_home", "themes", "lock", "optional_apps", "advanced" -> requested
            else -> "root"
        }

    fun parent(page: String): String? =
        when (page) {
            "root" -> null
            "themes" -> "appearance_home"
            else -> "root"
        }

    fun backLabel(page: String): String = if (page == "themes") "Appearance & Home" else "All settings"
}
