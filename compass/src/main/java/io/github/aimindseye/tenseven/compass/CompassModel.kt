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
    /** The sensor's own heading before the north setting is applied. */
    val raw: Float = heading,
    /** Degrees the person set north to differ from the sensor's: shown heading = raw less this. */
    val northOffset: Float = 0f,
    /** T: the heading is from true north, the magnetic one turned by [declination]. */
    val trueNorth: Boolean = false,
    /** Degrees true north is east of magnetic north where the phone is; 0 until a location is known. */
    val declination: Float = 0f,
    /** T was pressed but the phone has no location to work the declination out from. */
    val needsLocation: Boolean = false,
    /** How much the dial is squashed from above: 1 flat on a table, [CompassModel.MIN_TILT] held upright. */
    val tilt: Float = CompassModel.DEFAULT_TILT,
    /** Degrees the dial leans sideways with the phone's roll. */
    val lean: Float = 0f,
) {
    val degrees: Int get() = CompassModel.wholeDegrees(heading)
    val direction: String get() = CompassModel.direction(heading)
    val text: String get() = "$degrees° $direction"

    /** The north setting for the screen: "0°", "+12°" or "-12°". */
    val offsetText: String
        get() {
            val turn = CompassModel.wholeDegrees(northOffset).let { if (it > HALF_DEGREES) it - FULL_DEGREES else it }
            return if (turn > 0) "+$turn°" else "$turn°"
        }

    /** "Southeast", "North-northwest": the point written out under the big degrees. */
    val directionName: String get() = CompassModel.directionName(heading)
}

private const val HALF_DEGREES = 180
private const val FULL_DEGREES = 360

object CompassModel {
    private const val FULL_TURN = 360f
    private const val HALF_TURN = 180f
    private const val POINTS = 16
    private const val SMOOTHING = 0.2f
    private const val TILT_SMOOTHING = 0.15f
    private const val MAX_LEAN = 35f
    const val MIN_TILT = 0.35f
    const val DEFAULT_TILT = 0.5f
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
    ): CompassReading {
        if (reading.held) return reading
        val raw = smooth(reading.raw, fromAzimuth(azimuthRadians))
        return CompassModel.shown(reading.copy(raw = raw))
    }

    /**
     * The dial follows how the phone is held: round when it lies flat, squashed toward [MIN_TILT] when it
     * stands upright, and leaning with the roll. [pitchRadians] and [rollRadians] are SensorManager's.
     */
    fun tiltTo(
        reading: CompassReading,
        pitchRadians: Float,
        rollRadians: Float,
    ): CompassReading {
        val flatness = kotlin.math.abs(kotlin.math.cos(pitchRadians) * kotlin.math.cos(rollRadians))
        val target = flatness.coerceIn(MIN_TILT, 1f)
        val lean = Math.toDegrees(rollRadians.toDouble()).toFloat().coerceIn(-MAX_LEAN, MAX_LEAN)
        return reading.copy(
            tilt = reading.tilt + (target - reading.tilt) * TILT_SMOOTHING,
            lean = reading.lean + (-lean - reading.lean) * TILT_SMOOTHING,
        )
    }

    /** Calibrate north: the way the phone points now becomes north (offset = the sensor's heading). */
    fun northHere(reading: CompassReading): CompassReading = withOffset(reading, reading.raw + trueShift(reading))

    /** Moves north by [degrees], for fine adjustment. */
    fun nudgeNorth(
        reading: CompassReading,
        degrees: Float,
    ): CompassReading = withOffset(reading, reading.northOffset + degrees)

    fun resetNorth(reading: CompassReading): CompassReading = withOffset(reading, 0f)

    fun withOffset(
        reading: CompassReading,
        offset: Float,
    ): CompassReading {
        return shown(reading.copy(northOffset = normalize(offset)))
    }

    /** What true north adds to the magnetic heading: the declination, or nothing when the reading is magnetic. */
    private fun trueShift(reading: CompassReading): Float = if (reading.trueNorth) reading.declination else 0f

    /** The heading to show: the sensor's, less the north the person set, turned to true north if asked. */
    fun shown(reading: CompassReading): CompassReading =
        reading.copy(heading = normalize(reading.raw - reading.northOffset + trueShift(reading)))

    /** T: true north from [declination] (null: no location), or back to magnetic north. */
    fun toggleTrueNorth(
        reading: CompassReading,
        declination: Float?,
    ): CompassReading =
        when {
            reading.trueNorth -> shown(reading.copy(trueNorth = false, needsLocation = false))
            declination == null -> reading.copy(needsLocation = true)
            else -> shown(reading.copy(trueNorth = true, declination = declination, needsLocation = false))
        }
}
