package io.github.aimindseye.tenseven.compass

import kotlin.math.roundToInt

/** How sure Android is of the magnetic reading, from SensorManager's accuracy levels. */
enum class CompassAccuracy(
    val label: String,
    val status: String,
) {
    Unreliable("Unreliable. Move the phone in a figure 8 to calibrate.", "unreliable. Press C to calibrate"),
    Low("Low accuracy. Move the phone in a figure 8 to calibrate.", "low. Press C to calibrate"),
    Medium("Medium accuracy", "medium"),
    High("High accuracy", "high"),
    ;

    val needsCalibration: Boolean get() = this == Unreliable || this == Low

    companion object {
        /** SensorManager.SENSOR_STATUS_* values: 0 unreliable to 3 high. */
        fun of(status: Int): CompassAccuracy = entries.getOrElse(status.coerceIn(0, entries.lastIndex)) { Unreliable }
    }
}

/** What the screen shows. */
data class CompassReading(
    /** Degrees clockwise from magnetic north, 0 until 360. */
    val heading: Float = 0f,
    val accuracy: CompassAccuracy = CompassAccuracy.Medium,
    /** False when the phone has no compass sensor. */
    val available: Boolean = true,
    /** Held: the reading stays still until released. */
    val held: Boolean = false,
    /** C was pressed: the screen shows how to calibrate until it is pressed again. */
    val calibrating: Boolean = false,
) {
    val degrees: Int get() = CompassModel.wholeDegrees(heading)
    val direction: String get() = CompassModel.direction(heading)
    val text: String get() = "$degrees° $direction"

    /** "Southeast", "North-northwest": the point written out under the big degrees. */
    val directionName: String get() = CompassModel.directionName(heading)
}

object CompassModel {
    private const val FULL_TURN = 360f
    private const val HALF_TURN = 180f
    private const val POINTS = 16
    private const val SMOOTHING = 0.2f
    private val NAMES =
        listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
    private val SPOKEN =
        mapOf(
            "N" to "north",
            "E" to "east",
            "S" to "south",
            "W" to "west",
        )

    /** Any angle in degrees, as 0 until 360. */
    fun normalize(degrees: Float): Float = ((degrees % FULL_TURN) + FULL_TURN) % FULL_TURN

    /** The heading from the sensor's azimuth in radians (-π to π). */
    fun fromAzimuth(radians: Float): Float = normalize(Math.toDegrees(radians.toDouble()).toFloat())

    /** Whole degrees for display; 359.6 shows as 0, never 360. */
    fun wholeDegrees(heading: Float): Int = normalize(heading).roundToInt() % FULL_TURN.toInt()

    /** One of the 16 compass points: N, NNE, NE and so on. */
    fun direction(heading: Float): String {
        val step = FULL_TURN / POINTS
        return NAMES[((normalize(heading) + step / 2) / step).toInt() % POINTS]
    }

    /** The compass point written out, such as "Southeast" or "West-northwest". */
    fun directionName(heading: Float): String {
        val words = direction(heading).map { SPOKEN.getValue(it.toString()) }
        val joined =
            when (words.size) {
                1 -> words[0]
                2 -> words.joinToString("")
                else -> "${words[0]}-${words[1]}${words[2]}"
            }
        return joined.replaceFirstChar { it.uppercase() }
    }

    /** "273 degrees, west" style text for TalkBack. */
    fun spoken(heading: Float): String {
        val point = direction(heading)
        val words = point.map { SPOKEN.getValue(it.toString()) }
        val name = if (words.size == 3) "${words[0]} ${words[1]}-${words[2]}" else words.joinToString("-")
        return "${wholeDegrees(heading)} degrees, $name"
    }

    /** Moves part of the way to the new heading along the shorter arc, so the dial does not jump at north. */
    fun smooth(
        previous: Float,
        next: Float,
        factor: Float = SMOOTHING,
    ): Float {
        var delta = normalize(next) - normalize(previous)
        if (delta > HALF_TURN) delta -= FULL_TURN
        if (delta < -HALF_TURN) delta += FULL_TURN
        return normalize(previous + delta * factor)
    }

    /** The heading after a new sensor value: a held reading does not move. */
    fun update(
        reading: CompassReading,
        azimuthRadians: Float,
    ): CompassReading = if (reading.held) reading else reading.copy(heading = smooth(reading.heading, fromAzimuth(azimuthRadians)))
}
