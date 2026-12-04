package io.github.aimindseye.tenseven.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.provider.Settings

/** How the tuner is reached: the SableOS bridge, the stock FM Radio app's remote service, or not at all. */
internal enum class FmMode { Bridge, Stock, None }

/**
 * Drives the FM tuner through the FM bridge in the LineageOS FM Radio app (SableOS framework patch
 * packages/apps/FMRadio 1062). The MediaTek tuner (/dev/fm, libfmjni) is only reachable from that
 * platform-signed app, so Sable Media sends it commands over a Messenger and shows the state it reports.
 *
 * FM_HAL_OR_VENDOR_SERVICE_GATE: without the bridge, [FmUiState.available] is false and the FM mode
 * is not offered.
 */
internal class FmController(
    private val context: Context,
    private val onState: (FmUiState) -> Unit,
) {
    private val handler =
        Handler(Looper.getMainLooper()) { message ->
            if (message.what == FmBridgeProtocol.MSG_STATE) {
                publish(parse(message.data))
                true
            } else {
                false
            }
        }
    private val replyTo = Messenger(handler)
    private var bridge: Messenger? = null
    private var bound = false

    /** A station the person asked for (a Favourites shortcut) before the bridge was bound; played on connect. */
    private var pendingStation: Int? = null

    /** Songs, podcasts and online radio are about to play: the tuner is switched off once the bridge answers. */
    private var pendingPowerDown = false

    private val mode = detect(context)

    var state =
        when (mode) {
            FmMode.Bridge -> FmUiState(available = true)
            FmMode.Stock -> StockFmBackend.initialState()
            FmMode.None -> FmUiState()
        }
        private set

    private val stock: StockFmBackend? =
        if (mode == FmMode.Stock) StockFmBackend(context, { state }, ::publish) else null

    private val connection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName?,
                service: IBinder?,
            ) {
                bridge = service?.let(::Messenger)
                publish(state.copy(connected = bridge != null))
                send(FmBridgeProtocol.MSG_REGISTER)
                if (pendingPowerDown) {
                    pendingPowerDown = false
                    send(FmBridgeProtocol.MSG_POWER_DOWN)
                }
                pendingStation?.let { station ->
                    pendingStation = null
                    // The bridge's state is not known yet; power-up on a running radio retunes to the station.
                    send(FmBridgeProtocol.MSG_POWER_UP, station)
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                bridge = null
                publish(state.copy(connected = false, powered = false, scanning = false, seeking = false))
            }
        }

    /** Binds the bridge; called when the FM screen is first opened. */
    fun connect() {
        stock?.let {
            if (state.available) it.connect()
            return
        }
        if (bound || !state.available) return
        bound = context.bindService(bridgeIntent(), connection, Context.BIND_AUTO_CREATE)
        if (!bound) publish(state.copy(available = false))
    }

    /** Unbinds; the radio keeps playing with its notification until it is switched off. */
    fun disconnect() {
        stock?.let {
            it.disconnect()
            return
        }
        if (!bound) return
        send(FmBridgeProtocol.MSG_UNREGISTER)
        context.unbindService(connection)
        bound = false
        bridge = null
    }

    fun togglePower(favorites: Set<Int>) {
        stock?.let {
            it.togglePower(favorites)
            return
        }
        if (state.powered) {
            send(FmBridgeProtocol.MSG_POWER_DOWN)
        } else {
            val start = state.station.takeIf(FmBand::isValid) ?: FmPresets.ordered(favorites).firstOrNull() ?: 0
            send(FmBridgeProtocol.MSG_POWER_UP, start)
        }
    }

    /**
     * The radio and the player share the audio output, so FM yields when a song, an episode or an online station
     * starts: a radio left on kept the player paused at 0:00. Reaches the radio even when its screen was never opened.
     */
    fun yieldToPlayer() {
        if (!state.available) return
        stock?.let {
            it.yieldToPlayer()
            return
        }
        when {
            bridge == null -> {
                pendingPowerDown = true
                connect()
            }
            state.powered -> send(FmBridgeProtocol.MSG_POWER_DOWN)
        }
    }

    /** Plays [station]: tunes when the radio is on, otherwise powers it up on that station. */
    fun playStation(station: Int) {
        if (!FmBand.isValid(station)) return
        stock?.let {
            it.playStation(station)
            return
        }
        if (bridge == null) {
            pendingStation = station
            connect()
            return
        }
        if (state.powered) send(FmBridgeProtocol.MSG_TUNE, station) else send(FmBridgeProtocol.MSG_POWER_UP, station)
    }

    fun tune(station: Int) {
        stock?.let {
            it.tune(station)
            return
        }
        if (FmBand.isValid(station)) send(FmBridgeProtocol.MSG_TUNE, station)
    }

    fun step(up: Boolean) = tune(FmBand.step(state.station, up))

    fun seek(up: Boolean) {
        if (stock != null) stock.seek(up) else send(FmBridgeProtocol.MSG_SEEK, if (up) 1 else 0)
    }

    /** The stock service cannot scan the band, so there is nothing to do there. */
    fun toggleScan() {
        if (stock == null) send(if (state.scanning) FmBridgeProtocol.MSG_STOP_SCAN else FmBridgeProtocol.MSG_SCAN)
    }

    /** On the stock service the output is not ours to switch: the system's output panel is the way. */
    fun toggleSpeaker() {
        if (stock != null) openOutputPanel() else send(FmBridgeProtocol.MSG_SET_SPEAKER, if (state.speaker) 0 else 1)
    }

    fun toggleMute() {
        if (stock != null) stock.toggleMute() else send(FmBridgeProtocol.MSG_SET_MUTE, if (state.muted) 0 else 1)
    }

    /** Recording stays in the stock FM Radio app, which has it. */
    fun toggleRecording() {
        if (stock == null) {
            send(if (state.recording) FmBridgeProtocol.MSG_RECORD_STOP else FmBridgeProtocol.MSG_RECORD_START)
        }
    }

    /** Opens the stock FM Radio app, for RDS, recording and its speaker switch. */
    fun openStockApp() {
        runCatching { context.startActivity(StockFm.mainActivityIntent()) }
    }

    /** Opens the system sound panel, where the FM audio can be moved to the speaker or another output. */
    fun openOutputPanel() {
        runCatching {
            context.startActivity(Intent(Settings.Panel.ACTION_VOLUME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun send(
        what: Int,
        arg1: Int = 0,
    ) {
        val target = bridge ?: return
        val message = Message.obtain(null, what, arg1, 0)
        message.replyTo = replyTo
        // RemoteException: the FM Radio process died; onServiceDisconnected follows.
        runCatching { target.send(message) }.onFailure {
            bridge = null
            publish(state.copy(connected = false, powered = false))
        }
    }

    private fun publish(next: FmUiState) {
        state = next
        onState(next)
    }

    private fun parse(data: Bundle): FmUiState {
        val stations = data.getIntArray(FmBridgeProtocol.KEY_STATIONS) ?: IntArray(0)
        val names = data.getStringArray(FmBridgeProtocol.KEY_STATION_NAMES) ?: emptyArray()
        return state.copy(
            connected = true,
            powered = data.getBoolean(FmBridgeProtocol.KEY_POWERED, state.powered),
            station = data.getInt(FmBridgeProtocol.KEY_STATION, state.station),
            antenna = data.getBoolean(FmBridgeProtocol.KEY_ANTENNA, state.antenna),
            speaker = data.getBoolean(FmBridgeProtocol.KEY_SPEAKER, state.speaker),
            muted = data.getBoolean(FmBridgeProtocol.KEY_MUTED, state.muted),
            scanning = data.getBoolean(FmBridgeProtocol.KEY_SCANNING, false),
            seeking = data.getBoolean(FmBridgeProtocol.KEY_SEEKING, false),
            deviceOpen = data.getBoolean(FmBridgeProtocol.KEY_DEVICE_OPEN, state.deviceOpen),
            programService = data.getString(FmBridgeProtocol.KEY_PS).orEmpty(),
            radioText = data.getString(FmBridgeProtocol.KEY_RT).orEmpty(),
            stations = stations.mapIndexed { index, station -> FmStation(station, names.getOrNull(index).orEmpty()) },
            lastOk = data.getBoolean(FmBridgeProtocol.KEY_OK, true),
            lastEvent = data.getInt(FmBridgeProtocol.KEY_EVENT, 0),
            recording = data.getBoolean(FmBridgeProtocol.KEY_RECORDING, false),
            recordMs = data.getLong(FmBridgeProtocol.KEY_RECORD_MS, 0L),
            recordFile = data.getString(FmBridgeProtocol.KEY_RECORD_FILE).orEmpty(),
        )
    }

    companion object {
        fun bridgeIntent(): Intent = Intent(FmBridgeProtocol.ACTION_CONTROL).setPackage(FmBridgeProtocol.BRIDGE_PACKAGE)

        /** The SableOS bridge when it is there, else the stock Titan 2 FM Radio app's service, else no FM. */
        fun detect(context: Context): FmMode =
            when {
                isAvailable(context) -> FmMode.Bridge
                StockFm.isBindable(context) -> FmMode.Stock
                else -> FmMode.None
            }

        /** The FM bridge is installed (the SableOS FM Radio app, on devices whose tree builds it). */
        fun isAvailable(context: Context): Boolean {
            val pm = context.packageManager
            val matches =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentServices(bridgeIntent(), PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentServices(bridgeIntent(), 0)
                }
            return matches.isNotEmpty()
        }
    }
}

/** Starred FM stations, kept with the other Sable Media preferences. */
internal class FmPresetStore(
    context: Context,
) {
    private val preferences = context.getSharedPreferences("sable_media", Context.MODE_PRIVATE)

    fun load(): Set<Int> =
        preferences
            .getStringSet(KEY_FAVORITES, emptySet())
            .orEmpty()
            .mapNotNull(String::toIntOrNull)
            .filter(FmBand::isValid)
            .toSet()

    fun save(favorites: Set<Int>) {
        preferences.edit().putStringSet(KEY_FAVORITES, favorites.map(Int::toString).toSet()).apply()
    }

    /** The names the person gave stations, kept as "frequency=name" entries. */
    fun loadNames(): Map<Int, String> =
        preferences
            .getStringSet(KEY_NAMES, emptySet())
            .orEmpty()
            .mapNotNull { entry ->
                val station = entry.substringBefore('=').toIntOrNull() ?: return@mapNotNull null
                val name = entry.substringAfter('=', "").trim()
                (station to name).takeIf { FmBand.isValid(station) && name.isNotEmpty() }
            }.toMap()

    fun saveNames(names: Map<Int, String>) {
        preferences.edit().putStringSet(KEY_NAMES, names.map { (station, name) -> "$station=$name" }.toSet()).apply()
    }

    private companion object {
        const val KEY_FAVORITES = "fm_favorites"
        const val KEY_NAMES = "fm_names"
    }
}
