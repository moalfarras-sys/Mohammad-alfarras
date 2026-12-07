package com.mo.moplayer.ui.living.sky

import android.content.Context
import android.util.AttributeSet
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.AbstractComposeView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Observable inputs for one Living Sky surface. Safe to mutate from the main thread. */
@Stable
class LivingSkyState(seed: Long = 7L) {
    var conditions by mutableStateOf(SkyConditions())
    var layer by mutableStateOf(SkyLayer.FULL)
    var quality by mutableStateOf(SkyQuality.MEDIUM)
    var lightning by mutableStateOf(true)
    /** False while the host is paused, hidden or covered by video. */
    var running by mutableStateOf(true)
    /** Appearance background the sky settles into below the horizon. */
    var baseColor by mutableIntStateOf(0xFF081625.toInt())
    /** Theme light the sky is graded toward, and how strongly (0 keeps true sky colors). */
    var gradeColor by mutableIntStateOf(0)
    var gradeAmount by mutableFloatStateOf(0f)
    /** Horizon line in pixels from the top of the surface; <= 0 uses 18% of the height. */
    var horizonPx by mutableFloatStateOf(0f)
    internal var wiperRequests by mutableIntStateOf(0)
    var onPalette: ((SkyPalette) -> Unit)? = null

    internal val simulation = SkySimulation(seed)

    fun triggerWiper() {
        wiperRequests++
    }
}

@Composable
fun LivingSky(state: LivingSkyState, modifier: Modifier = Modifier) {
    val conditions = state.conditions
    val base = state.baseColor
    val grade = state.gradeColor
    val gradeAmount = state.gradeAmount
    val target = remember(conditions, base, grade, gradeAmount) { SkyPalette.resolve(conditions, base, grade, gradeAmount) }
    val recipe = remember(conditions) { SkyRecipe.from(conditions) }

    // Crossfade palettes so a weather or sunset change drifts in instead of snapping.
    val mix = remember { Animatable(1f) }
    val from = remember { mutableStateOf(target) }
    val to = remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        if (to.value != target) {
            from.value = blend(from.value, to.value, mix.value)
            to.value = target
            mix.snapTo(0f)
            mix.animateTo(1f, tween(durationMillis = if (state.quality == SkyQuality.STATIC) 0 else 2200))
        }
        state.onPalette?.invoke(target)
    }

    val tick = remember { mutableLongStateOf(0L) }
    val animate = state.running && state.quality != SkyQuality.STATIC
    val quality = state.quality
    val layer = state.layer
    val hasActiveMotion = state.simulation.hasActiveMotion(layer, quality, recipe) || state.wiperRequests > 0
    LaunchedEffect(animate, quality, recipe, layer, state.wiperRequests) {
        if (!animate || !hasActiveMotion) return@LaunchedEffect
        var last = withFrameNanos { it }
        val budgetMs = quality.frameNanos / 1_000_000L
        while (isActive) {
            delay((budgetMs - 6L).coerceAtLeast(0L))
            val now = withFrameNanos { it }
            state.simulation.step(((now - last) / 1e9f).coerceIn(0f, 0.1f))
            last = now
            tick.longValue = now
        }
    }
    LaunchedEffect(state.wiperRequests) {
        if (state.wiperRequests > 0) state.simulation.requestWiper()
    }
    DisposableEffect(state) {
        onDispose { state.simulation.release() }
    }

    Box(modifier.fillMaxSize()) {
        // Static scenery: gradient, sun, moon, distant stars, ridges and chrome scrim.
        // Compose Canvas already caches draw commands per RenderNode without forcing an 8MB FBO.
        Canvas(Modifier.fillMaxSize()) {
            val horizon = state.horizonPx.takeIf { it > 0f } ?: (size.height * 0.18f)
            val sim = state.simulation
            sim.configure(size.width, size.height, horizon, density, conditions, recipe, quality, state.lightning)
            val palette = blend(from.value, to.value, mix.value)
            with(sim) {
                drawStatic(palette, layer)
                if (!animate || !hasActiveMotion) drawDynamic(palette, layer)
            }
        }
        if (animate && hasActiveMotion) Canvas(Modifier.fillMaxSize()) {
            tick.longValue // Subscribes this draw phase only; composition is untouched per frame.
            val horizon = state.horizonPx.takeIf { it > 0f } ?: (size.height * 0.18f)
            val sim = state.simulation
            sim.configure(size.width, size.height, horizon, density, conditions, recipe, quality, state.lightning)
            with(sim) { drawDynamic(blend(from.value, to.value, mix.value), layer) }
        }
    }
}

private fun blend(a: SkyPalette, b: SkyPalette, t: Float): SkyPalette {
    if (t >= 1f || a == b) return b
    if (t <= 0f) return a
    fun l(x: Int, y: Int) = SkyPalette.lerp(x, y, t)
    return SkyPalette(
        l(a.zenith, b.zenith), l(a.mid, b.mid), l(a.horizon, b.horizon), l(a.deep, b.deep), l(a.glow, b.glow),
        l(a.cloudLight, b.cloudLight), l(a.ridgeFar, b.ridgeFar), l(a.ridgeNear, b.ridgeNear), l(a.sunCore, b.sunCore),
        l(a.ambient, b.ambient)
    )
}

/**
 * View host so XML screens can place the Living Sky behind their content. It never takes
 * focus or accessibility traversal and stops its frame loop whenever it is not visible.
 */
class LivingSkyView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AbstractComposeView(context, attrs, defStyleAttr) {

    val state = LivingSkyState()
    private var hostRunning = true

    override val shouldCreateCompositionOnAttachedToWindow: Boolean
        get() = false

    init {
        isFocusable = false
        isClickable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    @Composable
    override fun Content() {
        LivingSky(state)
    }

    fun setConditions(conditions: SkyConditions) {
        state.conditions = conditions
    }

    fun setRendering(layer: SkyLayer, quality: SkyQuality, lightning: Boolean) {
        state.layer = layer
        state.quality = quality
        state.lightning = lightning
    }

    fun setBaseColor(color: Int) {
        state.baseColor = color
    }

    fun setGrade(color: Int, amount: Float) {
        state.gradeColor = color
        state.gradeAmount = amount
    }

    fun setHorizon(px: Float) {
        state.horizonPx = px
    }

    fun triggerWiper() = state.triggerWiper()

    /** Called by the owning screen on resume/pause or when video covers the sky. */
    fun setHostRunning(running: Boolean) {
        hostRunning = running
        syncRunning()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        syncRunning()
    }

    override fun onVisibilityChanged(changedView: android.view.View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncRunning()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncRunning()
    }

    private fun syncRunning() {
        // View callbacks can arrive from the super constructor before properties exist.
        @Suppress("SENSELESS_COMPARISON")
        if (state == null) return
        val visible = isAttachedToWindow && windowVisibility == VISIBLE && isShown
        if (visible && !hasComposition) {
            createComposition()
        }
        state.running = hostRunning && visible
    }
}
