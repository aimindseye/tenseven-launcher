package io.github.aimindseye.tenseven.notes.widget

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.RemoteViews
import android.widget.TextView
import io.github.aimindseye.tenseven.design.CompanionAppearance
import io.github.aimindseye.tenseven.design.SableViewPalette
import io.github.aimindseye.tenseven.design.WidgetRestyleReceiver
import io.github.aimindseye.tenseven.design.WidgetStyle
import io.github.aimindseye.tenseven.design.WidgetStyleForm
import io.github.aimindseye.tenseven.design.WidgetStyleStore
import io.github.aimindseye.tenseven.design.WidgetTheme
import io.github.aimindseye.tenseven.notes.MainActivity
import io.github.aimindseye.tenseven.notes.R
import io.github.aimindseye.tenseven.notes.core.Checklist
import io.github.aimindseye.tenseven.notes.core.Note
import io.github.aimindseye.tenseven.notes.core.NoteStore
import io.github.aimindseye.tenseven.notes.core.NotesText
import java.io.File

/** A line of a pinned note as the widget shows it. [line] is its index in the note's text, for ticking. */
internal sealed interface PinnedLine {
    data class Item(
        val line: Int,
        val text: String,
        val done: Boolean,
    ) : PinnedLine

    data class Text(
        val text: String,
        val heading: Boolean,
    ) : PinnedLine
}

/** The widget's view of a note: every line with text after the title; checklist items stay items. */
internal object PinnedNoteModel {
    private val HEADING = Regex("""^#+\s*""")

    fun lines(body: String): List<PinnedLine> {
        val raw = body.split('\n')
        val titleLine = raw.indexOfFirst { it.isNotBlank() }
        return raw.mapIndexedNotNull { index, line ->
            val item = Checklist.parse(line)
            when {
                item != null -> PinnedLine.Item(index, item.text.trim(), item.done)
                index == titleLine || line.isBlank() -> null
                HEADING.containsMatchIn(line) -> PinnedLine.Text(line.replace(HEADING, "").trim(), heading = true)
                else -> PinnedLine.Text(line.trim(), heading = false)
            }
        }
    }

    /** Lines that fit a widget [heightDp] tall, keeping one for "N more lines" when some are left out. */
    fun fit(
        heightDp: Int,
        count: Int,
    ): Int {
        val all = ((heightDp - HEADER_DP) / LINE_DP).coerceAtLeast(1)
        return if (count <= all) count else (all - 1).coerceAtLeast(1)
    }

    private const val HEADER_DP = 48
    private const val LINE_DP = 36
}

/** Which note each widget shows, kept by widget id. */
internal object PinnedNotes {
    private const val PREFS = "pinned_note_widgets"

    fun noteId(
        context: Context,
        widgetId: Int,
    ): String? = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(widgetId.toString(), null)

    fun pin(
        context: Context,
        widgetId: Int,
        noteId: String,
    ) = context
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(widgetId.toString(), noteId)
        .apply()

    fun forget(
        context: Context,
        widgetIds: IntArray,
    ) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        widgetIds.forEach { editor.remove(it.toString()) }
        editor.apply()
    }

    fun store(context: Context) = NoteStore(File(context.applicationContext.filesDir, "notes"))
}

/**
 * Pinned note: one note on Home, chosen when the widget is added. Checklist items can be ticked right there;
 * tapping the title or a line opens the note in Notes. Only the system (BIND_APPWIDGET) sends it updates;
 * ticks go to [PinnedNoteActions].
 */
class PinnedNoteWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
    ) = render(context, manager, ids)

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        options: Bundle,
    ) = render(context, manager, intArrayOf(id))

    override fun onDeleted(
        context: Context,
        appWidgetIds: IntArray,
    ) {
        PinnedNotes.forget(context, appWidgetIds)
        WidgetStyleStore(context).remove(appWidgetIds)
    }

    companion object {
        private const val DEFAULT_HEIGHT_DP = 180

        /** Redraws every pinned note, after a note was saved or deleted. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, PinnedNoteWidget::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids)
        }

        internal fun render(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
        ) {
            val app = context.applicationContext
            NotesText.t.bindTo(app)
            val notes = runCatching { PinnedNotes.store(app).list() }.getOrDefault(emptyList())
            ids.forEach { id ->
                val note = PinnedNotes.noteId(app, id)?.let { wanted -> notes.firstOrNull { it.id == wanted } }
                manager.updateAppWidget(id, views(app, manager.getAppWidgetOptions(id), note, WidgetStyleStore(app).get(id)))
            }
        }

        internal fun views(
            context: Context,
            options: Bundle,
            note: Note?,
            style: WidgetStyle = WidgetStyle(),
        ): RemoteViews {
            val theme = WidgetTheme.of(context, style)
            val views = RemoteViews(context.packageName, R.layout.notes_widget)
            theme.surface(views, R.id.note_root)
            theme.text(views, R.id.note_title) { it.fg }
            theme.text(views, R.id.note_more) { it.muted }
            views.removeAllViews(R.id.note_lines)
            views.setOnClickPendingIntent(R.id.note_root, open(context, note?.id))
            views.setOnClickPendingIntent(R.id.note_title, open(context, note?.id))
            if (note == null) {
                theme.fill(views, R.id.note_label) { it.line }
                views.setTextViewText(R.id.note_title, context.getString(R.string.notes_widget_missing))
                views.setViewVisibility(R.id.note_more, View.GONE)
                return views
            }
            views.setInt(R.id.note_label, "setBackgroundColor", note.label.argb.toInt())
            views.setTextViewText(R.id.note_title, note.title)
            val lines = PinnedNoteModel.lines(note.body)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: DEFAULT_HEIGHT_DP
            val shown = PinnedNoteModel.fit(height, lines.size)
            lines.take(shown).forEach { line ->
                views.addView(R.id.note_lines, lineView(context, theme, note.id, line))
            }
            val more = lines.size - shown
            views.setViewVisibility(R.id.note_more, if (more > 0) View.VISIBLE else View.GONE)
            if (more > 0) {
                views.setTextViewText(R.id.note_more, context.getString(R.string.notes_widget_more, more))
                views.setOnClickPendingIntent(R.id.note_more, open(context, note.id))
            }
            return views
        }

        private fun lineView(
            context: Context,
            theme: WidgetTheme,
            noteId: String,
            line: PinnedLine,
        ): RemoteViews =
            when (line) {
                is PinnedLine.Item -> {
                    RemoteViews(context.packageName, R.layout.notes_widget_item).apply {
                        setTextViewText(R.id.item_text, line.text)
                        theme.text(this, R.id.item_text) { if (line.done) it.muted else it.fg }
                        setCompoundButtonChecked(R.id.item_check, line.done)
                        setColorStateList(R.id.item_check, "setButtonTintList", ColorStateList.valueOf(theme.accent))
                        setContentDescription(R.id.item_check, line.text)
                        setOnCheckedChangeResponse(
                            R.id.item_check,
                            RemoteViews.RemoteResponse.fromPendingIntent(PinnedNoteActions.toggle(context, noteId, line.line)),
                        )
                        setOnClickPendingIntent(R.id.item_text, open(context, noteId))
                    }
                }

                is PinnedLine.Text -> {
                    val layout = if (line.heading) R.layout.notes_widget_heading else R.layout.notes_widget_text
                    RemoteViews(context.packageName, layout).apply {
                        setTextViewText(R.id.line_text, line.text)
                        theme.text(this, R.id.line_text) { it.fg }
                        setOnClickPendingIntent(R.id.line_text, open(context, noteId))
                    }
                }
            }

        private fun open(
            context: Context,
            noteId: String?,
        ): PendingIntent {
            val intent =
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .setData(Uri.parse("sable-note://widget/" + (noteId ?: "list")))
            noteId?.let { intent.putExtra(MainActivity.EXTRA_NOTE_ID, it) }
            return PendingIntent.getActivity(context, 0, intent, PENDING_FLAGS)
        }

        internal const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}

/** A tick on a pinned note's checklist: the item is ticked or unticked in the note's text. Not exported. */
class PinnedNoteActions : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION_TOGGLE) return
        val id = intent.getStringExtra(EXTRA_NOTE) ?: return
        val line = intent.getIntExtra(EXTRA_LINE, -1).takeIf { it >= 0 } ?: return
        val pending = goAsync()
        Thread {
            try {
                val store = PinnedNotes.store(context)
                val note = store.list().firstOrNull { it.id == id }
                val body = note?.let { Checklist.toggleLine(it.body, line) }
                if (note != null && body != null) {
                    runCatching { store.save(note.copy(body = body, updatedAt = System.currentTimeMillis())) }
                }
                PinnedNoteWidget.refresh(context)
            } finally {
                pending.finish()
            }
        }.start()
    }

    companion object {
        const val ACTION_TOGGLE = "io.github.aimindseye.tenseven.notes.action.WIDGET_TOGGLE"
        const val EXTRA_NOTE = "note"
        const val EXTRA_LINE = "line"

        fun toggle(
            context: Context,
            noteId: String,
            line: Int,
        ): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, PinnedNoteActions::class.java)
                    .setAction(ACTION_TOGGLE)
                    .setData(Uri.parse("sable-note://widget-toggle/$noteId/$line"))
                    .putExtra(EXTRA_NOTE, noteId)
                    .putExtra(EXTRA_LINE, line),
                PinnedNoteWidget.PENDING_FLAGS,
            )
    }
}

/** Asked when a Pinned note widget is added (or changed): which note it shows. Started by the launcher. */
class PinnedNoteChooser : Activity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(CompanionAppearance.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == null || widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        NotesText.t.bindTo(applicationContext)
        val palette = SableViewPalette.forContext(this)
        val notes = runCatching { PinnedNotes.store(this).list() }.getOrDefault(emptyList())
        title = getString(R.string.notes_widget_choose)
        if (notes.isEmpty()) {
            setContentView(
                TextView(this).apply {
                    text = getString(R.string.notes_widget_none)
                    setTextColor(palette.fg)
                    setBackgroundColor(palette.bg)
                    textSize = BODY_SP
                    val pad = (PAD_DP * resources.displayMetrics.density).toInt()
                    setPadding(pad, pad, pad, pad)
                },
            )
            return
        }
        val list =
            ListView(this).apply {
                setBackgroundColor(palette.bg)
                divider = android.graphics.drawable.ColorDrawable(palette.line)
                dividerHeight = 1
                // Theme and transparency of this widget, above the notes; a choice is saved and drawn at once.
                addHeaderView(
                    WidgetStyleForm.build(this@PinnedNoteChooser, widgetId, withTitle = false) {
                        PinnedNoteWidget.render(
                            this@PinnedNoteChooser,
                            AppWidgetManager.getInstance(applicationContext),
                            intArrayOf(widgetId),
                        )
                    },
                    null,
                    false,
                )
                adapter =
                    object : ArrayAdapter<Note>(this@PinnedNoteChooser, R.layout.notes_widget_chooser_row, notes) {
                        override fun getView(
                            position: Int,
                            convertView: View?,
                            parent: ViewGroup,
                        ): View =
                            (super.getView(position, convertView, parent) as TextView).apply {
                                text = getItem(position)?.title
                                setTextColor(palette.fg)
                            }
                    }
                setOnItemClickListener { _, _, position, _ ->
                    PinnedNotes.pin(this@PinnedNoteChooser, widgetId, notes[position - headerViewsCount].id)
                    PinnedNoteWidget.render(
                        this@PinnedNoteChooser,
                        AppWidgetManager.getInstance(applicationContext),
                        intArrayOf(widgetId),
                    )
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                    finish()
                }
            }
        setContentView(list)
    }

    private companion object {
        const val BODY_SP = 16f
        const val PAD_DP = 24
    }
}

/** Redraws the pinned note widgets after the theme or accent changed in Launcher Settings. */
class PinnedNoteRestyle : WidgetRestyleReceiver({ PinnedNoteWidget.refresh(it) })
