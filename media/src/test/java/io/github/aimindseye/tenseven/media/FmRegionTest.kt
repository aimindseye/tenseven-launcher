package io.github.aimindseye.tenseven.media

import android.Manifest
import android.location.Location
import android.location.LocationManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class FmRegionTest {
    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun withoutLocationThePlaceIsTheCountry() {
        assertEquals("", FmRegion.state(app))
        val country = FmRegion.country(app)
        val expected = if (country.isEmpty()) "" else Locale.Builder().setRegion(country).build().displayCountry
        assertEquals(expected, FmRegion.place(app))
    }

    @Test
    fun withLocationButNoAddressThePlaceIsTheCountry() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        val manager = app.getSystemService(LocationManager::class.java)
        shadowOf(manager).setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        val here = Location(LocationManager.NETWORK_PROVIDER).apply {
            latitude = 40.7
            longitude = -74.2
            time = 1L
        }
        shadowOf(manager).setLastKnownLocation(LocationManager.NETWORK_PROVIDER, here)
        // Robolectric's geocoder knows no addresses: the state is unknown and the place falls back to the country.
        assertEquals("", FmRegion.state(app))
        val country = FmRegion.country(app)
        val expected = if (country.isEmpty()) "" else Locale.Builder().setRegion(country).build().displayCountry
        assertEquals(expected, FmRegion.place(app))
    }
}
