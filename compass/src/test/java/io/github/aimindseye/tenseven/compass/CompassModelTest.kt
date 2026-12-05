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
    fun northCanBeCalibratedNudgedAndReset() {
        val facing = CompassReading(heading = 40f, raw = 40f)
        val set = CompassModel.northHere(facing)
        assertEquals(0f, set.heading, 0.001f)
        assertEquals(40f, set.northOffset, 0.001f)
        val turned = CompassModel.update(set.copy(raw = 130f), Math.toRadians(130.0).toFloat())
        assertEquals(90f, turned.heading, 1f)
        assertEquals(41f, CompassModel.nudgeNorth(set, 1f).northOffset, 0.001f)
        assertEquals("+40°", set.offsetText)
        assertEquals("-20°", CompassModel.withOffset(set, 340f).offsetText)
        val reset = CompassModel.resetNorth(set)
        assertEquals(0f, reset.northOffset, 0.001f)
        assertEquals(40f, reset.heading, 0.001f)
    }

    @Test
    fun trueNorthTurnsTheHeadingByTheDeclination() {
        val magnetic = CompassReading(heading = 100f, raw = 100f)
        val east = CompassModel.toggleTrueNorth(magnetic, 12f)
        assertTrue(east.trueNorth)
        assertEquals(112f, east.heading, 0.001f)
        assertEquals(0f, CompassModel.northHere(east).heading, 0.001f)
        val back = CompassModel.toggleTrueNorth(east, null)
        assertFalse(back.trueNorth)
        assertEquals(100f, back.heading, 0.001f)
        val unknown = CompassModel.toggleTrueNorth(magnetic, null)
        assertFalse(unknown.trueNorth)
        assertTrue(unknown.needsLocation)
    }

    @Test
    fun pointsAreWrittenOut() {
        assertEquals("North", CompassModel.directionName(0f))
        assertEquals("Southeast", CompassModel.directionName(130f))
        assertEquals("South-southwest", CompassModel.directionName(202f))
        assertEquals("West-northwest", CompassModel.directionName(292f))
    }

    @Test
    fun theDialFlattensToACircleOnATableAndSquashesWhenUpright() {
        var flat = CompassReading()
        repeat(60) { flat = CompassModel.tiltTo(flat, 0f, 0f) }
        assertEquals(1f, flat.tilt, 0.01f)
        var upright = CompassReading()
        repeat(60) { upright = CompassModel.tiltTo(upright, (-Math.PI / 2).toFloat(), 0f) }
        assertEquals(CompassModel.MIN_TILT, upright.tilt, 0.01f)
    }

    @Test
    fun theDialLeansOppositeTheRollAndStopsAtTheLimit() {
        var rolled = CompassReading()
        repeat(80) { rolled = CompassModel.tiltTo(rolled, 0f, (Math.PI / 3).toFloat()) }
        assertEquals(-35f, rolled.lean, 0.5f)
    }
}
