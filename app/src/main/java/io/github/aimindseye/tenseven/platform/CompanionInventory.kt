package io.github.aimindseye.tenseven.platform

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import io.github.aimindseye.tenseven.model.CompanionState
import io.github.aimindseye.tenseven.model.InstalledCompanion
import io.github.aimindseye.tenseven.model.OptionalApp
import io.github.aimindseye.tenseven.model.OptionalApps

/** Reads which TenSeven companions are installed, their versions and whether they carry the launcher's key. */
internal object CompanionInventory {
    fun installed(
        context: Context,
        app: OptionalApp,
    ): InstalledCompanion? {
        val manager = context.packageManager
        val name = OptionalApps.packageFor(app, context.packageName)
        val info = runCatching { manager.getPackageInfo(name, 0) }.getOrNull() ?: return null
        return InstalledCompanion(
            versionName = info.versionName.orEmpty(),
            versionCode = info.longVersionCode,
            sameKey = manager.checkSignatures(context.packageName, name) == PackageManager.SIGNATURE_MATCH,
        )
    }

    /** Every companion's state. The launcher's own installed version is the reference, as the release stamped it. */
    fun states(context: Context): Map<OptionalApp, CompanionState> {
        val self = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return OptionalApps.ALL.associateWith { app ->
            OptionalApps.state(
                installed = installed(context, app),
                launcherVersionCode = self?.longVersionCode ?: 0L,
                launcherVersionName = self?.versionName.orEmpty(),
                compareVersions = self != null && !debuggable,
            )
        }
    }
}
