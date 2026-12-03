package io.github.aimindseye.tenseven.design

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Redraws a companion's widgets when the theme or accent changes in Launcher Settings. Each companion declares a
 * subclass, exported but protected by the launcher's signature permission, so only the launcher can send it.
 */
abstract class WidgetRestyleReceiver(
    private val redraw: (Context) -> Unit,
) : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action == ACTION) redraw(context.applicationContext)
    }

    companion object {
        const val ACTION = "io.github.aimindseye.tenseven.action.APPEARANCE_CHANGED"

        /** Sent by the launcher to each companion package after the theme or accent changed. */
        fun intent(companionPackage: String): Intent = Intent(ACTION).setPackage(companionPackage)
    }
}
