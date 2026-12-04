package io.github.aimindseye.tenseven.design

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

/**
 * The Widget settings choices every TenSeven widget offers: light or dark, and how much of the surface shows (solid,
 * half, or none so the wallpaper shows through). Each choice is saved for the widget and [onChanged] redraws it.
 */
object WidgetStyleForm {
    private const val PADDING_DP = 16
    private const val TITLE_SP = 22f
    private const val HEADING_SP = 16f

    fun build(
        activity: Activity,
        widgetId: Int,
        withTitle: Boolean = true,
        onChanged: () -> Unit,
    ): LinearLayout {
        val store = WidgetStyleStore(activity)
        var style = store.get(widgetId)

        fun change(next: WidgetStyle) {
            style = next
            store.set(widgetId, next)
            onChanged()
        }
        return LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            if (withTitle) addView(heading(activity, R.string.widget_settings_title, TITLE_SP))
            addView(heading(activity, R.string.widget_settings_theme, HEADING_SP))
            addView(choices(activity, WidgetLook.entries, style.look, ::lookLabel) { change(style.copy(look = it)) })
            addView(heading(activity, R.string.widget_settings_background, HEADING_SP))
            addView(
                choices(activity, WidgetBackground.entries, style.background, ::backgroundLabel) { change(style.copy(background = it)) },
            )
        }
    }

    private fun heading(
        activity: Activity,
        text: Int,
        size: Float,
    ): TextView =
        TextView(activity).apply {
            setText(text)
            textSize = size
            val pad = (PADDING_DP * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad / 2)
        }

    private fun <T> choices(
        activity: Activity,
        options: List<T>,
        selected: T,
        label: (T) -> Int,
        onPick: (T) -> Unit,
    ): RadioGroup =
        RadioGroup(activity).apply {
            val pad = (PADDING_DP * resources.displayMetrics.density).toInt()
            setPadding(pad, 0, pad, 0)
            options.forEach { option ->
                addView(
                    RadioButton(activity).apply {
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
}

/**
 * A widget's settings screen: android opens it when the widget is added and the launcher again from the widget's
 * menu. A companion declares a subclass (exported, `APPWIDGET_CONFIGURE`) and says how to redraw its widgets.
 */
abstract class WidgetStyleActivity : Activity() {
    /** Redraws this companion's widgets after a choice. */
    protected abstract fun redraw()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out of the first screen keeps the widget with its default look.
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val scroll = ScrollView(this).apply { addView(WidgetStyleForm.build(this@WidgetStyleActivity, widgetId, onChanged = ::redraw)) }
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(scroll)
    }
}
