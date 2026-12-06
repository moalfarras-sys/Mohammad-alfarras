package com.mo.moplayer.ui.common

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import kotlin.math.abs

/**
 * Branded cover for titles whose provider sends no artwork: a calm two-tone gradient with a
 * soft glow, picked from the title so it is stable per title and varied across a shelf. Cards
 * and detail screens print the title next to it, so the cover itself carries no text. It
 * replaces a generic clapperboard icon so sparse libraries still read as a designed poster wall.
 */
class PosterPlaceholderDrawable(title: String?) : Drawable() {

    private val palette = PALETTES[abs((title ?: "").hashCode()) % PALETTES.size]
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        if (bounds.isEmpty) return
        fill.shader = LinearGradient(0f, bounds.top.toFloat(), 0f, bounds.bottom.toFloat(),
            palette[0], palette[1], Shader.TileMode.CLAMP)
        glow.shader = RadialGradient(bounds.exactCenterX(), bounds.top + bounds.height() * 0.32f,
            bounds.width() * 0.75f, intArrayOf(0x40FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        canvas.drawRect(b, fill)
        canvas.drawRect(b, glow)
    }

    override fun setAlpha(alpha: Int) {
        fill.alpha = alpha; glow.alpha = alpha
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
