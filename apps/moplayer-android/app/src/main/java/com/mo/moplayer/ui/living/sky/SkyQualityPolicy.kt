package com.mo.moplayer.ui.living.sky

import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.util.DevicePerformance

/**
 * How much the living sky may move. Home, Login and the setup preview use this one rule.
 *
 * Low-tier TVs (2 GB ARMv7 boxes) get a still, cached sky unless the viewer explicitly picks an
 * effects level: an animated full-screen sky redrew constantly at ~20 fps there and competed
 * with remote navigation and poster decoding ("the app is very slow").
 */
object SkyQualityPolicy {
    fun resolve(
        configuredQuality: Int,
        tier: DevicePerformance.Tier,
        motionAllowed: Boolean,
        livingMode: Boolean,
    ): SkyQuality {
        if (!motionAllowed || !livingMode) return SkyQuality.STATIC
        return when (configuredQuality) {
            WeatherService.EFFECT_QUALITY_LOW -> SkyQuality.LOW
            WeatherService.EFFECT_QUALITY_MEDIUM -> SkyQuality.MEDIUM
            WeatherService.EFFECT_QUALITY_HIGH -> SkyQuality.HIGH
            WeatherService.EFFECT_QUALITY_OFF -> SkyQuality.STATIC
            else -> when (tier) { // AUTO
                DevicePerformance.Tier.LOW -> SkyQuality.STATIC
                DevicePerformance.Tier.MEDIUM -> SkyQuality.MEDIUM
                DevicePerformance.Tier.HIGH -> SkyQuality.HIGH
            }
        }
    }
}
