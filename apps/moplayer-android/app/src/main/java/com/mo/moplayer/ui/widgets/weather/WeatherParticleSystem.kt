package com.mo.moplayer.ui.widgets.weather

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import com.mo.moplayer.data.weather.WeatherService
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Mo Atmosphere Particle & HTC-Sense Glass Physics System
 *
 * - 3-depth parallax tapered rain streaks + subtle horizon splash ripples
 * - Pre-baked sculpted multi-lobe volumetric cumulus cloud sprites (day / night / storm tones)
 * - Feathered elongated horizon fog bands and crisp swaying snowflakes
 * - Glass condensation droplets & signature windshield wiper sweep in Rain/Storm
 */
class WeatherParticleSystem(
    @Suppress("UNUSED_PARAMETER") private val context: Context,
    private val view: View,
    private val onLightningFlash: (Float) -> Unit = {}
) {
    private val particles = mutableListOf<Particle>()
    private val particlePool = mutableListOf<Particle>()
    private val screenDroplets = mutableListOf<ScreenDroplet>()
    private val rainSplashes = mutableListOf<RainSplash>()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dropletHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val wiperArmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val wiperBladePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val wiperWakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val srcCloudRect = Rect(0, 0, CLOUD_TEX_W, CLOUD_TEX_H)
    private val srcFogRect = Rect(0, 0, FOG_TEX_W, FOG_TEX_H)
    private val dstRect = RectF()
    private val splashRect = RectF()

    private val cloudBitmaps = mutableMapOf<CloudTone, Bitmap>()
    private var fogBandBitmap: Bitmap? = null

    private enum class CloudTone {
        DAY,
        NIGHT,
        STORM
    }

    private var currentCategory = WeatherService.WeatherCategory.CLEAR
    private var isDay = true

    private var windSpeedKph: Double = 0.0
    private var windDegree: Int = 0
    private var humidity: Int = 0
    private var precipMm: Double = 0.0
    private var cloud: Int = 0

    private var windX: Float = 0.16f
    private var targetParticleCount: Int = 0

    // Lightning state
    private var lightningActive = false
    private var lightningAlpha = 0
    private val lightningPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    // HTC-Sense windshield wiper sweep state
    private var wiperSweeping = false
    private var wiperProgress = 0f // 0..1 forward, 1..2 return
    private var wiperCooldownFrames = 110

    companion object {
        private const val CLOUD_TEX_W = 240
        private const val CLOUD_TEX_H = 112
        private const val FOG_TEX_W = 280
        private const val FOG_TEX_H = 92
        private const val MAX_POOL_SIZE = 320
        private const val MAX_SPLASHES = 28

        private val MAX_PARTICLES_BY_QUALITY = mapOf(
            WeatherService.EFFECT_QUALITY_LOW to 32,
            WeatherService.EFFECT_QUALITY_MEDIUM to 72,
            WeatherService.EFFECT_QUALITY_HIGH to 124
        )
        private val MAX_DROPLETS_BY_QUALITY = mapOf(
            WeatherService.EFFECT_QUALITY_LOW to 8,
            WeatherService.EFFECT_QUALITY_MEDIUM to 14,
            WeatherService.EFFECT_QUALITY_HIGH to 22
        )
        private const val RAIN_SPEED = 16f
        private const val SNOW_SPEED = 3.4f
        private const val CLOUD_SPEED = 0.65f
        private const val SNOW_ALPHA = 155
    }

    private var effectsQuality = WeatherService.EFFECT_QUALITY_MEDIUM
    private var reduceMotion = false
    private var disableLightning = false
    private var scrollOffsetY = 0f
    private var parallaxFactor = 0.14f

    init {
        paint.isDither = true
        paint.strokeCap = Paint.Cap.ROUND
    }

    private fun stripScale(h: Float): Float =
        if (isWeatherHorizon(view.width, h)) (h / 320f).coerceIn(0.34f, 0.72f) else 1f

    private fun isCompactStrip(h: Float): Boolean = isWeatherHorizon(view.width, h)

    fun setScrollOffset(y: Int) {
        scrollOffsetY = y.toFloat()
    }

    fun setEffectSettings(quality: Int, reduceMotion: Boolean, disableLightning: Boolean) {
        this.effectsQuality = quality.coerceIn(
            WeatherService.EFFECT_QUALITY_OFF,
            WeatherService.EFFECT_QUALITY_HIGH
        )
        this.reduceMotion = reduceMotion
        this.disableLightning = disableLightning
        parallaxFactor = if (reduceMotion) 0f else 0.14f
        targetParticleCount = computeTargetParticleCount()
        syncScreenDroplets()
    }

    fun setWeatherState(
        category: WeatherService.WeatherCategory,
        isDay: Boolean,
        params: FullScreenWeatherOverlay.WeatherFxParams
    ) {
        val categoryChanged = this.currentCategory != category || this.isDay != isDay
        this.currentCategory = category
        this.isDay = isDay

        setIntensity(params)
        initializeParticles()
        if (categoryChanged) {
            rainSplashes.clear()
            if (category == WeatherService.WeatherCategory.RAINY || category == WeatherService.WeatherCategory.STORMY) {
                wiperCooldownFrames = 26
            } else {
                wiperSweeping = false
                screenDroplets.clear()
            }
        }
        syncScreenDroplets()
    }

    fun triggerWiperSweep() {
        if (reduceMotion || effectsQuality == WeatherService.EFFECT_QUALITY_OFF) return
        if (!wiperSweeping) {
            wiperSweeping = true
            wiperProgress = 0f
        }
    }

    fun cleanup() {
        particlePool.addAll(particles.filter { particlePool.size < MAX_POOL_SIZE })
        particles.clear()
        screenDroplets.clear()
        rainSplashes.clear()
        wiperSweeping = false
        cloudBitmaps.values.forEach { if (!it.isRecycled) it.recycle() }
        cloudBitmaps.clear()
        fogBandBitmap?.recycle()
        fogBandBitmap = null
    }

    private fun activeCloudTone(): CloudTone = when {
        currentCategory == WeatherService.WeatherCategory.STORMY -> CloudTone.STORM
        !isDay -> CloudTone.NIGHT
        else -> CloudTone.DAY
    }

    /**
     * Pre-bakes a multi-lobe volumetric cumulus sprite with a wide flat mist base, billowing
     * sunlit/moonlit crown lobes, and subtle cool underside depth.
     */
    private fun ensureCloudSprite(tone: CloudTone): Bitmap {
        cloudBitmaps[tone]?.let { if (!it.isRecycled) return it }
        val bmp = Bitmap.createBitmap(CLOUD_TEX_W, CLOUD_TEX_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        val (highlightRgb, bodyRgb, shadowRgb) = when (tone) {
            CloudTone.DAY -> Triple(
                intArrayOf(252, 254, 255),
                intArrayOf(228, 238, 250),
                intArrayOf(158, 178, 204)
            )
            CloudTone.NIGHT -> Triple(
                intArrayOf(178, 196, 224),
                intArrayOf(118, 138, 168),
                intArrayOf(64, 80, 108)
            )
            CloudTone.STORM -> Triple(
                intArrayOf(148, 164, 186),
                intArrayOf(88, 102, 124),
                intArrayOf(40, 50, 68)
            )
        }

        fun drawLobe(cx: Float, cy: Float, rx: Float, ry: Float, rgb: IntArray, centerAlpha: Int) {
            c.save()
            c.translate(cx, cy)
            c.scale(1f, ry / rx)
            p.shader = RadialGradient(
                0f, 0f, rx,
                intArrayOf(
                    Color.argb(centerAlpha, rgb[0], rgb[1], rgb[2]),
                    Color.argb((centerAlpha * 0.56f).toInt(), rgb[0], rgb[1], rgb[2]),
                    Color.argb(0, rgb[0], rgb[1], rgb[2])
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(0f, 0f, rx, p)
            c.restore()
        }

        // Cool flat-bottom cumulus base shadow
        drawLobe(CLOUD_TEX_W * 0.50f, CLOUD_TEX_H * 0.72f, CLOUD_TEX_W * 0.44f, CLOUD_TEX_H * 0.22f, shadowRgb, 175)
        drawLobe(CLOUD_TEX_W * 0.26f, CLOUD_TEX_H * 0.70f, CLOUD_TEX_W * 0.24f, CLOUD_TEX_H * 0.18f, shadowRgb, 145)
        drawLobe(CLOUD_TEX_W * 0.75f, CLOUD_TEX_H * 0.71f, CLOUD_TEX_W * 0.23f, CLOUD_TEX_H * 0.18f, shadowRgb, 145)

        // Mid cumulus shoulders
        drawLobe(CLOUD_TEX_W * 0.28f, CLOUD_TEX_H * 0.55f, CLOUD_TEX_W * 0.22f, CLOUD_TEX_H * 0.26f, bodyRgb, 195)
        drawLobe(CLOUD_TEX_W * 0.70f, CLOUD_TEX_H * 0.54f, CLOUD_TEX_W * 0.24f, CLOUD_TEX_H * 0.27f, bodyRgb, 195)
        drawLobe(CLOUD_TEX_W * 0.49f, CLOUD_TEX_H * 0.46f, CLOUD_TEX_W * 0.28f, CLOUD_TEX_H * 0.32f, bodyRgb, 220)

        // Sunlit/moonlit upper crown highlights
        drawLobe(CLOUD_TEX_W * 0.44f, CLOUD_TEX_H * 0.34f, CLOUD_TEX_W * 0.19f, CLOUD_TEX_H * 0.24f, highlightRgb, 210)
        drawLobe(CLOUD_TEX_W * 0.62f, CLOUD_TEX_H * 0.41f, CLOUD_TEX_W * 0.16f, CLOUD_TEX_H * 0.20f, highlightRgb, 175)
        drawLobe(CLOUD_TEX_W * 0.30f, CLOUD_TEX_H * 0.46f, CLOUD_TEX_W * 0.14f, CLOUD_TEX_H * 0.18f, highlightRgb, 160)

        cloudBitmaps[tone] = bmp
        return bmp
    }

    private fun ensureFogBandBitmap(): Bitmap {
        fogBandBitmap?.let { if (!it.isRecycled) return it }
        val bmp = Bitmap.createBitmap(FOG_TEX_W, FOG_TEX_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.save()
        c.translate(FOG_TEX_W * 0.5f, FOG_TEX_H * 0.5f)
        c.scale(1f, (FOG_TEX_H * 0.48f) / (FOG_TEX_W * 0.48f))
        p.shader = RadialGradient(
            0f, 0f, FOG_TEX_W * 0.48f,
            intArrayOf(
                Color.argb(175, 224, 232, 242),
                Color.argb(85, 214, 224, 236),
                Color.argb(0, 214, 224, 236)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(0f, 0f, FOG_TEX_W * 0.48f, p)
        c.restore()
        fogBandBitmap = bmp
        return bmp
    }

    private fun initializeParticles() {
        particlePool.addAll(particles.filter { particlePool.size < MAX_POOL_SIZE })
        particles.clear()
        targetParticleCount = computeTargetParticleCount()
        repeat(targetParticleCount) {
            particles.add(createParticle())
        }
    }

    private fun getOrCreateParticle(): Particle {
        val candidate = if (particlePool.isNotEmpty()) {
            val reused = particlePool.removeAt(particlePool.lastIndex)
            if (isMatchingParticleType(reused)) {
                reused.x = Random.nextFloat() * view.width.coerceAtLeast(1)
                reused.y = Random.nextFloat() * view.height.coerceAtLeast(1)
                return reused
            }
            null
        } else null
        return candidate ?: createParticle()
    }

    private fun isMatchingParticleType(p: Particle): Boolean = when (currentCategory) {
        WeatherService.WeatherCategory.RAINY,
        WeatherService.WeatherCategory.STORMY -> p is RainDrop
        WeatherService.WeatherCategory.SNOWY -> p is Snowflake
        WeatherService.WeatherCategory.CLOUDY -> p is CloudParticle
        WeatherService.WeatherCategory.FOGGY -> p is FogParticle
        else -> false
    }

    private fun createParticle(): Particle {
        val w = view.width.coerceAtLeast(1).toFloat()
        val h = view.height.coerceAtLeast(1).toFloat()
        val scale = stripScale(h)
        val speedScale = 0.48f + 0.52f * scale
        val compact = isCompactStrip(h)
        val depthLayer = Random.nextInt(3) // 0 = far, 1 = mid, 2 = near
        val depthMul = 0.72f + depthLayer * 0.28f

        return when (currentCategory) {
            WeatherService.WeatherCategory.RAINY -> RainDrop(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h,
                speed = (RAIN_SPEED + Random.nextFloat() * 4f) * speedScale * depthMul,
                length = (18f + Random.nextFloat() * 10f) * scale * depthMul,
                depthLayer = depthLayer,
                isStorm = false
            )
            WeatherService.WeatherCategory.SNOWY -> Snowflake(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h,
                speed = (SNOW_SPEED + Random.nextFloat() * 1.8f) * speedScale * depthMul,
                size = (3.4f + Random.nextFloat() * 4.2f) * (0.55f + 0.45f * scale) * (0.8f + depthLayer * 0.16f),
                rotation = Random.nextFloat() * 360f,
                rotationSpeed = Random.nextFloat() * 1.8f - 0.9f
            )
            WeatherService.WeatherCategory.STORMY -> RainDrop(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h,
                speed = (RAIN_SPEED * 1.38f + Random.nextFloat() * 6f) * speedScale * depthMul,
                length = (24f + Random.nextFloat() * 13f) * scale * depthMul,
                depthLayer = depthLayer,
                isStorm = true
            )
            WeatherService.WeatherCategory.CLOUDY -> {
                val layer = depthLayer.coerceAtMost(1)
                CloudParticle(
                    x = Random.nextFloat() * (w + 180f) - 90f,
                    y = if (compact) {
                        h * (0.18f + Random.nextFloat() * 0.34f)
                    } else {
                        h * (0.08f + Random.nextFloat() * 0.26f)
                    },
                    speed = (CLOUD_SPEED + Random.nextFloat() * 0.38f) * (0.65f + layer * 0.35f),
                    width = (if (compact) 150f + Random.nextFloat() * 90f else 280f + Random.nextFloat() * 160f) * (0.82f + layer * 0.24f),
                    alpha = (if (compact) 74 else 88) + layer * 28 + Random.nextInt(24)
                )
            }
            WeatherService.WeatherCategory.FOGGY -> FogParticle(
                x = Random.nextFloat() * w,
                y = if (compact) h * (0.28f + Random.nextFloat() * 0.56f) else h * (0.25f + Random.nextFloat() * 0.65f),
                speed = (0.45f + Random.nextFloat() * 0.3f) * (0.75f + 0.25f * scale),
                width = (if (compact) 210f + Random.nextFloat() * 110f else 340f + Random.nextFloat() * 180f),
                alpha = 38 + Random.nextInt(32)
            )
            else -> RainDrop(0f, 0f, 0f, 0f, 0)
        }
    }

    private fun syncScreenDroplets() {
        val isWet = currentCategory == WeatherService.WeatherCategory.RAINY ||
            currentCategory == WeatherService.WeatherCategory.STORMY
        val w = view.width.coerceAtLeast(320).toFloat()
        val h = view.height.coerceAtLeast(64).toFloat()
        val compact = isCompactStrip(h)
        val baseCap = MAX_DROPLETS_BY_QUALITY[effectsQuality] ?: 14
        val target = when {
            !isWet || reduceMotion || effectsQuality == WeatherService.EFFECT_QUALITY_OFF -> 0
            compact -> (baseCap * 0.6f).toInt().coerceAtLeast(5)
            else -> baseCap
        }

        val scale = stripScale(h)
        while (screenDroplets.size < target) {
            screenDroplets.add(ScreenDroplet.random(w, h, scale, compact))
        }
        while (screenDroplets.size > target) {
            screenDroplets.removeAt(screenDroplets.lastIndex)
        }
    }

    fun update() {
        val w = view.width
        val h = view.height
        if (w <= 0 || h <= 0) return

        if (particles.size < targetParticleCount) {
            val toAdd = minOf(4, targetParticleCount - particles.size)
            repeat(toAdd) { particles.add(getOrCreateParticle()) }
        } else if (particles.size > targetParticleCount) {
            val toRemove = minOf(4, particles.size - targetParticleCount)
            repeat(toRemove) {
                val p = particles.removeAt(particles.lastIndex)
                if (particlePool.size < MAX_POOL_SIZE) particlePool.add(p)
            }
        }

        for (i in particles.indices) {
            val p = particles[i]
            p.update(w, h)
            if (p.isOffScreen(w, h)) {
                if (p is RainDrop && p.depthLayer == 2 && rainSplashes.size < MAX_SPLASHES && Random.nextFloat() < 0.42f) {
                    spawnSplash(p.x, h.toFloat())
                }
                p.reset(w, h)
            }
        }

        // Update horizon rain splashes
        for (i in rainSplashes.indices.reversed()) {
            val splash = rainSplashes[i]
            splash.progress += 0.14f
            if (splash.progress >= 1f) {
                rainSplashes.removeAt(i)
            }
        }

        // Update glass droplets & windshield wipers in Rain / Storm
        val isWet = currentCategory == WeatherService.WeatherCategory.RAINY ||
            currentCategory == WeatherService.WeatherCategory.STORMY
        if (isWet && !reduceMotion && effectsQuality != WeatherService.EFFECT_QUALITY_OFF) {
            updateDropletsAndWipers(w.toFloat(), h.toFloat())
        }

        if (currentCategory == WeatherService.WeatherCategory.STORMY && !disableLightning) {
            val lightningChance = 0.0022f + (precipMm.toFloat().coerceAtMost(20f) / 20f) * 0.008f
            if (Random.nextFloat() < lightningChance) {
                triggerLightning()
            }
        }
        if (currentCategory == WeatherService.WeatherCategory.STORMY) {
            updateLightning()
        }
    }

    private fun spawnSplash(x: Float, h: Float) {
        val compact = isCompactStrip(h)
        rainSplashes.add(
            RainSplash(
                x = x.coerceIn(12f, view.width.toFloat().coerceAtLeast(24f) - 12f),
                y = h * (if (compact) 0.92f else 0.96f),
                maxRadius = if (compact) 4.5f + Random.nextFloat() * 3.5f else 7f + Random.nextFloat() * 5f,
                progress = 0f
            )
        )
    }

    private fun updateDropletsAndWipers(w: Float, h: Float) {
        val scale = stripScale(h)
        val compact = isCompactStrip(h)
        for (i in screenDroplets.indices) {
            screenDroplets[i].update(w, h, scale, compact)
        }

        if (!wiperSweeping) {
            wiperCooldownFrames--
            if (wiperCooldownFrames <= 0) {
                wiperSweeping = true
                wiperProgress = 0f
                wiperCooldownFrames = if (currentCategory == WeatherService.WeatherCategory.STORMY) 320 else 460
            }
        } else {
            val step = if (currentCategory == WeatherService.WeatherCategory.STORMY) 0.055f else 0.042f
            wiperProgress += step
            val sweepFraction = if (wiperProgress <= 1f) wiperProgress else (2f - wiperProgress).coerceAtLeast(0f)

            wipeDropletsInArc(w, h, sweepFraction)

            if (wiperProgress >= 2f) {
                wiperSweeping = false
                wiperProgress = 0f
            }
        }
    }

    private fun wiperPivotY(h: Float): Float = if (isCompactStrip(h)) h + 6f else h + 16f

    private fun wiperBladeLen(h: Float): Float = if (isCompactStrip(h)) h * 0.90f else h * 0.54f

    private fun wipeDropletsInArc(w: Float, h: Float, sweepFraction: Float) {
        val leftPivotX = w * 0.24f
        val rightPivotX = w * 0.76f
        val pivotY = wiperPivotY(h)
        val bladeLen = wiperBladeLen(h)

        val leftAngleRad = Math.toRadians((-158f + sweepFraction * 126f).toDouble())
        val rightAngleRad = Math.toRadians((-154f + sweepFraction * 124f).toDouble())

        for (i in screenDroplets.indices) {
            val d = screenDroplets[i]
            if (d.alpha <= 10f) continue
            val distL = hypot(d.x - leftPivotX, d.y - pivotY)
            if (distL <= bladeLen) {
                val angle = kotlin.math.atan2((d.y - pivotY).toDouble(), (d.x - leftPivotX).toDouble())
                if (kotlin.math.abs(angle - leftAngleRad) < 0.24) {
                    d.alpha = 0f
                    continue
                }
            }
            val distR = hypot(d.x - rightPivotX, d.y - pivotY)
            if (distR <= bladeLen) {
                val angle = kotlin.math.atan2((d.y - pivotY).toDouble(), (d.x - rightPivotX).toDouble())
                if (kotlin.math.abs(angle - rightAngleRad) < 0.24) {
                    d.alpha = 0f
                }
            }
        }
    }

    fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(0f, -scrollOffsetY * parallaxFactor)
        for (i in particles.indices) {
            particles[i].draw(canvas, paint)
        }
        drawRainSplashes(canvas)
        canvas.restore()

        val isWet = currentCategory == WeatherService.WeatherCategory.RAINY ||
            currentCategory == WeatherService.WeatherCategory.STORMY
        if (isWet && !reduceMotion && effectsQuality != WeatherService.EFFECT_QUALITY_OFF) {
            drawScreenDroplets(canvas)
            if (wiperSweeping) {
                drawWindshieldWipers(canvas)
            }
        }

        if (lightningActive && lightningAlpha > 0) {
            lightningPaint.alpha = lightningAlpha.coerceAtMost(84)
            canvas.drawRect(0f, 0f, view.width.toFloat(), view.height.toFloat(), lightningPaint)
        }
    }

    private fun drawRainSplashes(canvas: Canvas) {
        if (rainSplashes.isEmpty()) return
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.1f
        for (i in rainSplashes.indices) {
            val splash = rainSplashes[i]
            val inv = 1f - splash.progress
            val rx = splash.maxRadius * (0.25f + 0.75f * splash.progress)
            val ry = rx * 0.34f
            val alpha = (95 * inv).toInt().coerceIn(0, 95)
            if (alpha <= 4) continue
            paint.color = Color.argb(alpha, 195, 232, 255)
            splashRect.set(splash.x - rx, splash.y - ry, splash.x + rx, splash.y + ry)
            canvas.drawArc(splashRect, 185f, 170f, false, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawScreenDroplets(canvas: Canvas) {
        val compact = isCompactStrip(view.height.toFloat())
        val maxAlpha = if (compact) 115 else 160
        for (i in screenDroplets.indices) {
            val d = screenDroplets[i]
            val a = d.alpha.toInt().coerceIn(0, maxAlpha)
            if (a <= 4) continue

            paint.style = Paint.Style.FILL
            paint.color = Color.argb((a * 0.32f).toInt(), 185, 218, 248)
            canvas.drawCircle(d.x, d.y, d.radius, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.9f
            paint.color = Color.argb((a * 0.56f).toInt(), 230, 245, 255)
            canvas.drawCircle(d.x, d.y, d.radius, paint)

            dropletHighlightPaint.color = Color.argb((a * 0.85f).toInt(), 255, 255, 255)
            canvas.drawCircle(
                d.x - d.radius * 0.30f,
                d.y - d.radius * 0.30f,
                (d.radius * 0.26f).coerceAtLeast(0.8f),
                dropletHighlightPaint
            )
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawWindshieldWipers(canvas: Canvas) {
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f) return

        val compact = isCompactStrip(h)
        val sweepFraction = if (wiperProgress <= 1f) wiperProgress else (2f - wiperProgress).coerceAtLeast(0f)
        val pivotY = wiperPivotY(h)
        val bladeLen = wiperBladeLen(h)
        val scale = stripScale(h)

        wiperWakePaint.strokeWidth = 18f * (0.42f + 0.58f * scale)
        wiperWakePaint.color = Color.argb(if (compact) 18 else 26, 195, 226, 255)
        wiperArmPaint.strokeWidth = 3.8f * (0.55f + 0.45f * scale)
        wiperArmPaint.color = Color.argb(if (compact) 78 else 128, 20, 32, 48)
        wiperBladePaint.strokeWidth = 1.8f * (0.65f + 0.35f * scale)
        wiperBladePaint.color = Color.argb(if (compact) 125 else 170, 210, 234, 252)

        drawSingleWiper(canvas, w * 0.24f, pivotY, bladeLen, Math.toRadians((-158f + sweepFraction * 126f).toDouble()))
        drawSingleWiper(canvas, w * 0.76f, pivotY, bladeLen, Math.toRadians((-154f + sweepFraction * 124f).toDouble()))
    }

    private fun drawSingleWiper(canvas: Canvas, pivotX: Float, pivotY: Float, len: Float, angleRad: Double) {
        val cosA = cos(angleRad).toFloat()
        val sinA = sin(angleRad).toFloat()
        val tipX = pivotX + cosA * len
        val tipY = pivotY + sinA * len
        val innerX = pivotX + cosA * (len * 0.28f)
        val innerY = pivotY + sinA * (len * 0.28f)

        canvas.drawLine(innerX, innerY, tipX, tipY, wiperWakePaint)
        canvas.drawLine(pivotX, pivotY, tipX, tipY, wiperArmPaint)
        canvas.drawLine(innerX, innerY, tipX, tipY, wiperBladePaint)
    }

    private fun triggerLightning() {
        lightningActive = true
        lightningAlpha = 82
        onLightningFlash(0.6f + Random.nextFloat() * 0.4f)
    }

    private fun updateLightning() {
        if (lightningActive) {
            lightningAlpha -= 16
            if (lightningAlpha <= 0) {
                lightningAlpha = 0
                lightningActive = false
            }
        }
    }

    private data class RainSplash(
        val x: Float,
        val y: Float,
        val maxRadius: Float,
        var progress: Float
    )

    private class ScreenDroplet(
        var x: Float,
        var y: Float,
        var radius: Float,
        var alpha: Float,
        var slideSpeed: Float,
        var phase: Float
    ) {
        fun update(w: Float, h: Float, scale: Float, compact: Boolean) {
            if (alpha <= 0f) {
                if (Random.nextFloat() < 0.032f) {
                    x = Random.nextFloat() * w
                    y = Random.nextFloat() * h * (if (compact) 0.78f else 0.85f)
                    radius = (if (compact) 1.8f + Random.nextFloat() * 2.4f else 2.6f + Random.nextFloat() * 4.2f) *
                        (0.62f + 0.38f * scale)
                    alpha = 85f + Random.nextFloat() * 45f
                    slideSpeed = (0.18f + Random.nextFloat() * 0.45f) * (0.55f + 0.45f * scale)
                }
                return
            }
            phase += 0.04f
            y += slideSpeed
            x += sin(phase) * 0.12f
            if (y > h + radius) {
                y = Random.nextFloat() * (h * 0.30f)
                x = Random.nextFloat() * w
            }
        }

        companion object {
            fun random(w: Float, h: Float, scale: Float, compact: Boolean) = ScreenDroplet(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h * (if (compact) 0.82f else 1f),
                radius = (if (compact) 1.8f + Random.nextFloat() * 2.4f else 2.6f + Random.nextFloat() * 4.2f) *
                    (0.62f + 0.38f * scale),
                alpha = 75f + Random.nextFloat() * 55f,
                slideSpeed = (0.18f + Random.nextFloat() * 0.45f) * (0.55f + 0.45f * scale),
                phase = Random.nextFloat() * (Math.PI.toFloat() * 2f)
            )
        }
    }

    abstract inner class Particle(
        var x: Float,
        var y: Float,
        var speed: Float
    ) {
        abstract fun update(width: Int, height: Int)
        abstract fun draw(canvas: Canvas, paint: Paint)
        abstract fun isOffScreen(width: Int, height: Int): Boolean
        abstract fun reset(width: Int, height: Int)
    }

    inner class RainDrop(
        x: Float,
        y: Float,
        speed: Float,
        private val length: Float,
        val depthLayer: Int = 1,
        private val isStorm: Boolean = false
    ) : Particle(x, y, speed) {

        override fun update(width: Int, height: Int) {
            y += speed
            x += speed * (if (isStorm) 0.28f else 0.16f) * windX
        }

        override fun draw(canvas: Canvas, paint: Paint) {
            val dx = length * (if (isStorm) 0.26f else 0.15f) * windX
            val midX = x + dx * 0.48f
            val midY = y + length * 0.48f
            val endX = x + dx
            val endY = y + length

            val baseAlpha = when (depthLayer) {
                0 -> if (isStorm) 58 else 46
                1 -> if (isStorm) 98 else 82
                else -> if (isStorm) 150 else 128
            }
            val baseStroke = when (depthLayer) {
                0 -> 0.9f
                1 -> 1.35f
                else -> if (isStorm) 2.0f else 1.75f
            }

            paint.style = Paint.Style.STROKE
            // Faint mist tail
            paint.strokeWidth = baseStroke * 0.72f
            paint.color = Color.argb((baseAlpha * 0.38f).toInt(), 182, 220, 252)
            canvas.drawLine(x, y, midX, midY, paint)

            // Crisp luminous drop head
            paint.strokeWidth = baseStroke
            paint.color = Color.argb(baseAlpha, 214, 238, 255)
            canvas.drawLine(midX, midY, endX, endY, paint)
        }

        override fun isOffScreen(width: Int, height: Int): Boolean =
            y > height || x > width + 32 || x < -32

        override fun reset(width: Int, height: Int) {
            y = -length
            x = Random.nextFloat() * (width.coerceAtLeast(1) + 40f) - 20f
        }
    }

    inner class Snowflake(
        x: Float,
        y: Float,
        speed: Float,
        private val size: Float,
        private var rotation: Float,
        private val rotationSpeed: Float
    ) : Particle(x, y, speed) {

        private val swaySpeed = Random.nextFloat() * 0.03f
        private var swayPhase = Random.nextFloat() * Math.PI.toFloat() * 2

        override fun update(width: Int, height: Int) {
            y += speed
            swayPhase += swaySpeed
            x += sin(swayPhase.toDouble()).toFloat() * 1.1f
            x += windX * (0.45f + speed * 0.04f)
            rotation += rotationSpeed
        }

        override fun draw(canvas: Canvas, paint: Paint) {
            paint.color = Color.argb(SNOW_ALPHA, 244, 249, 255)
            paint.style = Paint.Style.FILL
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(rotation)
            if (size < 5.5f) {
                canvas.drawCircle(0f, 0f, size * 0.55f, paint)
            } else {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.2f
                for (i in 0..5) {
                    canvas.rotate(60f)
                    canvas.drawLine(0f, 0f, 0f, size, paint)
                }
            }
            canvas.restore()
            paint.style = Paint.Style.FILL
        }

        override fun isOffScreen(width: Int, height: Int): Boolean = y > height + size

        override fun reset(width: Int, height: Int) {
            y = -size
            x = Random.nextFloat() * width.coerceAtLeast(1)
        }
    }

    inner class CloudParticle(
        x: Float,
        y: Float,
        speed: Float,
        private val width: Float,
        private val alpha: Int
    ) : Particle(x, y, speed) {

        override fun update(width: Int, height: Int) {
            val windBoost = (windSpeedKph.toFloat().coerceAtMost(45f) / 45f) * 0.45f
            x += speed + windBoost
        }

        override fun draw(canvas: Canvas, paint: Paint) {
            val bmp = ensureCloudSprite(activeCloudTone())
            val h = width * (CLOUD_TEX_H.toFloat() / CLOUD_TEX_W.toFloat())
            bitmapPaint.alpha = alpha.coerceIn(45, 210)
            dstRect.set(x - width * 0.5f, y - h * 0.5f, x + width * 0.5f, y + h * 0.5f)
            canvas.drawBitmap(bmp, srcCloudRect, dstRect, bitmapPaint)
        }

        override fun isOffScreen(width: Int, height: Int): Boolean = x > width + this.width * 0.7f

        override fun reset(width: Int, height: Int) {
            x = -this.width * 0.7f
            val h = height.coerceAtLeast(1).toFloat()
            y = if (isCompactStrip(h)) {
                h * (0.18f + Random.nextFloat() * 0.34f)
            } else {
                h * (0.08f + Random.nextFloat() * 0.26f)
            }
        }
    }

    inner class FogParticle(
        x: Float,
        y: Float,
        speed: Float,
        private val width: Float,
        private val alpha: Int
    ) : Particle(x, y, speed) {

        private var phase = Random.nextFloat() * Math.PI.toFloat() * 2

        override fun update(width: Int, height: Int) {
            x += speed + kotlin.math.abs(windX) * 0.22f
            phase += 0.005f
            y += sin(phase.toDouble()).toFloat() * 0.45f
        }

        override fun draw(canvas: Canvas, paint: Paint) {
            val bmp = ensureFogBandBitmap()
            val h = width * (FOG_TEX_H.toFloat() / FOG_TEX_W.toFloat())
            bitmapPaint.alpha = alpha.coerceIn(24, 120)
            dstRect.set(x - width * 0.5f, y - h * 0.5f, x + width * 0.5f, y + h * 0.5f)
            canvas.drawBitmap(bmp, srcFogRect, dstRect, bitmapPaint)
        }

        override fun isOffScreen(width: Int, height: Int): Boolean = x > width + this.width * 0.7f

        override fun reset(width: Int, height: Int) {
            x = -this.width * 0.7f
            val h = height.coerceAtLeast(1).toFloat()
            y = if (isCompactStrip(h)) h * (0.28f + Random.nextFloat() * 0.56f) else h * (0.25f + Random.nextFloat() * 0.65f)
        }
    }

    private fun setIntensity(params: FullScreenWeatherOverlay.WeatherFxParams) {
        windSpeedKph = params.windSpeedKph
        windDegree = params.windDegree
        humidity = params.humidity
        precipMm = params.precipMm
        cloud = params.cloud

        val rad = Math.toRadians(windDegree.toDouble())
        // Natural slight wind tilt rather than chaotic sideways rain.
        val rawWindX = sin(rad).toFloat()
        windX = if (kotlin.math.abs(rawWindX) < 0.12f) 0.16f else rawWindX.coerceIn(-0.85f, 0.85f)

        targetParticleCount = computeTargetParticleCount()
    }

    private fun computeTargetParticleCount(): Int {
        val maxForQuality = MAX_PARTICLES_BY_QUALITY[effectsQuality] ?: 72
        val cloudFactor = (cloud / 100f).coerceIn(0f, 1f)
        val humidityFactor = (humidity / 100f).coerceIn(0f, 1f)
        val precipFactor = (precipMm.toFloat() / 6f).coerceIn(0f, 1.5f)
        val windFactor = (windSpeedKph.toFloat() / 40f).coerceIn(0f, 1.5f)

        val raw = when (currentCategory) {
            WeatherService.WeatherCategory.RAINY -> (24 + 34 * precipFactor + 6 * windFactor).toInt()
            WeatherService.WeatherCategory.STORMY -> (36 + 44 * precipFactor + 10 * windFactor).toInt()
            WeatherService.WeatherCategory.SNOWY -> (18 + 26 * precipFactor.coerceIn(0f, 1.2f) + 6 * windFactor).toInt()
            WeatherService.WeatherCategory.CLOUDY -> (4 + 6 * cloudFactor).toInt()
            WeatherService.WeatherCategory.FOGGY -> (5 + 8 * humidityFactor).toInt()
            else -> 0
        }
        return raw.coerceIn(0, maxForQuality)
    }
}
