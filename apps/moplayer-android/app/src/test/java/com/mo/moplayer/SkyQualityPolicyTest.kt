package com.mo.moplayer

import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.ui.living.sky.SkyQuality
import com.mo.moplayer.ui.living.sky.SkyQualityPolicy
import com.mo.moplayer.util.DevicePerformance.Tier
import org.junit.Assert.assertEquals
import org.junit.Test

/** One rule for how much the living sky moves on Home, Login and in setup. */
class SkyQualityPolicyTest {

    private fun resolve(configured: Int, tier: Tier, motion: Boolean = true, living: Boolean = true) =
        SkyQualityPolicy.resolve(configured, tier, motionAllowed = motion, livingMode = living)

    @Test
    fun lowTierTvsGetACalmCachedSkyByDefault() {
        // A 2 GB ARMv7 TV redrew the full-screen sky continuously, competing with the remote.
        assertEquals(SkyQuality.STATIC, resolve(WeatherService.EFFECT_QUALITY_AUTO, Tier.LOW))
    }

    @Test
    fun automaticQualityFollowsTheDeviceTier() {
        assertEquals(SkyQuality.MEDIUM, resolve(WeatherService.EFFECT_QUALITY_AUTO, Tier.MEDIUM))
        assertEquals(SkyQuality.HIGH, resolve(WeatherService.EFFECT_QUALITY_AUTO, Tier.HIGH))
    }

    @Test
    fun anExplicitChoiceIsRespectedOnEveryTier() {
        assertEquals(SkyQuality.LOW, resolve(WeatherService.EFFECT_QUALITY_LOW, Tier.LOW))
        assertEquals(SkyQuality.MEDIUM, resolve(WeatherService.EFFECT_QUALITY_MEDIUM, Tier.LOW))
        assertEquals(SkyQuality.HIGH, resolve(WeatherService.EFFECT_QUALITY_HIGH, Tier.MEDIUM))
    }

    @Test
    fun motionOffOrACalmModeAlwaysStaysStill() {
        assertEquals(SkyQuality.STATIC, resolve(WeatherService.EFFECT_QUALITY_HIGH, Tier.HIGH, motion = false))
        assertEquals(SkyQuality.STATIC, resolve(WeatherService.EFFECT_QUALITY_HIGH, Tier.HIGH, living = false))
    }
}
