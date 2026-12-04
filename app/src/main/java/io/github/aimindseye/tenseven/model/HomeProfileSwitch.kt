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

    /** The switch shows only while there are work apps to switch to. */
    fun visible(workApps: Int): Boolean = workApps > 0

    /** Work is shown only when it was chosen and there are still work apps; otherwise Personal. */
    fun shown(
        chosen: HomeProfile,
        workApps: Int,
    ): HomeProfile = if (chosen == HomeProfile.Work && visible(workApps)) HomeProfile.Work else HomeProfile.Personal

    /** Back on the Work view returns to Personal; on Personal it does nothing here. */
    fun back(shown: HomeProfile): HomeProfile? = if (shown == HomeProfile.Work) HomeProfile.Personal else null
}
