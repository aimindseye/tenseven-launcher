package io.github.aimindseye.tenseven.compass

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
        reading = reading.copy(available = rotation != null)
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
        reading = CompassModel.update(reading, orientation[0])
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
                if (event.repeatCount == 0) toggleHold()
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
        const val MATRIX_SIZE = 9
        const val AXES = 3
    }
}
