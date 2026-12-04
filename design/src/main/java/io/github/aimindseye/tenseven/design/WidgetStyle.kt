package io.github.aimindseye.tenseven.design

import android.content.Context
import androidx.core.content.edit

/** How much of a widget's surface shows: the colour itself, half of it, or only what is drawn on it. */
enum class WidgetBackground(
    val alpha: Int,
) {
    Solid(ALPHA_OPAQUE),
    Translucent(ALPHA_HALF),
    Transparent(0),
}

/** Light or dark for one widget: the launcher's choice (and the home screen's mode), or fixed. */
enum class WidgetLook { FollowLauncher, Light, Dark }

/** One widget's own options, set from its Widget settings screen. */
data class WidgetStyle(
    val look: WidgetLook = WidgetLook.FollowLauncher,
    val background: WidgetBackground = WidgetBackground.Solid,
)

private const val ALPHA_OPAQUE = 255
private const val ALPHA_HALF = 128

/** Per-widget options, kept in the companion's own storage by widget id and dropped when the widget is removed. */
class WidgetStyleStore(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(id: Int): WidgetStyle =
        WidgetStyle(
            look = WidgetLook.entries.firstOrNull { it.name == prefs.getString("$id.look", null) } ?: WidgetLook.FollowLauncher,
            background =
                WidgetBackground.entries.firstOrNull { it.name == prefs.getString("$id.background", null) }
                    ?: WidgetBackground.Solid,
        )

    fun set(
        id: Int,
        style: WidgetStyle,
    ) = prefs.edit {
        putString("$id.look", style.look.name)
        putString("$id.background", style.background.name)
    }

    fun remove(ids: IntArray) =
        prefs.edit {
            ids.forEach { id ->
                remove("$id.look")
                remove("$id.background")
            }
        }

    private companion object {
        const val FILE = "tenseven_widget_style"
    }
}
