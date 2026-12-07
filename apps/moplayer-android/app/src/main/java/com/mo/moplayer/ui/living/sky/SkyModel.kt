package com.mo.moplayer.ui.living.sky

import com.mo.moplayer.data.weather.WeatherService.WeatherCategory
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Real-world inputs for the Living Sky. Everything visual is derived from these values,
 * so the same conditions always produce the same sky on Home, Login and the setup preview.
 */
data class SkyConditions(
    val category: WeatherCategory = WeatherCategory.CLEAR,
    val isDay: Boolean = true,
    val nowMs: Long = System.currentTimeMillis(),
    val sunriseMs: Long? = null,
    val sunsetMs: Long? = null,
    val timeZoneId: String? = null,
    val windKph: Double = 0.0,
    val windDegree: Int = 0,
    val precipMm: Double = 0.0,
    val cloud: Int = -1,
    val humidity: Int = 0
)

/** How much of the sky is painted. WEATHER_ONLY keeps a photo wallpaper visible underneath. */
enum class SkyLayer { FULL, WEATHER_ONLY }

/** Rendering budget. STATIC paints one calm frame and never schedules frame callbacks. */
enum class SkyQuality(val frameNanos: Long, val particleScale: Float, val maxDrops: Int) {
    STATIC(Long.MAX_VALUE, 0.55f, 8),
    LOW(50_000_000L, 0.38f, 6),
    MEDIUM(40_000_000L, 0.66f, 14),
    HIGH(33_000_000L, 1f, 22)
}

object SkyMath {
    const val DAY_MS = 86_400_000L
    private const val SYNODIC_MONTH_MS = 2_551_442_877L // 29.530588853 days
    private const val REFERENCE_NEW_MOON_MS = 947_182_440_000L // 2000-01-06 18:14 UTC

    /**
     * Sun height proxy in -1..1: 0 at sunrise/sunset, 1 at solar noon, -1 at solar midnight.
     * Uses provider sunrise/sunset when present and falls back to a 06:30-18:30 local day.
     */
    fun sunHeight(c: SkyConditions): Float {
        val (rise, set) = sunTimes(c)
        val day = set - rise
        val now = c.nowMs
        val raw = if (now in rise..set) {
            sin(PI * (now - rise).toDouble() / day).toFloat()
        } else {
            val night = (DAY_MS - day).coerceAtLeast(1L)
            val sinceSet = Math.floorMod(now - set, DAY_MS).coerceAtMost(night)
            -sin(PI * sinceSet.toDouble() / night).toFloat()
        }
        // Providers occasionally disagree by a few minutes; trust their day flag near the edges.
        return when {
            c.isDay && raw < 0f && raw > -0.12f -> 0.01f
            !c.isDay && raw > 0f && raw < 0.12f -> -0.01f
            else -> raw
        }
    }

    /** Fraction of the daylight arc travelled (0 sunrise .. 1 sunset); night maps the moon arc. */
    fun arcProgress(c: SkyConditions): Float {
        val (rise, set) = sunTimes(c)
        val now = c.nowMs
        return if (now in rise..set) {
            ((now - rise).toFloat() / (set - rise)).coerceIn(0f, 1f)
        } else {
            val night = (DAY_MS - (set - rise)).coerceAtLeast(1L)
            (Math.floorMod(now - set, DAY_MS).toFloat() / night).coerceIn(0f, 1f)
        }
    }

    /** True from solar noon until the next solar midnight; evenings are warmer and redder. */
    fun isEvening(c: SkyConditions): Boolean {
        val (rise, set) = sunTimes(c)
        val noon = rise + (set - rise) / 2
        val sinceNoon = Math.floorMod(c.nowMs - noon, DAY_MS)
        return sinceNoon < DAY_MS / 2
    }

    /**
     * Where the moon is on its arc (0 rising .. 1 setting), or null while it is below the
     * horizon. The moon transits about phase x 24.84 h after solar noon, so a full moon rides
     * high at midnight and a waning crescent only appears before dawn.
     */
    fun moonArc(c: SkyConditions): Float? {
        val (rise, set) = sunTimes(c)
        val noon = rise + (set - rise) / 2
        val transit = noon + (moonPhase(c.nowMs) * 89_424_000f).toLong()
        val diff = Math.floorMod(c.nowMs - transit + DAY_MS / 2, DAY_MS) - DAY_MS / 2
        val half = 22_320_000L // 6.2 h above the horizon either side of transit
        if (abs(diff) > half) return null
        return (diff + half).toFloat() / (2 * half)
    }

    /** Moon age as a fraction of the synodic month: 0 new, 0.25 first quarter, 0.5 full. */
    fun moonPhase(nowMs: Long): Float {
        val age = Math.floorMod(nowMs - REFERENCE_NEW_MOON_MS, SYNODIC_MONTH_MS)
        return age.toFloat() / SYNODIC_MONTH_MS
    }

    /** Lit fraction of the moon disc for a [moonPhase] value. */
    fun moonIllumination(phase: Float): Float = ((1 - cos(2 * PI * phase)) / 2).toFloat()

    private fun sunTimes(c: SkyConditions): Pair<Long, Long> {
        val rise = c.sunriseMs
        val set = c.sunsetMs
        if (rise != null && set != null && set > rise && set - rise < DAY_MS) {
            // Provider values belong to the forecast day; shift them onto the current day.
            val shift = floor((c.nowMs - rise).toDouble() / DAY_MS).toLong() * DAY_MS
            val todayRise = rise + shift
            return todayRise to todayRise + (set - rise)
        }
        val zone = c.timeZoneId?.let { TimeZone.getTimeZone(it) } ?: TimeZone.getDefault()
        val cal = Calendar.getInstance(zone).apply {
            timeInMillis = c.nowMs
            set(Calendar.HOUR_OF_DAY, 6)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis to cal.timeInMillis + 12 * 3_600_000L
    }

    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/** ARGB colors for one sky. Kept as Ints so the model stays free of Android and Compose. */
data class SkyPalette(
    val zenith: Int,
    val mid: Int,
    val horizon: Int,
    val deep: Int,
    val glow: Int,
    val cloudLight: Int,
    val ridgeFar: Int,
    val ridgeNear: Int,
    val sunCore: Int,
    /** A legible accent that matches the sky, used to tint ambient chrome. */
    val ambient: Int
) {
    companion object {
        private data class Key(val h: Float, val zenith: Int, val mid: Int, val horizon: Int, val deep: Int, val glow: Int)

        // Sun-height keyframes from deep night to full day.
        private val MORNING = listOf(
            Key(-0.40f, 0xFF03060F.toInt(), 0xFF0A1430.toInt(), 0xFF15264A.toInt(), 0xFF050A16.toInt(), 0xFF4A6CC0.toInt()),
            Key(-0.16f, 0xFF0B1534.toInt(), 0xFF2B2F6B.toInt(), 0xFF6A4C8C.toInt(), 0xFF0A0F24.toInt(), 0xFF8D7BE0.toInt()),
            Key(-0.04f, 0xFF15244E.toInt(), 0xFF5B4483.toInt(), 0xFFE08872.toInt(), 0xFF120F2A.toInt(), 0xFFFF9C70.toInt()),
            Key(0.05f, 0xFF2E5494.toInt(), 0xFFB985A2.toInt(), 0xFFFFC27A.toInt(), 0xFF161A33.toInt(), 0xFFFFBE7A.toInt()),
            Key(0.20f, 0xFF3E76C4.toInt(), 0xFF90BCE6.toInt(), 0xFFFFE6BE.toInt(), 0xFF12223A.toInt(), 0xFFFFD796.toInt()),
            Key(0.48f, 0xFF1D5FC2.toInt(), 0xFF5CA3EA.toInt(), 0xFFC4E6FA.toInt(), 0xFF0E1F35.toInt(), 0xFF9AD8FF.toInt())
        )
        private val EVENING = MORNING.map { key ->
            when (key.h) {
                -0.04f -> key.copy(mid = 0xFF6A3A7E.toInt(), horizon = 0xFFF0704E.toInt(), glow = 0xFFFF7A4D.toInt())
                0.05f -> key.copy(zenith = 0xFF2A4482.toInt(), mid = 0xFFD06C86.toInt(), horizon = 0xFFFF9A52.toInt(), glow = 0xFFFF9248.toInt())
                0.20f -> key.copy(mid = 0xFFA8B7DA.toInt(), horizon = 0xFFFFCF94.toInt(), glow = 0xFFFFC072.toInt())
                else -> key
            }
        }

        /**
         * [grade] tints the sky toward a theme's light ([gradeAmount] 0..1) after the real sun and
         * weather are resolved, so a warm or violet look still follows the actual time of day.
         */
        fun resolve(
            c: SkyConditions,
            base: Int = 0xFF081625.toInt(),
            grade: Int = 0,
            gradeAmount: Float = 0f
        ): SkyPalette {
            val h = SkyMath.sunHeight(c)
            val keys = if (SkyMath.isEvening(c)) EVENING else MORNING
            var zenith: Int; var mid: Int; var horizon: Int; var deep: Int; var glow: Int
            if (h <= keys.first().h) {
                keys.first().let { zenith = it.zenith; mid = it.mid; horizon = it.horizon; deep = it.deep; glow = it.glow }
            } else if (h >= keys.last().h) {
                keys.last().let { zenith = it.zenith; mid = it.mid; horizon = it.horizon; deep = it.deep; glow = it.glow }
            } else {
                val upper = keys.indexOfFirst { it.h >= h }
                val a = keys[upper - 1]
                val b = keys[upper]
                val t = (h - a.h) / (b.h - a.h)
                zenith = lerp(a.zenith, b.zenith, t); mid = lerp(a.mid, b.mid, t); horizon = lerp(a.horizon, b.horizon, t)
                deep = lerp(a.deep, b.deep, t); glow = lerp(a.glow, b.glow, t)
            }

            val light = SkyMath.smoothstep(-0.12f, 0.25f, h)
            val recipe = SkyRecipe.from(c)
            val (weatherTint, weight) = weatherTint(c.category, light, recipe.cloudCover)
            if (weight > 0f) {
                zenith = lerp(zenith, weatherTint[0], weight)
                mid = lerp(mid, weatherTint[1], weight)
                horizon = lerp(horizon, weatherTint[2], weight * 0.86f)
                glow = lerp(glow, desaturate(glow, 0.7f), weight)
            }
            if (gradeAmount > 0f) {
                val g = gradeAmount.coerceAtMost(1f)
                zenith = lerp(zenith, lerp(base, grade, 0.22f), g * 0.6f)
                mid = lerp(mid, lerp(base, grade, 0.5f), g * 0.62f)
                horizon = lerp(horizon, grade, g * 0.58f)
                glow = lerp(glow, grade, g * 0.75f)
            }
            deep = lerp(deep, base, 0.45f)
            val cloudLight = when {
                light < 0.2f -> lerp(0xFF56627A.toInt(), 0xFF8E9BB4.toInt(), light * 5f)
                h in 0f..0.16f -> lerp(0xFFFFD2B0.toInt(), 0xFFF4F7FC.toInt(), h / 0.16f)
                else -> 0xFFF4F7FC.toInt()
            }.let { if (c.category == WeatherCategory.STORMY) lerp(it, 0xFF5C6476.toInt(), 0.7f) else it }
                .let { if (gradeAmount > 0f) lerp(it, grade, gradeAmount.coerceAtMost(1f) * 0.28f) else it }
            val ridgeFar = lerp(horizon, deep, 0.62f)
            val ridgeNear = lerp(horizon, deep, 0.86f)
            val sunCore = lerp(0xFFFFB25E.toInt(), 0xFFFFF6E2.toInt(), SkyMath.smoothstep(0f, 0.3f, h))
            val ambient = lerp(glow, 0xFFFFFFFF.toInt(), 0.12f)
            return SkyPalette(zenith, mid, horizon, deep, glow, cloudLight, ridgeFar, ridgeNear, sunCore, ambient)
        }

        private fun weatherTint(category: WeatherCategory, light: Float, cover: Float): Pair<IntArray, Float> {
            fun pick(day: IntArray, night: IntArray) = IntArray(3) { lerp(night[it], day[it], light) }
            return when (category) {
                WeatherCategory.CLEAR -> pick(
                    intArrayOf(0xFF6E8098.toInt(), 0xFF98A8BB.toInt(), 0xFFC4CED9.toInt()),
                    intArrayOf(0xFF0A0F1A.toInt(), 0xFF141C2C.toInt(), 0xFF1E2A3E.toInt())
                ) to (cover - 0.35f).coerceAtLeast(0f) * 0.6f
                WeatherCategory.CLOUDY -> pick(
                    intArrayOf(0xFF6B7C93.toInt(), 0xFF95A5B8.toInt(), 0xFFC2CCD8.toInt()),
                    intArrayOf(0xFF0A0F1A.toInt(), 0xFF141C2C.toInt(), 0xFF1E2A3E.toInt())
                ) to 0.3f + cover * 0.4f
                WeatherCategory.FOGGY -> pick(
                    intArrayOf(0xFF8E99A6.toInt(), 0xFFA9B3BE.toInt(), 0xFFCBD2D9.toInt()),
                    intArrayOf(0xFF121925.toInt(), 0xFF1A2230.toInt(), 0xFF27303F.toInt())
                ) to 0.7f
                WeatherCategory.RAINY -> pick(
                    intArrayOf(0xFF46566A.toInt(), 0xFF67778B.toInt(), 0xFF8B99A9.toInt()),
                    intArrayOf(0xFF070B14.toInt(), 0xFF0F1624.toInt(), 0xFF182234.toInt())
                ) to 0.74f
                WeatherCategory.STORMY -> pick(
                    intArrayOf(0xFF292E40.toInt(), 0xFF3B4056.toInt(), 0xFF5A5D73.toInt()),
                    intArrayOf(0xFF05060C.toInt(), 0xFF0B0E1A.toInt(), 0xFF16192C.toInt())
                ) to 0.86f
                WeatherCategory.SNOWY -> pick(
                    intArrayOf(0xFF8A9AB0.toInt(), 0xFFB7C4D3.toInt(), 0xFFE3EAF2.toInt()),
                    intArrayOf(0xFF10172A.toInt(), 0xFF1C2740.toInt(), 0xFF2D3B58.toInt())
                ) to 0.62f
            }
        }

        fun lerp(a: Int, b: Int, t: Float): Int {
            val f = t.coerceIn(0f, 1f)
            fun ch(shift: Int) = (((a ushr shift) and 0xFF) + (((b ushr shift) and 0xFF) - ((a ushr shift) and 0xFF)) * f).toInt()
            return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }

        private fun desaturate(color: Int, amount: Float): Int {
            val r = (color shr 16) and 0xFF
            val g = (color shr 8) and 0xFF
            val b = color and 0xFF
            val grey = (r * 0.3f + g * 0.59f + b * 0.11f).toInt()
            val gray = (0xFF shl 24) or (grey shl 16) or (grey shl 8) or grey
            return lerp(color, gray, amount)
        }
    }
}

/** Weather-driven intensities in 0..1, shared by every renderer and by tests. */
data class SkyRecipe(
    val cloudCover: Float,
    val rain: Float,
    val snow: Float,
    val fog: Float,
    val storm: Boolean,
    /** Signed horizontal wind, -1 (towards the left) .. 1 (towards the right). */
    val wind: Float,
    val night: Float,
    val starVisibility: Float,
    val sunVisibility: Float,
    val moonVisibility: Float,
    val moonPhase: Float,
    val glassDrops: Float,
    val sunRays: Float
) {
    companion object {
        fun from(c: SkyConditions): SkyRecipe {
            val h = SkyMath.sunHeight(c)
            val providerCover = if (c.cloud in 0..100) c.cloud / 100f else -1f
            val categoryCover = when (c.category) {
                WeatherCategory.CLEAR -> 0.08f
                WeatherCategory.CLOUDY -> 0.72f
                WeatherCategory.FOGGY -> 0.45f
                WeatherCategory.RAINY -> 0.86f
                WeatherCategory.SNOWY -> 0.8f
                WeatherCategory.STORMY -> 0.96f
            }
            val cover = when {
                providerCover < 0f -> categoryCover
                c.category == WeatherCategory.CLEAR -> min(providerCover * 0.7f, 0.5f)
                else -> max(providerCover, categoryCover * 0.7f)
            }
            val rain = when (c.category) {
                WeatherCategory.RAINY -> (0.38f + c.precipMm.toFloat() / 6f).coerceIn(0.32f, 1f)
                WeatherCategory.STORMY -> (0.72f + c.precipMm.toFloat() / 10f).coerceIn(0.72f, 1f)
                else -> 0f
            }
            val snow = if (c.category == WeatherCategory.SNOWY) (0.45f + c.precipMm.toFloat() / 4f).coerceIn(0.4f, 1f) else 0f
            val fog = when {
                c.category == WeatherCategory.FOGGY -> 0.85f
                c.category == WeatherCategory.SNOWY -> 0.22f
                c.category == WeatherCategory.RAINY && c.humidity >= 90 -> 0.2f
                c.humidity >= 97 -> 0.16f
                else -> 0f
            }
            val strength = (c.windKph / 45.0).toFloat().coerceIn(0f, 1f)
            val direction = -sin(Math.toRadians(c.windDegree.toDouble())).toFloat()
            val wind = if (abs(direction) < 0.15f) 0.12f * strength + 0.06f else direction * max(strength, 0.08f)
            val night = SkyMath.smoothstep(0.02f, -0.2f, h)
            val phase = SkyMath.moonPhase(c.nowMs)
            val sun = SkyMath.smoothstep(-0.07f, 0.04f, h) * (1f - cover * 0.88f) * (1f - fog * 0.7f)
            // A daytime moon is real but pale; below the horizon it is not drawn at all.
            val moonUp = SkyMath.moonArc(c) != null
            val moon = (if (moonUp) 0.3f + 0.7f * SkyMath.smoothstep(0.08f, -0.08f, h) else 0f) *
                (1f - cover * 0.82f) * (1f - fog * 0.6f) *
                if (SkyMath.moonIllumination(phase) < 0.03f) 0f else 1f
            return SkyRecipe(
                cloudCover = cover,
                rain = rain,
                snow = snow,
                fog = fog,
                storm = c.category == WeatherCategory.STORMY,
                wind = wind.coerceIn(-1f, 1f),
                night = night,
                starVisibility = night * (1f - cover * 0.95f) * (1f - fog),
                sunVisibility = sun,
                moonVisibility = moon,
                moonPhase = phase,
                glassDrops = when {
                    rain > 0f -> 0.45f + rain * 0.55f
                    fog > 0.6f -> 0.18f
                    else -> 0f
                },
                sunRays = if (h > 0.02f && cover in 0.12f..0.75f) sun else sun * 0.45f
            )
        }
    }
}
