package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherTextSizeTest {
    @Test fun boundedPresetsAndFallback() {
        assertEquals(LauncherTextSize.Default, LauncherTextSize.decode("unexpected"))
        assertEquals(LauncherTextSize.Large, LauncherTextSize.decode("Large"))
        // Default reads a little larger than Android's own text; Small is never below it.
        assertTrue(LauncherTextSize.Small.multiplier >= 1f)
        assertTrue(LauncherTextSize.Default.multiplier > LauncherTextSize.Small.multiplier)
        assertTrue(LauncherTextSize.Large.multiplier > LauncherTextSize.Default.multiplier)
        assertTrue(LauncherTextSize.Large.multiplier <= 1.3f)
    }

    @Test fun weatherCodeConditions() {
        assertEquals("Clear", HomeWeatherCodes.description(0))
        assertEquals("Rain", HomeWeatherCodes.description(61))
        assertEquals("Weather", HomeWeatherCodes.description(999))
    }
}
