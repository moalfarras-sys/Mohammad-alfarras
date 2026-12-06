package com.mo.moplayer.ui.living

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import com.mo.moplayer.ui.common.design.ClassicAppearance

/**
 * MoPlayer Living design tokens for Compose screens. Values mirror the XML surfaces
 * (ClassicAppearance + saved accent) so migrated and legacy screens read as one product.
 */
object LivingTokens {
    val radiusSmall = 10.dp
    val radius = 14.dp
    val radiusLarge = 22.dp
    val gap = 10.dp
    val gapLarge = 18.dp
    const val FOCUS_SCALE = 1.045f
    const val MOTION_FAST = 140
    const val MOTION = 220
    const val MOTION_SLOW = 420
    val ink = Color(0xFFF4F6FB)
    val inkSoft = Color(0xFFF4F6FB).copy(alpha = 0.72f)
    val inkFaint = Color(0xFFF4F6FB).copy(alpha = 0.48f)
    val hairline = Color.White.copy(alpha = 0.12f)
}

data class LivingColors(
    val accent: Color,
    val background: Color,
    val surface: Color,
    val panel: Color,
    val card: Color,
    val motion: Boolean
)

val LocalLivingColors = compositionLocalOf {
    LivingColors(Color(0xFF5B7CFF), Color(0xFF081625), Color(0xFF172D43), Color(0xCC0D1E32), Color(0x9C152B42), true)
}

@Composable
fun LivingTheme(accent: Color, appearance: ClassicAppearance, motion: Boolean, content: @Composable () -> Unit) {
    val spec = if (motion) tween<Color>(LivingTokens.MOTION_SLOW) else tween(0)
    val animatedAccent by animateColorAsState(accent, spec, label = "living_accent")
    val background by animateColorAsState(Color(appearance.background), spec, label = "living_bg")
    val surface by animateColorAsState(Color(appearance.surface), spec, label = "living_surface")
    val colors = LivingColors(animatedAccent, background, surface, Color(appearance.panelBackground), Color(appearance.cardBackground), motion)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = animatedAccent,
            onPrimary = Color(0xFF07101A),
            background = background,
            surface = surface,
            onSurface = LivingTokens.ink
        )
    ) {
        CompositionLocalProvider(LocalLivingColors provides colors, content = content)
    }
}

/** Glass panel: translucent appearance surface, hairline border and soft depth. */
@Composable
fun LivingPanel(modifier: Modifier = Modifier, padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalLivingColors.current
    val shape = RoundedCornerShape(LivingTokens.radiusLarge)
    Column(
        modifier
            .shadow(18.dp, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.panel, colors.panel.copy(alpha = colors.panel.alpha * 0.82f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.05f))), shape)
            .padding(padding),
        content = content
    )
}

/**
 * Focusable choice used by every Living setup and settings list. Focus scales and lights
 * the card; selection keeps an accent wash so the two states never look the same.
 */
@Composable
fun LivingOption(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = LocalLivingColors.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (focused) LivingTokens.FOCUS_SCALE else 1f,
        if (colors.motion) tween(LivingTokens.MOTION_FAST, easing = FastOutSlowInEasing) else tween(0),
        label = "option_scale"
    )
    val shape = RoundedCornerShape(LivingTokens.radius)
    val container = when {
        !enabled -> colors.card.copy(alpha = 0.35f)
        focused -> colors.accent
        selected -> colors.accent.copy(alpha = 0.22f)
        else -> colors.card
    }
    val ink = when {
        !enabled -> LivingTokens.inkFaint
        focused -> MaterialTheme.colorScheme.onPrimary
        else -> LivingTokens.ink
    }
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(if (focused) Modifier.shadow(14.dp, shape, ambientColor = colors.accent, spotColor = colors.accent) else Modifier)
            .clip(shape)
            .background(container)
            .border(
                if (focused) 2.dp else 1.dp,
                when {
                    focused -> Color.White.copy(alpha = 0.9f)
                    selected -> colors.accent.copy(alpha = 0.75f)
                    else -> LivingTokens.hairline
                },
                shape
            )
            .semantics { this.selected = selected }
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, color = ink.copy(alpha = 0.72f), fontSize = 11.5.sp, lineHeight = 14.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) trailing()
        else if (selected) SelectedDot(if (focused) MaterialTheme.colorScheme.onPrimary else colors.accent)
    }
}

@Composable
fun SelectedDot(color: Color) {
    Box(Modifier.size(9.dp).clip(CircleShape).background(color))
}

@Composable
fun LivingButton(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = LocalLivingColors.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) LivingTokens.FOCUS_SCALE else 1f,
        if (colors.motion) tween(LivingTokens.MOTION_FAST) else tween(0), label = "button_scale")
    val shape = RoundedCornerShape(999.dp)
    val container = when {
        !enabled -> colors.card.copy(alpha = 0.3f)
        focused -> if (primary) Color.White else colors.accent
        primary -> colors.accent
        else -> colors.card
    }
    val ink = when {
        !enabled -> LivingTokens.inkFaint
        focused || primary -> Color(0xFF07101A)
        else -> LivingTokens.ink
    }
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(container)
            .border(1.dp, if (focused) Color.White else LivingTokens.hairline, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

@Composable
fun LivingSectionTitle(title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = LivingTokens.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (subtitle != null) Text(subtitle, color = LivingTokens.inkSoft, fontSize = 13.sp, lineHeight = 17.sp)
    }
}

@Composable
fun LivingSwitch(on: Boolean) {
    val colors = LocalLivingColors.current
    val knob by animateFloatAsState(if (on) 1f else 0f, if (colors.motion) tween(LivingTokens.MOTION) else tween(0), label = "switch")
    Box(
        Modifier
            .size(width = 40.dp, height = 22.dp)
            .clip(CircleShape)
            .background(if (on) colors.accent else Color.White.copy(alpha = 0.18f))
            .padding(3.dp)
    ) {
        Box(
            Modifier
                .padding(start = (18 * knob).dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}
