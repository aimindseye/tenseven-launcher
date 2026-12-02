package io.github.aimindseye.tenseven.model

import android.content.pm.ShortcutInfo

/** Something a Home cell or folder can hold: an app, or an app's pinned shortcut (such as one contact or chat). */
internal sealed interface HomeEntry {
    val label: String

    data class App(
        val app: AppEntry,
    ) : HomeEntry {
        override val label: String get() = app.label
    }

    data class Shortcut(
        val info: ShortcutInfo,
    ) : HomeEntry {
        override val label: String
            get() = (info.shortLabel ?: info.longLabel)?.toString().orEmpty().ifBlank { info.`package` }
    }
}

/**
 * Keys for pinned shortcuts on Home: `shortcut:<user>:<package>:<id>`, where user is the same number
 * [AppEntry.stableKey] uses. The shortcut id goes last because it may itself hold colons.
 */
internal object ShortcutKeys {
    const val PREFIX = "shortcut:"

    data class Parts(
        val user: Int,
        val packageName: String,
        val id: String,
    )

    fun key(
        user: Int,
        packageName: String,
        id: String,
    ): String = "$PREFIX$user:$packageName:$id"

    fun parse(key: String): Parts? {
        if (!key.startsWith(PREFIX)) return null
        val parts = key.removePrefix(PREFIX).split(':', limit = 3)
        if (parts.size != 3 || parts[1].isBlank() || parts[2].isEmpty()) return null
        val user = parts[0].toIntOrNull() ?: return null
        return Parts(user, parts[1], parts[2])
    }

    /** The shortcut keys in [keys], by app (user and package), for asking Android to keep exactly those pinned. */
    fun byApp(keys: Collection<String>): Map<Pair<Int, String>, Set<String>> =
        keys
            .mapNotNull(::parse)
            .groupBy({ it.user to it.packageName }, { it.id })
            .mapValues { it.value.toSet() }
}
