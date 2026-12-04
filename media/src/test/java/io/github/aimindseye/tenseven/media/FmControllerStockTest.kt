package io.github.aimindseye.tenseven.media

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ServiceInfo
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** FM on a stock Titan 2: the stock FM Radio app's service stands in for the SableOS bridge. */
@RunWith(RobolectricTestRunner::class)
class FmControllerStockTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    private fun installStockFm(exported: Boolean) {
        val applicationInfo = ApplicationInfo().apply { packageName = StockFm.PACKAGE }
        val service =
            ServiceInfo().apply {
                packageName = StockFm.PACKAGE
                name = StockFm.SERVICE
                this.exported = exported
                this.applicationInfo = applicationInfo
            }
        val packageInfo =
            PackageInfo().apply {
                packageName = StockFm.PACKAGE
                this.applicationInfo = applicationInfo
            }
        shadowOf(app.packageManager).installPackage(packageInfo)
        shadowOf(app.packageManager).addOrUpdateService(service)
    }

    @Test
    fun noFmWithoutTheBridgeOrTheStockApp() {
        assertEquals(FmMode.None, FmController.detect(app))
        assertFalse(StockFm.isBindable(app))
        assertFalse(FmController(app) {}.state.available)
    }

    @Test
    fun anExportedStockServiceMeansStockMode() {
        installStockFm(exported = true)
        assertTrue(StockFm.isBindable(app))
        assertEquals(FmMode.Stock, FmController.detect(app))
        val state = FmController(app) {}.state
        assertTrue(state.available)
        assertTrue(state.stock)
    }

    @Test
    fun aServiceOtherAppsCannotBindIsNotUsed() {
        installStockFm(exported = false)
        assertEquals(FmMode.None, FmController.detect(app))
    }

    @Test
    fun stockModeHasNoScanRecordingOrSpeakerSwitchOfItsOwn() {
        installStockFm(exported = true)
        val controller = FmController(app) {}
        controller.connect()
        controller.togglePower(setOf(1011))
        controller.playStation(1011)
        controller.tune(1011)
        controller.step(true)
        controller.seek(false)
        controller.toggleMute()
        controller.toggleScan()
        controller.toggleRecording()
        controller.yieldToPlayer()
        controller.disconnect()
        assertFalse(controller.state.scanning)
        assertFalse(controller.state.recording)
    }

    @Test
    fun outputOpensTheSystemSoundPanelAndTheStockAppOpens() {
        installStockFm(exported = true)
        val controller = FmController(app) {}
        controller.toggleSpeaker()
        assertEquals(Settings.Panel.ACTION_VOLUME, shadowOf(app).nextStartedActivity.action)
        controller.openStockApp()
        val opened = shadowOf(app).nextStartedActivity
        assertNotNull(opened)
        assertEquals(StockFm.MAIN_ACTIVITY, opened.component?.className)
    }
}
