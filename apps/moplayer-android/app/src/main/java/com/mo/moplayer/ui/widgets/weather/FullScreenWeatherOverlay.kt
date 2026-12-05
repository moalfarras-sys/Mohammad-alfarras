package com.mo.moplayer.ui.widgets.weather

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.util.DevicePerformance

// The same home horizon can exceed 260 physical pixels on UHD screens.
internal fun isWeatherHorizon(width: Int, height: Float): Boolean =
    height > 0f && width >= height * 4f

/** Target frame times by resolved quality: Low=20 FPS (50ms), Medium=26 FPS (38ms), High=31 FPS (32ms) */
private val FRAME_TIME_BY_QUALITY = mapOf(
    WeatherService.EFFECT_QUALITY_LOW to 50L,
    WeatherService.EFFECT_QUALITY_MEDIUM to 38L,
    WeatherService.EFFECT_QUALITY_HIGH to 32L
)

/**
 * Full-Screen Mo Atmosphere Overlay
 *
 * Renders HTC-Sense inspired living weather across Home:
 * - Dynamic 5-band time-of-day + artwork-reactive atmospheric gradients
 * - Zero-BlurMaskFilter cloud/fog puffs, rain streaks, snow, night stars, lightning
 * - Glass screen water droplets & signature windshield wiper sweep in Rain/Storm
 */
class FullScreenWeatherOverlay @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var particleSystem: WeatherParticleSystem
    private var effectsRenderer: WeatherEffectsRenderer

    private var animationRunning = false
    private var targetFrameTime = 38L
    private var lastFrameTime = 0L

    private var effectsQuality = WeatherService.EFFECT_QUALITY_AUTO
    private var resolvedQuality = WeatherService.EFFECT_QUALITY_MEDIUM
    private var reduceMotion = false
    private var disableLightning = false

    private var currentCategory = WeatherService.WeatherCategory.CLEAR
    private var isDay = true
    private var currentParams = WeatherFxParams()

    init {
        // Draw into the hardware-accelerated window; a changing sky cannot reuse a cached layer.
        isClickable = false
        isFocusable = false

        particleSystem = WeatherParticleSystem(context, this) { intensity ->
            effectsRenderer.triggerLightning(intensity)
        }
        effectsRenderer = WeatherEffectsRenderer(context, this, drawCelestialBodies = true)

        resolvedQuality = resolveAdaptiveQuality(effectsQuality)
        targetFrameTime = FRAME_TIME_BY_QUALITY[resolvedQuality] ?: 38L
        setWeatherCategory(WeatherService.WeatherCategory.CLEAR, true)
    }

    data class WeatherFxParams(
        val windSpeedKph: Double = 0.0,
        val windDegree: Int = 0,
        val humidity: Int = 0,
        val precipMm: Double = 0.0,
        val cloud: Int = 0
    )

    fun setWeatherCategory(category: WeatherService.WeatherCategory, isDay: Boolean) {
        setWeatherData(category, isDay, currentParams)
    }

    fun setWeatherData(category: WeatherService.WeatherCategory, isDay: Boolean, params: WeatherFxParams) {
        this.currentCategory = category
        this.isDay = isDay
        this.currentParams = params

        particleSystem.setWeatherState(category, isDay, params)
        effectsRenderer.setWeatherState(category, isDay, params)
        invalidate()
    }

    fun setSunTimes(sunriseEpochMs: Long?, sunsetEpochMs: Long?, timeZoneId: String? = null) {
        effectsRenderer.setSunTimes(sunriseEpochMs, sunsetEpochMs, timeZoneId)
        invalidate()
    }

    fun triggerWiperSweep() {
        particleSystem.triggerWiperSweep()
    }

    fun setScrollOffset(y: Int) {
        particleSystem.setScrollOffset(y)
        invalidate()
    }

    fun setEffectSettings(quality: Int, reduceMotion: Boolean, disableLightning: Boolean) {
        this.effectsQuality = quality.coerceIn(
            WeatherService.EFFECT_QUALITY_OFF,
            WeatherService.EFFECT_QUALITY_AUTO
        )
        this.resolvedQuality = resolveAdaptiveQuality(this.effectsQuality)
        this.reduceMotion = reduceMotion || (android.os.Build.VERSION.SDK_INT >= 26 && !android.animation.ValueAnimator.areAnimatorsEnabled())
        this.disableLightning = disableLightning
        targetFrameTime = FRAME_TIME_BY_QUALITY[resolvedQuality] ?: 38L
        particleSystem.setEffectSettings(resolvedQuality, this.reduceMotion, disableLightning)
        effectsRenderer.setEffectSettings(resolvedQuality, this.reduceMotion, disableLightning)
        if (canAnimate()) startAnimation() else pauseAnimation()
        invalidate()
    }

    fun setAccentPalette(primaryColor: Int, horizonColor: Int) {
        effectsRenderer.setAccentPalette(primaryColor, horizonColor)
        invalidate()
    }

    fun startAnimation() {
        if (canAnimate() && !animationRunning) {
            animationRunning = true
            scheduleNextFrame()
        }
    }

    fun pauseAnimation() {
        animationRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    fun stopAnimation() {
        pauseAnimation()
        particleSystem.cleanup()
    }

    private fun resolveAdaptiveQuality(configured: Int): Int {
        if (configured != WeatherService.EFFECT_QUALITY_AUTO) {
            return configured.coerceIn(WeatherService.EFFECT_QUALITY_OFF, WeatherService.EFFECT_QUALITY_HIGH)
        }
        return when (DevicePerformance.tier(context)) {
            DevicePerformance.Tier.LOW -> WeatherService.EFFECT_QUALITY_LOW
            DevicePerformance.Tier.MEDIUM -> WeatherService.EFFECT_QUALITY_MEDIUM
            DevicePerformance.Tier.HIGH -> WeatherService.EFFECT_QUALITY_HIGH
        }
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!animationRunning || !canAnimate()) {
                pauseAnimation()
                return
            }
            val currentTime = frameTimeNanos / 1_000_000L
            if (currentTime - lastFrameTime >= targetFrameTime) {
                lastFrameTime = currentTime
                particleSystem.update()
                effectsRenderer.update()
                invalidate()
            }
            if (animationRunning) {
                val delay = (targetFrameTime - (currentTime - lastFrameTime) - 5L).coerceAtLeast(0L)
                Choreographer.getInstance().postFrameCallbackDelayed(this, delay)
            }
        }
    }

    private fun scheduleNextFrame() {
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun canAnimate(): Boolean = isAttachedToWindow && isShown && windowVisibility == VISIBLE &&
        resolvedQuality != WeatherService.EFFECT_QUALITY_OFF && !reduceMotion &&
        (android.os.Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled())

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) startAnimation() else pauseAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        effectsRenderer.draw(canvas)
        particleSystem.draw(canvas)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            particleSystem.setWeatherState(currentCategory, isDay, currentParams)
            effectsRenderer.onSizeChanged(w, h)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAnimation()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopAnimation()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) {
            startAnimation()
        } else {
            pauseAnimation()
        }
    }
}
