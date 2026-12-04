package com.moalfarras.moplayer.data.repository

import com.moalfarras.moplayer.data.network.FreeWeatherService
import com.moalfarras.moplayer.data.network.SportsDbService
import com.moalfarras.moplayer.data.network.WebFootballService
import com.moalfarras.moplayer.data.network.WebWeatherService
import com.moalfarras.moplayer.domain.model.AppSettings
import com.moalfarras.moplayer.domain.model.ManualWeatherEffect
import com.moalfarras.moplayer.domain.model.WeatherMode
import com.moalfarras.moplayerpro.BuildConfig
import java.lang.reflect.Proxy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetDistributionTest {
    @Test
    fun productionDistributionEnforcesNetworkBoundaryWithEnabledPreferences() = runTest {
        val probe = ServiceCallProbe()
        // Use the production constructor default, not a test override of the flavor policy.
        val repository = WidgetRepository(
            probe.service(WebWeatherService::class.java),
            probe.service(FreeWeatherService::class.java),
            probe.service(SportsDbService::class.java),
            probe.service(WebFootballService::class.java),
        )
        val liveSettings = AppSettings(showWeatherWidget = true, showFootballWidget = true)
        repository.weather(liveSettings.copy(weatherMode = WeatherMode.AUTO_IP))
        repository.weather(liveSettings.copy(weatherMode = WeatherMode.CITY, weatherCityOverride = "Berlin"))
        repository.football(liveSettings)

        when (BuildConfig.FLAVOR) {
            "play" -> {
                assertFalse(BuildConfig.NETWORK_WIDGET_SERVICES)
                assertEquals("Play must not contact first-party or third-party widget services", 0, probe.calls)
            }
            "sideload" -> {
                assertTrue(BuildConfig.NETWORK_WIDGET_SERVICES)
                assertTrue("Sideload provider behavior must remain available", probe.calls > 0)
            }
            else -> error("Add an explicit widget policy for this distribution")
        }
    }

    @Test
    fun disabledNetworkServicesKeepManualEffectsOfflineAndIgnoreRestoredLiveSettings() = runTest {
        val probe = ServiceCallProbe()
        val repository = WidgetRepository(
            probe.service(WebWeatherService::class.java),
            probe.service(FreeWeatherService::class.java),
            probe.service(SportsDbService::class.java),
            probe.service(WebFootballService::class.java),
            networkServicesEnabled = false,
        )
        val restored = AppSettings(showWeatherWidget = true, showFootballWidget = true)
        for (mode in listOf(WeatherMode.AUTO_IP, WeatherMode.CITY)) {
            val weather = repository.weather(restored.copy(weatherMode = mode, weatherCityOverride = "Dubai"))
            assertFalse(weather.hasRealWeather)
        }
        assertTrue(repository.football(restored).isEmpty())
        val manual = repository.weather(restored.copy(
            weatherMode = WeatherMode.MANUAL,
            manualWeatherEffect = ManualWeatherEffect.STORM,
        ))
        assertTrue(manual.isManual)
        assertFalse(manual.hasRealWeather)
        assertEquals("Thunderstorm", manual.condition)
        assertEquals("Manual effects and enabled/restored live preferences must make zero network calls", 0, probe.calls)
    }
}

/** Count attempted API calls before failing; no Retrofit client or network socket is created. */
private class ServiceCallProbe {
    var calls = 0
        private set

    @Suppress("UNCHECKED_CAST")
    fun <T> service(type: Class<T>): T = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
        if (method.declaringClass == Any::class.java) {
            error("Unexpected Object method on service probe")
        }
        calls++
        error("Widget API disabled in this test fixture")
    } as T
}
