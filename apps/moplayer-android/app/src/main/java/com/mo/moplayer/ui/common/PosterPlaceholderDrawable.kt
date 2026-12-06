package com.mo.moplayer.ui.common

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.abs

/**
 * Branded cover for titles whose provider sends no artwork: a calm two-tone gradient picked
 * from the title (stable per title, varied across a shelf) with the title set in white. It
 * replaces a generic clapperboard icon so sparse libraries still read as a designed poster wall.
 */
class PosterPlaceholderDrawable(
    private val title: String?,
    private val density: Float,
    /** Off where the card already prints the title beside a small thumbnail. */
    private val showTitle: Boolean = true
) : Drawable() {

    private val palette = PALETTES[abs((title ?: "").hashCode()) % PALETTES.size]
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(6f * density, 0f, 2f * density, 0x99000000.toInt())
    }
    private var layout: StaticLayout? = null
    private var layoutWidth = 0

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        if (bounds.isEmpty) return
        fill.shader = LinearGradient(0f, bounds.top.toFloat(), 0f, bounds.bottom.toFloat(),
            palette[0], palette[1], Shader.TileMode.CLAMP)
        glow.shader = RadialGradient(bounds.exactCenterX(), bounds.top + bounds.height() * 0.32f,
            bounds.width() * 0.75f, intArrayOf(0x40FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        layout = null
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        canvas.drawRect(b, fill)
        canvas.drawRect(b, glow)
        if (!showTitle) return
        val label = title?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val padding = (b.width() * 0.1f).toInt()
        val width = b.width() - padding * 2
        if (width <= 0) return
        if (layout == null || layoutWidth != width) {
            text.textSize = (b.width() * 0.12f).coerceIn(10f * density, 20f * density)
            layoutWidth = width
            layout = buildLayout(label, width)
        }
        val l = layout ?: return
        canvas.save()
        canvas.translate(b.left + padding.toFloat(), b.bottom - padding - l.height.toFloat())
        l.draw(canvas)
        canvas.restore()
    }

    private fun buildLayout(label: String, width: Int): StaticLayout {
        val builder = StaticLayout.Builder.obtain(label, 0, label.length, text, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(0f, 1.05f)
        return builder.build()
    }

    override fun setAlpha(alpha: Int) {
        fill.alpha = alpha; text.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fill.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java", ReplaceWith("PixelFormat.OPAQUE"))
    override fun getOpacity(): Int = PixelFormat.OPAQUE

    companion object {
        // Deep cinematic pairs that sit well under white text and beside real posters.
        private val PALETTES = listOf(
            intArrayOf(0xFF1E3A5F.toInt(), 0xFF0B1424.toInt()),
            intArrayOf(0xFF3B2A5C.toInt(), 0xFF120C22.toInt()),
            intArrayOf(0xFF14504A.toInt(), 0xFF07201D.toInt()),
            intArrayOf(0xFF5A2E2A.toInt(), 0xFF1F0F0D.toInt()),
            intArrayOf(0xFF2B3D6B.toInt(), 0xFF0E1428.toInt()),
            intArrayOf(0xFF4A3A1C.toInt(), 0xFF1A1408.toInt())
        )
    }
}
