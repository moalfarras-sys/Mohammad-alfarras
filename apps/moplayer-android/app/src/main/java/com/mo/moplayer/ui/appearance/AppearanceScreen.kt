package com.mo.moplayer.ui.appearance

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import com.mo.moplayer.R
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.util.TvUiPreferences
import com.mo.moplayer.util.ThemeManager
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
    val accent = ThemeManager.AccentId.valueOf(selectedAccent)
    val accentColor = Color(accentColors.getValue(accent))
    val initialFocus = remember { FocusRequester() }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = accentColor,
        onPrimary = Color(0xff08101a),
        background = Color(preview.background),
        surface = Color(preview.surface),
        onSurface = Color(0xfff3f5fa)
    )) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val wide = maxWidth >= 570.dp
            val sidePadding = if (wide) 34.dp else 18.dp
            val controls: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    ClassicAppearance.entries.forEach { option ->
                        val modifier = Modifier.fillMaxWidth()
                            .then(if (option == initial.mode) Modifier.focusRequester(initialFocus) else Modifier)
                            .onFocusChanged { focus ->
                                if (focus.isFocused) focusedMode = option
                                else if (focusedMode == option) focusedMode = null
                            }
                        AppearanceButton(
                            label = stringResource(option.title),
                            selected = chosen == option,
                            modifier = modifier,
                            onClick = { selectedMode = option.name }
                        )
                    }
                }
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(sidePadding, 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.appearance_title), color = MaterialTheme.colorScheme.onSurface, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column(Modifier.width(172.dp)) { controls() }
                        Column(Modifier.weight(1f)) {
                            TheatrePreview(preview, use24Hours, motion && canAnimate)
                        }
                    }
                } else {
                    TheatrePreview(preview, use24Hours, motion && canAnimate)
                    controls()
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppearanceButton(
                        stringResource(R.string.appearance_accent_format, stringResource(accent.title())),
                        modifier = Modifier.weight(1f), onClick = {
                            val options = ThemeManager.AccentId.entries
                            selectedAccent = options[(accent.ordinal + 1) % options.size].name
                        }
                    )
                    AppearanceButton(
                        stringResource(if (use24Hours) R.string.settings_clock_format_24 else R.string.settings_clock_format_12),
                        modifier = Modifier.weight(1f), onClick = { use24Hours = !use24Hours }
                    )
                    AppearanceButton(
                        stringResource(if (motion) R.string.appearance_motion_on else R.string.appearance_motion_off),
                        modifier = Modifier.weight(1f), enabled = canAnimate, onClick = { motion = !motion }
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
                            modifier = Modifier.weight(1f), onClick = onAdvanced
                        )
                    }
                    AppearanceButton(
                        stringResource(if (firstSetup) R.string.appearance_skip else android.R.string.cancel),
                        modifier = Modifier.weight(1f), onClick = onCancel
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) { initialFocus.requestFocus() }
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
}

@Composable
private fun AppearanceButton(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.colors(
            containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
            else MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Text(label, fontSize = 14.sp, maxLines = 2)
    }
}

@Composable
private fun TheatrePreview(appearance: ClassicAppearance, use24Hours: Boolean, motion: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    val surface = Color(appearance.surface)
    val base = Color(appearance.background)
    val visualDepth by animateFloatAsState(appearance.atmosphere, if (motion) tween(360) else snap(), label = "scene depth")
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            now = System.currentTimeMillis()
        }
    }
    val time = remember(now, use24Hours) {
        SimpleDateFormat(if (use24Hours) "HH:mm" else "h:mm a", Locale.getDefault()).format(Date(now))
    }
    val corners = RoundedCornerShape(18.dp)
    Box(
        Modifier.fillMaxWidth().height(188.dp).clip(corners)
            .background(base).border(1.dp, surface, corners)
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val horizon = when (appearance) {
                ClassicAppearance.CINEMA -> 0.55f
                ClassicAppearance.LIVING -> 0.45f
                ClassicAppearance.GLASS -> 0.60f
                ClassicAppearance.PURE -> 0.74f
            }
            if (appearance != ClassicAppearance.PURE) {
                val light = if (appearance == ClassicAppearance.CINEMA) Color(0xffefa46e) else accent
                val sun = Offset(w * 0.76f, h * horizon)
                drawRect(Brush.radialGradient(listOf(light.copy(alpha = visualDepth), Color.Transparent), sun, w * 0.44f))
                if (appearance != ClassicAppearance.GLASS) {
                    drawCircle(light.copy(alpha = 0.86f), h * 0.10f, sun)
                }
                for (ridge in 0..2) {
                    val y = h * (0.61f + ridge * 0.085f)
                    val path = Path().apply {
                        moveTo(0f, y)
                        cubicTo(w * 0.32f, y - h * 0.26f, w * 0.48f, y + h * 0.17f, w * 0.73f, y - h * 0.11f)
                        quadraticTo(w * 0.86f, y - h * 0.18f, w, y)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(path, if (ridge == 0) surface.copy(alpha = 0.86f) else base.copy(alpha = 0.66f + ridge * 0.1f))
                }
            }
            val railWidth = if (appearance == ClassicAppearance.CINEMA) w * 0.1f else w * 0.14f
            repeat(if (appearance == ClassicAppearance.PURE) 3 else 4) { index ->
                drawRoundRect(
                    surface.copy(alpha = if (appearance == ClassicAppearance.GLASS) 0.68f else 0.92f),
                    Offset(w * 0.06f + (railWidth + w * 0.025f) * index, h * 0.71f),
                    Size(railWidth, h * 0.17f),
                    androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
                )
            }
        }
        Column(Modifier.align(Alignment.TopStart).padding(16.dp)) {
            Text(time, color = MaterialTheme.colorScheme.onSurface, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(appearance.description), fontSize = 13.sp, color = Color(0xffdee6f3))
            if (!motion) {
                Text(stringResource(R.string.appearance_preview_static), fontSize = 11.sp, color = Color(0xffb7c5d6))
            }
        }
    }
}
