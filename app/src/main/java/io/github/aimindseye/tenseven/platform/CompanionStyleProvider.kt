package io.github.aimindseye.tenseven.platform

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import io.github.aimindseye.tenseven.design.CompanionAppearance
import io.github.aimindseye.tenseven.design.WidgetRestyleReceiver
import io.github.aimindseye.tenseven.model.CompanionStyleRow
import io.github.aimindseye.tenseven.model.OptionalApps

/**
 * The theme and text size chosen in Launcher Settings, for TenSeven companion apps signed with the launcher's key.
 * One read-only row; it holds no personal data.
 */
class CompanionStyleProvider : ContentProvider() {
    private var stop: (() -> Unit)? = null

    override fun onCreate(): Boolean {
        val app = context ?: return false
        val uri = CompanionAppearance.uri(app.packageName)
        stop =
            StartStateRepository(app).onCompanionStyleChanged {
                app.contentResolver.notifyChange(uri, null)
                restyleWidgets(app)
            }
        return true
    }

    /** Companion widgets are drawn by their own apps, which may not be running: tell each one to redraw. */
    private fun restyleWidgets(app: android.content.Context) {
        OptionalApps.ALL.forEach { companion ->
            val target = WidgetRestyleReceiver.intent(OptionalApps.packageFor(companion, app.packageName))
            runCatching { app.sendBroadcast(target) }
        }
    }

    override fun shutdown() {
        stop?.invoke()
        stop = null
        super.shutdown()
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val app = context ?: return null
        if (uri != CompanionAppearance.uri(app.packageName)) return null
        val row = StartStateRepository(app).loadCompanionStyle()
        return MatrixCursor(CompanionStyleRow.COLUMNS, 1).apply {
            addRow(row.values())
            setNotificationUri(app.contentResolver, uri)
        }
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
