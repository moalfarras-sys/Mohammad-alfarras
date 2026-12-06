package com.mo.moplayer.ui.widgets.weather

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import androidx.core.graphics.withScale
import com.mo.moplayer.data.weather.WeatherService
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.sin
import kotlin.random.Random

/**
 * Mo Atmosphere Renderer — HTC Sense inspired dynamic sky, soft solar sheen, moonlit stars,
 * frost/fog atmosphere, regional time-band palette, and branching storm lightning.
 *
 * Designed to integrate cleanly inside the compact Home sky horizon (bottom-feathered so there
 * are zero harsh rectangular seams) as well as full-screen overlays.
 */
class WeatherEffectsRenderer(
    @Suppress("UNUSED_PARAMETER") private val context: Context,
    private val view: View,
    private val drawCelestialBodies: Boolean = true
) {
    data class WeatherVisualPalette(
        val topColor: Int,
        val midColor: Int,
        val horizonColor: Int,
        val glowColor: Int,
        val overlayAlpha: Int
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val lightningGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 9f
    }
    private val lightningCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 2.6f
    }

    private val lightningPath = Path()

    private var fromCategory = WeatherService.WeatherCategory.CLEAR
    private var toCategory = WeatherService.WeatherCategory.CLEAR
    private var fromIsDay = true
    private var toIsDay = true
    private var transitionT = 1f
    private var animationPhase = 0f

    private var fxParams = FullScreenWeatherOverlay.WeatherFxParams()
    private var effectsQuality = WeatherService.EFFECT_QUALITY_MEDIUM
    private var reduceMotion = false
    private var disableLightning = false
    private var timeBand = TimeBand.DAY
    private var sunriseEpochMs: Long? = null
    private var sunsetEpochMs: Long? = null
    private var locationTimeZoneId: String? = null

    private var celestialX = 0f
    private var celestialY = 0f
    private var celestialRadius = 36f

    private val sunColor = Color.rgb(255, 214, 118)
    private val moonColor = Color.rgb(228, 236, 255)

    // Target & smoothly interpolated artwork accent colors
    private var targetAccentPrimary = Color.parseColor("#112D4E")
    private var targetAccentHorizon = Color.parseColor("#8CE9FD")
    private var accentPrimaryColor = targetAccentPrimary
    private var accentHorizonColor = targetAccentHorizon

    // Precomputed star positions (normalized 0..1)
    private data class Star(val nx: Float, val ny: Float, val radius: Float, val phase: Float, val warm: Boolean)
    private val stars: List<Star> = List(38) { index ->
        val r = Random(index * 7919 + 17)
        Star(
            nx = r.nextFloat(),
            ny = 0.06f + r.nextFloat() * 0.64f,
            radius = 0.9f + r.nextFloat() * 1.3f,
            phase = r.nextFloat() * (Math.PI.toFloat() * 2f),
            warm = index % 5 == 0
        )
    }

    // Cached shaders rebuilt only on size/color changes
    private var cachedWidth = 0
    private var cachedHeight = 0
    private var cachedBgGradient: LinearGradient? = null
    private var cachedHorizonGlowShader: RadialGradient? = null
    private var cachedCelestialGlowShader: RadialGradient? = null
    private var cachedCelestialDay = true
    private var cachedCelestialRadius = 0f
    private var cachedSunDiscShader: RadialGradient? = null
    private var cachedSolarSheenShader: RadialGradient? = null
    private var cachedSolarSheenColor = 0
    private var cachedMoonHaloShader: RadialGradient? = null
    private var cachedFrostShader: RadialGradient? = null
    private var cachedStormGradient: LinearGradient? = null
    private var gradientPhase = -1f
    private var gradientAlpha = 0
    private var gradientBand: TimeBand? = null

    private enum class TimeBand {
        DAWN,
        DAY,
        GOLDEN_HOUR,
        DUSK,
        NIGHT
    }

    private fun isCompactStrip(): Boolean = isWeatherHorizon(view.width, view.height.toFloat())

    fun setSunTimes(sunriseMs: Long?, sunsetMs: Long?, timeZoneId: String? = null) {
        sunriseEpochMs = sunriseMs
        sunsetEpochMs = sunsetMs
        locationTimeZoneId = timeZoneId?.takeIf { it.isNotBlank() }
        val nextBand = resolveTimeBand(toIsDay)
        if (nextBand != timeBand) {
            timeBand = nextBand
            cachedBgGradient = null
            cachedHorizonGlowShader = null
            cachedSolarSheenShader = null
        }
    }

    fun setWeatherCategory(category: WeatherService.WeatherCategory, isDay: Boolean) {
        val changed = (toCategory != category) || (toIsDay != isDay)
        if (changed) {
            fromCategory = toCategory
            fromIsDay = toIsDay
            toCategory = category
            toIsDay = isDay
            transitionT = if (reduceMotion) 1f else 0f
            cachedBgGradient = null
            cachedHorizonGlowShader = null
            cachedSolarSheenShader = null
        }
        updateCelestialPosition()
    }

    fun setWeatherState(
        category: WeatherService.WeatherCategory,
        isDay: Boolean,
        params: FullScreenWeatherOverlay.WeatherFxParams
    ) {
        fxParams = params
        val nextBand = resolveTimeBand(isDay)
        if (timeBand != nextBand) {
            timeBand = nextBand
            cachedHorizonGlowShader = null
            cachedSolarSheenShader = null
        }
        setWeatherCategory(category, isDay)
    }

    fun setEffectSettings(quality: Int, reduceMotion: Boolean, disableLightning: Boolean) {
        this.effectsQuality = quality.coerceIn(
            WeatherService.EFFECT_QUALITY_OFF,
            WeatherService.EFFECT_QUALITY_HIGH
        )
        this.reduceMotion = reduceMotion
        this.disableLightning = disableLightning
        if (reduceMotion) {
            transitionT = 1f
            lightingIntensity = 0f
            setAccentPalette(targetAccentPrimary, targetAccentHorizon)
        }
    }

    fun setAccentPalette(primaryColor: Int, horizonColor: Int) {
        targetAccentPrimary = primaryColor
        targetAccentHorizon = horizonColor
        if (reduceMotion && (primaryColor != accentPrimaryColor || horizonColor != accentHorizonColor)) {
            accentPrimaryColor = primaryColor
            accentHorizonColor = horizonColor
            cachedBgGradient = null
            cachedHorizonGlowShader = null
        }
    }

    private fun updateCelestialPosition() {
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f) return

        val compact = isCompactStrip()
        val nextRadius = if (compact) (h * 0.19f).coerceIn(10f, 18f) else 36f
        if (nextRadius != celestialRadius) {
            celestialRadius = nextRadius
            cachedCelestialGlowShader = null
            cachedSunDiscShader = null
            cachedSolarSheenShader = null
            cachedMoonHaloShader = null
        }
        // Tuck the celestial body cleanly into the upper-right sky pocket, away from widgets.
        celestialX = if (compact) w * 0.93f else w * 0.86f
        celestialY = if (compact) h * 0.28f else h * 0.14f
    }

    fun update() {
        animationPhase += if (reduceMotion) 0.004f else 0.008f
        if (animationPhase > Math.PI * 2) {
            animationPhase = 0f
        }
        if (transitionT < 1f) {
            transitionT = (transitionT + 0.04f).coerceAtMost(1f)
        }
        if (accentPrimaryColor != targetAccentPrimary) {
            accentPrimaryColor = lerpColor(accentPrimaryColor, targetAccentPrimary, 0.14f)
            cachedBgGradient = null
        }
        if (accentHorizonColor != targetAccentHorizon) {
            accentHorizonColor = lerpColor(accentHorizonColor, targetAccentHorizon, 0.14f)
            cachedBgGradient = null
            cachedHorizonGlowShader = null
        }
    }

    var lightingIntensity = 0f

    fun triggerLightning(intensity: Float) {
        lightingIntensity = intensity.coerceIn(0f, 1f)
        rebuildLightningBolt()
    }

    private fun rebuildLightningBolt() {
        val w = view.width.toFloat().coerceAtLeast(100f)
        val h = view.height.toFloat().coerceAtLeast(36f)
        lightningPath.rewind()

        var x = w * (0.24f + Random.nextFloat() * 0.52f)
        var y = 0f
        lightningPath.moveTo(x, y)

        val segments = if (h < 200f) 4 else 7
        val stepY = (h * (if (h < 200f) 0.78f else 0.58f)) / segments
        for (i in 1..segments) {
            x += (Random.nextFloat() - 0.5f) * (w * 0.06f)
            y += stepY * (0.85f + Random.nextFloat() * 0.3f)
            lightningPath.lineTo(x, y)

            if (i == 2 || i == 4) {
                val branchX = x + (if (Random.nextBoolean()) 1 else -1) * (w * 0.035f + Random.nextFloat() * w * 0.025f)
                val branchY = y + stepY * 0.75f
                lightningPath.lineTo(branchX, branchY)
                lightningPath.moveTo(x, y)
            }
        }
    }

    private fun drawLightningFlash(canvas: Canvas) {
        if (disableLightning || lightingIntensity <= 0.01f) return
        val flashAlpha = (lightingIntensity * 46).toInt().coerceAtMost(46)
        canvas.drawColor(Color.argb(flashAlpha, 210, 232, 255))

        if (lightingIntensity > 0.24f && effectsQuality != WeatherService.EFFECT_QUALITY_OFF) {
            val boltAlpha = ((lightingIntensity - 0.2f) * 230).toInt().coerceIn(0, 200)
            lightningGlowPaint.color = Color.argb((boltAlpha * 0.42f).toInt(), 135, 200, 255)
            lightningCorePaint.color = Color.argb(boltAlpha, 248, 252, 255)
            canvas.drawPath(lightningPath, lightningGlowPaint)
            canvas.drawPath(lightningPath, lightningCorePaint)
        }

        lightingIntensity *= 0.84f
    }

    private fun drawNightStars(canvas: Canvas, alphaMul: Float) {
        if (alphaMul <= 0.05f || effectsQuality == WeatherService.EFFECT_QUALITY_OFF) return
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f) return

        val compact = isCompactStrip()
        val starCount = when (effectsQuality) {
            WeatherService.EFFECT_QUALITY_LOW -> 14
            WeatherService.EFFECT_QUALITY_MEDIUM -> 24
            else -> stars.size
        }

        for (i in 0 until starCount) {
            val star = stars[i]
            val twinkle = 0.48f + 0.52f * ((sin(animationPhase * 2.0f + star.phase) + 1f) * 0.5f)
            val edgeFade = if (compact) (1f - (star.ny / 0.78f)).coerceIn(0.25f, 1f) else 1f
            val a = (170 * twinkle * alphaMul * edgeFade).toInt().coerceIn(0, 215)
            if (a <= 4) continue
            starPaint.color = if (star.warm) {
                Color.argb(a, 255, 242, 218)
            } else {
                Color.argb(a, 224, 238, 255)
            }
            val r = if (compact) star.radius * 0.72f else star.radius
            canvas.drawCircle(star.nx * w, star.ny * h, r, starPaint)
        }
    }

    /**
     * Stationary soft solar atmospheric bloom anchored at the sun corner — replaces the old
     * rotating god-ray cones that swept vertical light bars across the screen.
     */
    private fun drawSolarAtmosphericBloom(canvas: Canvas, alphaMul: Float) {
        if (alphaMul <= 0.02f || effectsQuality == WeatherService.EFFECT_QUALITY_OFF) return
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f) return

        val compact = isCompactStrip()
        val warmTint = when (timeBand) {
            TimeBand.DAWN -> Color.rgb(255, 194, 138)
            TimeBand.GOLDEN_HOUR -> Color.rgb(255, 182, 108)
            TimeBand.DUSK -> Color.rgb(232, 146, 178)
            else -> Color.rgb(255, 232, 176)
        }
        val bloomRadius = if (compact) w * 0.34f else w * 0.48f

        if (cachedSolarSheenShader == null || cachedSolarSheenColor != warmTint) {
            cachedSolarSheenColor = warmTint
            cachedSolarSheenShader = RadialGradient(
                celestialX, celestialY, bloomRadius,
                intArrayOf(
                    Color.argb(46, Color.red(warmTint), Color.green(warmTint), Color.blue(warmTint)),
                    Color.argb(18, Color.red(warmTint), Color.green(warmTint), Color.blue(warmTint)),
                    Color.argb(0, Color.red(warmTint), Color.green(warmTint), Color.blue(warmTint))
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        val breathe = 1f + 0.03f * sin(animationPhase * 0.8f)
        sheenPaint.shader = cachedSolarSheenShader
        sheenPaint.alpha = (225 * alphaMul).toInt().coerceIn(0, 225)
        canvas.withScale(breathe, breathe * if (compact) 0.58f else 0.85f, celestialX, celestialY) {
            drawCircle(celestialX, celestialY, bloomRadius, sheenPaint)
        }
        sheenPaint.shader = null
        sheenPaint.alpha = 255
    }

    private fun drawFrostVignette(canvas: Canvas, alphaMul: Float) {
        if (alphaMul <= 0.02f) return
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f) return

        if (cachedFrostShader == null) {
            val radius = maxOf(w, h) * 0.78f
            cachedFrostShader = RadialGradient(
                w / 2f, h / 2f, radius,
                intArrayOf(
                    Color.argb(0, 255, 255, 255),
                    Color.argb(44, 200, 225, 255)
                ),
                floatArrayOf(0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        paint.shader = cachedFrostShader
        paint.style = Paint.Style.FILL
        paint.alpha = (255 * alphaMul).toInt().coerceIn(0, 255)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        paint.alpha = 255
    }

    fun draw(canvas: Canvas) {
        drawBackgroundGradient(canvas)
        drawHorizonGlow(canvas)

        val t = easeInOut(transitionT)
        val fromAlpha = 1f - t
        val toAlpha = t

        if (!fromIsDay && (fromCategory == WeatherService.WeatherCategory.CLEAR || fromCategory == WeatherService.WeatherCategory.CLOUDY)) {
            drawNightStars(canvas, fromAlpha * if (fromCategory == WeatherService.WeatherCategory.CLEAR) 1f else 0.4f)
        }
        if (!toIsDay && (toCategory == WeatherService.WeatherCategory.CLEAR || toCategory == WeatherService.WeatherCategory.CLOUDY)) {
            drawNightStars(canvas, toAlpha * if (toCategory == WeatherService.WeatherCategory.CLEAR) 1f else 0.4f)
        }

        if (fromCategory == WeatherService.WeatherCategory.CLEAR && fromIsDay) drawSolarAtmosphericBloom(canvas, fromAlpha)
        if (toCategory == WeatherService.WeatherCategory.CLEAR && toIsDay) drawSolarAtmosphericBloom(canvas, toAlpha)

        if (drawCelestialBodies) {
            drawCelestialBody(canvas)
        }

        if (fromCategory == WeatherService.WeatherCategory.SNOWY || fromCategory == WeatherService.WeatherCategory.FOGGY) {
            drawFrostVignette(canvas, fromAlpha)
        }
        if (toCategory == WeatherService.WeatherCategory.SNOWY || toCategory == WeatherService.WeatherCategory.FOGGY) {
            drawFrostVignette(canvas, toAlpha)
        }

        drawSpecialEffects(canvas)
        drawLightningFlash(canvas)
    }

    private fun drawBackgroundGradient(canvas: Canvas) {
        val w = view.width
        val h = view.height
        if (w <= 0 || h <= 0) return

        val compact = isCompactStrip()
        if (cachedBgGradient == null || gradientPhase != transitionT || gradientBand != timeBand) {
            val destination = getGradientColors(toCategory, toIsDay, compact)
            val palette = if (transitionT >= 1f) destination else blendGradients(
                getGradientColors(fromCategory, fromIsDay, compact), destination, easeInOut(transitionT)
            )
            cachedBgGradient = LinearGradient(0f, 0f, 0f, h.toFloat(), palette.colors, palette.positions, Shader.TileMode.CLAMP)
            gradientAlpha = palette.baseAlpha
            gradientPhase = transitionT
            gradientBand = timeBand
        }

        val intensityAlphaBoost =
            ((fxParams.cloud.coerceIn(0, 100) / 100f) * 8f + (fxParams.humidity.coerceIn(0, 100) / 100f) * 5f).toInt()
        val dynamicAlpha = (gradientAlpha + intensityAlphaBoost).coerceIn(0, if (compact) 118 else 82)
        paint.shader = cachedBgGradient
        paint.style = Paint.Style.FILL
        paint.alpha = dynamicAlpha
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        paint.alpha = 255
    }

    private fun drawHorizonGlow(canvas: Canvas) {
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f) return

        val compact = isCompactStrip()
        if (cachedHorizonGlowShader == null) {
            val glowColor = resolvePalette(toCategory, toIsDay).glowColor
            val cx = if (compact) w * 0.72f else w * 0.5f
            val cy = if (compact) h * 0.84f else h * 0.92f
            val radius = if (compact) w * 0.36f else maxOf(w * 0.45f, h * 0.85f)
            cachedHorizonGlowShader = RadialGradient(
                cx, cy, radius,
                intArrayOf(
                    Color.argb(42, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                    Color.argb(14, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                    Color.argb(0, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor))
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        paint.shader = cachedHorizonGlowShader
        paint.style = Paint.Style.FILL
        paint.alpha = if (compact) 135 else 115
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        paint.alpha = 255
    }

    private data class GradientData(
        val colors: IntArray,
        val positions: FloatArray,
        val baseAlpha: Int
    )

    private fun getGradientColors(category: WeatherService.WeatherCategory, isDay: Boolean, compact: Boolean): GradientData {
        val palette = resolvePalette(category, isDay)
        val bottomHorizon = if (compact) {
            Color.argb(0, Color.red(palette.horizonColor), Color.green(palette.horizonColor), Color.blue(palette.horizonColor))
        } else {
            palette.horizonColor
        }
        return GradientData(
            colors = intArrayOf(
                palette.topColor,
                palette.midColor,
                blendColor(palette.horizonColor, Color.WHITE, if (isDay) 0.08f else 0.03f),
                bottomHorizon
            ),
            positions = if (compact) {
                floatArrayOf(0f, 0.36f, 0.76f, 1f)
            } else if (category == WeatherService.WeatherCategory.STORMY) {
                floatArrayOf(0f, 0.32f, 0.76f, 1f)
            } else {
                floatArrayOf(0f, 0.42f, 0.82f, 1f)
            },
            baseAlpha = palette.overlayAlpha
        )
    }

    private fun resolvePalette(category: WeatherService.WeatherCategory, isDay: Boolean): WeatherVisualPalette {
        return when (category) {
            WeatherService.WeatherCategory.CLEAR -> {
                if (isDay || timeBand == TimeBand.DAWN || timeBand == TimeBand.DUSK) {
                    val isDawnOrGolden = timeBand == TimeBand.DAWN || timeBand == TimeBand.GOLDEN_HOUR || timeBand == TimeBand.DUSK
                    val horizon = when (timeBand) {
                        TimeBand.DAWN -> Color.parseColor("#FFAE78")
                        TimeBand.GOLDEN_HOUR -> Color.parseColor("#F59B4E")
                        TimeBand.DUSK -> Color.parseColor("#C66B9E")
                        else -> accentHorizonColor
                    }
                    val mid = if (isDawnOrGolden) {
                        blendColor(accentPrimaryColor, Color.parseColor("#6B47B8"), 0.36f)
                    } else {
                        blendColor(accentPrimaryColor, Color.parseColor("#216BA0"), 0.44f)
                    }
                    WeatherVisualPalette(
                        topColor = blendColor(accentPrimaryColor, Color.parseColor("#0D2748"), 0.5f),
                        midColor = mid,
                        horizonColor = horizon,
                        glowColor = blendColor(horizon, Color.WHITE, 0.14f),
                        overlayAlpha = if (isDawnOrGolden) 64 else 52
                    )
                } else {
                    WeatherVisualPalette(
                        topColor = Color.parseColor("#050B18"),
                        midColor = blendColor(accentPrimaryColor, Color.parseColor("#112848"), 0.72f),
                        horizonColor = Color.parseColor("#1E4164"),
                        glowColor = Color.parseColor("#7AD7F0"),
                        overlayAlpha = 56
                    )
                }
            }
            WeatherService.WeatherCategory.CLOUDY -> WeatherVisualPalette(
                topColor = if (isDay) Color.parseColor("#213452") else Color.parseColor("#121D30"),
                midColor = if (isDay) Color.parseColor("#3E5470") else Color.parseColor("#1E2C42"),
                horizonColor = if (isDay) Color.parseColor("#7E90A5") else Color.parseColor("#334762"),
                glowColor = Color.parseColor("#B6C8DE"),
                overlayAlpha = 58
            )
            WeatherService.WeatherCategory.RAINY -> WeatherVisualPalette(
                topColor = if (isDay) 0xff193148.toInt() else 0xff0a1626.toInt(),
                midColor = if (isDay) 0xff345771.toInt() else 0xff182b41.toInt(),
                horizonColor = if (isDay) 0xff65879a.toInt() else 0xff33485f.toInt(),
                glowColor = Color.parseColor("#75CBE8"),
                overlayAlpha = 64
            )
            WeatherService.WeatherCategory.STORMY -> WeatherVisualPalette(
                topColor = Color.parseColor("#080E1A"),
                midColor = Color.parseColor("#121E36"),
                horizonColor = Color.parseColor("#243956"),
                glowColor = Color.parseColor("#88A8D9"),
                overlayAlpha = 72
            )
            WeatherService.WeatherCategory.SNOWY -> WeatherVisualPalette(
                topColor = if (isDay) Color.parseColor("#6B86A6") else Color.parseColor("#1E2E46"),
                midColor = if (isDay) Color.parseColor("#9AB3CE") else Color.parseColor("#334966"),
                horizonColor = if (isDay) Color.parseColor("#CADBF0") else Color.parseColor("#546F8F"),
                glowColor = Color.parseColor("#E8F2FF"),
                overlayAlpha = 60
            )
            WeatherService.WeatherCategory.FOGGY -> WeatherVisualPalette(
                topColor = if (isDay) Color.parseColor("#5C6C7D") else Color.parseColor("#1D2736"),
                midColor = if (isDay) Color.parseColor("#8796A5") else Color.parseColor("#39475A"),
                horizonColor = if (isDay) Color.parseColor("#B8C4D0") else Color.parseColor("#56667A"),
                glowColor = Color.parseColor("#D8E2EC"),
                overlayAlpha = 64
            )
        }
    }

    private fun blendGradients(a: GradientData, b: GradientData, t: Float): GradientData {
        val count = minOf(a.colors.size, b.colors.size)
        val colors = IntArray(count) { i -> lerpColor(a.colors[i], b.colors[i], t) }
        val positions = if (a.positions.size == b.positions.size) b.positions else FloatArray(count) { i ->
            (i.toFloat() / (count - 1).coerceAtLeast(1))
        }
        val baseAlpha = lerpInt(a.baseAlpha, b.baseAlpha, t)
        return GradientData(colors = colors, positions = positions, baseAlpha = baseAlpha)
    }

    private fun drawCelestialBody(canvas: Canvas) {
        val t = easeInOut(transitionT)
        val showFrom = !isOvercast(fromCategory)
        val showTo = !isOvercast(toCategory)
        if (!showFrom && !showTo) return

        val color = if (toIsDay) sunColor else moonColor
        val glowRadius = celestialRadius * 2.4f
        val pulseScale = 1f + sin(animationPhase) * 0.04f
        val currentGlowRadius = glowRadius * pulseScale

        val alphaMul = when {
            showFrom && showTo -> 1f
            showFrom && !showTo -> 1f - t
            !showFrom && showTo -> t
            else -> 0f
        }
        if (alphaMul <= 0.02f) return

        if (cachedCelestialGlowShader == null || cachedCelestialDay != toIsDay || cachedCelestialRadius != celestialRadius) {
            cachedCelestialDay = toIsDay
            cachedCelestialRadius = celestialRadius
            cachedCelestialGlowShader = RadialGradient(
                celestialX, celestialY, glowRadius,
                intArrayOf(
                    Color.argb(72, Color.red(color), Color.green(color), Color.blue(color)),
                    Color.argb(22, Color.red(color), Color.green(color), Color.blue(color)),
                    Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        paint.shader = cachedCelestialGlowShader
        paint.alpha = (255 * alphaMul).toInt().coerceIn(0, 255)
        canvas.drawCircle(celestialX, celestialY, currentGlowRadius, paint)
        paint.shader = null
        paint.alpha = 255

        if (toIsDay) drawSun(canvas, alphaMul) else drawMoon(canvas, alphaMul)
    }

    private fun drawSun(canvas: Canvas, alphaMul: Float) {
        if (cachedSunDiscShader == null) {
            cachedSunDiscShader = RadialGradient(
                celestialX, celestialY, celestialRadius * 1.45f,
                intArrayOf(
                    Color.argb(255, 255, 252, 232),
                    Color.argb(225, 255, 224, 130),
                    Color.argb(90, 255, 198, 72),
                    Color.argb(0, 255, 190, 60)
                ),
                floatArrayOf(0f, 0.42f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        paint.shader = cachedSunDiscShader
        paint.style = Paint.Style.FILL
        paint.alpha = (255 * alphaMul).toInt().coerceIn(0, 255)
        canvas.drawCircle(celestialX, celestialY, celestialRadius * 1.45f, paint)
        paint.shader = null
        paint.alpha = 255
    }

    private fun drawMoon(canvas: Canvas, alphaMul: Float) {
        paint.style = Paint.Style.FILL
        if (cachedMoonHaloShader == null) {
            cachedMoonHaloShader = RadialGradient(
                celestialX, celestialY, celestialRadius * 2.1f,
                intArrayOf(
                    Color.argb(60, 196, 222, 255),
                    Color.argb(0, 196, 222, 255)
                ),
                floatArrayOf(0.35f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        paint.shader = cachedMoonHaloShader
        paint.alpha = (255 * alphaMul).toInt().coerceIn(0, 255)
        canvas.drawCircle(celestialX, celestialY, celestialRadius * 2.1f, paint)
        paint.shader = null
        paint.alpha = 255

        // Lit moon sphere + subtle shadowed limb for depth
        paint.color = Color.argb((240 * alphaMul).toInt(), 234, 240, 252)
        canvas.drawCircle(celestialX, celestialY, celestialRadius * 0.85f, paint)

        val r = celestialRadius * 0.85f
        paint.color = Color.argb((38 * alphaMul).toInt(), 132, 148, 178)
        canvas.drawCircle(celestialX - r * 0.25f, celestialY - r * 0.14f, r * 0.20f, paint)
        canvas.drawCircle(celestialX + r * 0.24f, celestialY + r * 0.20f, r * 0.15f, paint)

        paint.color = Color.argb((75 * alphaMul).toInt(), 255, 255, 255)
        canvas.drawCircle(celestialX - r * 0.28f, celestialY - r * 0.28f, r * 0.36f, paint)
    }

    private fun drawSpecialEffects(canvas: Canvas) {
        val t = easeInOut(transitionT)
        drawSpecialEffectsForCategory(canvas, fromCategory, 1f - t)
        drawSpecialEffectsForCategory(canvas, toCategory, t)
    }

    private fun drawSpecialEffectsForCategory(canvas: Canvas, category: WeatherService.WeatherCategory, alphaMul: Float) {
        if (alphaMul <= 0.02f) return
        when (category) {
            WeatherService.WeatherCategory.SNOWY -> drawSnowSparkle(canvas, alphaMul)
            WeatherService.WeatherCategory.STORMY -> drawStormDarkness(canvas, alphaMul)
            else -> Unit
        }
    }

    private fun drawSnowSparkle(canvas: Canvas, alphaMul: Float) {
        paint.style = Paint.Style.FILL
        val sparkleCount = if (effectsQuality == WeatherService.EFFECT_QUALITY_LOW) 8 else 14
        val w = view.width.toFloat().coerceAtLeast(1f)
        val h = view.height.toFloat().coerceAtLeast(1f)
        for (i in 0 until sparkleCount) {
            val x = (w * ((i * 0.09f + 0.05f) + sin(animationPhase * 0.7f + i) * 0.03f)) % w
            val y = (h * ((i * 0.13f + 0.1f) % 0.85f))
            val size = (if (isCompactStrip()) 1.2f else 1.8f) + sin(animationPhase * 1.8f + i) * 0.5f
            paint.color = Color.argb(((80 + sin(animationPhase * 2.5f + i) * 40) * alphaMul).toInt().coerceIn(0, 220), 255, 255, 255)
            canvas.drawCircle(x, y, size, paint)
        }
    }

    private fun drawStormDarkness(canvas: Canvas, alphaMul: Float) {
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f) return

        if (isCompactStrip()) {
            if (cachedStormGradient == null) {
                cachedStormGradient = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(Color.argb(64, 4, 8, 18), Color.argb(28, 6, 12, 24), Color.argb(0, 6, 12, 24)),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            paint.shader = cachedStormGradient
            paint.alpha = (255 * alphaMul).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
            paint.alpha = 255
        } else {
            paint.color = Color.argb((26 * alphaMul).toInt(), 4, 8, 18)
            paint.style = Paint.Style.FILL
            canvas.drawRect(0f, 0f, w, h, paint)
        }
    }

    fun onSizeChanged(width: Int, height: Int) {
        if (width != cachedWidth || height != cachedHeight) {
            cachedWidth = width
            cachedHeight = height
            cachedBgGradient = null
            cachedHorizonGlowShader = null
            cachedCelestialGlowShader = null
            cachedSunDiscShader = null
            cachedSolarSheenShader = null
            cachedMoonHaloShader = null
            cachedFrostShader = null
            cachedStormGradient = null
        }
        updateCelestialPosition()
    }

    private fun isOvercast(category: WeatherService.WeatherCategory): Boolean {
        return category == WeatherService.WeatherCategory.RAINY ||
            category == WeatherService.WeatherCategory.SNOWY ||
            category == WeatherService.WeatherCategory.CLOUDY ||
            category == WeatherService.WeatherCategory.FOGGY ||
            category == WeatherService.WeatherCategory.STORMY
    }

    private fun lerpInt(a: Int, b: Int, t: Float): Int {
        val next = (a + (b - a) * t).toInt()
        return if (next == a && t > 0f) a + b.compareTo(a) else next
    }

    private fun lerpColor(a: Int, b: Int, t: Float): Int {
        val ar = Color.red(a); val ag = Color.green(a); val ab = Color.blue(a); val aa = Color.alpha(a)
        val br = Color.red(b); val bg = Color.green(b); val bb = Color.blue(b); val ba = Color.alpha(b)
        return Color.argb(
            lerpInt(aa, ba, t),
            lerpInt(ar, br, t),
            lerpInt(ag, bg, t),
            lerpInt(ab, bb, t)
        )
    }

    private fun easeInOut(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }

    private fun blendColor(from: Int, to: Int, factor: Float): Int {
        val t = factor.coerceIn(0f, 1f)
        return Color.argb(
            lerpInt(Color.alpha(from), Color.alpha(to), t),
            lerpInt(Color.red(from), Color.red(to), t),
            lerpInt(Color.green(from), Color.green(to), t),
            lerpInt(Color.blue(from), Color.blue(to), t)
        )
    }

    private fun resolveTimeBand(isDay: Boolean): TimeBand {
        val now = System.currentTimeMillis()
        val sunrise = sunriseEpochMs
        val sunset = sunsetEpochMs
        if (sunrise != null && sunset != null && sunrise < sunset) {
            val window = 45 * 60 * 1000L
            return when {
                now in (sunrise - window)..(sunrise + window) -> TimeBand.DAWN
                now in (sunset - window)..sunset -> TimeBand.GOLDEN_HOUR
                now in sunset..(sunset + window) -> TimeBand.DUSK
                now in sunrise..sunset -> TimeBand.DAY
                else -> TimeBand.NIGHT
            }
        }
        if (!isDay) return TimeBand.NIGHT
        val tz = locationTimeZoneId?.let { runCatching { TimeZone.getTimeZone(it) }.getOrNull() }
            ?: TimeZone.getDefault()
        val hour = Calendar.getInstance(tz).get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..7 -> TimeBand.DAWN
            in 17..18 -> TimeBand.GOLDEN_HOUR
            in 19..20 -> TimeBand.DUSK
            in 8..16 -> TimeBand.DAY
            else -> TimeBand.NIGHT
        }
    }
}
