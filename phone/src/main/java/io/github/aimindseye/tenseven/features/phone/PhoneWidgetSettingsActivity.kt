package io.github.aimindseye.tenseven.features.phone

import io.github.aimindseye.tenseven.design.WidgetStyleActivity

/** Widget settings: theme and how much of the widget's surface shows. */
class PhoneWidgetSettingsActivity : WidgetStyleActivity() {
    override fun redraw() {
        PhoneFavouritesWidget.refresh(this)
    }
}
