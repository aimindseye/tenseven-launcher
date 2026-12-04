package io.github.aimindseye.tenseven.tasks.widget

import io.github.aimindseye.tenseven.design.WidgetStyleActivity

/** Widget settings: theme and how much of the widget's surface shows. */
class TasksWidgetSettingsActivity : WidgetStyleActivity() {
    override fun redraw() {
        TasksTodayWidget.refresh(this)
    }
}
