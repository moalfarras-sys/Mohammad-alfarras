package com.mo.moplayer.ui.setup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.util.DevicePerformance
import com.mo.moplayer.util.DisplayScale
import com.mo.moplayer.util.PlayerPreferences
import com.mo.moplayer.util.ThemeManager
import com.mo.moplayer.util.TvUiPreferences

/** How Home is painted behind the content. Each maps to real background and weather settings. */
enum class Backdrop { LIVING_SKY, CITY_PHOTO, CALM }

enum class SetupStep { LANGUAGE, LOOK, SKY, CLOCK, LIBRARY, PLAYER, MOTION, PARENTAL, READY }

/** Every value here is persisted by [LivingSetupActivity.apply]; nothing is preview-only. */
data class SetupDraft(
    val language: String = DisplayScale.LANGUAGE_SYSTEM,
    val mode: ClassicAppearance = ClassicAppearance.LIVING,
    val accent: ThemeManager.AccentId = ThemeManager.DEFAULT_ACCENT_ID,
    val backdrop: Backdrop = Backdrop.LIVING_SKY,
    val weatherEnabled: Boolean = true,
    val effects: Int = WeatherService.EFFECT_QUALITY_AUTO,
    val lightning: Boolean = true,
    val clock: TvUiPreferences.ClockFormat = TvUiPreferences.ClockFormat.HOUR_24,
    val layout: TvUiPreferences.LayoutStyle = TvUiPreferences.LayoutStyle.ROWS,
    val poster: TvUiPreferences.PosterSize = TvUiPreferences.PosterSize.MEDIUM,
    val engine: Int = PlayerPreferences.PLAYER_INTERNAL_VLC,
    val profile: Int = PlayerPreferences.PLAYBACK_PROFILE_BALANCED,
    val motion: Boolean = true,
    val parental: Boolean = false,
    val adultLock: Boolean = true,
    val newPin: String? = null,
    val pinAlreadySet: Boolean = false
) {
    companion object {
        /** Recommended values for this hardware, used by "Set up for me". */
        fun recommended(current: SetupDraft, tier: DevicePerformance.Tier): SetupDraft = current.copy(
            mode = ClassicAppearance.LIVING,
            backdrop = if (tier == DevicePerformance.Tier.LOW) Backdrop.CALM else Backdrop.LIVING_SKY,
            weatherEnabled = true,
            effects = when (tier) {
                DevicePerformance.Tier.LOW -> WeatherService.EFFECT_QUALITY_LOW
                DevicePerformance.Tier.MEDIUM -> WeatherService.EFFECT_QUALITY_MEDIUM
                DevicePerformance.Tier.HIGH -> WeatherService.EFFECT_QUALITY_HIGH
            },
            motion = tier != DevicePerformance.Tier.LOW,
            layout = TvUiPreferences.LayoutStyle.ROWS,
            poster = if (tier == DevicePerformance.Tier.LOW) TvUiPreferences.PosterSize.SMALL else TvUiPreferences.PosterSize.MEDIUM,
            profile = if (tier == DevicePerformance.Tier.LOW) PlayerPreferences.PLAYBACK_PROFILE_PERFORMANCE else PlayerPreferences.PLAYBACK_PROFILE_BALANCED
        )
    }
}

/** Survives the activity recreation that applies a new language mid-setup. */
class LivingSetupViewModel : ViewModel() {
    var loaded = false
    var draft by mutableStateOf(SetupDraft())
    var step by mutableStateOf(SetupStep.LANGUAGE)
    var weather by mutableStateOf<WeatherService.WeatherData?>(null)
    var weatherCategory by mutableStateOf<WeatherService.WeatherCategory?>(null)
    var cityName by mutableStateOf("")
}
