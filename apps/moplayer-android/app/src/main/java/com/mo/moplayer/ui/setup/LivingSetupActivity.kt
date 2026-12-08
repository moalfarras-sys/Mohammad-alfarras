package com.mo.moplayer.ui.setup

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import com.mo.moplayer.R
import com.mo.moplayer.data.location.IpLocationService
import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.ui.common.BaseTvActivity
import com.mo.moplayer.ui.home.HomeActivity
import com.mo.moplayer.ui.settings.SettingsActivity
import com.mo.moplayer.ui.weather.CitySearchDialogHelper
import com.mo.moplayer.util.BackgroundManager
import com.mo.moplayer.util.DevicePerformance
import com.mo.moplayer.util.DisplayScale
import com.mo.moplayer.util.ParentalLockManager
import com.mo.moplayer.util.PlayerPreferences
import com.mo.moplayer.util.TvUiPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * First-run personalization for MoPlayer Classic 3.0. Every step writes to the same stores
 * Settings uses, so choices can be changed later from Settings without migration.
 */
@AndroidEntryPoint
class LivingSetupActivity : BaseTvActivity() {
    override val screenId = "living_setup"
    override val restoreFocusOnResume = false

    @Inject lateinit var tvUi: TvUiPreferences
    @Inject lateinit var weatherService: WeatherService
    @Inject lateinit var playerPreferences: PlayerPreferences
    @Inject lateinit var parental: ParentalLockManager
    @Inject lateinit var locationService: IpLocationService

    private val vm: LivingSetupViewModel by viewModels()
    private val firstSetup by lazy { intent.getBooleanExtra(FIRST_SETUP, true) }
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        }
        setContentView(compose)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (saving) return
                val step = vm.step
                if (step.ordinal > 0) vm.step = SetupStep.entries[step.ordinal - 1] else leave(applied = false)
            }
        })
        lifecycleScope.launch {
            val (draft, cachedWeather, tier) = withContext(Dispatchers.IO) {
                val loadedDraft = if (vm.loaded) vm.draft else loadDraft()
                val weather = weatherService.cachedWeather.first()
                val perfTier = DevicePerformance.tier(this@LivingSetupActivity)
                Triple(loadedDraft, weather, perfTier)
            }
            if (!vm.loaded) {
                vm.draft = draft
                vm.loaded = true
            }
            cachedWeather?.let { data ->
                vm.weather = data
                vm.weatherCategory = weatherService.getWeatherCategory(data.conditionCode)
                vm.cityName = data.cityName
            }
            compose.setContent {
                LivingSetupScreen(
                    vm = vm,
                    accentColors = themeManager.getAllAccentColors(),
                    tier = tier,
                    onLanguage = ::changeLanguage,
                    onChangeCity = ::changeCity,
                    onFinish = ::apply,
                    onSkip = { leave(applied = false) }
                )
            }
        }
    }

    private suspend fun loadDraft(): SetupDraft {
        val theme = backgroundManager.currentTheme.first()
        return SetupDraft(
            language = DisplayScale.language(this),
            mode = themeManager.appearance.value,
            accent = themeManager.currentAccentId.value,
            backdrop = when {
                theme == BackgroundManager.THEME_CITY_WALLPAPER -> Backdrop.CITY_PHOTO
                weatherService.weatherReduceMotion.first() -> Backdrop.CALM
                else -> Backdrop.LIVING_SKY
            },
            weatherEnabled = weatherService.weatherEnabled.first(),
            effects = weatherService.weatherEffectsQuality.first(),
            lightning = !weatherService.weatherDisableLightning.first(),
            clock = tvUi.clockFormat.first(),
            layout = tvUi.layoutStyle.first(),
            poster = tvUi.posterSize.first(),
            engine = playerPreferences.playerType.first().let {
                if (it == PlayerPreferences.PLAYER_INTERNAL_EXOPLAYER) it else PlayerPreferences.PLAYER_INTERNAL_VLC
            },
            profile = playerPreferences.playbackProfile.first(),
            motion = tvUi.animationsEnabled.first() && DevicePerformance.allowAnimatedBackground(this),
            parental = parental.isParentalEnabled.first(),
            adultLock = parental.isAdultContentLocked.first(),
            pinAlreadySet = parental.isPinSet()
        )
    }

    /** Language is applied immediately so the rest of setup is shown in the chosen language. */
    private fun changeLanguage(code: String) {
        vm.draft = vm.draft.copy(language = code)
        if (DisplayScale.language(this) == code) return
        DisplayScale.setLanguage(this, code)
        vm.step = SetupStep.LOOK
        recreate()
    }

    private fun changeCity() {
        CitySearchDialogHelper.show(
            context = this,
            scope = lifecycleScope,
            locationService = locationService,
            weatherService = weatherService,
            backgroundManager = backgroundManager
        ) {
            lifecycleScope.launch {
                weatherService.fetchWeather(forceRefresh = true).onSuccess { data ->
                    vm.weather = data
                    vm.weatherCategory = weatherService.getWeatherCategory(data.conditionCode)
                    vm.cityName = data.cityName
                }
            }
        }
    }

    private fun apply(draft: SetupDraft) {
        if (saving) return
        saving = true
        lifecycleScope.launch {
            try {
                themeManager.setAppearance(draft.mode)
                if (draft.accent != themeManager.currentAccentId.value) themeManager.setAccentPreset(draft.accent)

                weatherService.setWeatherEnabled(draft.weatherEnabled)
                weatherService.setWeatherEffectsQuality(draft.effects)
                weatherService.setWeatherDisableLightning(!draft.lightning)
                weatherService.setWeatherReduceMotion(draft.backdrop == Backdrop.CALM)
                when (draft.backdrop) {
                    Backdrop.CITY_PHOTO -> {
                        backgroundManager.setAutoCityWallpaperEnabled(true)
                        backgroundManager.setTheme(BackgroundManager.THEME_CITY_WALLPAPER)
                    }
                    Backdrop.LIVING_SKY, Backdrop.CALM -> {
                        // Automatic city photos would otherwise stay on in Settings without being shown.
                        if (backgroundManager.autoCityWallpaperEnabled.first()) backgroundManager.setAutoCityWallpaperEnabled(false)
                        val theme = backgroundManager.currentTheme.first()
                        if (theme == BackgroundManager.THEME_CITY_WALLPAPER) backgroundManager.setTheme(BackgroundManager.THEME_SOLID)
                    }
                }

                tvUi.setClockFormat(draft.clock)
                tvUi.setLayoutStyle(draft.layout)
                tvUi.setPosterSize(draft.poster)
                tvUi.setAnimationsEnabled(draft.motion)
                backgroundManager.setAnimationEnabled(draft.motion && draft.backdrop != Backdrop.CALM)

                playerPreferences.setPlayerType(draft.engine)
                playerPreferences.setPlaybackProfile(draft.profile)

                draft.newPin?.let { parental.setPin(it) }
                if (draft.parental && (draft.pinAlreadySet || draft.newPin != null)) {
                    parental.setParentalEnabled(true)
                    parental.setAdultContentLocked(draft.adultLock)
                } else if (!draft.parental) {
                    parental.setParentalEnabled(false)
                }
                leave(applied = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                saving = false
                Toast.makeText(this@LivingSetupActivity, R.string.appearance_save_error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun leave(applied: Boolean) {
        if (firstSetup) {
            SettingsActivity.completePersonalization(this)
            startActivity(Intent(this, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        } else if (applied) {
            Toast.makeText(this, R.string.living_setup_saved, Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    companion object {
        private const val FIRST_SETUP = "first_setup"

        fun intent(context: Context, firstSetup: Boolean): Intent =
            Intent(context, LivingSetupActivity::class.java).putExtra(FIRST_SETUP, firstSetup)
    }
}
