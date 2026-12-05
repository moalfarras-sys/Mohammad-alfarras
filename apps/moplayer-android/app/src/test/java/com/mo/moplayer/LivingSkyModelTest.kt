package com.mo.moplayer

import com.mo.moplayer.data.weather.WeatherService.WeatherCategory
import com.mo.moplayer.ui.living.sky.SkyConditions
import com.mo.moplayer.ui.living.sky.SkyMath
import com.mo.moplayer.ui.living.sky.SkyPalette
import com.mo.moplayer.ui.living.sky.SkyRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LivingSkyModelTest {
    private val hour = 3_600_000L
    // 2026-06-21 00:00 UTC
    private val midnight = 1_781_913_600_000L
    private val rise = midnight + 5 * hour
    private val set = midnight + 21 * hour

    private fun at(time: Long, category: WeatherCategory = WeatherCategory.CLEAR, cloud: Int = -1, isDay: Boolean = time in rise..set) =
        SkyConditions(category = category, isDay = isDay, nowMs = time, sunriseMs = rise, sunsetMs = set, timeZoneId = "UTC", cloud = cloud)

    @Test fun sunHeightFollowsRealSunriseAndSunset() {
        assertEquals(1f, SkyMath.sunHeight(at(midnight + 13 * hour)), 0.01f)
        assertTrue(SkyMath.sunHeight(at(rise + 60_000)) in 0f..0.05f)
        assertTrue(SkyMath.sunHeight(at(set + 20 * 60_000)) < 0f)
        assertTrue(SkyMath.sunHeight(at(midnight + hour)) < -0.6f)
    }

    @Test fun providerTimesFromAnotherDayAreShiftedToToday() {
        val nextDay = at(midnight + 37 * hour) // 13:00 the following day
        assertEquals(1f, SkyMath.sunHeight(nextDay), 0.02f)
    }

    @Test fun moonPhaseMatchesAKnownFullMoon() {
        // Full moon on 2026-12-24 01:28 UTC.
        val phase = SkyMath.moonPhase(1_798_075_680_000L)
        assertEquals(0.5f, phase, 0.03f)
        assertTrue(SkyMath.moonIllumination(phase) > 0.97f)
    }

    @Test fun sunsetSkyIsWarmAndNoonSkyIsBlue() {
        val sunset = SkyPalette.resolve(at(set - 5 * 60_000))
        val red = (sunset.horizon shr 16) and 0xFF
        val blue = sunset.horizon and 0xFF
        assertTrue("sunset horizon should be warm", red > blue + 60)

        val noon = SkyPalette.resolve(at(midnight + 13 * hour))
        assertTrue("noon zenith should be blue", (noon.zenith and 0xFF) > ((noon.zenith shr 16) and 0xFF) + 80)
    }

    @Test fun stormDarkensTheSameMoment() {
        val clear = SkyPalette.resolve(at(midnight + 13 * hour))
        val storm = SkyPalette.resolve(at(midnight + 13 * hour, WeatherCategory.STORMY))
        fun luma(c: Int) = ((c shr 16) and 0xFF) * 0.3f + ((c shr 8) and 0xFF) * 0.59f + (c and 0xFF) * 0.11f
        assertTrue(luma(storm.mid) < luma(clear.mid) - 40)
    }

    @Test fun recipesDescribeTheWeather() {
        val rain = SkyRecipe.from(at(midnight + 13 * hour, WeatherCategory.RAINY))
        assertTrue(rain.rain > 0.3f && rain.glassDrops > 0.5f && rain.snow == 0f)
        val snow = SkyRecipe.from(at(midnight + 13 * hour, WeatherCategory.SNOWY))
        assertTrue(snow.snow > 0.3f && snow.rain == 0f)
        val night = SkyRecipe.from(at(midnight + hour))
        assertTrue(night.starVisibility > 0.8f && night.sunVisibility == 0f)
        val overcastNight = SkyRecipe.from(at(midnight + hour, WeatherCategory.CLOUDY, cloud = 100))
        assertTrue(overcastNight.starVisibility < 0.1f)
        val partly = SkyRecipe.from(at(midnight + 13 * hour, WeatherCategory.CLEAR, cloud = 40))
        assertTrue(partly.cloudCover in 0.2f..0.5f && partly.sunRays > 0.4f)
    }

    @Test fun westerlyWindBlowsRightAndEasterlyLeft() {
        val west = SkyRecipe.from(at(midnight + 13 * hour).copy(windKph = 30.0, windDegree = 270))
        val east = SkyRecipe.from(at(midnight + 13 * hour).copy(windKph = 30.0, windDegree = 90))
        assertTrue(west.wind > 0.5f)
        assertTrue(east.wind < -0.5f)
    }
}
