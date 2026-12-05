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
 * Features:
 * - Zero BlurMaskFilter usage (uses pre-baked 96x96 soft radial puff bitmaps for clouds & fog)
 * - Rain streaks with wind-driven drift + storm lightning triggers
 * - Specular glass screen water droplets with refraction highlight
 * - Signature HTC-Sense windshield wipers that sweep across bottom corners in rain/storm
 *   and physically wipe droplets inside their arc
 * - Snowflakes with gentle sinusoidal drift & rotation
 */
class WeatherParticleSystem(
    private val context: Context,
    private val view: View,
    private val onLightningFlash: (Float) -> Unit = {}
) {
    private val particles = mutableListOf<Particle>()
    private val particlePool = mutableListOf<Particle>()
    private val screenDroplets = mutableListOf<ScreenDroplet>()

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

    private val srcPuffRect = Rect(0, 0, PUFF_TEX_SIZE, PUFF_TEX_SIZE)
    private val dstPuffRect = RectF()
    private var cloudPuffBitmap: Bitmap? = null
    private var fogPuffBitmap: Bitmap? = null

    private var currentCategory = WeatherService.WeatherCategory.CLEAR
    private var isDay = true

    private var windSpeedKph: Double = 0.0
    private var windDegree: Int = 0
    private var humidity: Int = 0
    private var precipMm: Double = 0.0
    private var cloud: Int = 0

    private var windX: Float = 0f
    private var windY: Float = 1f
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
    private var wiperCooldownFrames = 85

    companion object {
        private const val PUFF_TEX_SIZE = 96
        private const val MAX_POOL_SIZE = 320
        private val MAX_PARTICLES_BY_QUALITY = mapOf(
            WeatherService.EFFECT_QUALITY_LOW to 28,
            WeatherService.EFFECT_QUALITY_MEDIUM to 68,
            WeatherService.EFFECT_QUALITY_HIGH to 130
        )
        private val MAX_DROPLETS_BY_QUALITY = mapOf(
            WeatherService.EFFECT_QUALITY_LOW to 10,
            WeatherService.EFFECT_QUALITY_MEDIUM to 18,
            WeatherService.EFFECT_QUALITY_HIGH to 28
        )
        private const val RAIN_SPEED = 18f
        private const val SNOW_SPEED = 4f
        private const val CLOUD_SPEED = 1.4f
        private const val SNOW_ALPHA = 140
    }

    private var effectsQuality = WeatherService.EFFECT_QUALITY_MEDIUM
    private var reduceMotion = false
    private var disableLightning = false
    private var scrollOffsetY = 0f
    private var parallaxFactor = 0.14f

    init {
        paint.isDither = true
    }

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

        if (categoryChanged) {
            initializeParticles()
            if (category == WeatherService.WeatherCategory.RAINY || category == WeatherService.WeatherCategory.STORMY) {
                wiperCooldownFrames = 24
            } else {
                wiperSweeping = false
                screenDroplets.clear()
            }
        } else {
            targetParticleCount = computeTargetParticleCount()
        }
        syncScreenDroplets()
    }

    fun setWeatherCategory(category: WeatherService.WeatherCategory, isDay: Boolean) {
        this.currentCategory = category
        this.isDay = isDay
        initializeParticles()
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
        wiperSweeping = false
        cloudPuffBitmap?.recycle()
        cloudPuffBitmap = null
        fogPuffBitmap?.recycle()
        fogPuffBitmap = null
    }

    private fun ensureCloudPuffBitmap(): Bitmap {
        cloudPuffBitmap?.let { if (!it.isRecycled) return it }
        val bmp = Bitmap.createBitmap(PUFF_TEX_SIZE, PUFF_TEX_SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val half = PUFF_TEX_SIZE / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                half, half, half,
                intArrayOf(
                    Color.argb(235, 240, 246, 255),
                    Color.argb(145, 232, 240, 252),
                    Color.argb(0, 232, 240, 252)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(half, half, half, p)
        cloudPuffBitmap = bmp
        return bmp
    }

    private fun ensureFogPuffBitmap(): Bitmap {
        fogPuffBitmap?.let { if (!it.isRecycled) return it }
        val bmp = Bitmap.createBitmap(PUFF_TEX_SIZE, PUFF_TEX_SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val half = PUFF_TEX_SIZE / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                half, half, half,
                intArrayOf(
                    Color.argb(210, 228, 234, 242),
                    Color.argb(105, 224, 230, 238),
                    Color.argb(0, 224, 230, 238)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(half, half, half, p)
        fogPuffBitmap = bmp
        return bmp
    }

    private fun initializeParticles() {
        particlePool.addAll(particles.filter { particlePool.size < MAX_POOL_SIZE })
        particles.clear()
        targetParticleCount = computeTargetParticleCount()
        repeat(targetParticleCount) {
            particles.add(getOrCreateParticle())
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
        WeatherService.WeatherCategory.RAINY -> p is RainDrop
        WeatherService.WeatherCategory.STORMY -> p is RainDrop
        WeatherService.WeatherCategory.SNOWY -> p is Snowflake
        WeatherService.WeatherCategory.CLOUDY -> p is CloudParticle
        WeatherService.WeatherCategory.FOGGY -> p is FogParticle
        else -> false
    }

    private fun createParticle(): Particle {
        val w = view.width.coerceAtLeast(1).toFloat()
        val h = view.height.coerceAtLeast(1).toFloat()
        return when (currentCategory) {
            WeatherService.WeatherCategory.RAINY -> RainDrop(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h,
                speed = RAIN_SPEED + Random.nextFloat() * 5f,
                length = 20f + Random.nextFloat() * 12f
            )
            WeatherService.WeatherCategory.SNOWY -> Snowflake(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h,
                speed = SNOW_SPEED + Random.nextFloat() * 2f,
                size = 4.5f + Random.nextFloat() * 5.5f,
                rotation = Random.nextFloat() * 360f,
                rotationSpeed = Random.nextFloat() * 2f - 1f
            )
            WeatherService.WeatherCategory.STORMY -> RainDrop(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h,
                speed = RAIN_SPEED * 1.45f + Random.nextFloat() * 8f,
                length = 26f + Random.nextFloat() * 16f,
                isStorm = true
            )
            WeatherService.WeatherCategory.CLOUDY -> CloudParticle(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h * 0.36f,
                speed = CLOUD_SPEED + Random.nextFloat() * 0.5f,
                size = 140f + Random.nextFloat() * 90f,
                alpha = 34 + Random.nextInt(38)
            )
            WeatherService.WeatherCategory.FOGGY -> FogParticle(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h,
                speed = 0.55f + Random.nextFloat() * 0.35f,
                size = 180f + Random.nextFloat() * 120f,
                alpha = 24 + Random.nextInt(28)
            )
            else -> RainDrop(0f, 0f, 0f, 0f)
        }
    }

    private fun syncScreenDroplets() {
        val isWet = currentCategory == WeatherService.WeatherCategory.RAINY ||
            currentCategory == WeatherService.WeatherCategory.STORMY
        val target = if (!isWet || reduceMotion || effectsQuality == WeatherService.EFFECT_QUALITY_OFF) {
            0
        } else {
            MAX_DROPLETS_BY_QUALITY[effectsQuality] ?: 14
        }

        val w = view.width.coerceAtLeast(320).toFloat()
        val h = view.height.coerceAtLeast(180).toFloat()
        while (screenDroplets.size < target) {
            screenDroplets.add(ScreenDroplet.random(w, h))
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
                p.reset(w, h)
            }
        }

        // Update glass droplets & windshield wipers in Rain / Storm
        val isWet = currentCategory == WeatherService.WeatherCategory.RAINY ||
            currentCategory == WeatherService.WeatherCategory.STORMY
        if (isWet && !reduceMotion && effectsQuality != WeatherService.EFFECT_QUALITY_OFF) {
            updateDropletsAndWipers(w.toFloat(), h.toFloat())
        }

        if (currentCategory == WeatherService.WeatherCategory.STORMY && !disableLightning) {
            val lightningChance = 0.0025f + (precipMm.toFloat().coerceAtMost(20f) / 20f) * 0.01f
            if (Random.nextFloat() < lightningChance) {
                triggerLightning()
            }
        }
        if (currentCategory == WeatherService.WeatherCategory.STORMY) {
            updateLightning()
        }
    }

    private fun updateDropletsAndWipers(w: Float, h: Float) {
        for (i in screenDroplets.indices) {
            val d = screenDroplets[i]
            d.update(w, h)
        }

        if (!wiperSweeping) {
            wiperCooldownFrames--
            if (wiperCooldownFrames <= 0) {
                wiperSweeping = true
                wiperProgress = 0f
                wiperCooldownFrames = if (currentCategory == WeatherService.WeatherCategory.STORMY) 280 else 420
            }
        } else {
            val step = if (currentCategory == WeatherService.WeatherCategory.STORMY) 0.058f else 0.045f
            wiperProgress += step
            val sweepFraction = if (wiperProgress <= 1f) wiperProgress else (2f - wiperProgress).coerceAtLeast(0f)

            // Wipe droplets caught inside dual bottom-corner wiper arcs
            wipeDropletsInArc(w, h, sweepFraction)

            if (wiperProgress >= 2f) {
                wiperSweeping = false
                wiperProgress = 0f
            }
        }
    }

    private fun wipeDropletsInArc(w: Float, h: Float, sweepFraction: Float) {
        val leftPivotX = w * 0.24f
        val rightPivotX = w * 0.76f
        val pivotY = h + 16f
        val bladeLen = h * 0.56f

        // Left wiper sweeps from -158° (left) to -24° (center-right)
        val leftAngleRad = Math.toRadians((-158f + sweepFraction * 126f).toDouble())
        // Right wiper sweeps from -150° to -22° synchronously
        val rightAngleRad = Math.toRadians((-154f + sweepFraction * 124f).toDouble())

        for (i in screenDroplets.indices) {
            val d = screenDroplets[i]
            if (d.alpha <= 10f) continue
            val distL = hypot(d.x - leftPivotX, d.y - pivotY)
            if (distL <= bladeLen) {
                val angle = kotlin.math.atan2((d.y - pivotY).toDouble(), (d.x - leftPivotX).toDouble())
                if (kotlin.math.abs(angle - leftAngleRad) < 0.22) {
                    d.alpha = 0f
                    continue
                }
            }
            val distR = hypot(d.x - rightPivotX, d.y - pivotY)
            if (distR <= bladeLen) {
                val angle = kotlin.math.atan2((d.y - pivotY).toDouble(), (d.x - rightPivotX).toDouble())
                if (kotlin.math.abs(angle - rightAngleRad) < 0.22) {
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
            lightningPaint.alpha = lightningAlpha.coerceAtMost(90)
            canvas.drawRect(0f, 0f, view.width.toFloat(), view.height.toFloat(), lightningPaint)
        }
    }

    private fun drawScreenDroplets(canvas: Canvas) {
        for (i in screenDroplets.indices) {
            val d = screenDroplets[i]
            val a = d.alpha.toInt().coerceIn(0, 170)
            if (a <= 4) continue

            // Outer translucent water bead
            paint.style = Paint.Style.FILL
            paint.color = Color.argb((a * 0.42f).toInt(), 185, 215, 245)
            canvas.drawCircle(d.x, d.y, d.radius, paint)

            // Subtle refraction rim
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.1f
            paint.color = Color.argb((a * 0.65f).toInt(), 230, 244, 255)
            canvas.drawCircle(d.x, d.y, d.radius, paint)

            // Crisp top-left specular gleam
            dropletHighlightPaint.color = Color.argb(a, 255, 255, 255)
            canvas.drawCircle(d.x - d.radius * 0.32f, d.y - d.radius * 0.32f, (d.radius * 0.28f).coerceAtLeast(1.2f), dropletHighlightPaint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawWindshieldWipers(canvas: Canvas) {
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f) return

        val sweepFraction = if (wiperProgress <= 1f) wiperProgress else (2f - wiperProgress).coerceAtLeast(0f)
        val pivotY = h + 16f
        val bladeLen = h * 0.56f

        wiperWakePaint.strokeWidth = 22f
        wiperWakePaint.color = Color.argb(22, 195, 224, 255)
        wiperArmPaint.strokeWidth = 5f
        wiperArmPaint.color = Color.argb(125, 20, 28, 42)
        wiperBladePaint.strokeWidth = 2.5f
        wiperBladePaint.color = Color.argb(165, 205, 225, 245)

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
        lightningAlpha = 90
        onLightningFlash(0.6f + Random.nextFloat() * 0.4f)
    }

    private fun updateLightning() {
        if (lightningActive) {
            lightningAlpha -= 18
            if (lightningAlpha <= 0) {
                lightningAlpha = 0
                lightningActive = false
            }
        }
    }

    private class ScreenDroplet(
        var x: Float,
        var y: Float,
        var radius: Float,
        var alpha: Float,
        var slideSpeed: Float,
        var phase: Float
    ) {
        fun update(w: Float, h: Float) {
            if (alpha <= 0f) {
                // Respawn slowly after being wiped
                if (Random.nextFloat() < 0.035f) {
                    x = Random.nextFloat() * w
                    y = Random.nextFloat() * h * 0.85f
                    radius = 2.6f + Random.nextFloat() * 4.4f
                    alpha = 115f + Random.nextFloat() * 45f
                    slideSpeed = 0.22f + Random.nextFloat() * 0.55f
                }
                return
            }
            phase += 0.04f
            y += slideSpeed
            x += sin(phase) * 0.16f
            if (y > h + radius) {
                y = Random.nextFloat() * (h * 0.35f)
                x = Random.nextFloat() * w
            }
        }

        companion object {
            fun random(w: Float, h: Float) = ScreenDroplet(
                x = Random.nextFloat() * w,
                y = Random.nextFloat() * h,
                radius = 2.6f + Random.nextFloat() * 4.4f,
                alpha = 95f + Random.nextFloat() * 60f,
                slideSpeed = 0.22f + Random.nextFloat() * 0.55f,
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
        private val isStorm: Boolean = false
    ) : Particle(x, y, speed) {

        override fun update(width: Int, height: Int) {
            y += speed
            x += (if (isStorm) speed * 0.35f else speed * 0.18f) * windX
            y += (if (isStorm) speed * 0.12f else speed * 0.06f) * (windY - 1f)
        }

        override fun draw(canvas: Canvas, paint: Paint) {
            paint.style = Paint.Style.STROKE
            paint.color = Color.argb(if (isStorm) 105 else 82, 200, 230, 255)
            paint.strokeWidth = if (isStorm) 2.4f else 1.5f
            canvas.drawLine(x, y, x + length * 0.15f * windX, y + length, paint)
        }

        override fun isOffScreen(width: Int, height: Int): Boolean =
            y > height || x > width + 32 || x < -32

        override fun reset(width: Int, height: Int) {
            y = -length
            x = Random.nextFloat() * width.coerceAtLeast(1)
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
            x += sin(swayPhase.toDouble()).toFloat() * 1.4f
            x += windX * (0.6f + speed * 0.05f)
            rotation += rotationSpeed
        }

        override fun draw(canvas: Canvas, paint: Paint) {
            paint.color = Color.argb(SNOW_ALPHA, 255, 255, 255)
            paint.style = Paint.Style.FILL
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(rotation)
            if (size < 6f) {
                canvas.drawCircle(0f, 0f, size * 0.6f, paint)
            } else {
                paint.strokeWidth = 1.4f
                for (i in 0..5) {
                    canvas.rotate(60f)
                    canvas.drawLine(0f, 0f, 0f, size, paint)
                }
            }
            canvas.restore()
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
        private val size: Float,
        private val alpha: Int
    ) : Particle(x, y, speed) {

        override fun update(width: Int, height: Int) {
            x += speed + windX * 0.45f + (windSpeedKph.toFloat().coerceAtMost(40f) / 40f) * 0.55f
        }

        override fun draw(canvas: Canvas, paint: Paint) {
            val bmp = ensureCloudPuffBitmap()
            bitmapPaint.alpha = alpha
            dstPuffRect.set(x - size, y - size * 0.72f, x + size, y + size * 0.72f)
            canvas.drawBitmap(bmp, srcPuffRect, dstPuffRect, bitmapPaint)

            val puffW = size * 0.72f
            dstPuffRect.set(x + size * 0.45f - puffW, y - size * 0.18f - puffW * 0.7f, x + size * 0.45f + puffW, y - size * 0.18f + puffW * 0.7f)
            canvas.drawBitmap(bmp, srcPuffRect, dstPuffRect, bitmapPaint)
        }

        override fun isOffScreen(width: Int, height: Int): Boolean = x > width + size * 2f

        override fun reset(width: Int, height: Int) {
            x = -size * 2f
            y = Random.nextFloat() * height.coerceAtLeast(1) * 0.36f
        }
    }

    inner class FogParticle(
        x: Float,
        y: Float,
        speed: Float,
        private val size: Float,
        private val alpha: Int
    ) : Particle(x, y, speed) {

        private var phase = Random.nextFloat() * Math.PI.toFloat() * 2

        override fun update(width: Int, height: Int) {
            x += speed + windX * 0.35f
            phase += 0.005f
            y += sin(phase.toDouble()).toFloat() * 0.65f
        }

        override fun draw(canvas: Canvas, paint: Paint) {
            val bmp = ensureFogPuffBitmap()
            bitmapPaint.alpha = alpha
            dstPuffRect.set(x - size * 1.3f, y - size * 0.65f, x + size * 1.3f, y + size * 0.65f)
            canvas.drawBitmap(bmp, srcPuffRect, dstPuffRect, bitmapPaint)
        }

        override fun isOffScreen(width: Int, height: Int): Boolean = x > width + size * 2.2f

        override fun reset(width: Int, height: Int) {
            x = -size * 2.2f
            y = Random.nextFloat() * height.coerceAtLeast(1)
        }
    }

    private fun setIntensity(params: FullScreenWeatherOverlay.WeatherFxParams) {
        windSpeedKph = params.windSpeedKph
        windDegree = params.windDegree
        humidity = params.humidity
        precipMm = params.precipMm
        cloud = params.cloud

        val rad = Math.toRadians(windDegree.toDouble())
        windX = sin(rad).toFloat()
        windY = cos(rad).toFloat()
        if (windY < 0.15f) windY = 0.15f

        targetParticleCount = computeTargetParticleCount()
    }

    private fun computeTargetParticleCount(): Int {
        val maxForQuality = MAX_PARTICLES_BY_QUALITY[effectsQuality] ?: 68
        val cloudFactor = (cloud / 100f).coerceIn(0f, 1f)
        val humidityFactor = (humidity / 100f).coerceIn(0f, 1f)
        val precipFactor = (precipMm.toFloat() / 6f).coerceIn(0f, 1.5f)
        val windFactor = (windSpeedKph.toFloat() / 40f).coerceIn(0f, 1.5f)

        val raw = when (currentCategory) {
            WeatherService.WeatherCategory.RAINY -> (22 + 38 * precipFactor + 8 * windFactor).toInt()
            WeatherService.WeatherCategory.STORMY -> (36 + 48 * precipFactor + 12 * windFactor).toInt()
            WeatherService.WeatherCategory.SNOWY -> (20 + 30 * precipFactor.coerceIn(0f, 1.2f) + 8 * windFactor).toInt()
            WeatherService.WeatherCategory.CLOUDY -> (7 + 14 * cloudFactor).toInt()
            WeatherService.WeatherCategory.FOGGY -> (8 + 16 * humidityFactor).toInt()
            else -> 0
        }
        return raw.coerceIn(0, maxForQuality)
    }
}
