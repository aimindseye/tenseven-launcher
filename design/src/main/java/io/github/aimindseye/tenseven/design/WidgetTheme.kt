package io.github.aimindseye.tenseven.design

import android.content.Context
import android.content.res.ColorStateList
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.RequiresApi

/**
 * Colours for the TenSeven home screen widgets. Like stock Android widgets, each colour is sent in a light and a
 * dark version and the home screen shows the one that matches its own light or dark mode, so a widget turns dark
 * with the phone without being redrawn. When Launcher Settings fixes Light or Dark, both versions are that one.
 * The accent is the one chosen in Launcher Settings.
 */
@RequiresApi(Build.VERSION_CODES.S)
class WidgetTheme(
    val day: SableViewPalette,
    val night: SableViewPalette,
) {
    val accent: Int get() = day.accent

    /** The rounded widget surface (`@drawable/tenseven_widget_background`) in the background colour. */
    fun surface(
        views: RemoteViews,
        id: Int,
    ) = views.setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(day.bg), ColorStateList.valueOf(night.bg))

    fun text(
        views: RemoteViews,
        id: Int,
        pick: (SableViewPalette) -> Int,
    ) = views.setColorInt(id, "setTextColor", pick(day), pick(night))

    fun fill(
        views: RemoteViews,
        id: Int,
        pick: (SableViewPalette) -> Int,
    ) = views.setColorInt(id, "setBackgroundColor", pick(day), pick(night))

    fun tint(
        views: RemoteViews,
        id: Int,
        pick: (SableViewPalette) -> Int,
    ) = views.setColorInt(id, "setColorFilter", pick(day), pick(night))

    companion object {
        /** Reads the launcher's current style; call on each redraw. */
        fun of(context: Context): WidgetTheme = forMode(CompanionAppearance.load(context).mode)

        fun forMode(mode: AppearanceMode): WidgetTheme =
            when (mode) {
                AppearanceMode.FollowSystem -> WidgetTheme(SableViewPalette.light, SableViewPalette.dark)
                AppearanceMode.Light -> WidgetTheme(SableViewPalette.light, SableViewPalette.light)
                AppearanceMode.Dark -> WidgetTheme(SableViewPalette.dark, SableViewPalette.dark)
            }
    }
}
