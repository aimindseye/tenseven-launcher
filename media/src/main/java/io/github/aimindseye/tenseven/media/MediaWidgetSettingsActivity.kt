package io.github.aimindseye.tenseven.media

import io.github.aimindseye.tenseven.design.WidgetStyleActivity

/** Widget settings: theme and how much of the widget's surface shows. */
class MediaWidgetSettingsActivity : WidgetStyleActivity() {
    override fun redraw() {
        MediaNowPlayingWidget.refresh(this)
    }
}
