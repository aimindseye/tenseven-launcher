package io.github.aimindseye.tenseven.platform

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import android.os.UserHandle
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.ShortcutKeys

/**
 * App shortcuts through LauncherApps, as Android's launcher shows them: the ones an app offers (held on its icon)
 * and the ones pinned to Home. Android answers only the default Home app, so every call is wrapped and simply
 * returns nothing when TenSeven is not the default.
 */
internal class AppShortcuts(
    private val context: Context,
) {
    private val launcherApps: LauncherApps? = context.getSystemService(LauncherApps::class.java)

    fun available(): Boolean = runCatching { launcherApps?.hasShortcutHostPermission() == true }.getOrDefault(false)

    /** The shortcuts [app] offers, its own (manifest) ones first, at most [MAX_OFFERED]. */
    fun offered(app: AppEntry): List<ShortcutInfo> {
        val apps = launcherApps ?: return emptyList()
        if (!available()) return emptyList()
        val query =
            LauncherApps
                .ShortcutQuery()
                .setPackage(app.component.packageName)
                .setActivity(app.component)
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
        return runCatching { apps.getShortcuts(query, app.user).orEmpty() }
            .getOrDefault(emptyList())
            .filter { it.isEnabled }
            .sortedWith(compareBy<ShortcutInfo>({ !it.isDeclaredInManifest }, { it.rank }))
            .take(MAX_OFFERED)
    }

    /** The pinned shortcuts behind these Home [keys], by key; a key Android no longer knows is left out. */
    fun pinned(keys: Collection<String>): Map<String, ShortcutInfo> {
        val apps = launcherApps ?: return emptyMap()
        if (!available()) return emptyMap()
        return ShortcutKeys
            .byApp(keys)
            .flatMap { (app, ids) ->
                val user = userOf(app.first) ?: return@flatMap emptyList()
                val query =
                    LauncherApps
                        .ShortcutQuery()
                        .setPackage(app.second)
                        .setShortcutIds(ids.toList())
                        .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
                runCatching { apps.getShortcuts(query, user).orEmpty() }
                    .getOrDefault(emptyList())
                    .map { keyOf(it) to it }
            }.toMap()
    }

    fun keyOf(info: ShortcutInfo): String = ShortcutKeys.key(info.userHandle.hashCode(), info.`package`, info.id)

    /** Pins [info] to Home: Android keeps it while it is pinned, even if the app later drops it from its list. */
    fun pin(
        info: ShortcutInfo,
        onHome: Collection<String>,
    ): String {
        val key = keyOf(info)
        keep(onHome + key)
        return key
    }

    /**
     * Tells Android which shortcuts Home still shows: for each app with a shortcut in [before] or [after], exactly
     * the ones in [after] stay pinned.
     */
    fun sync(
        before: Collection<String>,
        after: Collection<String>,
    ) {
        val apps = launcherApps ?: return
        if (!available()) return
        val wanted = ShortcutKeys.byApp(after)
        (ShortcutKeys.byApp(before).keys + wanted.keys).forEach { app ->
            val user = userOf(app.first) ?: return@forEach
            runCatching { apps.pinShortcuts(app.second, wanted[app].orEmpty().toList(), user) }
        }
    }

    private fun keep(keys: Collection<String>) = sync(keys, keys)

    fun start(info: ShortcutInfo) {
        runCatching { launcherApps?.startShortcut(info, null, null) }
    }

    fun icon(info: ShortcutInfo): Drawable? =
        runCatching { launcherApps?.getShortcutIconDrawable(info, context.resources.displayMetrics.densityDpi) }.getOrNull()

    private fun userOf(hash: Int): UserHandle? = runCatching { launcherApps?.profiles?.firstOrNull { it.hashCode() == hash } }.getOrNull()

    companion object {
        const val MAX_OFFERED = 5
    }
}
