package io.github.aimindseye.tenseven.tasks.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import io.github.aimindseye.tenseven.design.AppearanceMode
import io.github.aimindseye.tenseven.design.SableViewPalette
import io.github.aimindseye.tenseven.design.WidgetRestyleReceiver
import io.github.aimindseye.tenseven.design.WidgetTheme
import io.github.aimindseye.tenseven.tasks.R
import io.github.aimindseye.tenseven.tasks.core.TaskRecord
import io.github.aimindseye.tenseven.tasks.platform.taskRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class WidgetThemeTest {
    private fun host(night: Boolean): Context {
        val base = RuntimeEnvironment.getApplication()
        val config = Configuration(base.resources.configuration)
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        return base.createConfigurationContext(config)
    }

    @Test
    fun followingThePhoneSendsALightAndADarkColourAndTheHomeScreenPicksOne() {
        val theme = WidgetTheme.forMode(AppearanceMode.FollowSystem)
        val views = RemoteViews(RuntimeEnvironment.getApplication().packageName, R.layout.tasks_widget)
        theme.surface(views, R.id.tasks_root)
        theme.text(views, R.id.tasks_title) { it.fg }
        theme.fill(views, R.id.tasks_add) { it.panel }
        for (night in listOf(false, true)) {
            val context = host(night)
            val view = views.apply(context, FrameLayout(context))
            val expected = SableViewPalette.of(night)
            assertEquals(expected.fg, view.findViewById<TextView>(R.id.tasks_title).currentTextColor)
            assertEquals(ColorStateList.valueOf(expected.bg), view.findViewById<android.view.View>(R.id.tasks_root).backgroundTintList)
        }
    }

    @Test
    fun aFixedLightOrDarkChoiceInLauncherSettingsWins() {
        assertSame(SableViewPalette.light, WidgetTheme.forMode(AppearanceMode.Light).night)
        assertSame(SableViewPalette.dark, WidgetTheme.forMode(AppearanceMode.Dark).day)
        assertEquals(SableViewPalette.light.accent, WidgetTheme.of(RuntimeEnvironment.getApplication()).accent)
    }

    @Test
    fun aThemeChangeFromTheLauncherRedrawsTheTodayWidget() {
        val context = RuntimeEnvironment.getApplication()
        val manager = shadowOf(AppWidgetManager.getInstance(context))
        val id = manager.createWidget(TasksTodayWidget::class.java, R.layout.tasks_widget)
        taskRepository(context).save(TaskRecord(title = "Water the plants", dueAtEpochMs = System.currentTimeMillis(), zoneId = "UTC"))
        val change = WidgetRestyleReceiver.intent(context.packageName)
        assertEquals(context.packageName, change.`package`)
        TasksWidgetRestyle().onReceive(context, Intent("something.else"))
        TasksWidgetRestyle().onReceive(context, change)
        TasksTodayWidget().onAppWidgetOptionsChanged(context, AppWidgetManager.getInstance(context), id, Bundle())
    }
}
