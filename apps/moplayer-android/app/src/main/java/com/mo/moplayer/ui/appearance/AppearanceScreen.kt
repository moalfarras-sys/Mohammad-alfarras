package com.mo.moplayer.ui.appearance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import com.mo.moplayer.R
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.util.ThemeManager
import com.mo.moplayer.util.TvUiPreferences
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class AppearanceDraft(
    val mode: ClassicAppearance,
    val clock: TvUiPreferences.ClockFormat,
    val motion: Boolean,
    val accent: ThemeManager.AccentId
)

@Composable
internal fun AppearanceScreen(
    initial: AppearanceDraft,
    accentColors: Map<ThemeManager.AccentId, Int>,
    canAnimate: Boolean,
    firstSetup: Boolean,
    onApply: (AppearanceDraft) -> Unit,
    onAdvanced: () -> Unit,
    onCancel: () -> Unit
) {
    var selectedMode by rememberSaveable { mutableStateOf(initial.mode.name) }
    var focusedMode by remember { mutableStateOf<ClassicAppearance?>(null) }
    var use24Hours by rememberSaveable { mutableStateOf(initial.clock == TvUiPreferences.ClockFormat.HOUR_24) }
    var motion by rememberSaveable { mutableStateOf(initial.motion && canAnimate) }
    val chosen = ClassicAppearance.fromStorage(selectedMode)
    val preview = focusedMode ?: chosen
    var selectedAccent by rememberSaveable { mutableStateOf(initial.accent.name) }
    val accent = runCatching { ThemeManager.AccentId.valueOf(selectedAccent) }
        .getOrDefault(ThemeManager.DEFAULT_ACCENT_ID)
    val accentColor = Color(accentColors[accent] ?: ThemeManager.DEFAULT_ACCENT_COLOR)
    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = if (motion && canAnimate) tween(220) else snap(),
        label = "accent_color"
    )
    val animatedBg by animateColorAsState(
        targetValue = Color(preview.background),
        animationSpec = if (motion && canAnimate) tween(260) else snap(),
        label = "bg_color"
    )
    val animatedSurface by animateColorAsState(
        targetValue = Color(preview.surface),
        animationSpec = if (motion && canAnimate) tween(260) else snap(),
        label = "surface_color"
    )
    val initialFocus = remember { FocusRequester() }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = animatedAccent,
            onPrimary = Color(0xff08101a),
            background = animatedBg,
            surface = animatedSurface,
            onSurface = Color(0xfff3f5fa)
        )
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(animatedBg)
                .drawBehind {
                    drawRect(animatedSurface.copy(alpha = 0.14f))
                }
        ) {
            val wide = maxWidth >= 570.dp
            val sidePadding = if (wide) 32.dp else 18.dp
            val controls: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClassicAppearance.entries.forEach { option ->
                        val isChosen = chosen == option
                        val modifier = Modifier
                            .fillMaxWidth()
                            .then(if (option == initial.mode) Modifier.focusRequester(initialFocus) else Modifier)
                            .onFocusChanged { focus ->
                                if (focus.isFocused) focusedMode = option
                                else if (focusedMode == option) focusedMode = null
                            }
                        AppearanceModeButton(
                            option = option,
                            label = stringResource(option.title),
                            selected = isChosen,
                            modifier = modifier,
                            onClick = { selectedMode = option.name }
                        )
                    }
                }
            }

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = sidePadding, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.appearance_title),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(animatedSurface.copy(alpha = 0.72f))
                            .border(1.dp, animatedAccent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(animatedAccent)
                        )
                        Text(
                            text = "${stringResource(preview.title)} · ${stringResource(accent.title())}",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(Modifier.width(184.dp)) { controls() }
                        Column(Modifier.weight(1f)) {
                            TheatrePreview(preview, use24Hours, motion && canAnimate)
                        }
                    }
                } else {
                    TheatrePreview(preview, use24Hours, motion && canAnimate)
                    controls()
                }

                // Visual multi-color swatch strip for quick one-click/D-pad accent picking
                AccentSwatchStrip(
                    accentColors = accentColors,
                    selectedAccent = accent,
                    onSelectAccent = { selectedAccent = it.name }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppearanceButton(
                        stringResource(R.string.appearance_accent_format, stringResource(accent.title())),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val options = ThemeManager.AccentId.entries
                            selectedAccent = options[(accent.ordinal + 1) % options.size].name
                        }
                    )
                    AppearanceButton(
                        stringResource(if (use24Hours) R.string.settings_clock_format_24 else R.string.settings_clock_format_12),
                        modifier = Modifier.weight(1f),
                        onClick = { use24Hours = !use24Hours }
                    )
                    AppearanceButton(
                        stringResource(if (motion) R.string.appearance_motion_on else R.string.appearance_motion_off),
                        modifier = Modifier.weight(1f),
                        enabled = canAnimate,
                        onClick = { motion = !motion }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppearanceButton(
                        stringResource(R.string.appearance_apply),
                        modifier = Modifier.weight(1f),
                        selected = true,
                        onClick = {
                            val clock = if (use24Hours) TvUiPreferences.ClockFormat.HOUR_24 else TvUiPreferences.ClockFormat.HOUR_12
                            onApply(AppearanceDraft(chosen, clock, motion, accent))
                        }
                    )
                    if (firstSetup) {
                        AppearanceButton(
                            stringResource(R.string.appearance_advanced),
                            modifier = Modifier.weight(1f),
                            onClick = onAdvanced
                        )
                    }
                    AppearanceButton(
                        stringResource(if (firstSetup) R.string.appearance_skip else android.R.string.cancel),
                        modifier = Modifier.weight(1f),
                        onClick = onCancel
                    )
                }

                LaunchedEffect(initial.mode) {
                    withFrameNanos { }
                    initialFocus.requestFocus()
                }
            }
        }
    }
}

private fun ThemeManager.AccentId.title(): Int = when (this) {
    ThemeManager.AccentId.BLUE -> R.string.setup_blue
    ThemeManager.AccentId.CYAN -> R.string.setup_cyan
    ThemeManager.AccentId.PURPLE -> R.string.setup_purple
    ThemeManager.AccentId.ORANGE -> R.string.setup_orange
    ThemeManager.AccentId.GOLD -> R.string.setup_gold
    ThemeManager.AccentId.PINK -> R.string.setup_pink
    ThemeManager.AccentId.WHITE -> R.string.setup_white
    ThemeManager.AccentId.GREEN -> R.string.setup_green
    ThemeManager.AccentId.TEAL -> R.string.setup_teal
    ThemeManager.AccentId.AMBER -> R.string.setup_amber
    ThemeManager.AccentId.CRIMSON -> R.string.setup_crimson
    ThemeManager.AccentId.INDIGO -> R.string.setup_indigo
}

@Composable
private fun AppearanceModeButton(
    option: ClassicAppearance,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    val swatch = remember(option) { Color(option.surface) }
    val shape = RoundedCornerShape(12.dp)
    val containerColor = when {
        focused -> accent
        selected -> accent.copy(alpha = 0.24f)
        else -> MaterialTheme.colorScheme.surface
    }
    val contentColor = if (focused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val borderColor = when {
        focused -> Color.White.copy(alpha = 0.85f)
        selected -> accent.copy(alpha = 0.65f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(if (focused) 1.5.dp else 1.dp, borderColor, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (selected) accent else swatch)
                    .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
            )
            Text(
                text = label,
                color = contentColor,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.9f))
                )
            }
        }
    }
}

@Composable
private fun AccentSwatchStrip(
    accentColors: Map<ThemeManager.AccentId, Int>,
    selectedAccent: ThemeManager.AccentId,
    onSelectAccent: (ThemeManager.AccentId) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.52f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.appearance_swatch_palette),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Spacer(Modifier.width(4.dp))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThemeManager.AccentId.entries.forEach { accentId ->
                val rawColor = accentColors[accentId] ?: return@forEach
                val swatchColor = Color(rawColor)
                val isSelected = accentId == selectedAccent
                val label = stringResource(accentId.title())
                var focused by remember { mutableStateOf(false) }
                val ringColor = when {
                    focused -> Color.White
                    isSelected -> swatchColor
                    else -> Color.White.copy(alpha = 0.22f)
                }
                Box(
                    modifier = Modifier
                        .size(if (focused || isSelected) 28.dp else 24.dp)
                        .clip(CircleShape)
                        .background(if (focused) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                        .border(if (focused || isSelected) 2.dp else 1.dp, ringColor, CircleShape)
                        .padding(3.dp)
                        .semantics {
                            contentDescription = label
                            selected = isSelected
                        }
                        .onFocusChanged { focused = it.isFocused }
                        .clickable(role = Role.Button) { onSelectAccent(accentId) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(swatchColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceButton(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(12.dp)
    val containerColor = when {
        !enabled -> MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
        focused -> accent
        selected -> accent.copy(alpha = 0.26f)
        else -> MaterialTheme.colorScheme.surface
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        focused -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        focused -> Color.White.copy(alpha = 0.85f)
        selected -> accent.copy(alpha = 0.65f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(if (focused) 1.5.dp else 1.dp, borderColor, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TheatrePreview(appearance: ClassicAppearance, use24Hours: Boolean, motion: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    val surface = Color(appearance.surface)
    val base = Color(appearance.background)
    val visualDepth by animateFloatAsState(
        targetValue = appearance.atmosphere,
        animationSpec = if (motion) tween(320) else snap(),
        label = "scene_depth"
    )
    val spotlightWidthFraction by animateFloatAsState(
        targetValue = if (appearance.decorative) appearance.spotlightWeight * 0.76f else 0f,
        animationSpec = if (motion) tween(260) else snap(),
        label = "spotlight_fraction"
    )

    val shimmerState: State<Float>? = if (motion && appearance == ClassicAppearance.LIVING) {
        val transition = rememberInfiniteTransition(label = "living_shimmer")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "rain_phase"
        )
    } else {
        null
    }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            now = System.currentTimeMillis()
        }
    }
    val hourText = remember(now, use24Hours) {
        SimpleDateFormat(if (use24Hours) "HH" else "hh", Locale.ROOT).format(Date(now))
    }
    val minuteText = remember(now) {
        SimpleDateFormat("mm", Locale.ROOT).format(Date(now))
    }
    val amPmText = remember(now, use24Hours) {
        if (use24Hours) "" else SimpleDateFormat("a", Locale.ROOT).format(Date(now)).uppercase(Locale.ROOT)
    }

    val corners = RoundedCornerShape(appearance.panelCornerDp.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(194.dp)
            .clip(corners)
            .background(base)
            .border(
                BorderStroke(1.2.dp, accent.copy(alpha = appearance.panelBorderAlpha)),
                corners
            )
    ) {
        // Cached backdrop & morphing shelves drawing (zero per-frame Path allocations)
        Box(
            Modifier
                .matchParentSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val ridge0 = Path().apply {
                        val y = h * 0.62f
                        moveTo(0f, y)
                        cubicTo(w * 0.30f, y - h * 0.22f, w * 0.50f, y + h * 0.14f, w * 0.76f, y - h * 0.10f)
                        quadraticTo(w * 0.88f, y - h * 0.16f, w, y)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    val ridge1 = Path().apply {
                        val y = h * 0.72f
                        moveTo(0f, y)
                        cubicTo(w * 0.26f, y - h * 0.14f, w * 0.58f, y + h * 0.10f, w * 0.82f, y - h * 0.08f)
                        lineTo(w, y + h * 0.03f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    onDrawBehind {
                        val horizon = when (appearance) {
                            ClassicAppearance.CINEMA -> 0.44f
                            ClassicAppearance.LIVING -> 0.34f
                            ClassicAppearance.GLASS -> 0.48f
                            ClassicAppearance.PURE -> 0.70f
                            ClassicAppearance.NOIR -> 0.62f
                            ClassicAppearance.SUNSET -> 0.40f
                            ClassicAppearance.NEON -> 0.46f
                        }

                        if (appearance.atmosphere > 0f) {
                            // Living and Glass glow in the chosen accent; the other themes keep their own light.
                            val orbColor = if (appearance.livingSky && appearance != ClassicAppearance.SUNSET &&
                                appearance != ClassicAppearance.NEON
                            ) accent else Color(appearance.glow)
                            val orbCenter = Offset(w * 0.78f, h * horizon)
                            drawRect(
                                Brush.radialGradient(
                                    colors = listOf(orbColor.copy(alpha = visualDepth * 0.65f), Color.Transparent),
                                    center = orbCenter,
                                    radius = w * 0.48f
                                )
                            )
                            if (appearance == ClassicAppearance.LIVING) {
                                drawCircle(orbColor.copy(alpha = 0.82f), h * 0.085f, orbCenter)
                                drawCircle(
                                    orbColor.copy(alpha = 0.24f),
                                    h * 0.14f,
                                    orbCenter
                                )
                            }
                            if (appearance == ClassicAppearance.GLASS) {
                                drawLine(
                                    color = Color.White.copy(alpha = 0.22f),
                                    start = Offset(0f, 1.dp.toPx()),
                                    end = Offset(w, 1.dp.toPx()),
                                    strokeWidth = 2.dp.toPx()
                                )
                            }
                            if (appearance == ClassicAppearance.SUNSET) {
                                // A low, banded sun sitting on the horizon.
                                val r = h * 0.26f
                                val sunCenter = Offset(w * 0.72f, h * 0.62f)
                                drawCircle(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFFFFD27A), orbColor, Color(0xFFE0533D)),
                                        startY = sunCenter.y - r,
                                        endY = sunCenter.y + r
                                    ),
                                    r,
                                    sunCenter
                                )
                                for (band in 0..3) {
                                    val y = sunCenter.y - r * 0.05f + band * r * 0.16f
                                    drawLine(base, Offset(sunCenter.x - r, y), Offset(sunCenter.x + r, y), (1.2f + band) * 1.dp.toPx())
                                }
                            }
                            if (appearance == ClassicAppearance.NEON) {
                                // Glowing perspective floor instead of hills.
                                val floorTop = h * 0.58f
                                drawRect(base, Offset(0f, floorTop), Size(w, h - floorTop))
                                val lineColor = orbColor.copy(alpha = 0.55f)
                                drawLine(orbColor, Offset(0f, floorTop), Offset(w, floorTop), 1.6.dp.toPx())
                                for (i in -6..6) {
                                    drawLine(lineColor, Offset(w / 2f + i * w * 0.05f, floorTop), Offset(w / 2f + i * w * 0.22f, h), 1.dp.toPx())
                                }
                                var y = floorTop
                                var step = (h - floorTop) * 0.08f
                                while (y < h) {
                                    drawLine(lineColor, Offset(0f, y), Offset(w, y), 1.dp.toPx())
                                    y += step
                                    step *= 1.45f
                                }
                            } else {
                                drawPath(ridge0, surface.copy(alpha = if (appearance == ClassicAppearance.GLASS) 0.55f else 0.82f))
                                drawPath(ridge1, base.copy(alpha = 0.86f))
                            }
                        } else if (appearance.decorative) {
                            // Noir: one soft key light from above, nothing else.
                            drawRect(
                                Brush.radialGradient(
                                    listOf(Color(appearance.glow).copy(alpha = 0.10f), Color.Transparent),
                                    center = Offset(w * 0.5f, 0f),
                                    radius = w * 0.55f
                                )
                            )
                        }

                        // Subtle diagonal raindrops in Living mode when motion is enabled
                        if (appearance == ClassicAppearance.LIVING && motion) {
                            val shimmerPhase = shimmerState?.value ?: 0f
                            val dropColor = accent.copy(alpha = 0.22f)
                            for (i in 0..9) {
                                val x = ((i * 0.11f + shimmerPhase * 0.15f) % 1f) * w
                                val y = ((i * 0.23f + shimmerPhase) % 1f) * h * 0.78f
                                drawLine(
                                    color = dropColor,
                                    start = Offset(x, y),
                                    end = Offset(x - 6f, y + 16f),
                                    strokeWidth = 1.4f
                                )
                            }
                        }

                        // Morphing Home stage: Spotlight card + Poster shelves + Bottom TV Dock
                        val stageTop = h * 0.44f
                        val cardCorner = CornerRadius((appearance.panelCornerDp * 0.42f).dp.toPx())
                        val edgeAlpha = appearance.panelBorderAlpha
                        val startMargin = w * 0.045f
                        var shelfStartX = startMargin
                        if (spotlightWidthFraction > 0.01f) {
                            val spotW = w * spotlightWidthFraction
                            val spotH = h * 0.36f
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    listOf(surface.copy(alpha = 0.95f), accent.copy(alpha = 0.24f))
                                ),
                                topLeft = Offset(startMargin, stageTop),
                                size = Size(spotW, spotH),
                                cornerRadius = cardCorner
                            )
                            drawRoundRect(
                                color = accent.copy(alpha = (edgeAlpha + 0.25f).coerceAtMost(0.9f)),
                                topLeft = Offset(startMargin, stageTop),
                                size = Size(spotW, spotH),
                                cornerRadius = cardCorner,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                            // Mini spotlight CTA bar inside hero card
                            drawRoundRect(
                                color = accent,
                                topLeft = Offset(startMargin + 8.dp.toPx(), stageTop + spotH - 12.dp.toPx()),
                                size = Size(spotW * 0.42f, 5.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            shelfStartX = startMargin + spotW + w * 0.025f
                        }

                        val availableShelfW = (w - shelfStartX - startMargin).coerceAtLeast(w * 0.3f)
                        val cardCount = if (spotlightWidthFraction > 0.35f) 3 else 4
                        val gap = w * 0.018f
                        val cardW = (availableShelfW - gap * (cardCount - 1)) / cardCount
                        val cardH = h * 0.29f
                        repeat(cardCount) { idx ->
                            val x = shelfStartX + idx * (cardW + gap)
                            val y = stageTop + h * 0.04f
                            val isFocusedPoster = idx == 0
                            drawRoundRect(
                                color = surface.copy(alpha = if (appearance == ClassicAppearance.GLASS) 0.72f else 0.92f),
                                topLeft = Offset(x, y),
                                size = Size(cardW, cardH),
                                cornerRadius = cardCorner
                            )
                            if (!isFocusedPoster && edgeAlpha >= 0.4f) {
                                drawRoundRect(
                                    color = accent.copy(alpha = edgeAlpha * 0.6f),
                                    topLeft = Offset(x, y),
                                    size = Size(cardW, cardH),
                                    cornerRadius = cardCorner,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                            if (isFocusedPoster) {
                                drawRoundRect(
                                    color = accent,
                                    topLeft = Offset(x, y),
                                    size = Size(cardW, cardH),
                                    cornerRadius = cardCorner,
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                            }
                        }

                        // Mini bottom TV Dock
                        val dockW = w * 0.34f
                        val dockH = 9.dp.toPx()
                        val dockX = (w - dockW) * 0.5f
                        val dockY = h - 16.dp.toPx()
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.45f),
                            topLeft = Offset(dockX, dockY),
                            size = Size(dockW, dockH),
                            cornerRadius = CornerRadius(5.dp.toPx())
                        )
                        repeat(5) { idx ->
                            val dotX = dockX + (dockW / 6f) * (idx + 1)
                            drawCircle(
                                color = if (idx == 0) accent else Color.White.copy(alpha = 0.42f),
                                radius = if (idx == 0) 2.5.dp.toPx() else 1.8.dp.toPx(),
                                center = Offset(dotX, dockY + dockH * 0.5f)
                            )
                        }
                    }
                }
        )

        // Top HUD inside TheatrePreview: Mechanical Mini Flip Clock + Weather Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MiniSplitFlapTile(hourText, surface, accent)
                    Text(":", color = accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    MiniSplitFlapTile(minuteText, surface, accent)
                    if (amPmText.isNotEmpty()) {
                        Text(
                            text = amPmText,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 3.dp)
                        )
                    }
                }
            }

            if (appearance.showsSky) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(surface.copy(alpha = 0.72f))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (appearance.livingSky) accent else Color(appearance.glow))
                    )
                    Text(
                        text = stringResource(R.string.appearance_preview_weather),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Mode description & static status strip
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 22.dp)
        ) {
            Text(
                text = stringResource(appearance.description),
                fontSize = 12.sp,
                color = Color(0xffdee6f3),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!motion) {
                Text(
                    text = stringResource(R.string.appearance_preview_static),
                    fontSize = 10.sp,
                    color = accent.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun MiniSplitFlapTile(digits: String, surface: Color, accent: Color) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 38.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        surface.copy(alpha = 0.96f),
                        Color(0xFF0A0F1A),
                        surface.copy(alpha = 0.88f)
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.38f), shape)
            .drawBehind {
                drawLine(
                    color = Color.Black.copy(alpha = 0.65f),
                    start = Offset(0f, size.height * 0.5f),
                    end = Offset(size.width, size.height * 0.5f),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = digits,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
