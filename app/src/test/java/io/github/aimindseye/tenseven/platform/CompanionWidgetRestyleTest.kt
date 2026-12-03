package io.github.aimindseye.tenseven.platform

import io.github.aimindseye.tenseven.design.WidgetRestyleReceiver
import io.github.aimindseye.tenseven.model.OptionalApps
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CompanionWidgetRestyleTest {
    @Test
    fun changingTheThemeTellsEveryCompanionToRedrawItsWidgets() {
        val app = RuntimeEnvironment.getApplication()
        val provider = Robolectric.buildContentProvider(CompanionStyleProvider::class.java).create().get()
        shadowOf(app).clearBroadcastIntents()
        StartStateRepository(app).saveAppearance("light", "green")
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val sent = shadowOf(app).broadcastIntents.filter { it.action == WidgetRestyleReceiver.ACTION }
        assertEquals(
            OptionalApps.ALL.map { OptionalApps.packageFor(it, app.packageName) }.toSet(),
            sent.mapNotNull { it.`package` }.toSet(),
        )
        provider.shutdown()
    }
}
