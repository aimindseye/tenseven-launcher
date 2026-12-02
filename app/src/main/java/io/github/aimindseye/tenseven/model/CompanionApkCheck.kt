package io.github.aimindseye.tenseven.model

/** What an APK file says about itself, read before it is handed to Android's installer. */
internal data class CompanionApk(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    /** SHA-256 of each signing certificate, lower-case hex. */
    val signers: Set<String>,
)

/** Whether a chosen APK may be installed from Setup. */
internal sealed interface ApkVerdict {
    data class Install(
        val app: OptionalApp,
        val apk: CompanionApk,
    ) : ApkVerdict

    data class Reject(
        val reason: String,
    ) : ApkVerdict
}

/**
 * Setup installs only TenSeven companions signed with this launcher's own key, and never a downgrade. A file
 * name or package name alone proves nothing: the signing certificate is what is checked.
 */
internal object CompanionApkCheck {
    fun verdict(
        apk: CompanionApk?,
        launcherPackage: String,
        launcherSigners: Set<String>,
        installedVersionCode: Long?,
    ): ApkVerdict {
        if (apk == null) return ApkVerdict.Reject("This file is not an Android app.")
        val app =
            OptionalApps.ALL.firstOrNull { OptionalApps.packageFor(it, launcherPackage) == apk.packageName }
                ?: return ApkVerdict.Reject("${apk.packageName} is not a TenSeven app for this launcher.")
        return when {
            launcherSigners.isEmpty() || apk.signers != launcherSigners ->
                ApkVerdict.Reject("${app.title} is not signed with this launcher's key.")
            installedVersionCode != null && apk.versionCode < installedVersionCode ->
                ApkVerdict.Reject("${app.title} ${apk.versionName} is older than the version already installed.")
            else -> ApkVerdict.Install(app, apk)
        }
    }
}
