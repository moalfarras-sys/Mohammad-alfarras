package com.mo.moplayer.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.LruCache
import androidx.core.graphics.ColorUtils
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Lightweight, dependency-free artwork palette extractor.
 *
 * Samples a tiny 48x48 downscaled bitmap via Glide off the main thread and extracts
 * cinema-safe ambient colors (dominant deep backdrop glow, vibrant horizon tint, and highlight)
 * with LRU caching to keep D-pad browsing instantaneous and allocation-free.
 */
object ArtworkPaletteExtractor {

    data class ExtractedPalette(
        val primaryGlow: Int,
        val horizonTint: Int,
        val accentHighlight: Int
    )

    private val cache = LruCache<String, ExtractedPalette>(64)

    suspend fun extract(context: Context, imageUrl: String?, fallbackAccent: Int): ExtractedPalette {
        if (imageUrl.isNullOrBlank()) {
            return defaultPalette(fallbackAccent)
        }
        cache.get(imageUrl)?.let { return it }

        return withContext(Dispatchers.IO) {
            cache.get(imageUrl)?.let { return@withContext it }
            val bitmap = runCatching {
                Glide.with(context.applicationContext)
                    .asBitmap()
                    .load(imageUrl)
                    .override(48, 48)
                    .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                    .submit()
                    .get()
            }.getOrNull()

            if (bitmap == null || bitmap.isRecycled) {
                return@withContext defaultPalette(fallbackAccent)
            }

            val palette = withContext(Dispatchers.Default) {
                analyzeBitmap(bitmap, fallbackAccent)
            }
            cache.put(imageUrl, palette)
            palette
        }
    }

    private fun analyzeBitmap(bitmap: Bitmap, fallbackAccent: Int): ExtractedPalette {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val hueBins = FloatArray(12)
        val hueRSum = FloatArray(12)
        val hueGSum = FloatArray(12)
        val hueBSum = FloatArray(12)
        val hueCounts = IntArray(12)

        var totalR = 0L
        var totalG = 0L
        var totalB = 0L
        var totalCount = 0

        val hsl = FloatArray(3)
        for (pixel in pixels) {
            if (Color.alpha(pixel) < 128) continue
            val r = Color.red(pixel)
            val g = Color.green(pixel)
            val b = Color.blue(pixel)
            totalR += r
            totalG += g
            totalB += b
            totalCount++

            ColorUtils.RGBToHSL(r, g, b, hsl)
            val sat = hsl[1]
            val lum = hsl[2]
            if (sat < 0.18f || lum < 0.10f || lum > 0.88f) continue

            val bin = ((hsl[0] / 30f).toInt()).coerceIn(0, 11)
            val weight = (sat * 2.2f) * (1f - kotlin.math.abs(lum - 0.5f))
            hueBins[bin] += weight
            hueRSum[bin] += r * weight
            hueGSum[bin] += g * weight
            hueBSum[bin] += b * weight
            hueCounts[bin]++
        }

        val bestBin = hueBins.indices.maxByOrNull { hueBins[it] } ?: -1
        val vibrant = if (bestBin >= 0 && hueBins[bestBin] > 0f) {
            val wSum = hueBins[bestBin]
            Color.rgb(
                (hueRSum[bestBin] / wSum).roundToInt().coerceIn(0, 255),
                (hueGSum[bestBin] / wSum).roundToInt().coerceIn(0, 255),
                (hueBSum[bestBin] / wSum).roundToInt().coerceIn(0, 255)
            )
        } else {
            fallbackAccent
        }

        val dominant = if (totalCount > 0) {
            Color.rgb(
                (totalR / totalCount).toInt().coerceIn(0, 255),
                (totalG / totalCount).toInt().coerceIn(0, 255),
                (totalB / totalCount).toInt().coerceIn(0, 255)
            )
        } else {
            fallbackAccent
        }

        // Clamp into moody, cinema-friendly glow tones
        val primaryGlow = clampLuminanceAndSat(dominant, minLum = 0.14f, maxLum = 0.28f, minSat = 0.22f, maxSat = 0.65f)
        val horizonTint = clampLuminanceAndSat(vibrant, minLum = 0.24f, maxLum = 0.46f, minSat = 0.35f, maxSat = 0.78f)
        val accentHighlight = clampLuminanceAndSat(vibrant, minLum = 0.48f, maxLum = 0.70f, minSat = 0.50f, maxSat = 0.88f)
        return ExtractedPalette(primaryGlow, horizonTint, accentHighlight)
    }

    private fun clampLuminanceAndSat(
        color: Int,
        minLum: Float,
        maxLum: Float,
        minSat: Float,
        maxSat: Float
    ): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        hsl[1] = max(minSat, hsl[1].coerceAtMost(maxSat))
        hsl[2] = hsl[2].coerceIn(minLum, maxLum)
        return ColorUtils.HSLToColor(hsl)
    }

    fun defaultPalette(fallbackAccent: Int): ExtractedPalette {
        val primary = clampLuminanceAndSat(fallbackAccent, 0.14f, 0.24f, 0.30f, 0.60f)
        val horizon = clampLuminanceAndSat(fallbackAccent, 0.28f, 0.44f, 0.40f, 0.75f)
        val accent = clampLuminanceAndSat(fallbackAccent, 0.52f, 0.68f, 0.55f, 0.85f)
        return ExtractedPalette(primary, horizon, accent)
    }
}
