package io.github.aimindseye.tenseven.features.phone

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle

/**
 * Serves the current call's state to TenSeven Launcher and takes its Answer, Decline and End requests. The manifest
 * guards reads with the CALL_CONTROL signature permission; [call] checks the same permission itself, because
 * Android does not apply a provider's permission to call().
 */
class PhoneCallStateProvider : ContentProvider() {
    /** The current call; replaced in tests. */
    internal var current: () -> PhoneCallLink.Controls? = { PhoneCallState.controls() }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor =
        MatrixCursor(arrayOf(PhoneCallLink.STATE_COLUMN)).apply {
            addRow(arrayOf(PhoneCallLink.status(current()?.state)))
        }

    override fun call(
        method: String,
        arg: String?,
        extras: Bundle?,
    ): Bundle {
        val owner = requireNotNull(context)
        if (owner.checkCallingPermission(PhoneCallLink.permission(owner.packageName)) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("TenSeven call control needs the same signing key")
        }
        return Bundle().apply { putBoolean(PhoneCallLink.RESULT_DONE, PhoneCallLink.perform(method, current())) }
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
