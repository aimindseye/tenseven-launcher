package io.github.aimindseye.tenseven.media

import android.os.DeadObjectException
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
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class StockFmBackendTest {
    /** A stand-in for the stock app's remote service that records what it was asked. */
    private class FakeService(
        var antenna: Boolean = true,
        var powerUpOk: Boolean = true,
        var seekResult: Float = 98.1f,
        var failWith: Exception? = null,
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

        override fun agIsAntennaAvailable(): Boolean {
            failWith?.let { throw it }
            return antenna
        }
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

    @Test
    fun theSignalIsPolledWhileTheRadioIsOn() {
        val backend = backend()
        backend.powerUp(1011)
        idle()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(StockFm.RSSI_POLL_MS + 1))
        assertEquals(RSSI, state.rssi)
        backend.powerDown()
        idle()
        assertEquals(0, state.rssi)
        backend.disconnect()
    }

    @Test
    fun tuneAndPlayStationRetuneARunningRadio() {
        val backend = backend()
        backend.tune(0)
        backend.playStation(0)
        idle()
        assertTrue(service.calls.isEmpty())
        backend.playStation(921)
        idle()
        assertEquals(listOf("up:92.1", "audio:true"), service.calls)
        backend.playStation(931)
        backend.tune(941)
        idle()
        assertEquals(listOf("up:92.1", "audio:true", "tune:93.1", "tune:94.1"), service.calls)
        assertEquals(941, state.station)
        backend.disconnect()
    }

    @Test
    fun togglePowerStartsOnTheFirstPresetAndStopsAgain() {
        val backend = backend()
        backend.togglePower(setOf(1043, 887))
        idle()
        assertEquals("up:88.7", service.calls.first())
        backend.togglePower(emptySet())
        idle()
        assertFalse(state.powered)
        backend.togglePower(emptySet())
        idle()
        assertEquals(StockFm.toStation(StockFm.toMhz(887)), state.station)
        backend.disconnect()
    }

    @Test
    fun theRadioYieldsToThePlayerEvenFromAFreshScreen() {
        val backend = backend()
        backend.yieldToPlayer()
        idle()
        assertTrue(service.calls.isEmpty())
        backend.powerUp(1011)
        idle()
        backend.yieldToPlayer()
        idle()
        assertFalse(state.powered)
        assertEquals("down", service.calls.last())

        // A fresh screen: the last known state says the radio is on, but there is no connection yet.
        state = StockFmBackend.initialState().copy(powered = true)
        service.calls.clear()
        val fresh = backend()
        fresh.disconnect()
        fresh.attach(null)
        fresh.yieldToPlayer()
        fresh.connection.onServiceConnected(null, service)
        idle()
        assertEquals(listOf("down"), service.calls)
        fresh.disconnect()
    }

    @Test
    fun aStationAskedForBeforeTheServiceIsBoundPlaysOnConnect() {
        val backend = backend()
        backend.connection.onServiceDisconnected(null)
        assertFalse(state.connected)
        backend.powerUp(1011)
        // Robolectric answers the bind on its own with no binder; let that settle before the real one arrives.
        idle()
        backend.connection.onServiceConnected(null, service)
        idle()
        assertTrue(state.connected)
        assertEquals(listOf("up:101.1", "audio:true"), service.calls)
        backend.connection.onBindingDied(null)
        assertFalse(state.powered)
        backend.disconnect()
    }

    @Test
    fun aRefusingServiceMarksFmUnavailable() {
        service.failWith = SecurityException("no")
        val backend = backend()
        backend.powerUp(1011)
        idle()
        assertFalse(state.available)
        assertFalse(state.connected)
        backend.disconnect()
    }

    @Test
    fun aDeadServiceDisconnectsButStaysAvailable() {
        service.failWith = DeadObjectException()
        val backend = backend()
        backend.powerUp(1011)
        idle()
        assertTrue(state.available)
        assertFalse(state.connected)
        service.failWith = IllegalStateException("x")
        val again = backend()
        again.powerUp(1011)
        idle()
        assertFalse(state.connected)
        again.disconnect()
        backend.disconnect()
    }

    @Test
    fun aFreshControllerStartsFromWhatTheRadioWasDoing() {
        val backend = backend()
        backend.powerUp(1011)
        idle()
        backend.toggleMute()
        idle()
        val fresh = StockFmBackend.initialState()
        assertTrue(fresh.stock)
        assertTrue(fresh.powered)
        assertEquals(1011, fresh.station)
        assertTrue(fresh.muted)
        backend.disconnect()
    }

    @Test
    fun connectBindsTheRemoteService() {
        val backend = backend()
        backend.connect()
        backend.disconnect()
        val intent = StockFm.mainActivityIntent()
        assertEquals(StockFm.MAIN_ACTIVITY, intent.component?.className)
    }

    private companion object {
        const val RSSI = -60
    }
}
