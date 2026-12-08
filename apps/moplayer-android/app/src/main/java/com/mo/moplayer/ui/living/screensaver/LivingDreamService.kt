package com.mo.moplayer.ui.living.screensaver

import android.content.Context
import android.service.dreams.DreamService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.mo.moplayer.data.repository.IptvRepository
import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.ui.living.sky.SkyConditions
import com.mo.moplayer.ui.living.sky.SkyLayer
import com.mo.moplayer.ui.living.sky.SkyQuality
import com.mo.moplayer.ui.living.sky.SkyQualityPolicy
import com.mo.moplayer.util.DevicePerformance
import com.mo.moplayer.util.DisplayScale
import com.mo.moplayer.util.ParentalLockManager
import com.mo.moplayer.util.ThemeManager
import com.mo.moplayer.util.TvUiPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

/**
 * The living screensaver as the TV's own screensaver (Settings > Device preferences > Screen
 * saver on Android TV). It shows the same scene as Home's screensaver from saved data only:
 * cached weather, the look the viewer chose and recently added titles that pass the adult and
 * parental filters. The system closes it on any key.
 */
@AndroidEntryPoint
class LivingDreamService : DreamService(), LifecycleOwner, SavedStateRegistryOwner {

    @Inject lateinit var repository: IptvRepository
    @Inject lateinit var weatherService: WeatherService
    @Inject lateinit var themeManager: ThemeManager
    @Inject lateinit var tvUiPreferences: TvUiPreferences
    @Inject lateinit var parentalLockManager: ParentalLockManager

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private var scope: CoroutineScope? = null
    private var view: LivingScreensaverView? = null

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(DisplayScale.wrap(newBase))
    }

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        val saver = LivingScreensaverView(this).also {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
        }
        window?.decorView?.let {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
        }
        // The dream window follows the system language; the scene follows MoPlayer's.
        val direction = resources.configuration.layoutDirection
        window?.decorView?.layoutDirection = direction
        saver.layoutDirection = direction
        view = saver
        setContentView(saver)
        val tier = DevicePerformance.tier(this)
        saver.state.showHints = false
        saver.state.slideSeconds = if (tier == DevicePerformance.Tier.LOW) 20 else 12
        saver.state.artWidthPx = if (tier == DevicePerformance.Tier.LOW) 960 else 1280
        saver.state.sky.layer = SkyLayer.FULL
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        bind(saver, tier)
    }

    private fun bind(saver: LivingScreensaverView, tier: DevicePerformance.Tier) {
        val job = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = job
        val state = saver.state
        job.launch {
            themeManager.appearance.collect { look ->
                state.background = look.background
                state.showSky = look.showsSky
                state.sky.baseColor = look.background
                state.sky.gradeColor = look.glow
                state.sky.gradeAmount = look.skyGrade
            }
        }
        job.launch { themeManager.currentAccentColor.collect { state.accent = it } }
        job.launch {
            tvUiPreferences.clockFormat.collect { state.use24Hours = it == TvUiPreferences.ClockFormat.HOUR_24 }
        }
        job.launch {
            combine(
                weatherService.weatherEffectsQuality,
                weatherService.weatherReduceMotion,
                tvUiPreferences.animationsEnabled,
                themeManager.appearance
            ) { quality, reduce, animations, look ->
                SkyQualityPolicy.resolve(quality, tier, motionAllowed = animations && !reduce, livingMode = look.livingSky)
            }.collect { quality ->
                state.sky.quality = quality
                state.motion = tier != DevicePerformance.Tier.LOW && quality != SkyQuality.STATIC
            }
        }
        job.launch {
            combine(weatherService.cachedWeather, weatherService.weatherEnabled) { data, enabled ->
                data.takeIf { enabled }
            }.collect { data ->
                val category = data?.let { weatherService.getWeatherCategory(it.conditionCode) }
                state.sky.conditions = if (data == null || category == null) {
                    SkyConditions(isDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) in 7..18)
                } else {
                    SkyConditions(
                        category = category,
                        isDay = data.isDay,
                        sunriseMs = data.sunriseEpochMs,
                        sunsetMs = data.sunsetEpochMs,
                        timeZoneId = data.timezone.ifBlank { null },
                        windKph = data.windSpeed,
                        windDegree = data.windDegree,
                        precipMm = data.precipMm,
                        cloud = data.cloud,
                        humidity = data.humidity
                    )
                }
                state.weather = data?.let {
                    ScreensaverWeather(it.temperature, it.condition, it.cityName, weatherService.getWeatherIconResource(it.conditionCode, it.isDay))
                }
            }
        }
        job.launch { state.slides = loadSlides() }
    }

    private suspend fun loadSlides(): List<ScreensaverSlide> = runCatching {
        val server = repository.getActiveServerSync() ?: return emptyList()
        val movies = repository.getRecentlyAddedMovies(server.id, CANDIDATES).first()
            .filter { !it.isAdult && !parentalLockManager.isContentBlocked(server.id, "movie", it.movieId) }
            .map { movie ->
                ScreensaverSlide(
                    id = "MOVIE:${movie.movieId}",
                    title = movie.name,
                    meta = meta(movie.year ?: movie.releaseDate, movie.genre, movie.rating),
                    backdropUrl = movie.backdrop?.takeIf { it.isNotBlank() },
                    posterUrl = movie.streamIcon?.takeIf { it.isNotBlank() }
                )
            }
        val series = repository.getRecentlyAddedSeries(server.id, CANDIDATES).first()
            .filter { !it.isAdult && !parentalLockManager.isContentBlocked(server.id, "series", it.seriesId) }
            .map { show ->
                ScreensaverSlide(
                    id = "SERIES:${show.seriesId}",
                    title = show.name,
                    meta = meta(show.releaseDate, show.genre, show.rating),
                    backdropUrl = show.backdrop?.takeIf { it.isNotBlank() },
                    posterUrl = show.cover?.takeIf { it.isNotBlank() }
                )
            }
        // Alternate films and series so the screensaver feels like the whole library.
        val mixed = mutableListOf<ScreensaverSlide>()
        for (i in 0 until maxOf(movies.size, series.size)) {
            movies.getOrNull(i)?.let(mixed::add)
            series.getOrNull(i)?.let(mixed::add)
        }
        mixed.filter { it.backdropUrl != null || it.posterUrl != null }.take(MAX_SLIDES)
    }.getOrDefault(emptyList())

    private fun meta(year: String?, genre: String?, rating: Double?): String = buildList {
        year?.trim()?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) }?.let(::add)
        genre?.split(',', '/', '|')?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        rating?.takeIf { it > 0 }?.let { add("★ " + String.format(Locale.US, "%.1f", it)) }
    }.joinToString("  ·  ")

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        view?.state?.let {
            it.running = true
            it.sky.running = true
        }
    }

    override fun onDreamingStopped() {
        view?.state?.let {
            it.running = false
            it.sky.running = false
        }
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        scope?.cancel()
        scope = null
        view = null
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDetachedFromWindow()
    }

    private companion object {
        const val CANDIDATES = 16
        const val MAX_SLIDES = 12
    }
}
