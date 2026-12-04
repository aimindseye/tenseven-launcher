package io.github.aimindseye.tenseven.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.DeadObjectException
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.android.fmradio.IAgoldFmService
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/** Where the stock Titan 2 FM Radio app (AguiFMRadio) exposes its remote service, and how stations map to MHz. */
internal object StockFm {
    const val PACKAGE = "com.android.fmradio"
    const val SERVICE = "com.android.fmradio.FmService"
    const val MAIN_ACTIVITY = "com.android.fmradio.FmMainActivity"

    /** Makes FmService.onBind() return the IAgoldFmService binder instead of the app's own in-process one. */
    const val EXTRA_IS_REMOTE = "IS_REMOTE"

    const val RSSI_POLL_MS = 2000L
    private const val STATIONS_PER_MHZ = 10f

    /** Stations are 100 kHz units here, the service takes MHz: 875 is 87.5f. */
    fun toMhz(station: Int): Float = station / STATIONS_PER_MHZ

    fun toStation(mhz: Float): Int = Math.round(mhz * STATIONS_PER_MHZ)

    fun serviceIntent(): Intent =
        Intent().setComponent(ComponentName(PACKAGE, SERVICE)).putExtra(EXTRA_IS_REMOTE, true)

    fun mainActivityIntent(): Intent =
        Intent(Intent.ACTION_MAIN)
            .setComponent(ComponentName(PACKAGE, MAIN_ACTIVITY))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** The stock app is installed and its service can be bound by other apps. */
    fun isBindable(context: Context): Boolean =
        runCatching {
            context.packageManager.getServiceInfo(ComponentName(PACKAGE, SERVICE), 0).exported
        }.getOrDefault(false)
}

/**
 * Drives the tuner through the remote IAgoldFmService of the stock Titan 2 FM Radio app, with no root and no ROM
 * patch. The service only offers power, tune, seek, mute, signal strength and antenna: recording, the speaker
 * switch and RDS stay inside the stock app (see [FmUiState.stock]). It cannot report whether the radio is on, so
 * the last known state is kept for the process and a reconnect (screen rotation) starts from it.
 *
 * [current] and [publish] are called on the main thread only; blocking binder calls run on [worker].
 */
internal class StockFmBackend(
    private val context: Context,
    private val current: () -> FmUiState,
    private val publish: (FmUiState) -> Unit,
    private val worker: Executor = Executors.newSingleThreadExecutor(),
    private val main: Handler = Handler(Looper.getMainLooper()),
) {
    @Volatile private var service: IAgoldFmService? = null
    private var bound = false
    private var pendingStation: Int? = null
    private var pendingPowerDown = false

    private val poll = Runnable { pollSignal() }

    internal val connection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName?,
                binder: IBinder?,
            ) {
                attach(binder?.let { IAgoldFmService.Stub.asInterface(it) })
            }

            override fun onServiceDisconnected(name: ComponentName?) = detach()

            override fun onBindingDied(name: ComponentName?) = detach()
        }

    /** Binds the stock service; called when the FM screen is first opened. */
    fun connect() {
        if (bound) return
        // A started service keeps the radio playing after this screen unbinds, like the stock app does.
        runCatching { context.startService(StockFm.serviceIntent()) }
        bound = context.bindService(StockFm.serviceIntent(), connection, Context.BIND_AUTO_CREATE)
        if (!bound) emit(current().copy(available = false))
    }

    /** Unbinds; the radio keeps playing until it is switched off. */
    fun disconnect() {
        main.removeCallbacks(poll)
        if (!bound) return
        runCatching { context.unbindService(connection) }
        bound = false
        service = null
    }

    /** Called once the binder is there (also by tests). */
    fun attach(binder: IAgoldFmService?) {
        service = binder
        emit(current().copy(connected = binder != null, stock = true, deviceOpen = binder != null))
        if (binder == null) return
        if (pendingPowerDown) {
            pendingPowerDown = false
            powerDown()
        }
        pendingStation?.let {
            pendingStation = null
            powerUp(it)
        }
        if (current().powered) schedulePoll()
    }

    private fun detach() {
        service = null
        main.removeCallbacks(poll)
        emit(current().copy(connected = false, powered = false, seeking = false))
    }

    fun togglePower(favorites: Set<Int>) {
        if (current().powered) {
            powerDown()
        } else {
            powerUp(FmPresets.ordered(favorites).firstOrNull() ?: 0)
        }
    }

    /** Powers up on [station], or on the last station (or the band's start) when it is not a valid one. */
    fun powerUp(station: Int) {
        val target =
            station.takeIf(FmBand::isValid)
                ?: current().station.takeIf(FmBand::isValid)
                ?: FmBridgeProtocol.LOWEST_STATION
        if (service == null) {
            pendingStation = target
            connect()
            return
        }
        call { svc ->
            if (!svc.agIsAntennaAvailable()) {
                post { copy(antenna = false, powered = false) }
                return@call
            }
            val ok = svc.agPowerUp(StockFm.toMhz(target))
            if (ok) svc.agEnableFmAudio(true)
            post {
                copy(
                    antenna = true,
                    powered = ok,
                    muted = false,
                    lastOk = ok,
                    station = if (ok) target else this.station,
                )
            }
            if (ok) main.post { schedulePoll() }
        }
    }

    fun powerDown() {
        main.removeCallbacks(poll)
        call { svc ->
            svc.agPowerDownAsync()
            post { copy(powered = false, muted = false, seeking = false, rssi = 0) }
        }
    }

    /** Songs, podcasts and online radio are about to play: switch the tuner off, even from a fresh screen. */
    fun yieldToPlayer() {
        if (!current().powered) return
        if (service == null) {
            pendingPowerDown = true
            connect()
        } else {
            powerDown()
        }
    }

    /** Plays [station]: tunes when the radio is on, otherwise powers it up on that station. */
    fun playStation(station: Int) {
        if (!FmBand.isValid(station)) return
        if (current().powered) tune(station) else powerUp(station)
    }

    fun tune(station: Int) {
        if (!FmBand.isValid(station)) return
        call { svc ->
            svc.agTuneStationAsync(StockFm.toMhz(station))
            post { copy(station = station) }
        }
    }

    fun seek(up: Boolean) {
        val from = current().station.takeIf(FmBand::isValid) ?: FmBridgeProtocol.LOWEST_STATION
        emit(current().copy(seeking = true))
        call { svc ->
            val found = StockFm.toStation(svc.agSeekStation(StockFm.toMhz(from), up))
            post { copy(station = found.takeIf(FmBand::isValid) ?: this.station, seeking = false) }
        }
    }

    fun toggleMute() {
        if (!current().powered) return
        val mute = !current().muted
        call { svc ->
            svc.agEnableFmAudio(!mute)
            post { copy(muted = mute) }
        }
    }

    private fun pollSignal() {
        if (!current().powered) return
        call { svc ->
            val rssi = svc.agGetRssi()
            val antenna = svc.agIsAntennaAvailable()
            post { copy(rssi = rssi, antenna = antenna) }
            main.post { schedulePoll() }
        }
    }

    private fun schedulePoll() {
        main.removeCallbacks(poll)
        main.postDelayed(poll, StockFm.RSSI_POLL_MS)
    }

    /** Runs a blocking binder call off the main thread; a dead or refusing service marks FM unavailable. */
    private fun call(block: (IAgoldFmService) -> Unit) {
        val svc = service ?: return
        worker.execute {
            try {
                block(svc)
            } catch (e: SecurityException) {
                fail(e)
            } catch (e: DeadObjectException) {
                fail(e)
            } catch (e: IllegalStateException) {
                fail(e)
            }
        }
    }

    private fun fail(error: Exception) {
        main.post {
            service = null
            emit(
                current().copy(
                    available = error !is SecurityException,
                    connected = false,
                    powered = false,
                    seeking = false,
                ),
            )
        }
    }

    private fun post(change: FmUiState.() -> FmUiState) {
        main.post { emit(current().change()) }
    }

    private fun emit(next: FmUiState) {
        remembered = next.takeIf { it.stock }?.let { Remembered(it.powered, it.station, it.muted) } ?: remembered
        publish(next)
    }

    /** What the radio was last doing in this process, for a screen that reconnects while it plays. */
    private data class Remembered(
        val powered: Boolean,
        val station: Int,
        val muted: Boolean,
    )

    companion object {
        @Volatile private var remembered: Remembered? = null

        /** A new [FmUiState] for a freshly created controller, carrying what the radio was last doing. */
        fun initialState(): FmUiState {
            val last = remembered
            return FmUiState(
                available = true,
                stock = true,
                powered = last?.powered ?: false,
                station = last?.station ?: 0,
                muted = last?.muted ?: false,
            )
        }
    }
}
