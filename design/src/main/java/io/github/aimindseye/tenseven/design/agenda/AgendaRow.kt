package io.github.aimindseye.tenseven.design.agenda

import android.os.Parcel

/**
 * One event, or one task due, as TenSeven apps share it with each other: across the Work and Personal copies of the
 * same app, and with other TenSeven apps such as Cosgrove (docs/2.0/TENSEVEN_AGENDA.md). A task's [begin] and [end]
 * are its due time.
 */
data class AgendaRow(
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val work: Boolean = false,
)

/** The window a caller asks for: epoch milliseconds, [from] included and [to] not, at most [MAX_SPAN_MS] long. */
data class AgendaWindow(
    val from: Long,
    val to: Long,
) {
    /** Whether [row] overlaps the window; a task (no length) counts when it is due inside it. */
    fun holds(row: AgendaRow): Boolean =
        if (row.end > row.begin) row.begin < to && row.end > from else row.begin in from until to

    companion object {
        const val MAX_SPAN_MS = 62L * 24 * 60 * 60 * 1000
        const val MAX_ROWS = 200

        /** The window from a query's `from` and `to`, or null when either is missing, reversed or too long. */
        fun parse(
            from: String?,
            to: String?,
        ): AgendaWindow? {
            val start = from?.toLongOrNull()
            val end = to?.toLongOrNull()
            return if (start == null || end == null) null else of(start, end)
        }

        /** The window, or null when it is reversed, negative or too long. */
        fun of(
            from: Long,
            to: Long,
        ): AgendaWindow? = if (from >= 0 && to > from && to - from <= MAX_SPAN_MS) AgendaWindow(from, to) else null
    }
}

/** Writes and reads rows in a [Parcel], for the link between an app's Work and Personal copies. */
object AgendaRows {
    fun write(
        parcel: Parcel,
        rows: List<AgendaRow>,
    ) {
        val sent = rows.take(AgendaWindow.MAX_ROWS)
        parcel.writeInt(sent.size)
        sent.forEach { row ->
            parcel.writeString(row.title)
            parcel.writeLong(row.begin)
            parcel.writeLong(row.end)
            parcel.writeInt(if (row.allDay) 1 else 0)
        }
    }

    /** Rows from the other copy, all marked [work]. */
    fun read(
        parcel: Parcel,
        work: Boolean,
    ): List<AgendaRow> {
        val count = parcel.readInt().coerceIn(0, AgendaWindow.MAX_ROWS)
        return List(count) {
            AgendaRow(parcel.readString().orEmpty(), parcel.readLong(), parcel.readLong(), parcel.readInt() == 1, work)
        }
    }
}
