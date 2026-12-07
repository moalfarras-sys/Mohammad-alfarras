package com.mo.moplayer.ui.home.controllers

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.ui.home.ContentItem
import com.mo.moplayer.ui.home.ContentType
import com.mo.moplayer.ui.living.screensaver.LivingScreensaverView
import com.mo.moplayer.ui.living.screensaver.ScreensaverSlide
import com.mo.moplayer.ui.living.screensaver.ScreensaverWeather
import com.mo.moplayer.ui.living.sky.SkyConditions
import com.mo.moplayer.ui.living.sky.SkyLayer
import com.mo.moplayer.ui.living.sky.SkyQuality
import com.mo.moplayer.util.DevicePerformance
import com.mo.moplayer.util.TvUiPreferences
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * After a few idle minutes on Home, lays the living screensaver over the screen: the same sky
 * and weather Home shows, a large clock, and new titles from the library. OK opens the title on
 * screen; any other key returns to Home with focus where it was. Home stops drawing meanwhile.
 */
class HomeScreensaverController(
    private val activity: AppCompatActivity,
    private val homeRoot: View,
    private val tvUiPreferences: TvUiPreferences,
    private val weatherService: WeatherService,
    private val chrome: HomeChromeController,
    private val appearance: () -> ClassicAppearance,
    private val accentColor: () -> Int,
    private val candidates: () -> List<ContentItem>,
    private val isAllowed: suspend (ContentItem) -> Boolean,
    private val onOpen: (ContentItem) -> Unit,
    private val onVisibilityChanged: (Boolean) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private val showRunnable = Runnable { showIfIdle() }
    private var delayMinutes = TvUiPreferences.SCREENSAVER_DEFAULT_MINUTES
    private var use24Hours = true
    private var view: LivingScreensaverView? = null
    private var shownItems: List<ContentItem> = emptyList()
    private var restoreFocus: View? = null
    private var swallowUntilUp = false
    private var shownAt = 0L

    val isShowing: Boolean get() = view?.visibility == View.VISIBLE

    fun setup() {
        activity.lifecycleScope.launch {
            tvUiPreferences.screensaverMinutes.collect { minutes ->
                delayMinutes = minutes
                if (!isShowing) schedule()
            }
        }
        activity.lifecycleScope.launch {
            tvUiPreferences.clockFormat.collect { use24Hours = it == TvUiPreferences.ClockFormat.HOUR_24 }
        }
    }

    fun onResume() = schedule()

    fun onPause() {
        handler.removeCallbacks(showRunnable)
        hide(restore = false)
    }

    /** Any key or touch on Home restarts the idle countdown. */
    fun onUserInteraction() {
        if (!isShowing) schedule()
    }

    private fun schedule() {
        handler.removeCallbacks(showRunnable)
        if (delayMinutes > 0) handler.postDelayed(showRunnable, delayMinutes * 60_000L)
    }

    private fun showIfIdle() {
        val resumed = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        // A dialog or menu holds the window focus: wait for the next idle period instead.
        if (!resumed || !activity.hasWindowFocus()) {
            schedule()
            return
        }
        show()
    }

    /** Shows the screensaver now (also used by tests). */
    fun show() {
        if (isShowing) return
        val host = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val saver = view ?: LivingScreensaverView(activity).also {
            host.addView(it, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            view = it
        }
        configure(saver)
        restoreFocus = activity.currentFocus
        saver.visibility = View.VISIBLE
        saver.alpha = 0f
        saver.animate().alpha(1f).setDuration(if (saver.state.motion) 600L else 0L).withEndAction {
            // Covered completely: a fully transparent Home is skipped by the renderer, and unlike
            // INVISIBLE it keeps the focused view, so closing returns exactly where the user was.
            if (isShowing) homeRoot.alpha = 0f
        }.start()
        saver.state.running = true
        saver.state.sky.running = true
        shownAt = SystemClock.uptimeMillis()
        onVisibilityChanged(true)

        activity.lifecycleScope.launch {
            val items = candidates()
                .filter { (it.type == ContentType.MOVIE || it.type == ContentType.SERIES) && artFor(it) != null }
                .distinctBy { it.type to it.id }
                .take(MAX_SLIDES)
                .filter { runCatching { isAllowed(it) }.getOrDefault(false) }
            shownItems = items
            saver.state.index = 0
            saver.state.slides = items.map { it.toSlide() }
        }
    }

    private fun configure(saver: LivingScreensaverView) {
        val look = appearance()
        val tier = DevicePerformance.tier(activity)
        val state = saver.state
        state.accent = accentColor()
        state.background = look.background
        state.use24Hours = use24Hours
        state.showSky = look.showsSky
        state.motion = tier != DevicePerformance.Tier.LOW && chrome.lastSkyQuality != SkyQuality.STATIC
        state.slideSeconds = if (tier == DevicePerformance.Tier.LOW) 20 else 12
        state.artWidthPx = if (tier == DevicePerformance.Tier.LOW) 960 else 1280
        state.sky.baseColor = look.background
        state.sky.gradeColor = look.glow
        state.sky.gradeAmount = look.skyGrade
        state.sky.layer = SkyLayer.FULL
        state.sky.quality = chrome.lastSkyQuality
        state.sky.lightning = chrome.lastLightning
        state.sky.conditions = chrome.lastSkyConditions ?: SkyConditions()
        state.weather = chrome.lastWeather?.let { data ->
            ScreensaverWeather(
                temperature = data.temperature,
                condition = data.condition,
                place = data.cityName,
                icon = weatherService.getWeatherIconResource(data.conditionCode, data.isDay)
            )
        }
    }

    fun hide(restore: Boolean = true) {
        val saver = view ?: return
        if (saver.visibility != View.VISIBLE) return
        saver.animate().cancel()
        saver.state.running = false
        saver.state.sky.running = false
        homeRoot.alpha = 1f
        saver.visibility = View.GONE
        onVisibilityChanged(false)
        if (restore) restoreFocus?.takeIf { it.isAttachedToWindow && it.isShown }?.requestFocus()
        restoreFocus = null
        schedule()
    }

    /** Consumes every key while showing; OK opens the title on screen, anything else returns. */
    fun handleKey(event: KeyEvent): Boolean {
        if (!isShowing) {
            // The key that closed the screensaver must not also act on Home when it is released.
            if (swallowUntilUp && event.action == KeyEvent.ACTION_UP) {
                swallowUntilUp = false
                return true
            }
            return false
        }
        if (event.action != KeyEvent.ACTION_DOWN) return true
        val open = event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            event.keyCode == KeyEvent.KEYCODE_ENTER ||
            event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
        val item = shownItems.getOrNull(view?.state?.index ?: -1)
        swallowUntilUp = true
        hide()
        if (open && item != null) onOpen(item)
        return true
    }

    fun handleTouch(event: MotionEvent): Boolean {
        if (!isShowing) return false
        // Ignore the touch that may still be in flight when the screensaver appears.
        if (event.actionMasked == MotionEvent.ACTION_UP && SystemClock.uptimeMillis() - shownAt > 300) hide()
        return true
    }

    fun release() {
        handler.removeCallbacks(showRunnable)
    }

    private fun artFor(item: ContentItem): String? =
        item.backdropUrl?.takeIf { it.isNotBlank() } ?: item.posterUrl?.takeIf { it.isNotBlank() }

    private fun ContentItem.toSlide(): ScreensaverSlide {
        val parts = buildList {
            year?.takeIf { it.isNotBlank() }?.let { add(it.take(4)) }
            genre?.split(',', '/', '|')?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            rating?.takeIf { it > 0 }?.let { add("★ " + String.format(Locale.US, "%.1f", it)) }
        }
        return ScreensaverSlide(
            id = "${type.name}:$id",
            title = title,
            meta = parts.joinToString("  ·  "),
            backdropUrl = backdropUrl?.takeIf { it.isNotBlank() },
            posterUrl = posterUrl?.takeIf { it.isNotBlank() }
        )
    }

    private companion object {
        const val MAX_SLIDES = 12
    }
}
