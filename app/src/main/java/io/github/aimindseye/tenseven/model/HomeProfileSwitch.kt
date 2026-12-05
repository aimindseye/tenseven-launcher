package io.github.aimindseye.tenseven.model

/** Which apps Home shows: the person's own Home pages, or the work profile's apps. */
internal enum class HomeProfile { Personal, Work }

/**
 * The Personal | Work switch under the date on Home, and the Work section of All Apps.
 * Pure Kotlin, so it is unit tested; work apps come from the launcher's own inventory (LauncherApps),
 * so the app that made the work profile is never asked for them.
 */
internal object HomeProfileSwitch {
    /** The work profile's apps, one per app instance, sorted by name as All Apps sorts them. */
    fun <T> workApps(
        apps: List<T>,
        profileOf: (T) -> String?,
        labelOf: (T) -> String,
        keyOf: (T) -> String,
    ): List<T> =
        apps
            .filter { profileOf(it) == AppProfiles.WORK }
            .distinctBy(keyOf)
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, labelOf))

    /** TenSeven Spaces, which makes and runs the work profile; its copy there is "Add apps", not an app. */
    const val SPACES_PACKAGE = "io.github.aimindseye.tenseven.spaces"

    /** Splits [workApps] into the apps shown as icons and the Spaces copy that runs the profile (Add apps). */
    fun <T> split(
        workApps: List<T>,
        packageOf: (T) -> String,
    ): Pair<List<T>, T?> {
        val (manager, apps) = workApps.partition { packageOf(it) == SPACES_PACKAGE }
        return apps to manager.firstOrNull()
    }

    /** The switch shows only while there are work apps to switch to. */
    fun visible(workApps: Int): Boolean = workApps > 0

    /** Work is shown only when it was chosen and there are still work apps; otherwise Personal. */
    fun shown(
        chosen: HomeProfile,
        workApps: Int,
    ): HomeProfile = if (chosen == HomeProfile.Work && visible(workApps)) HomeProfile.Work else HomeProfile.Personal

    /**
     * What All Apps lists, opened from Home showing [shown] (null: no Personal | Work switch, so everything).
     * First: the A-Z list and Private Space; second: the Work section.
     */
    fun drawer(shown: HomeProfile?): Pair<Boolean, Boolean> =
        when (shown) {
            null -> true to true
            HomeProfile.Personal -> true to false
            HomeProfile.Work -> false to true
        }

    /** Back on the Work view returns to Personal; on Personal it does nothing here. */
    fun back(shown: HomeProfile): HomeProfile? = if (shown == HomeProfile.Work) HomeProfile.Personal else null
}
