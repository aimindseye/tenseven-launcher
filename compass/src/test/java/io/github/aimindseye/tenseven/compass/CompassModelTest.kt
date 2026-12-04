package io.github.aimindseye.tenseven.compass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompassModelTest {
    @Test
    fun anglesWrapIntoOneTurn() {
        assertEquals(10f, CompassModel.normalize(370f), 0.001f)
        assertEquals(350f, CompassModel.normalize(-10f), 0.001f)
        assertEquals(90f, CompassModel.fromAzimuth((Math.PI / 2).toFloat()), 0.01f)
        assertEquals(270f, CompassModel.fromAzimuth((-Math.PI / 2).toFloat()), 0.01f)
        assertEquals(0, CompassModel.wholeDegrees(359.6f))
        assertEquals(273, CompassModel.wholeDegrees(272.6f))
    }

    @Test
    fun headingsNameSixteenPoints() {
        assertEquals("N", CompassModel.direction(0f))
        assertEquals("N", CompassModel.direction(355f))
        assertEquals("NNE", CompassModel.direction(22.5f))
        assertEquals("E", CompassModel.direction(90f))
        assertEquals("SW", CompassModel.direction(225f))
        assertEquals("WNW", CompassModel.direction(292f))
        assertEquals("273° W", CompassReading(heading = 273f).text)
    }

    @Test
    fun spokenTextNamesTheDirection() {
        assertEquals("0 degrees, north", CompassModel.spoken(0f))
        assertEquals("45 degrees, north-east", CompassModel.spoken(45f))
        assertEquals("293 degrees, west north-west", CompassModel.spoken(293f))
    }

    @Test
    fun smoothingTakesTheShortWayRoundNorth() {
        assertEquals(2f, CompassModel.smooth(350f, 10f, 0.6f), 0.01f)
        assertEquals(358f, CompassModel.smooth(10f, 350f, 0.6f), 0.01f)
        assertEquals(50f, CompassModel.smooth(0f, 100f, 0.5f), 0.01f)
        assertEquals(10f, CompassModel.smooth(10f, 200f, 0f), 0.01f)
    }

    @Test
    fun heldReadingStaysStill() {
        val moving = CompassReading(heading = 0f)
        assertTrue(CompassModel.update(moving, (Math.PI / 2).toFloat()).heading > 0f)
        val held = moving.copy(held = true)
        assertEquals(held, CompassModel.update(held, (Math.PI / 2).toFloat()))
    }

    @Test
    fun accuracyAsksForCalibrationWhenLow() {
        assertEquals(CompassAccuracy.Unreliable, CompassAccuracy.of(0))
        assertEquals(CompassAccuracy.High, CompassAccuracy.of(3))
        assertEquals(CompassAccuracy.Unreliable, CompassAccuracy.of(-5))
        assertEquals(CompassAccuracy.High, CompassAccuracy.of(9))
        assertTrue(CompassAccuracy.Low.needsCalibration)
        assertFalse(CompassAccuracy.Medium.needsCalibration)
    }

    @Test
    fun pointsAreWrittenOut() {
        assertEquals("North", CompassModel.directionName(0f))
        assertEquals("Southeast", CompassModel.directionName(130f))
        assertEquals("South-southwest", CompassModel.directionName(202f))
        assertEquals("West-northwest", CompassModel.directionName(292f))
    }
}
