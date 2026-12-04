package io.github.aimindseye.tenseven.media

import android.os.Handler
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.android.fmradio.IAgoldFmService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class StockFmBackendTest {
    /** A stand-in for the stock app's remote service that records what it was asked. */
    private class FakeService(
        var antenna: Boolean = true,
        var powerUpOk: Boolean = true,
        var seekResult: Float = 98.1f,
    ) : IAgoldFmService.Stub() {
        val calls = mutableListOf<String>()

        override fun agEnableFmAudio(enable: Boolean) {
            calls += "audio:$enable"
        }

        override fun agTuneStationAsync(frequency: Float) {
            calls += "tune:$frequency"
        }

        override fun agGetRssi(): Int = RSSI

        override fun agSeekStation(
            frequency: Float,
            isUp: Boolean,
        ): Float {
            calls += "seek:$frequency:$isUp"
            return seekResult
        }

        override fun agPowerUp(frequency: Float): Boolean {
            calls += "up:$frequency"
            return powerUpOk
        }

        override fun agPowerDownAsync() {
            calls += "down"
        }

        override fun agIsAntennaAvailable(): Boolean = antenna
    }

    private var state = FmUiState(available = true, stock = true)
    private val service = FakeService()

    private fun backend(): StockFmBackend {
        val backend =
            StockFmBackend(
                context = ApplicationProvider.getApplicationContext(),
                current = { state },
                publish = { state = it },
                worker = { it.run() },
                main = Handler(Looper.getMainLooper()),
            )
        backend.attach(service)
        return backend
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun stationsConvertToMegahertzAndBack() {
        assertEquals(88.5f, StockFm.toMhz(885), 0f)
        assertEquals(1011, StockFm.toStation(101.1f))
        for (station in FmBridgeProtocol.LOWEST_STATION..FmBridgeProtocol.HIGHEST_STATION) {
            assertEquals(station, StockFm.toStation(StockFm.toMhz(station)))
        }
    }

    @Test
    fun theServiceIsBoundAsTheRemoteBinder() {
        val intent = StockFm.serviceIntent()
        assertEquals(StockFm.PACKAGE, intent.component?.packageName)
        assertEquals(StockFm.SERVICE, intent.component?.className)
        assertTrue(intent.getBooleanExtra(StockFm.EXTRA_IS_REMOTE, false))
    }

    @Test
    fun powerUpTunesTheStationAndUnmutes() {
        val backend = backend()
        backend.powerUp(1011)
        idle()
        assertEquals(listOf("up:101.1", "audio:true"), service.calls)
        assertTrue(state.powered)
        assertEquals(1011, state.station)
        assertTrue(state.antenna)
        backend.disconnect()
    }

    @Test
    fun noAntennaMeansNoPowerUp() {
        service.antenna = false
        val backend = backend()
        backend.powerUp(1011)
        idle()
        assertFalse(state.powered)
        assertFalse(state.antenna)
        assertTrue(service.calls.isEmpty())
        backend.disconnect()
    }

    @Test
    fun aRefusedPowerUpKeepsTheRadioOff() {
        service.powerUpOk = false
        val backend = backend()
        backend.powerUp(1011)
        idle()
        assertFalse(state.powered)
        assertFalse(state.lastOk)
        assertEquals(listOf("up:101.1"), service.calls)
        backend.disconnect()
    }

    @Test
    fun seekTakesTheStationTheTunerLockedOn() {
        val backend = backend()
        backend.powerUp(1011)
        idle()
        service.calls.clear()
        backend.seek(true)
        idle()
        assertEquals(listOf("seek:101.1:true"), service.calls)
        assertEquals(981, state.station)
        assertFalse(state.seeking)
        backend.disconnect()
    }

    @Test
    fun muteAndPowerDownReachTheService() {
        val backend = backend()
        backend.powerUp(1011)
        idle()
        service.calls.clear()
        backend.toggleMute()
        idle()
        assertTrue(state.muted)
        backend.powerDown()
        idle()
        assertEquals(listOf("audio:false", "down"), service.calls)
        assertFalse(state.powered)
        backend.disconnect()
    }

    private companion object {
        const val RSSI = -60
    }
}
