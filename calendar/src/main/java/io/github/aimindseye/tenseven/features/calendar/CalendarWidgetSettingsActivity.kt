package io.github.aimindseye.tenseven.features.calendar

import io.github.aimindseye.tenseven.design.WidgetStyleActivity

/** Widget settings for the Calendar month and agenda widgets: theme and how much of the surface shows. */
class CalendarWidgetSettingsActivity : WidgetStyleActivity() {
    override fun redraw() {
        CalendarMonthWidgetReceiver.refresh(this)
        CalendarAgendaWidget.refresh(this)
    }
}
