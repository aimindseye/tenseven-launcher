package io.github.aimindseye.tenseven.platform

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.provider.Settings
import androidx.core.net.toUri
import io.github.aimindseye.tenseven.model.ApkVerdict
import io.github.aimindseye.tenseven.model.CompanionApk
import io.github.aimindseye.tenseven.model.CompanionApkCheck
import java.io.File
import java.security.MessageDigest

/**
 * Installs TenSeven companions the person picked (from the release folder or the Complete download) through
 * Android's PackageInstaller. Each file is copied to app-private storage, checked (a TenSeven package for this
 * launcher, signed with the launcher's own key, not a downgrade) and then handed to Android, which asks the
 * person to confirm every install. Nothing is installed silently.
 */
internal object CompanionInstaller {
    /** Whether Android lets this launcher ask to install apps; when not, [allowInstallsIntent] opens the switch. */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun allowInstallsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())

    /** Checks and installs each file in turn; returns one line per file for the page. */
    fun install(
        context: Context,
        files: List<Uri>,
    ): List<String> =
        files.map { uri ->
            val copy = File(context.cacheDir, "companion-install.apk")
            try {
                val copied =
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            copy.outputStream().use { output -> copyLimited(input, output) }
                        }
                    }.getOrNull() == true
                val apk = if (copied) read(context, copy) else null
                when (val verdict = check(context, apk)) {
                    is ApkVerdict.Reject -> verdict.reason
                    is ApkVerdict.Install -> {
                        commit(context, copy, verdict.apk.packageName)
                        "${verdict.app.title} ${verdict.apk.versionName}: confirm the install in Android's window."
                    }
                }
            } finally {
                copy.delete()
            }
        }

    private fun check(
        context: Context,
        apk: CompanionApk?,
    ): ApkVerdict {
        val installed =
            apk?.let { runCatching { context.packageManager.getPackageInfo(it.packageName, 0).longVersionCode }.getOrNull() }
        return CompanionApkCheck.verdict(apk, context.packageName, signers(context), installed)
    }

    private fun read(
        context: Context,
        file: File,
    ): CompanionApk? {
        val info =
            context.packageManager.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNING_CERTIFICATES)
                ?: return null
        return CompanionApk(
            packageName = info.packageName,
            versionName = info.versionName.orEmpty(),
            versionCode = info.longVersionCode,
            signers = digests(info.signingInfo?.apkContentsSigners),
        )
    }

    /** This launcher's own signing certificates, as SHA-256. */
    private fun signers(context: Context): Set<String> =
        runCatching {
            digests(
                context.packageManager
                    .getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                    .signingInfo
                    ?.apkContentsSigners,
            )
        }.getOrDefault(emptySet())

    private fun digests(signatures: Array<Signature>?): Set<String> =
        signatures
            .orEmpty()
            .map { signature ->
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(signature.toByteArray())
                    .joinToString("") { "%02x".format(it) }
            }.toSet()

    private fun copyLimited(
        input: java.io.InputStream,
        output: java.io.OutputStream,
    ): Boolean {
        val buffer = ByteArray(BUFFER_BYTES)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return true
            total += read
            if (total > MAX_APK_BYTES) return false
            output.write(buffer, 0, read)
        }
    }

    private fun commit(
        context: Context,
        file: File,
        packageName: String,
    ) {
        val installer = context.packageManager.packageInstaller
        val params =
            PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(packageName)
            }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val status =
                PendingIntent.getBroadcast(
                    context,
                    id,
                    Intent(context, CompanionInstallReceiver::class.java).setPackage(context.packageName),
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            session.commit(status.intentSender)
        }
    }

    private const val BUFFER_BYTES = 64 * 1024
    private const val MAX_APK_BYTES = 200L * 1024 * 1024
}

/** Android's answers about an install: asks the person to confirm when needed; the page re-reads versions on return. */
class CompanionInstallReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE) ==
            PackageInstaller.STATUS_PENDING_USER_ACTION
        ) {
            val confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) ?: return
            runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
