package io.github.aimindseye.tenseven.design.agenda

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/**
 * A read-only provider of an app's Personal and Work rows for other TenSeven apps (docs/2.0/TENSEVEN_AGENDA.md).
 * The manifest guards it with the `READ_AGENDA` signature permission. In the Personal profile it adds the Work
 * copy's rows through [WorkCopyLink]; in Work it serves its own rows, marked work.
 */
abstract class AgendaProvider : ContentProvider() {
    /** The one path served, such as `events`. */
    protected abstract val path: String

    /** The columns, ending with [SPACE]. */
    protected abstract val columns: Array<String>

    protected abstract val workService: Class<out WorkAgendaService>

    /** This copy's own rows in [window]. */
    protected abstract fun ownRows(window: AgendaWindow): List<AgendaRow>

    /** [row]'s values for [columns] before [SPACE]. */
    protected abstract fun values(row: AgendaRow): List<Any?>

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val context = context
        val window = AgendaWindow.parse(uri.getQueryParameter(FROM), uri.getQueryParameter(TO))
        if (context == null || uri.pathSegments != listOf(path) || window == null) return null
        val link = WorkCopyLink(context, workService)
        val inWork = !link.isPersonal()
        val own = ownRows(window).filter(window::holds).map { it.copy(work = inWork) }
        val rows = (own + link.fetch(window)).sortedBy { it.begin }.take(AgendaWindow.MAX_ROWS)
        return MatrixCursor(columns, rows.size).apply {
            rows.forEach { row -> addRow(values(row) + if (row.work) SPACE_WORK else SPACE_PERSONAL) }
        }
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = throw UnsupportedOperationException(READ_ONLY)

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException(READ_ONLY)

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException(READ_ONLY)

    companion object {
        const val FROM = "from"
        const val TO = "to"
        const val SPACE = "space"
        const val SPACE_WORK = "work"
        const val SPACE_PERSONAL = "personal"
        private const val READ_ONLY = "Read-only"
    }
}
