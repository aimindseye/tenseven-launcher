package io.github.aimindseye.tenseven.compass

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.Surface
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.aimindseye.tenseven.design.CompanionActivity
import io.github.aimindseye.tenseven.design.CompanionTheme

/**
 * TenSeven Compass: the magnetic heading from the phone's rotation sensor. Nothing is stored and nothing goes online.
 * Space or Enter holds the reading; the sensor stops while the app is in the background.
 */
class MainActivity :
    CompanionActivity(),
    SensorEventListener {
    private var reading by mutableStateOf(CompassReading())
    private lateinit var sensors: SensorManager
    private var rotation: Sensor? = null
    private val matrix = FloatArray(MATRIX_SIZE)
    private val remapped = FloatArray(MATRIX_SIZE)
    private val orientation = FloatArray(AXES)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        sensors = getSystemService(SensorManager::class.java)
        rotation = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val saved = getSharedPreferences(PREFS, MODE_PRIVATE).getFloat(KEY_NORTH, 0f)
        reading = CompassModel.withOffset(reading.copy(available = rotation != null), saved)
        setContent {
            CompanionTheme(window = window) {
                CompassScreen(reading, onToggleHold = ::toggleHold)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        rotation?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    override fun onPause() {
        sensors.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(matrix, event.values)
        val (x, y) = axesFor(display.rotation)
        SensorManager.remapCoordinateSystem(matrix, x, y, remapped)
        SensorManager.getOrientation(remapped, orientation)
        val turned = CompassModel.update(reading, orientation[0])
        reading = CompassModel.tiltTo(turned, orientation[1], orientation[2])
    }

    override fun onAccuracyChanged(
        sensor: Sensor,
        accuracy: Int,
    ) {
        reading = reading.copy(accuracy = CompassAccuracy.of(accuracy))
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean =
        when (keyCode) {
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                if (event.repeatCount == 0) {
                    if (reading.calibrating) setNorth(CompassModel.northHere(reading)) else toggleHold()
                }
                true
            }

            KeyEvent.KEYCODE_J, KeyEvent.KEYCODE_DPAD_LEFT -> nudge(-1f)

            KeyEvent.KEYCODE_K, KeyEvent.KEYCODE_DPAD_RIGHT -> nudge(1f)

            KeyEvent.KEYCODE_R -> {
                if (reading.calibrating) setNorth(CompassModel.resetNorth(reading))
                reading.calibrating
            }

            KeyEvent.KEYCODE_T -> {
                if (event.repeatCount == 0) toggleTrueNorth()
                true
            }

            KeyEvent.KEYCODE_H -> {
                if (event.repeatCount == 0) toggleHold()
                true
            }

            KeyEvent.KEYCODE_C -> {
                if (event.repeatCount == 0) reading = reading.copy(calibrating = !reading.calibrating)
                true
            }

            else -> {
                super.onKeyDown(keyCode, event)
            }
        }

    /** J and K move north a degree while calibrating; otherwise the keys are not ours. */
    private fun nudge(degrees: Float): Boolean {
        if (reading.calibrating) setNorth(CompassModel.nudgeNorth(reading, degrees))
        return reading.calibrating
    }

    private fun setNorth(next: CompassReading) {
        reading = next
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putFloat(KEY_NORTH, next.northOffset).apply()
    }

    /** T: needs the coarse location permission the first time; the declination comes from the last known location. */
    private fun toggleTrueNorth() {
        if (!reading.trueNorth && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), REQUEST_LOCATION)
            return
        }
        reading = CompassModel.toggleTrueNorth(reading, if (reading.trueNorth) null else declination())
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_LOCATION && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) toggleTrueNorth()
        if (requestCode == REQUEST_LOCATION && grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED) {
            reading = reading.copy(needsLocation = true)
        }
    }

    /** Degrees east of magnetic north at the phone's last known place; null when there is none. */
    @SuppressLint("MissingPermission") // Only called once the permission is granted.
    private fun declination(): Float? {
        val manager = getSystemService(LocationManager::class.java) ?: return null
        val place =
            listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
                .firstNotNullOfOrNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
                ?: return null
        return GeomagneticField(place.latitude.toFloat(), place.longitude.toFloat(), place.altitude.toFloat(), System.currentTimeMillis())
            .declination
    }

    private fun toggleHold() {
        reading = reading.copy(held = !reading.held)
    }

    private fun axesFor(rotation: Int): Pair<Int, Int> =
        when (rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }

    private companion object {
        const val REQUEST_LOCATION = 41
        const val PREFS = "compass"
        const val KEY_NORTH = "north_offset"
        const val MATRIX_SIZE = 9
        const val AXES = 3
    }
}
