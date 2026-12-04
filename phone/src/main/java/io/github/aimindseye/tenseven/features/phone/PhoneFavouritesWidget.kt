package io.github.aimindseye.tenseven.features.phone

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.view.View
import android.widget.RemoteViews
import io.github.aimindseye.tenseven.design.WidgetRestyleReceiver
import io.github.aimindseye.tenseven.design.WidgetStyle
import io.github.aimindseye.tenseven.design.WidgetStyleStore
import io.github.aimindseye.tenseven.design.WidgetTheme
import io.github.aimindseye.tenseven.phone.R

/** A starred contact on the Favourites widget. */
internal data class Favourite(
    val contactId: Long,
    val name: String,
    val number: String,
)

/** Layout rules of the Favourites widget, kept free of Android so they can be tested on their own. */
internal object PhoneFavouritesModel {
    /** Initials for a contact without a photo: first letters of the first and last words. */
    fun initials(name: String): String {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            words.isEmpty() -> "#"
            words.size == 1 -> words[0].take(1).uppercase()
            else -> (words.first().take(1) + words.last().take(1)).uppercase()
        }
    }

    /** One contact per person, in starred order, its primary number first. */
    fun distinct(rows: List<Favourite>): List<Favourite> = rows.distinctBy { it.contactId }

    /** How many contacts fit across [widthDp] and down [heightDp]: rows of [columns]. */
    fun grid(
        widthDp: Int,
        heightDp: Int,
    ): Pair<Int, Int> {
        val columns = (widthDp / CELL_WIDTH_DP).coerceIn(1, MAX_COLUMNS)
        val rows = ((heightDp - HEADER_DP) / CELL_HEIGHT_DP).coerceAtLeast(1)
        return columns to rows
    }

    private const val CELL_WIDTH_DP = 64
    private const val CELL_HEIGHT_DP = 68
    private const val HEADER_DP = 46
    private const val MAX_COLUMNS = 6
}

/**
 * Favourites: the contacts starred in Phone, tap one to call; the header shows calls missed since Recents was
 * last opened and opens Recents on Missed. Only the system (BIND_APPWIDGET) sends it updates.
 */
class PhoneFavouritesWidget : AppWidgetProvider() {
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

    companion object {
        /** Opens Phone on Recents, filtered to Missed. */
        const val EXTRA_SHOW_MISSED = "io.github.aimindseye.tenseven.phone.extra.SHOW_MISSED"
        private const val PREFS = "phone_widget"
        private const val SEEN_MISSED = "missed_seen_at"
        private const val DEFAULT_WIDTH_DP = 250
        private const val DEFAULT_HEIGHT_DP = 180
        private const val AVATAR_PX = 120
        private const val MAX_FAVOURITES = 24
        private const val INITIALS_SHARE = 0.4f

        /** Redraws every Favourites widget; contacts, calls and the missed count may have changed. */

        /** One redraw at a time, off the main thread: contacts and the call log are read here. */
        internal val worker: java.util.concurrent.ExecutorService by lazy {
            java.util.concurrent.Executors
                .newSingleThreadExecutor()
        }

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, PhoneFavouritesWidget::class.java))
            if (ids.isEmpty()) return
            val app = context.applicationContext
            worker.execute { render(app, manager, ids) }
        }

        /** Recents was looked at: missed calls before now no longer count on the widget. */
        fun missedSeen(context: Context) {
            context
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(SEEN_MISSED, System.currentTimeMillis())
                .apply()
            refresh(context)
        }

        private fun render(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
        ) {
            val app = context.applicationContext
            val favourites = favourites(app)
            val missed = missedCount(app)
            val avatars = favourites.mapNotNull { person -> avatar(app, person)?.let { person.contactId to it } }.toMap()
            ids.forEach { id ->
                manager.updateAppWidget(
                    id,
                    views(
                        app,
                        manager.getAppWidgetOptions(id),
                        favourites,
                        missed,
                        avatars,
                        WidgetStyleStore(app).get(id),
                    ),
                )
            }
        }

        internal fun views(
            context: Context,
            options: Bundle,
            favourites: List<Favourite>,
            missed: Int,
            avatars: Map<Long, Bitmap> = emptyMap(),
            style: WidgetStyle = WidgetStyle(),
        ): RemoteViews {
            val theme = WidgetTheme.of(context, style)
            val views = RemoteViews(context.packageName, R.layout.phone_widget)
            theme.surface(views, R.id.phone_root)
            theme.text(views, R.id.phone_title) { it.fg }
            theme.text(views, R.id.phone_empty) { it.muted }
            views.setOnClickPendingIntent(R.id.phone_title, openPhone(context, missed = false))
            views.setViewVisibility(R.id.phone_missed, if (missed > 0) View.VISIBLE else View.GONE)
            if (missed > 0) {
                views.setTextViewText(R.id.phone_missed, context.getString(R.string.phone_widget_missed, missed))
                views.setOnClickPendingIntent(R.id.phone_missed, openPhone(context, missed = true))
            }
            val permitted = allowed(context, Manifest.permission.READ_CONTACTS)
            val empty =
                when {
                    !permitted -> context.getString(R.string.phone_widget_permission)
                    favourites.isEmpty() -> context.getString(R.string.phone_widget_empty)
                    else -> null
                }
            views.setViewVisibility(R.id.phone_empty, if (empty != null) View.VISIBLE else View.GONE)
            empty?.let {
                views.setTextViewText(R.id.phone_empty, it)
                views.setOnClickPendingIntent(R.id.phone_empty, openPhone(context, missed = false))
            }
            views.removeAllViews(R.id.phone_rows)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: DEFAULT_WIDTH_DP
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: DEFAULT_HEIGHT_DP
            val (columns, rows) = PhoneFavouritesModel.grid(width, height)
            favourites.take(columns * rows).chunked(columns).forEach { chunk ->
                val row = RemoteViews(context.packageName, R.layout.phone_widget_row)
                chunk.forEach { person ->
                    val cell = RemoteViews(context.packageName, R.layout.phone_widget_person)
                    cell.setTextViewText(R.id.person_name, person.name.substringBefore(' ').ifBlank { person.name })
                    theme.text(cell, R.id.person_name) { it.fg }
                    cell.setImageViewBitmap(R.id.person_avatar, avatars[person.contactId] ?: initialsAvatar(person.name, theme.accent))
                    cell.setContentDescription(R.id.person, context.getString(R.string.phone_widget_call, person.name))
                    cell.setOnClickPendingIntent(R.id.person, PhoneWidgetCallActivity.call(context, person.number))
                    row.addView(R.id.favourite_row, cell)
                }
                repeat(
                    columns - chunk.size,
                ) { row.addView(R.id.favourite_row, RemoteViews(context.packageName, R.layout.phone_widget_spacer)) }
                views.addView(R.id.phone_rows, row)
            }
            return views
        }

        private fun allowed(
            context: Context,
            permission: String,
        ) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

        /** Starred contacts with a number, primary number first, as Phone's Favourites shows them. */
        private fun favourites(context: Context): List<Favourite> {
            if (!allowed(context, Manifest.permission.READ_CONTACTS)) return emptyList()
            val rows = mutableListOf<Favourite>()
            runCatching {
                context.contentResolver
                    .query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(
                            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ),
                        "${ContactsContract.CommonDataKinds.Phone.STARRED}=1",
                        null,
                        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE LOCALIZED ASC, " +
                            "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC",
                    )?.use { c ->
                        while (c.moveToNext() && rows.size < MAX_FAVOURITES * 2) {
                            val number = c.getString(2).orEmpty()
                            if (number.isNotBlank()) rows.add(Favourite(c.getLong(0), c.getString(1).orEmpty(), number))
                        }
                    }
            }
            return PhoneFavouritesModel.distinct(rows).take(MAX_FAVOURITES)
        }

        /** Missed calls since Recents was last opened. */
        private fun missedCount(context: Context): Int {
            if (!allowed(context, Manifest.permission.READ_CALL_LOG)) return 0
            val seen = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(SEEN_MISSED, 0L)
            return runCatching {
                context.contentResolver
                    .query(
                        CallLog.Calls.CONTENT_URI,
                        arrayOf(CallLog.Calls._ID),
                        "${CallLog.Calls.TYPE}=? AND ${CallLog.Calls.DATE}>?",
                        arrayOf(CallLog.Calls.MISSED_TYPE.toString(), seen.toString()),
                        null,
                    )?.use { it.count } ?: 0
            }.getOrDefault(0)
        }

        private fun avatar(
            context: Context,
            person: Favourite,
        ): Bitmap? =
            runCatching {
                val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, person.contactId)
                ContactsContract.Contacts.openContactPhotoInputStream(context.contentResolver, uri, false)?.use { input ->
                    BitmapFactory.decodeStream(input)?.let(::circle)
                }
            }.getOrNull()

        private fun circle(source: Bitmap): Bitmap {
            val output = Bitmap.createBitmap(AVATAR_PX, AVATAR_PX, Bitmap.Config.ARGB_8888)
            val scaled = Bitmap.createScaledBitmap(source, AVATAR_PX, AVATAR_PX, true)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
            Canvas(output).drawCircle(AVATAR_PX / 2f, AVATAR_PX / 2f, AVATAR_PX / 2f, paint)
            return output
        }

        private fun initialsAvatar(
            name: String,
            accent: Int,
        ): Bitmap {
            val output = Bitmap.createBitmap(AVATAR_PX, AVATAR_PX, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = accent
            canvas.drawCircle(AVATAR_PX / 2f, AVATAR_PX / 2f, AVATAR_PX / 2f, paint)
            paint.color = android.graphics.Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = AVATAR_PX * INITIALS_SHARE
            val y = AVATAR_PX / 2f - (paint.descent() + paint.ascent()) / 2
            canvas.drawText(PhoneFavouritesModel.initials(name), AVATAR_PX / 2f, y, paint)
            return output
        }

        private fun openPhone(
            context: Context,
            missed: Boolean,
        ): PendingIntent {
            val intent =
                Intent(context, TenSevenPhoneActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .setData(Uri.parse("tenseven-phone://widget/" + if (missed) "missed" else "open"))
                    .putExtra(EXTRA_SHOW_MISSED, missed)
            return PendingIntent.getActivity(context, 0, intent, PENDING_FLAGS)
        }

        internal const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    }
}

/**
 * A tap on a favourite: calls at once when TenSeven Phone is the phone app and may call, otherwise opens the
 * number on the dial pad. Not exported, so only this app's own widget can start it; shows nothing itself.
 */
class PhoneWidgetCallActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val number =
            intent
                ?.data
                ?.schemeSpecificPart
                .orEmpty()
                .trim()
        if (number.isNotEmpty()) place(number)
        finish()
    }

    private fun place(number: String) {
        val uri = Uri.fromParts("tel", number, null)
        val dialer = getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        val mayCall = checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val placed =
            dialer && mayCall &&
                runCatching {
                    getSystemService(TelecomManager::class.java)?.placeCall(uri, Bundle()) != null
                }.getOrDefault(false)
        if (!placed) {
            runCatching {
                startActivity(
                    Intent(Intent.ACTION_DIAL, uri)
                        .setClass(this, TenSevenPhoneActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                )
            }
        }
    }

    companion object {
        fun call(
            context: Context,
            number: String,
        ): PendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, PhoneWidgetCallActivity::class.java)
                    .setData(Uri.fromParts("tel", number, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
                PhoneFavouritesWidget.PENDING_FLAGS,
            )
    }
}

/** Redraws the Favourites widget after the theme or accent changed in Launcher Settings. */
class PhoneWidgetRestyle : WidgetRestyleReceiver({ PhoneFavouritesWidget.refresh(it) })
