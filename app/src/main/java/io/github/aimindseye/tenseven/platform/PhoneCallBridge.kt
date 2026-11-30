package io.github.aimindseye.tenseven.platform

import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import io.github.aimindseye.tenseven.model.CompanionPackages
import io.github.aimindseye.tenseven.model.DockCallControls
import io.github.aimindseye.tenseven.model.PhoneCallStatus

/**
 * Reads and controls the current call through TenSeven Phone. Android gives calls only to the default Phone app, so
 * the launcher asks Phone, over a provider only same-signed apps can reach. Every failure reads as "no integration".
 */
internal class PhoneCallBridge(
    private val context: Context,
) {
    private val phonePackage = CompanionPackages.phone(context.packageName)
    private val uri: Uri = Uri.parse(CompanionPackages.callStateUri(phonePackage))

    private fun phoneIsDefault(): Boolean =
        runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage == phonePackage }
            .getOrDefault(false)

    private fun status(): PhoneCallStatus =
        runCatching {
            context.contentResolver
                .query(uri, arrayOf(CompanionPackages.STATE_COLUMN), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull().let(PhoneCallStatus::decode)

    /** Blocking provider read: call off the main thread. */
    fun controls(): DockCallControls =
        if (phoneIsDefault()) DockCallControls.of(status(), phoneIsDefault = true) else DockCallControls.IDLE

    /** Answer, decline or end in TenSeven Phone; false when Phone refused or the call already changed. */
    fun perform(method: String): Boolean =
        runCatching {
            context.contentResolver.call(uri, method, null, null)?.getBoolean(CompanionPackages.RESULT_DONE) == true
        }.getOrDefault(false)

    /** Brings TenSeven Phone's call screen forward. */
    fun showCall(start: (Intent) -> Unit) {
        start(Intent().setClassName(phonePackage, IN_CALL_ACTIVITY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Calls [onChange] on the main thread whenever Phone reports a call change; returns the unregister action. */
    fun observe(onChange: () -> Unit): () -> Unit {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = onChange()
            }
        val registered = runCatching { context.contentResolver.registerContentObserver(uri, false, observer) }.isSuccess
        return { if (registered) runCatching { context.contentResolver.unregisterContentObserver(observer) } }
    }

    private companion object {
        const val IN_CALL_ACTIVITY = "io.github.aimindseye.tenseven.features.phone.TenSevenInCallActivity"
    }
}
