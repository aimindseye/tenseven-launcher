package io.github.aimindseye.tenseven.platform

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LauncherWeatherCityTest {
    @Test
    fun geocodesAndUsesTheSelectedCityInsteadOfTheFirstMatch() {
        val requests = mutableListOf<String>()
        val client =
            HomeWeatherClient(RuntimeEnvironment.getApplication()) { url ->
                requests += url
                if (url.contains("/search?")) {
                    JSONObject(
                        """{"results":[
                        {"name":"Paris","admin1":"Île-de-France","country":"France","latitude":48.86,"longitude":2.34},
                        {"name":"Paris","admin1":"Texas","country":"United States","latitude":33.66,"longitude":-95.56}
                    ]}""",
                    )
                } else {
                    JSONObject("""{"current":{"temperature_2m":65,"weather_code":2}}""")
                }
            }
        runBlocking {
            assertTrue(client.findCities("x").isEmpty())
            val cities = client.findCities("Paris")
            assertEquals(listOf("Paris, Île-de-France, France", "Paris, Texas, United States"), cities)
            assertEquals(65, client.current(cities.last(), fahrenheit = true)?.temperature)
            assertTrue(requests.last().contains("latitude=33.66&longitude=-95.56"))
        }
    }

    @Test
    fun networkFailureAndMissingResultsLeaveWeatherUnconfigured() {
        val client = HomeWeatherClient(RuntimeEnvironment.getApplication()) { JSONObject() }
        val offline = HomeWeatherClient(RuntimeEnvironment.getApplication()) { error("Offline") }
        runBlocking {
            assertTrue(client.findCities("Paris").isEmpty())
            assertNull(client.current("Paris", fahrenheit = true))
            assertTrue(offline.findCities("Paris").isEmpty())
        }
    }
}
