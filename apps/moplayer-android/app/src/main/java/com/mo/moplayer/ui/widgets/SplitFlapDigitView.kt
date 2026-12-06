package com.mo.moplayer.ui.widgets

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.provider.Settings
import android.util.AttributeSet
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.widget.AppCompatTextView
import kotlin.math.abs

/**
 * Authentic HTC Sense 2010–2013 Mechanical 3D Split-Flap Digit View.
 *
 * Subclasses [AppCompatTextView] so layout tooling, screen readers, and automated view assertions
 * continue reading [getText] cleanly while [onDraw] renders brushed metallic top/bottom cards,
 * center split seam, mechanical side hinge tabs, dynamic crease shadows, and true 2-stage
 * 3D Perspective [Camera] flap folding.
 */
class SplitFlapDigitView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr) {

    private var currentDigit: String = "0"
    private var previousDigit: String = "0"
    private var flipProgress: Float = 1f
    private var reduceMotion: Boolean = false
    private var animator: ValueAnimator? = null

    private val camera = Camera()
    private val flapMatrix = Matrix()
    private val cardRect = RectF()
    private val clipPath = Path()
    private val textBounds = Rect()

    private val topCardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bottomCardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val topRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(72, 255, 255, 255)
    }
    private val seamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(236, 4, 6, 10)
        style = Paint.Style.FILL
    }
    private val lowerPlateBevelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(46, 255, 255, 255)
        style = Paint.Style.STROKE
    }
    private val bottomRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(28, 140, 233, 253)
        style = Paint.Style.STROKE
    }
    private val hingePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val hingeHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(110, 255, 255, 255)
        style = Paint.Style.FILL
    }
    private val digitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isSubpixelText = true
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private var cornerRadius = 0f
    private var cachedWidth = 0
    private var cachedHeight = 0

    init {
        background = null
        setLayerType(LAYER_TYPE_HARDWARE, null)
        val initial = text?.toString()?.take(1)?.ifBlank { "0" } ?: "0"
        currentDigit = initial
        previousDigit = initial
        syncPaintTypography()
    }

    fun setReduceMotion(enabled: Boolean) {
        reduceMotion = enabled
        if (enabled && animator?.isRunning == true) {
            animator?.cancel()
            flipProgress = 1f
            previousDigit = currentDigit
            invalidate()
        }
    }

    fun setDigit(digit: String, animate: Boolean = true) {
        val clean = digit.take(1).ifBlank { "0" }
        val changed = clean != currentDigit
        if (text?.toString() != clean) {
            super.setText(clean)
        }
        if (!changed) return

        previousDigit = currentDigit
        currentDigit = clean

        if (!animate || !canAnimateFlip()) {
            animator?.cancel()
            flipProgress = 1f
            previousDigit = currentDigit
            invalidate()
            return
        }

        animator?.cancel()
        flipProgress = 0f
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 360L
            interpolator = DecelerateInterpolator(1.35f)
            addUpdateListener { anim ->
                flipProgress = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onTextChanged(
        text: CharSequence?,
        start: Int,
        lengthBefore: Int,
        lengthAfter: Int
    ) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        val clean = text?.toString()?.take(1)?.ifBlank { "0" } ?: return
        if (clean != currentDigit && animator?.isRunning != true) {
            previousDigit = currentDigit
            currentDigit = clean
            invalidate()
        }
    }

    private fun canAnimateFlip(): Boolean {
        if (reduceMotion) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) {
            return false
        }
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        return scale > 0f
    }

    private fun syncPaintTypography() {
        digitPaint.textSize = textSize
        digitPaint.color = currentTextColor
        digitPaint.typeface = typeface ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        cachedWidth = w
        cachedHeight = h
        val density = resources.displayMetrics.density
        cornerRadius = 7f * density
        borderPaint.strokeWidth = 1.1f * density
        topRimPaint.strokeWidth = 1f * density
        lowerPlateBevelPaint.strokeWidth = 0.9f * density
        bottomRimPaint.strokeWidth = 0.8f * density

        val midY = h * 0.5f
        topCardPaint.shader = LinearGradient(
            0f, 0f, 0f, midY,
            intArrayOf(
                Color.parseColor("#353C49"),
                Color.parseColor("#252B36"),
                Color.parseColor("#1B2029")
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        bottomCardPaint.shader = LinearGradient(
            0f, midY, 0f, h.toFloat(),
            intArrayOf(
                Color.parseColor("#141820"),
                Color.parseColor("#1D222C"),
                Color.parseColor("#12151B")
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        borderPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.argb(95, 255, 255, 255),
            Color.argb(30, 0, 0, 0),
            Shader.TileMode.CLAMP
        )
        hingePaint.shader = LinearGradient(
            0f, midY - 4f * density, 0f, midY + 4f * density,
            Color.parseColor("#8D97A8"),
            Color.parseColor("#3C4350"),
            Shader.TileMode.CLAMP
        )
        syncPaintTypography()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        syncPaintTypography()

        val midY = h * 0.5f
        val density = resources.displayMetrics.density
        val pad = 0.8f * density
        cardRect.set(pad, pad, w - pad, h - pad)
        clipPath.reset()
        clipPath.addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(clipPath)

        if (flipProgress >= 0.999f) {
            // Resting state: crisp top + bottom split halves
            drawHalfCard(canvas, currentDigit, isTop = true, w = w, h = h, midY = midY)
            drawHalfCard(canvas, currentDigit, isTop = false, w = w, h = h, midY = midY)
        } else if (flipProgress < 0.5f) {
            // Stage 1: New top card revealed behind, old bottom stays stationary,
            // old top flap folds forward toward 90 deg.
            val stageT = (flipProgress / 0.5f).coerceIn(0f, 1f)
            drawHalfCard(canvas, currentDigit, isTop = true, w = w, h = h, midY = midY)
            // Subtle reveal shadow on new top half
            shadowPaint.color = Color.argb(((1f - stageT) * 95f).toInt(), 0, 0, 0)
            canvas.drawRect(0f, 0f, w, midY, shadowPaint)

            drawHalfCard(canvas, previousDigit, isTop = false, w = w, h = h, midY = midY)

            // Rotating upper flap (0 -> -90 deg)
            val angle = -stageT * 90f
            drawTiltedHalfFlap(
                canvas = canvas,
                digit = previousDigit,
                isTop = true,
                angleDeg = angle,
                w = w,
                h = h,
                midY = midY,
                shadowAlpha = (stageT * 165f).toInt(),
                highlightAlpha = 0
            )
        } else {
            // Stage 2: New top card settled, old bottom card still behind,
            // new bottom flap unfolds from 90 -> 0 deg.
            val stageT = ((flipProgress - 0.5f) / 0.5f).coerceIn(0f, 1f)
            drawHalfCard(canvas, currentDigit, isTop = true, w = w, h = h, midY = midY)
            drawHalfCard(canvas, previousDigit, isTop = false, w = w, h = h, midY = midY)

            // Shadow cast onto bottom card beneath unfolding flap
            shadowPaint.color = Color.argb(((1f - stageT) * 135f).toInt(), 0, 0, 0)
            canvas.drawRect(0f, midY, w, h, shadowPaint)

            // Rotating lower flap (90 -> 0 deg)
            val angle = (1f - stageT) * 90f
            val specular = ((1f - abs(stageT - 0.45f) * 2f).coerceIn(0f, 1f) * 58f).toInt()
            drawTiltedHalfFlap(
                canvas = canvas,
                digit = currentDigit,
                isTop = false,
                angleDeg = angle,
                w = w,
                h = h,
                midY = midY,
                shadowAlpha = ((1f - stageT) * 90f).toInt(),
                highlightAlpha = specular
            )
        }

        // Center split seam + lower plate top bevel + mechanical side hinge pins
        val seamHalf = 0.85f * density
        canvas.drawRect(0f, midY - seamHalf, w, midY + seamHalf, seamPaint)
        canvas.drawLine(pad, midY + seamHalf + 0.5f * density, w - pad, midY + seamHalf + 0.5f * density, lowerPlateBevelPaint)

        val hingeW = 2.6f * density
        val hingeH = 5.4f * density
        // Left hinge
        canvas.drawRoundRect(
            pad, midY - hingeH * 0.5f, pad + hingeW, midY + hingeH * 0.5f,
            1.2f * density, 1.2f * density, hingePaint
        )
        canvas.drawCircle(pad + hingeW * 0.5f, midY - 0.4f * density, 0.7f * density, hingeHighlightPaint)
        // Right hinge
        canvas.drawRoundRect(
            w - pad - hingeW, midY - hingeH * 0.5f, w - pad, midY + hingeH * 0.5f,
            1.2f * density, 1.2f * density, hingePaint
        )
        canvas.drawCircle(w - pad - hingeW * 0.5f, midY - 0.4f * density, 0.7f * density, hingeHighlightPaint)

        canvas.restore()

        // Outer metallic bevel border + inner top specular rim + bottom ice-cyan accent rim
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, borderPaint)
        canvas.drawLine(
            cardRect.left + cornerRadius,
            cardRect.top + 0.5f * density,
            cardRect.right - cornerRadius,
            cardRect.top + 0.5f * density,
            topRimPaint
        )
        canvas.drawLine(
            cardRect.left + cornerRadius,
            cardRect.bottom - 0.5f * density,
            cardRect.right - cornerRadius,
            cardRect.bottom - 0.5f * density,
            bottomRimPaint
        )
    }

    private fun drawHalfCard(
        canvas: Canvas,
        digit: String,
        isTop: Boolean,
        w: Float,
        h: Float,
        midY: Float
    ) {
        canvas.save()
        if (isTop) {
            canvas.clipRect(0f, 0f, w, midY)
            canvas.drawRect(0f, 0f, w, midY, topCardPaint)
        } else {
            canvas.clipRect(0f, midY, w, h)
            canvas.drawRect(0f, midY, w, h, bottomCardPaint)
        }
        drawCenteredDigit(canvas, digit, w, h)
        canvas.restore()
    }

    private fun drawTiltedHalfFlap(
        canvas: Canvas,
        digit: String,
        isTop: Boolean,
        angleDeg: Float,
        w: Float,
        h: Float,
        midY: Float,
        shadowAlpha: Int,
        highlightAlpha: Int
    ) {
        canvas.save()
        camera.save()
        camera.setLocation(0f, 0f, -10f)
        camera.rotateX(angleDeg)
        camera.getMatrix(flapMatrix)
        camera.restore()

        flapMatrix.preTranslate(-w * 0.5f, -midY)
        flapMatrix.postTranslate(w * 0.5f, midY)
        canvas.concat(flapMatrix)

        if (isTop) {
            canvas.clipRect(0f, 0f, w, midY)
            canvas.drawRect(0f, 0f, w, midY, topCardPaint)
        } else {
            canvas.clipRect(0f, midY, w, h)
            canvas.drawRect(0f, midY, w, h, bottomCardPaint)
        }
        drawCenteredDigit(canvas, digit, w, h)

        if (shadowAlpha > 0) {
            shadowPaint.color = Color.argb(shadowAlpha.coerceIn(0, 200), 0, 0, 0)
            if (isTop) {
                canvas.drawRect(0f, 0f, w, midY, shadowPaint)
            } else {
                canvas.drawRect(0f, midY, w, h, shadowPaint)
            }
        }
        if (highlightAlpha > 0) {
            highlightPaint.color = Color.argb(highlightAlpha.coerceIn(0, 90), 255, 255, 255)
            if (isTop) {
                canvas.drawRect(0f, 0f, w, midY, highlightPaint)
            } else {
                canvas.drawRect(0f, midY, w, h, highlightPaint)
            }
        }
        canvas.restore()
    }

    private fun drawCenteredDigit(canvas: Canvas, digit: String, w: Float, h: Float) {
        digitPaint.getTextBounds(digit, 0, digit.length, textBounds)
        val x = w * 0.5f
        val y = h * 0.5f - textBounds.exactCenterY()
        canvas.drawText(digit, x, y, digitPaint)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }
}
