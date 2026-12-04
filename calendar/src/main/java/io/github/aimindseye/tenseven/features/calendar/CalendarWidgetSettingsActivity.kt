package io.github.aimindseye.tenseven.features.calendar

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import io.github.aimindseye.tenseven.calendar.R
import io.github.aimindseye.tenseven.design.WidgetBackground
import io.github.aimindseye.tenseven.design.WidgetLook
import io.github.aimindseye.tenseven.design.WidgetStyle
import io.github.aimindseye.tenseven.design.WidgetStyleStore

/**
 * Widget settings for the Calendar month and agenda widgets: light or dark, and how much of the widget's surface
 * shows (solid, half, or none, so the wallpaper shows through). Android opens it when a widget is added, and the
 * launcher opens it again from the widget's menu. Every choice is saved and drawn at once.
 */
class CalendarWidgetSettingsActivity : Activity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out of the first screen keeps the widget with its default look.
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val store = WidgetStyleStore(this)
        var style = store.get(widgetId)
        fun change(next: WidgetStyle) {
            style = next
            store.set(widgetId, next)
            CalendarMonthWidgetReceiver.refresh(this)
            CalendarAgendaWidget.refresh(this)
        }
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(heading(R.string.widget_settings_title, large = true))
        column.addView(heading(R.string.widget_settings_theme, large = false))
        column.addView(
            choices(WidgetLook.entries, style.look, ::lookLabel) { change(style.copy(look = it)) },
        )
        column.addView(heading(R.string.widget_settings_background, large = false))
        column.addView(
            choices(WidgetBackground.entries, style.background, ::backgroundLabel) { change(style.copy(background = it)) },
        )
        val scroll = ScrollView(this).apply { addView(column) }
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(scroll)
    }

    private fun heading(
        text: Int,
        large: Boolean,
    ): TextView =
        TextView(this).apply {
            setText(text)
            textSize = if (large) TITLE_SP else HEADING_SP
            val pad = (PADDING_DP * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad / 2)
        }

    private fun <T> choices(
        options: List<T>,
        selected: T,
        label: (T) -> Int,
        onPick: (T) -> Unit,
    ): RadioGroup =
        RadioGroup(this).apply {
            val pad = (PADDING_DP * resources.displayMetrics.density).toInt()
            setPadding(pad, 0, pad, 0)
            options.forEach { option ->
                addView(
                    RadioButton(context).apply {
                        id = View.generateViewId()
                        setText(label(option))
                        isChecked = option == selected
                        setOnClickListener { onPick(option) }
                    },
                )
            }
        }

    private fun lookLabel(look: WidgetLook): Int =
        when (look) {
            WidgetLook.FollowLauncher -> R.string.widget_settings_theme_follow
            WidgetLook.Light -> R.string.widget_settings_theme_light
            WidgetLook.Dark -> R.string.widget_settings_theme_dark
        }

    private fun backgroundLabel(background: WidgetBackground): Int =
        when (background) {
            WidgetBackground.Solid -> R.string.widget_settings_background_solid
            WidgetBackground.Translucent -> R.string.widget_settings_background_translucent
            WidgetBackground.Transparent -> R.string.widget_settings_background_transparent
        }

    private companion object {
        const val PADDING_DP = 16
        const val TITLE_SP = 22f
        const val HEADING_SP = 16f
    }
}
