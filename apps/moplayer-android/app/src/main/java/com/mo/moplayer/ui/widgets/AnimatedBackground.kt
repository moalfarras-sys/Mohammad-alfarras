package com.mo.moplayer.ui.widgets

import android.content.Context
import com.mo.moplayer.ui.common.design.ClassicAppearance
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.os.Build
import android.renderscript.Allocation
import android.renderscript.Element
import android.renderscript.RenderScript
import android.renderscript.ScriptIntrinsicBlur
import android.util.AttributeSet
import android.view.View
import com.mo.moplayer.util.BackgroundManager
import com.mo.moplayer.util.DevicePerformance
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

/**
 * Clean cinematic backdrop view supporting:
 * - Static cinematic ambient wash (THEME_SOLID)
 * - Auto-fetched City Wallpaper (THEME_CITY_WALLPAPER)
 * - Custom user-selected image (THEME_CUSTOM_IMAGE)
 */
class AnimatedBackground @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentTheme = BackgroundManager.THEME_SOLID
    private var shouldAnimate = true
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val backgroundPaint = Paint()
    private val photoDimPaint = Paint()
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var viewWidth = 0f
    private var viewHeight = 0f

    private var tvOptimizationMode = false
    private var cinematicMode = false

    private var offscreenBitmap: Bitmap? = null
    private var offscreenCanvas: Canvas? = null
    private var bufferNeedsRecreate = true
    private var useOffscreenBuffer: Boolean = true
    private var bufferScale: Float = 1f

    private val bitmapSourceRect = Rect()
    private val bitmapDestRect = Rect()
    private var staticFrameRendered = false

    private var primaryColor = Color.parseColor("#00E5FF")
    private var secondaryColor = Color.parseColor("#5B7CFF")
    private var horizonAccentColor = Color.parseColor("#0087A8")

    private val cinematicTop = Color.parseColor("#0C1B36")
    private val cinematicBottom = Color.parseColor("#04060D")

    private var customBitmap: Bitmap? = null
    private var blurredBitmap: Bitmap? = null
    private var imageLoad: Job? = null

    /**
     * Darkening drawn over a photo background (city wallpaper or custom image) so posters, lists
     * and text on top stay readable. Screens with their own scrim (Home) can lower it.
     */
    var photoDim: Float = 0.72f
        set(value) {
            field = value.coerceIn(0f, 0.95f)
            invalidate()
        }

    init {
        setLayerType(LAYER_TYPE_NONE, null)
        val tier = DevicePerformance.tier(context)
        tvOptimizationMode = tier != DevicePerformance.Tier.HIGH
        cinematicMode = tier == DevicePerformance.Tier.HIGH
    }

    private fun updateBufferConfig(w: Int = width, h: Int = height) {
        val pixels = w.toLong() * h.toLong()
        bufferScale = when {
            !shouldAnimate || DevicePerformance.isLow(context) -> 0.5f
            tvOptimizationMode && pixels >= 3_500_000L -> 0.5f
            tvOptimizationMode && pixels >= 2_000_000L -> 0.66f
            else -> 1f
        }
        useOffscreenBuffer = true
        bufferNeedsRecreate = true
    }

    fun initializeFromSettings(
        customImagePath: String?,
        cityImagePath: String? = null,
        currentTheme: Int,
        particleColor: Int
    ) {
        this.currentTheme = normalizeTheme(currentTheme)
        imageLoad?.cancel()
        setCustomImage(null)
        setParticleColor(particleColor)

        when {
            this.currentTheme == BackgroundManager.THEME_CUSTOM_IMAGE && !customImagePath.isNullOrEmpty() -> {
                loadCustomImageFromFile(customImagePath)
            }
            this.currentTheme == BackgroundManager.THEME_CITY_WALLPAPER && !cityImagePath.isNullOrEmpty() -> {
                loadCustomImageFromFile(cityImagePath, blurAmount = 0)
            }
        }
        updateBufferConfig()
    }

    fun setCinematicMode(enabled: Boolean) {
        cinematicMode = enabled
        updateBufferConfig()
        invalidate()
    }

    private fun normalizeTheme(theme: Int): Int {
        return when (theme) {
            BackgroundManager.THEME_CUSTOM_IMAGE, 10 -> BackgroundManager.THEME_CUSTOM_IMAGE
            BackgroundManager.THEME_CITY_WALLPAPER -> BackgroundManager.THEME_CITY_WALLPAPER
            else -> BackgroundManager.THEME_SOLID
        }
    }

    fun setCurrentTheme(theme: Int) {
        val normalizedTheme = normalizeTheme(theme)
        if (currentTheme != normalizedTheme) {
            currentTheme = normalizedTheme
            if (normalizedTheme == BackgroundManager.THEME_CITY_WALLPAPER) {
                val cityWallpaperPath = File(context.filesDir, BackgroundManager.CITY_BG_FILENAME).absolutePath
                if (File(cityWallpaperPath).exists()) {
                    loadCustomImageFromFile(cityWallpaperPath, blurAmount = 0)
                }
            }
            staticFrameRendered = false
            invalidate()
        }
    }

    fun reloadCityWallpaperIfAvailable(): Boolean {
        val cityWallpaperPath = File(context.filesDir, BackgroundManager.CITY_BG_FILENAME).absolutePath
        return if (File(cityWallpaperPath).exists()) {
            currentTheme = BackgroundManager.THEME_CITY_WALLPAPER
            loadCustomImageFromFile(cityWallpaperPath, blurAmount = 0)
            true
        } else {
            false
        }
    }

    private var appearance = ClassicAppearance.LIVING

    fun setAppearance(value: ClassicAppearance) {
        if (appearance == value) return
        appearance = value
        staticFrameRendered = false
        invalidate()
    }

    fun setParticleColor(color: Int) {
        this.primaryColor = color
        this.secondaryColor = adjustBrightness(color, 0.7f)
        staticFrameRendered = false
        invalidate()
    }

    fun setGlowColor(color: Int) {
        this.horizonAccentColor = color
        staticFrameRendered = false
        invalidate()
    }

    private fun adjustBrightness(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    fun setCustomImage(bitmap: Bitmap?, blurAmount: Int = 8) {
        customBitmap?.recycle()
        if (blurredBitmap !== customBitmap) blurredBitmap?.recycle()

        if (bitmap != null) {
            customBitmap = bitmap
            blurredBitmap = if (!cinematicMode && blurAmount > 0) {
                blurBitmap(bitmap, blurAmount)
            } else {
                bitmap
            }
        } else {
            customBitmap = null
            blurredBitmap = null
        }
        staticFrameRendered = false
        invalidate()
    }

    fun loadCustomImageFromFile(filePath: String, blurAmount: Int = 8) {
        imageLoad?.cancel()
        imageLoad = scope.launch {
            var decoded: Bitmap? = null
            try {
                withContext(Dispatchers.IO) { decoded = decodeSampledBitmap(filePath) }
                decoded?.let { bitmap ->
                    val scaled = scaleBitmapToFit(bitmap)
                    if (scaled === bitmap) decoded = null
                    setCustomImage(scaled, blurAmount)
                }
            } finally {
                decoded?.recycle()
            }
        }
    }

    private fun decodeSampledBitmap(filePath: String): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null

        val maxDimension = when (DevicePerformance.tier(context)) {
            DevicePerformance.Tier.LOW -> 960
            DevicePerformance.Tier.MEDIUM -> 1440
            DevicePerformance.Tier.HIGH -> 1920
        }
        var sampleSize = 1
        while ((options.outWidth / sampleSize) > maxDimension || (options.outHeight / sampleSize) > maxDimension) {
            sampleSize *= 2
        }

        return BitmapFactory.decodeFile(
            filePath,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = if (DevicePerformance.isLow(context)) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
        )
    }

    private fun scaleBitmapToFit(bitmap: Bitmap): Bitmap {
        if (viewWidth <= 0 || viewHeight <= 0) return bitmap

        val scaleX = viewWidth / bitmap.width
        val scaleY = viewHeight / bitmap.height
        val scale = maxOf(scaleX, scaleY)
        val maxTarget = when (DevicePerformance.tier(context)) {
            DevicePerformance.Tier.LOW -> 960f
            DevicePerformance.Tier.MEDIUM -> 1440f
            DevicePerformance.Tier.HIGH -> 1920f
        }
        val memoryScale = minOf(1f, maxTarget / maxOf(bitmap.width, bitmap.height).toFloat())
        val targetScale = minOf(scale, memoryScale).coerceAtLeast(0.1f)

        return if (targetScale != 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * targetScale).toInt().coerceAtLeast(1),
                (bitmap.height * targetScale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
    }

    @Suppress("DEPRECATION")
    private fun blurBitmap(bitmap: Bitmap, radius: Int): Bitmap {
        if (DevicePerformance.isLow(context)) return bitmap
        val safeRadius = radius.coerceIn(1, 12).toFloat()

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                bitmap
            } else {
                val output = Bitmap.createBitmap(bitmap.width, bitmap.height, bitmap.config ?: Bitmap.Config.ARGB_8888)
                val renderScript = RenderScript.create(context)
                val input = Allocation.createFromBitmap(renderScript, bitmap)
                val outputAlloc = Allocation.createFromBitmap(renderScript, output)
                val blur = ScriptIntrinsicBlur.create(renderScript, Element.U8_4(renderScript))
                blur.setRadius(safeRadius)
                blur.setInput(input)
                blur.forEach(outputAlloc)
                outputAlloc.copyTo(output)
                renderScript.destroy()
                output
            }
        } catch (_: Exception) {
            bitmap
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        viewWidth = w.toFloat()
        viewHeight = h.toFloat()
        updateBufferConfig(w, h)
        staticFrameRendered = false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!shouldAnimate && staticFrameRendered && offscreenBitmap != null && currentTheme != BackgroundManager.THEME_CUSTOM_IMAGE) {
            bitmapDestRect.set(0, 0, width, height)
            canvas.drawBitmap(offscreenBitmap!!, null, bitmapDestRect, null)
            return
        }

        if (useOffscreenBuffer && currentTheme != BackgroundManager.THEME_SOLID) {
            val bufferW = (width * bufferScale).toInt().coerceAtLeast(1)
            val bufferH = (height * bufferScale).toInt().coerceAtLeast(1)

            if (bufferNeedsRecreate || offscreenBitmap == null ||
                offscreenBitmap?.width != bufferW || offscreenBitmap?.height != bufferH
            ) {
                offscreenBitmap?.recycle()
                offscreenBitmap = null
                offscreenCanvas = null

                if (bufferW > 0 && bufferH > 0) {
                    try {
                        offscreenBitmap = Bitmap.createBitmap(bufferW, bufferH, Bitmap.Config.ARGB_8888)
                        offscreenCanvas = Canvas(offscreenBitmap!!)
                    } catch (_: OutOfMemoryError) {
                        offscreenBitmap = null
                        offscreenCanvas = null
                        useOffscreenBuffer = false
                    }
                }
                bufferNeedsRecreate = false
            }
        }

        val drawCanvas = if (useOffscreenBuffer && currentTheme != BackgroundManager.THEME_SOLID) {
            offscreenCanvas ?: canvas
        } else {
            canvas
        }
        val scaledOffscreen = useOffscreenBuffer && drawCanvas != canvas && bufferScale != 1f

        if (scaledOffscreen) {
            drawCanvas.save()
            drawCanvas.scale(bufferScale, bufferScale)
        }

        when (currentTheme) {
            BackgroundManager.THEME_CUSTOM_IMAGE -> drawCustomImage(drawCanvas)
            BackgroundManager.THEME_CITY_WALLPAPER -> if (blurredBitmap != null) drawCustomImage(drawCanvas) else drawAmbientBase(drawCanvas)
            else -> drawAmbientBase(drawCanvas)
        }

        if (scaledOffscreen) {
            drawCanvas.restore()
        }

        if (offscreenBitmap != null && drawCanvas != canvas) {
            bitmapDestRect.set(0, 0, width, height)
            canvas.drawBitmap(offscreenBitmap!!, null, bitmapDestRect, null)
        }
        staticFrameRendered = !shouldAnimate
    }

    private fun drawCustomImage(canvas: Canvas) {
        blurredBitmap?.let { bitmap ->
            val viewRatio = if (viewHeight > 0f) viewWidth / viewHeight else 16f / 9f
            val bitmapRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
            if (bitmapRatio > viewRatio) {
                val srcWidth = (bitmap.height * viewRatio).toInt().coerceAtLeast(1)
                val left = ((bitmap.width - srcWidth) / 2).coerceAtLeast(0)
                bitmapSourceRect.set(left, 0, left + srcWidth, bitmap.height)
            } else {
                val srcHeight = (bitmap.width / viewRatio).toInt().coerceAtLeast(1)
                val top = ((bitmap.height - srcHeight) / 2).coerceAtLeast(0)
                bitmapSourceRect.set(0, top, bitmap.width, top + srcHeight)
            }
            bitmapDestRect.set(0, 0, viewWidth.toInt(), viewHeight.toInt())
            canvas.drawBitmap(bitmap, bitmapSourceRect, bitmapDestRect, imagePaint)
        }

        backgroundPaint.shader = LinearGradient(
            0f, 0f, 0f, viewHeight,
            intArrayOf(
                Color.argb(96, 18, 5, 2),
                Color.argb(58, 32, 10, 5),
                Color.argb(122, 18, 5, 2)
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, backgroundPaint)
        backgroundPaint.shader = null
        val dim = if (appearance == ClassicAppearance.LIVING) photoDim else appearance.photoShade
        if (dim > 0f) {
            photoDimPaint.color = Color.argb((dim * 255).toInt(), 4, 10, 22)
            canvas.drawRect(0f, 0f, viewWidth, viewHeight, photoDimPaint)
        }
    }

    private fun drawAmbientBase(canvas: Canvas) {
        val base = appearance.background
        canvas.drawColor(base)
        if (appearance.atmosphere <= 0f) return // flat themes (Pure, Noir)
        backgroundPaint.shader = LinearGradient(
            0f, 0f, 0f, viewHeight,
            intArrayOf(
                blendColor(appearance.surface, primaryColor, 0.12f),
                appearance.background,
                base
            ),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, backgroundPaint)

        val stageGlow = RadialGradient(
            viewWidth * 0.82f,
            -viewHeight * 0.08f,
            viewWidth * 0.72f,
            intArrayOf(
                Color.argb(44, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
                Color.argb(14, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        backgroundPaint.shader = stageGlow
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, backgroundPaint)

        backgroundPaint.shader = RadialGradient(
            viewWidth * 0.10f,
            viewHeight * 1.05f,
            viewWidth * 0.62f,
            intArrayOf(
                Color.argb(30, Color.red(secondaryColor), Color.green(secondaryColor), Color.blue(secondaryColor)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, backgroundPaint)
        backgroundPaint.shader = null
    }

    fun setTvOptimizationMode(enabled: Boolean) {
        tvOptimizationMode = enabled
        updateBufferConfig()
    }

    fun resumeAnimation() {
        // Static cinematic gradient and photo themes require no per-frame redraw loop.
    }

    fun pauseAnimation() {
        // Static cinematic gradient and photo themes require no per-frame redraw loop.
    }

    fun setAnimationEnabled(enabled: Boolean) {
        shouldAnimate = enabled
        staticFrameRendered = false
        updateBufferConfig()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope.coroutineContext.cancelChildren()
        setCustomImage(null)
        offscreenBitmap?.recycle()
        offscreenBitmap = null
        offscreenCanvas = null
    }

    private fun blendColor(from: Int, to: Int, factor: Float): Int {
        val t = factor.coerceIn(0f, 1f)
        return Color.argb(
            (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * t).toInt(),
            (Color.red(from) + (Color.red(to) - Color.red(from)) * t).toInt(),
            (Color.green(from) + (Color.green(to) - Color.green(from)) * t).toInt(),
            (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t).toInt()
        )
    }
}
