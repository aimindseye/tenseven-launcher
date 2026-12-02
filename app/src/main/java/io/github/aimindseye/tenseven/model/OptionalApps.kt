package io.github.aimindseye.tenseven.model

/** A TenSeven companion app listed on Launcher Settings' Optional apps page and in Setup. */
internal data class OptionalApp(
    val id: String,
    val title: String,
    /** What the person gets by installing it. */
    val missing: String,
) {
    /** The release package; debug builds add ".debug". */
    val packageName: String get() = "io.github.aimindseye.tenseven." + id.removePrefix("tenseven_")
}

/** What the phone has of one companion: its version and whether it carries the launcher's signing key. */
internal data class InstalledCompanion(
    val versionName: String,
    val versionCode: Long,
    val sameKey: Boolean,
)

/** One companion's state next to this launcher. */
internal sealed interface CompanionState {
    data object Missing : CompanionState

    data class Current(
        val versionName: String,
    ) : CompanionState

    /** Older than the launcher: the release it came from is behind. */
    data class Outdated(
        val versionName: String,
        val launcherVersionName: String,
    ) : CompanionState

    /** Signed with another key: it cannot share calls or appearance, and Android will not update it in place. */
    data class OtherKey(
        val versionName: String,
    ) : CompanionState
}

internal object OptionalApps {
    val PHONE = OptionalApp("tenseven_phone", "TenSeven Phone", "Not installed. Green Phone opens your default phone app.")
    val CALENDAR = OptionalApp("tenseven_calendar", "TenSeven Calendar", "Not installed. Add it for the month widget with busy rings.")

    /** The companions after Phone and Calendar, which have pages of their own. */
    val MORE =
        listOf(
            OptionalApp("tenseven_notes", "TenSeven Notes", "Not installed. Notes and checklists, typed on the keyboard."),
            OptionalApp("tenseven_tasks", "TenSeven Tasks", "Not installed. Tasks with reminders, kept on the phone."),
            OptionalApp("tenseven_media", "TenSeven Media", "Not installed. Music, podcasts and online radio, with Favourites."),
            OptionalApp("tenseven_compass", "TenSeven Compass", "Not installed. A compass that needs no permissions."),
        )

    /** Every companion, in the order Setup and Settings list them. */
    val ALL = listOf(PHONE, CALENDAR) + MORE

    /** The package this launcher pairs with: debug launchers (".debug.l0") pair with debug companions. */
    fun packageFor(
        app: OptionalApp,
        launcherPackage: String,
    ): String = if (launcherPackage.endsWith(".debug.l0")) app.packageName + ".debug" else app.packageName

    /**
     * A release stamps one version on the launcher and every companion, so a companion with a lower version code is
     * left over from an earlier release. Debug builds keep their own numbers and are never called outdated.
     */
    fun state(
        installed: InstalledCompanion?,
        launcherVersionCode: Long,
        launcherVersionName: String,
        compareVersions: Boolean,
    ): CompanionState =
        when {
            installed == null -> CompanionState.Missing
            !installed.sameKey -> CompanionState.OtherKey(installed.versionName)
            compareVersions && installed.versionCode < launcherVersionCode ->
                CompanionState.Outdated(installed.versionName, launcherVersionName)
            else -> CompanionState.Current(installed.versionName)
        }

    /** The line under a companion's name. */
    fun describe(
        app: OptionalApp,
        state: CompanionState,
    ): String =
        when (state) {
            CompanionState.Missing -> app.missing
            is CompanionState.Current -> "Installed, version ${state.versionName}."
            is CompanionState.Outdated ->
                "Version ${state.versionName} is older than this launcher (${state.launcherVersionName}). " +
                    "Install the matching release to update it."
            is CompanionState.OtherKey ->
                "Version ${state.versionName} is signed with a different key, so it can't share calls or theme with " +
                    "this launcher. Uninstall it, then install the matching release."
        }

    /** The summary at the top of the page, or null when every companion is current. */
    fun summary(states: List<CompanionState>): String? {
        val missing = states.count { it == CompanionState.Missing }
        val stale = states.count { it is CompanionState.Outdated || it is CompanionState.OtherKey }
        val installed = states.size - missing
        return when {
            missing == 0 && stale == 0 -> null
            stale == 0 -> "$installed of ${states.size} TenSeven apps installed."
            else -> "$installed of ${states.size} TenSeven apps installed; $stale need updating."
        }
    }
}
