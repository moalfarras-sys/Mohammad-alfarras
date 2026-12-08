package com.mo.moplayer.ui.setup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.mo.moplayer.R
import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.util.DevicePerformance
import com.mo.moplayer.util.DisplayScale
import com.mo.moplayer.util.PlayerPreferences
import com.mo.moplayer.util.ThemeManager
import com.mo.moplayer.util.TvUiPreferences

/** How Home is painted behind the content. Each maps to real background and weather settings. */
enum class Backdrop { LIVING_SKY, CITY_PHOTO, CALM }

/**
 * Curated looks: one press sets mode, accent and backdrop together. Each value is an existing
 * setting, so a pack is only a shortcut and the user can fine-tune every part afterwards.
 */
enum class ThemePack(
    val title: Int,
    val mode: ClassicAppearance,
    val accent: ThemeManager.AccentId,
    val backdrop: Backdrop,
    val from: Long,
    val to: Long
) {
    AURORA(R.string.pack_aurora, ClassicAppearance.LIVING, ThemeManager.AccentId.TEAL, Backdrop.LIVING_SKY, 0xFF0B2A3A, 0xFF1FB59A),
    DUSK(R.string.pack_dusk, ClassicAppearance.LIVING, ThemeManager.AccentId.AMBER, Backdrop.LIVING_SKY, 0xFF2A1B3D, 0xFFFF8A3D),
    MIDNIGHT(R.string.pack_midnight, ClassicAppearance.CINEMA, ThemeManager.AccentId.CRIMSON, Backdrop.CALM, 0xFF090B12, 0xFFEF4444),
    ARCTIC(R.string.pack_arctic, ClassicAppearance.GLASS, ThemeManager.AccentId.CYAN, Backdrop.LIVING_SKY, 0xFF10304A, 0xFFAFC0FF),
    IRIS(R.string.pack_iris, ClassicAppearance.GLASS, ThemeManager.AccentId.PURPLE, Backdrop.LIVING_SKY, 0xFF1D1636, 0xFFBC9DFA),
    MONO(R.string.pack_mono, ClassicAppearance.PURE, ThemeManager.AccentId.WHITE, Backdrop.CALM, 0xFF101217, 0xFFE8EAF0),
    OLED(R.string.pack_oled, ClassicAppearance.NOIR, ThemeManager.AccentId.WHITE, Backdrop.CALM, 0xFF000000, 0xFF2A2A2E),
    GOLDEN(R.string.pack_golden, ClassicAppearance.SUNSET, ThemeManager.AccentId.AMBER, Backdrop.LIVING_SKY, 0xFF3D2419, 0xFFFF9F5A),
    SYNTH(R.string.pack_synth, ClassicAppearance.NEON, ThemeManager.AccentId.PINK, Backdrop.LIVING_SKY, 0xFF0A0614, 0xFFFF4FD8);

    fun matches(d: SetupDraft) = d.mode == mode && d.accent == accent && d.backdrop == backdrop
}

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
