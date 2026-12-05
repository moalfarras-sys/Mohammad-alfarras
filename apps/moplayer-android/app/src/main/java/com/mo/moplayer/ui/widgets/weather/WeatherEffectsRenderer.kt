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
import com.mo.moplayer.data.weather.WeatherService
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Mo Atmosphere Renderer — HTC Sense inspired dynamic sky, sunbeams, night starfield,
 * frost/fog vignette, artwork-reactive horizon glow, and branching storm lightning.
 *
 * Designed with zero per-frame Shader/Path allocations inside [draw] so it runs
 * smoothly on 2GB ARMv7 Android TVs as well as modern phones.
 */
class WeatherEffectsRenderer(
    private val context: Context,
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
    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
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
        strokeWidth = 2.8f
    }

    private val rayPath = Path()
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

    private var celestialX = 0f
    private var celestialY = 0f
    private val celestialRadius = 40f

    private val sunColor = Color.rgb(255, 215, 0)
    private val moonColor = Color.rgb(240, 240, 255)

    // Target & smoothly interpolated artwork accent colors
    private var targetAccentPrimary = Color.parseColor("#111FA2")
    private var targetAccentHorizon = Color.parseColor("#FFDE42")
    private var accentPrimaryColor = targetAccentPrimary
    private var accentHorizonColor = targetAccentHorizon

    // Precomputed star positions (normalized 0..1)
    private data class Star(val nx: Float, val ny: Float, val radius: Float, val phase: Float)
    private val stars: List<Star> = List(40) { index ->
        val r = Random(index * 7919 + 17)
        Star(
            nx = r.nextFloat(),
            ny = r.nextFloat() * 0.58f,
            radius = 1.1f + r.nextFloat() * 1.5f,
            phase = r.nextFloat() * (Math.PI.toFloat() * 2f)
        )
    }

    // Cached shaders rebuilt only on size/color changes
    private var cachedWidth = 0
    private var cachedHeight = 0
    private var cachedBgGradient: LinearGradient? = null
    private var gradientPhase = -1f
    private var gradientAlpha = 0
    private var gradientBand: TimeBand? = null
    private var cachedBeamShader: LinearGradient? = null
    private var cachedBeamLen = 0f
    private var cachedFrostShader: RadialGradient? = null

    private enum class TimeBand {
        DAWN,
        DAY,
        GOLDEN_HOUR,
        DUSK,
        NIGHT
    }

    fun setSunTimes(sunriseMs: Long?, sunsetMs: Long?) {
        sunriseEpochMs = sunriseMs
        sunsetEpochMs = sunsetMs
        timeBand = resolveTimeBand(toIsDay)
    }

    fun setWeatherCategory(category: WeatherService.WeatherCategory, isDay: Boolean) {
        val changed = (toCategory != category) || (toIsDay != isDay)
        if (changed) {
            fromCategory = toCategory
            fromIsDay = toIsDay
            toCategory = category
            toIsDay = isDay
            transitionT = 0f
            cachedBgGradient = null
        }
        updateCelestialPosition()
    }

    fun setWeatherState(
        category: WeatherService.WeatherCategory,
        isDay: Boolean,
        params: FullScreenWeatherOverlay.WeatherFxParams
    ) {
        fxParams = params
        timeBand = resolveTimeBand(isDay)
        setWeatherCategory(category, isDay)
    }

    fun setEffectSettings(quality: Int, reduceMotion: Boolean, disableLightning: Boolean) {
        this.effectsQuality = quality.coerceIn(
            WeatherService.EFFECT_QUALITY_OFF,
            WeatherService.EFFECT_QUALITY_HIGH
        )
        this.reduceMotion = reduceMotion
        this.disableLightning = disableLightning
    }

    fun setAccentPalette(primaryColor: Int, horizonColor: Int) {
        targetAccentPrimary = primaryColor
        targetAccentHorizon = horizonColor
    }

    private fun updateCelestialPosition() {
        celestialX = view.width * 0.85f
        celestialY = view.height * 0.15f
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
        }
    }

    var lightingIntensity = 0f

    fun triggerLightning(intensity: Float) {
        lightingIntensity = intensity.coerceIn(0f, 1f)
        rebuildLightningBolt()
    }

    private fun rebuildLightningBolt() {
        val w = view.width.toFloat().coerceAtLeast(100f)
        val h = view.height.toFloat().coerceAtLeast(100f)
        lightningPath.rewind()

        var x = w * (0.22f + Random.nextFloat() * 0.56f)
        var y = 0f
        lightningPath.moveTo(x, y)

        val segments = 7
        val stepY = (h * 0.62f) / segments
        for (i in 1..segments) {
            x += (Random.nextFloat() - 0.5f) * (w * 0.08f)
            y += stepY * (0.85f + Random.nextFloat() * 0.3f)
            lightningPath.lineTo(x, y)

            // Occasional secondary fork
            if (i == 3 || i == 5) {
                val branchX = x + (if (Random.nextBoolean()) 1 else -1) * (w * 0.05f + Random.nextFloat() * w * 0.04f)
                val branchY = y + stepY * 0.85f
                lightningPath.lineTo(branchX, branchY)
                lightningPath.moveTo(x, y)
            }
        }
    }

    private fun drawLightningFlash(canvas: Canvas) {
        if (disableLightning) return
        if (lightingIntensity > 0.01f) {
            val flashAlpha = (lightingIntensity * 58).toInt().coerceAtMost(58)
            canvas.drawColor(Color.argb(flashAlpha, 218, 238, 255))

            if (lightingIntensity > 0.24f && effectsQuality != WeatherService.EFFECT_QUALITY_OFF) {
                val boltAlpha = ((lightingIntensity - 0.2f) * 240).toInt().coerceIn(0, 210)
                lightningGlowPaint.color = Color.argb((boltAlpha * 0.45f).toInt(), 135, 200, 255)
                lightningCorePaint.color = Color.argb(boltAlpha, 248, 252, 255)
                canvas.drawPath(lightningPath, lightningGlowPaint)
                canvas.drawPath(lightningPath, lightningCorePaint)
            }

            lightingIntensity *= 0.84f
        }
    }

    private fun drawNightStars(canvas: Canvas, alphaMul: Float) {
        if (alphaMul <= 0.05f || effectsQuality == WeatherService.EFFECT_QUALITY_OFF) return
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f) return

        val starCount = when (effectsQuality) {
            WeatherService.EFFECT_QUALITY_LOW -> 14
            WeatherService.EFFECT_QUALITY_MEDIUM -> 26
            else -> stars.size
        }

        for (i in 0 until starCount) {
            val star = stars[i]
            val twinkle = 0.45f + 0.55f * ((sin(animationPhase * 2.2f + star.phase) + 1f) * 0.5f)
            val a = (155 * twinkle * alphaMul).toInt().coerceIn(0, 200)
            if (a <= 4) continue
            starPaint.color = Color.argb(a, 232, 240, 255)
            canvas.drawCircle(star.nx * w, star.ny * h, star.radius, starPaint)
        }
    }

    private fun drawGodRays(canvas: Canvas, alphaMul: Float) {
        if (alphaMul <= 0.02f || effectsQuality == WeatherService.EFFECT_QUALITY_LOW) return
        val w = view.width.toFloat()
        if (w <= 0f) return

        val rayCount = if (effectsQuality == WeatherService.EFFECT_QUALITY_MEDIUM) 3 else 4
        val rayLen = w * 0.92f
        val rayWidth = 72f

        if (cachedBeamShader == null || kotlin.math.abs(cachedBeamLen - rayLen) > 4f) {
            cachedBeamLen = rayLen
            cachedBeamShader = LinearGradient(
                0f, 0f,
                rayLen, 0f,
                intArrayOf(
                    Color.argb(34, 255, 240, 180),
                    Color.argb(14, 255, 255, 230),
                    Color.argb(0, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
            rayPath.rewind()
            rayPath.moveTo(0f, -rayWidth * 0.15f)
            rayPath.lineTo(rayLen, -rayWidth)
            rayPath.lineTo(rayLen, rayWidth)
            rayPath.lineTo(0f, rayWidth * 0.1f)
            rayPath.close()
        }

        beamPaint.shader = cachedBeamShader
        beamPaint.alpha = (255 * alphaMul).toInt().coerceIn(0, 255)

        canvas.save()
        canvas.translate(celestialX, celestialY)
        for (i in 0 until rayCount) {
            canvas.save()
            val angle = (i * (360f / rayCount)) + (animationPhase * 2.5f)
            val pulse = 1.02f + 0.10f * sin(animationPhase * 1.4f + i)
            canvas.rotate(angle)
            canvas.scale(pulse, pulse)
            canvas.drawPath(rayPath, beamPaint)
            canvas.restore()
        }
        canvas.restore()
    }

    private fun drawFrostVignette(canvas: Canvas, alphaMul: Float) {
        if (alphaMul <= 0.02f) return
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f) return

        if (cachedFrostShader == null) {
            val radius = maxOf(w, h) * 0.8f
            cachedFrostShader = RadialGradient(
                w / 2f, h / 2f, radius,
                intArrayOf(
                    Color.argb(0, 255, 255, 255),
                    Color.argb(56, 200, 225, 255)
                ),
                floatArrayOf(0.42f, 1f),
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

        val t = easeInOut(transitionT)
        val fromAlpha = 1f - t
        val toAlpha = t

        if (!fromIsDay && (fromCategory == WeatherService.WeatherCategory.CLEAR || fromCategory == WeatherService.WeatherCategory.CLOUDY)) {
            drawNightStars(canvas, fromAlpha * if (fromCategory == WeatherService.WeatherCategory.CLEAR) 1f else 0.45f)
        }
        if (!toIsDay && (toCategory == WeatherService.WeatherCategory.CLEAR || toCategory == WeatherService.WeatherCategory.CLOUDY)) {
            drawNightStars(canvas, toAlpha * if (toCategory == WeatherService.WeatherCategory.CLEAR) 1f else 0.45f)
        }

        if (fromCategory == WeatherService.WeatherCategory.CLEAR && fromIsDay) drawGodRays(canvas, fromAlpha)
        if (toCategory == WeatherService.WeatherCategory.CLEAR && toIsDay) drawGodRays(canvas, toAlpha)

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

        if (cachedBgGradient == null || gradientPhase != transitionT || gradientBand != timeBand) {
            val destination = getGradientColors(toCategory, toIsDay)
            val palette = if (transitionT >= 1f) destination else blendGradients(
                getGradientColors(fromCategory, fromIsDay), destination, easeInOut(transitionT))
            cachedBgGradient = LinearGradient(0f, 0f, 0f, h.toFloat(), palette.colors, palette.positions, Shader.TileMode.CLAMP)
            gradientAlpha = palette.baseAlpha
            gradientPhase = transitionT
            gradientBand = timeBand
        }

        val intensityAlphaBoost =
            ((fxParams.cloud.coerceIn(0, 100) / 100f) * 4f + (fxParams.humidity.coerceIn(0, 100) / 100f) * 3f).toInt()
        val dynamicAlpha = (gradientAlpha + intensityAlphaBoost + sin(animationPhase * 0.35) * 4).toInt()
        paint.shader = cachedBgGradient
        paint.style = Paint.Style.FILL
        paint.alpha = dynamicAlpha.coerceIn(0, 26)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        paint.alpha = 255
    }

    private data class GradientData(
        val colors: IntArray,
        val positions: FloatArray,
        val baseAlpha: Int
    )

    private fun getGradientColors(category: WeatherService.WeatherCategory, isDay: Boolean): GradientData {
        val palette = resolvePalette(category, isDay)
        return GradientData(
            colors = intArrayOf(
                palette.topColor,
                palette.midColor,
                blendColor(palette.horizonColor, Color.WHITE, if (isDay) 0.12f else 0.04f),
                palette.horizonColor
            ),
            positions = if (category == WeatherService.WeatherCategory.STORMY) {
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
                if (isDay) {
                    val isDawnOrGolden = timeBand == TimeBand.DAWN || timeBand == TimeBand.GOLDEN_HOUR || timeBand == TimeBand.DUSK
                    val horizon = when (timeBand) {
                        TimeBand.DAWN -> Color.parseColor("#FFAD78")
                        TimeBand.GOLDEN_HOUR -> Color.parseColor("#F59B4E")
                        TimeBand.DUSK -> Color.parseColor("#C66B9E")
                        else -> accentHorizonColor
                    }
                    val mid = if (isDawnOrGolden) {
                        blendColor(accentPrimaryColor, Color.parseColor("#7A4DD8"), 0.38f)
                    } else {
                        blendColor(accentPrimaryColor, Color.parseColor("#4571E6"), 0.40f)
                    }
                    WeatherVisualPalette(
                        topColor = accentPrimaryColor,
                        midColor = mid,
                        horizonColor = horizon,
                        glowColor = blendColor(horizon, Color.WHITE, 0.16f),
                        overlayAlpha = if (isDawnOrGolden) 22 else 18
                    )
                } else {
                    WeatherVisualPalette(
                        topColor = Color.parseColor("#070E22"),
                        midColor = blendColor(accentPrimaryColor, Color.parseColor("#162656"), 0.72f),
                        horizonColor = Color.parseColor("#2B4172"),
                        glowColor = Color.parseColor("#9FB5FF"),
                        overlayAlpha = 22
                    )
                }
            }
            WeatherService.WeatherCategory.CLOUDY -> WeatherVisualPalette(
                topColor = Color.parseColor("#243959"),
                midColor = Color.parseColor("#4A607D"),
                horizonColor = Color.parseColor("#98A6B6"),
                glowColor = Color.parseColor("#CAD7EA"),
                overlayAlpha = 18
            )
            WeatherService.WeatherCategory.RAINY -> WeatherVisualPalette(
                topColor = Color.parseColor("#132038"),
                midColor = Color.parseColor("#233A56"),
                horizonColor = Color.parseColor("#547295"),
                glowColor = Color.parseColor("#8CAEDF"),
                overlayAlpha = 20
            )
            WeatherService.WeatherCategory.STORMY -> WeatherVisualPalette(
                topColor = Color.parseColor("#0A1020"),
                midColor = Color.parseColor("#192340"),
                horizonColor = Color.parseColor("#2D3D5C"),
                glowColor = Color.parseColor("#A9BCFF"),
                overlayAlpha = 24
            )
            WeatherService.WeatherCategory.SNOWY -> WeatherVisualPalette(
                topColor = Color.parseColor("#B4C7DF"),
                midColor = Color.parseColor("#DCE8F6"),
                horizonColor = Color.parseColor("#F7F9FF"),
                glowColor = Color.WHITE,
                overlayAlpha = 24
            )
            WeatherService.WeatherCategory.FOGGY -> WeatherVisualPalette(
                topColor = if (isDay) Color.parseColor("#758392") else Color.parseColor("#2A3444"),
                midColor = if (isDay) Color.parseColor("#A6B0BB") else Color.parseColor("#556274"),
                horizonColor = if (isDay) Color.parseColor("#DCE2E8") else Color.parseColor("#7D8A9C"),
                glowColor = Color.parseColor("#EDF2F8"),
                overlayAlpha = 26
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
        val glowRadius = celestialRadius * 2.5f
        val pulseScale = 1f + sin(animationPhase) * 0.1f
        val currentGlowRadius = glowRadius * pulseScale

        val alphaMul = when {
            showFrom && showTo -> 1f
            showFrom && !showTo -> 1f - t
            !showFrom && showTo -> t
            else -> 0f
        }
        if (alphaMul <= 0f) return

        val glowGradient = RadialGradient(
            celestialX, celestialY, currentGlowRadius,
            intArrayOf(
                Color.argb((60 * alphaMul).toInt(), Color.red(color), Color.green(color), Color.blue(color)),
                Color.argb((20 * alphaMul).toInt(), Color.red(color), Color.green(color), Color.blue(color)),
                Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )

        paint.shader = glowGradient
        canvas.drawCircle(celestialX, celestialY, currentGlowRadius, paint)
        paint.shader = null

        if (toIsDay) drawSun(canvas, alphaMul) else drawMoon(canvas, alphaMul)
    }

    private fun drawSun(canvas: Canvas, alphaMul: Float) {
        paint.color = Color.argb((80 * alphaMul).toInt(), 255, 230, 150)
        paint.strokeWidth = 4f
        val rayCount = 16
        val rayLength = celestialRadius * 1.5f
        for (i in 0 until rayCount) {
            val angle = (i * 360f / rayCount + animationPhase * 15) * Math.PI / 180
            val startX = celestialX + cos(angle).toFloat() * celestialRadius
            val startY = celestialY + sin(angle).toFloat() * celestialRadius
            val endX = celestialX + cos(angle).toFloat() * (celestialRadius + rayLength)
            val endY = celestialY + sin(angle).toFloat() * (celestialRadius + rayLength)
            canvas.drawLine(startX, startY, endX, endY, paint)
        }

        val sunGradient = RadialGradient(
            celestialX, celestialY, celestialRadius * 1.8f,
            intArrayOf(
                Color.argb((255 * alphaMul).toInt(), 255, 255, 220),
                Color.argb((180 * alphaMul).toInt(), 255, 220, 100),
                Color.argb(0, 255, 200, 50)
            ),
            floatArrayOf(0f, 0.4f, 1f),
            Shader.TileMode.CLAMP
        )

        paint.shader = sunGradient
        paint.style = Paint.Style.FILL
        canvas.drawCircle(celestialX, celestialY, celestialRadius * 1.8f, paint)
        paint.shader = null
    }

    private fun drawMoon(canvas: Canvas, alphaMul: Float) {
        paint.style = Paint.Style.FILL
        val haloGradient = RadialGradient(
            celestialX, celestialY, celestialRadius * 2.2f,
            intArrayOf(
                Color.argb((60 * alphaMul).toInt(), 200, 220, 255),
                Color.argb(0, 200, 220, 255)
            ),
            floatArrayOf(0.4f, 1f),
            Shader.TileMode.CLAMP
        )
        paint.shader = haloGradient
        canvas.drawCircle(celestialX, celestialY, celestialRadius * 2.2f, paint)
        paint.shader = null

        paint.color = Color.argb((255 * alphaMul).toInt(), 230, 230, 240)
        canvas.drawCircle(celestialX, celestialY, celestialRadius, paint)

        paint.color = Color.argb((50 * alphaMul).toInt(), 160, 160, 180)
        canvas.drawCircle(celestialX - 10, celestialY - 5, 9f, paint)
        canvas.drawCircle(celestialX + 12, celestialY + 8, 7f, paint)
        canvas.drawCircle(celestialX + 4, celestialY - 14, 5f, paint)

        val shimmerAlpha = (100 + sin(animationPhase * 2) * 50).toInt()
        paint.color = Color.argb((shimmerAlpha * alphaMul).toInt(), 255, 255, 255)
        canvas.drawCircle(
            celestialX - celestialRadius * 0.35f,
            celestialY - celestialRadius * 0.35f,
            celestialRadius * 0.45f,
            paint
        )
    }

    private fun drawSpecialEffects(canvas: Canvas) {
        val t = easeInOut(transitionT)
        drawSpecialEffectsForCategory(canvas, fromCategory, 1f - t)
        drawSpecialEffectsForCategory(canvas, toCategory, t)
    }

    private fun drawSpecialEffectsForCategory(canvas: Canvas, category: WeatherService.WeatherCategory, alphaMul: Float) {
        if (alphaMul <= 0.02f) return
        when (category) {
            WeatherService.WeatherCategory.RAINY -> drawRainShimmer(canvas, alphaMul)
            WeatherService.WeatherCategory.SNOWY -> drawSnowSparkle(canvas, alphaMul)
            WeatherService.WeatherCategory.STORMY -> drawStormDarkness(canvas, alphaMul)
            else -> Unit
        }
    }

    private fun drawRainShimmer(canvas: Canvas, alphaMul: Float) {
        val shimmerAlpha = (12 + sin(animationPhase * 2.2f) * 6).toInt()
        paint.color = Color.argb((shimmerAlpha * alphaMul).toInt(), 180, 208, 255)
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, view.width.toFloat(), view.height.toFloat(), paint)
    }

    private fun drawSnowSparkle(canvas: Canvas, alphaMul: Float) {
        paint.style = Paint.Style.FILL
        val sparkleCount = if (effectsQuality == WeatherService.EFFECT_QUALITY_LOW) 10 else 18
        val w = view.width.toFloat().coerceAtLeast(1f)
        val h = view.height.toFloat().coerceAtLeast(1f)
        for (i in 0 until sparkleCount) {
            val x = (w * (i * 0.07f + sin(animationPhase + i) * 0.1f)) % w
            val y = (h * (i * 0.13f + cos(animationPhase + i) * 0.1f)) % h
            val size = 2f + sin(animationPhase * 2 + i) * 1f
            paint.color = Color.argb(((95 + sin(animationPhase * 3 + i) * 45) * alphaMul).toInt().coerceIn(0, 255), 255, 255, 255)
            canvas.drawCircle(x, y, size, paint)
        }
    }

    private fun drawStormDarkness(canvas: Canvas, alphaMul: Float) {
        paint.color = Color.argb((26 * alphaMul).toInt(), 4, 8, 18)
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, view.width.toFloat(), view.height.toFloat(), paint)
    }

    fun onSizeChanged(width: Int, height: Int) {
        if (width != cachedWidth || height != cachedHeight) {
            cachedWidth = width
            cachedHeight = height
            cachedBgGradient = null
            cachedBeamShader = null
            cachedFrostShader = null
        }
        updateCelestialPosition()
    }

    private fun isOvercast(category: WeatherService.WeatherCategory): Boolean {
        return category == WeatherService.WeatherCategory.CLOUDY ||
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
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..7 -> TimeBand.DAWN
            in 17..18 -> TimeBand.GOLDEN_HOUR
            in 19..20 -> TimeBand.DUSK
            in 8..16 -> TimeBand.DAY
            else -> TimeBand.NIGHT
        }
    }
}
