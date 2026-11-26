package com.drnitz.youcan.core.designsystem

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.core.util.HapticHelper
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.preferences.ThemeStyle

val LocalThemeStyle = staticCompositionLocalOf { ThemeStyle.CLAYMORPHISM }

private fun Color.blend(other: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * f,
        green = green + (other.green - green) * f,
        blue = blue + (other.blue - blue) * f,
        alpha = alpha + (other.alpha - alpha) * f
    )
}

private fun Color.isDarkColor(): Boolean =
    (red * 0.299f + green * 0.587f + blue * 0.114f) < 0.5f

/**
 * Universal tactile surface modifier adapting to the current active ThemeStyle.
 * Enforces soft corners and soft borders.
 */
fun Modifier.tactileSurface(
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color? = null,
    borderAlpha: Float = 0.16f,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    val themeStyle = LocalThemeStyle.current
    val haptic = rememberHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "TactileScale"
    )

    val baseColor = containerColor ?: when (themeStyle) {
        ThemeStyle.MONOCHROME -> MaterialTheme.colorScheme.surfaceContainer
        ThemeStyle.CLAYMORPHISM -> MaterialTheme.colorScheme.surfaceContainer
        ThemeStyle.NEUMORPHISM -> MaterialTheme.colorScheme.surface
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null
        ) {
            haptic.lightClick()
            onClick()
        }
    } else Modifier

    this
        .scale(scale)
        .then(clickableMod)
        .then(
            when (themeStyle) {
                ThemeStyle.CLAYMORPHISM -> Modifier.claymorphic(
                    shape = shape,
                    baseColor = baseColor,
                    isPressed = isPressed
                )
                ThemeStyle.NEUMORPHISM -> Modifier.neumorphic(
                    shape = shape,
                    baseColor = baseColor,
                    isPressed = isPressed
                )
                ThemeStyle.MONOCHROME -> Modifier.monochromeSoft(
                    shape = shape,
                    baseColor = baseColor,
                    borderAlpha = borderAlpha
                )
            }
        )
}

/**
 * Authentic 3D Claymorphism:
 * 1. Puffy, inflated physical depth with smooth spring-animated elevation drop shadow.
 * 2. Volumetric lighting surface gradient (top-left specular highlight down to bottom-right clay depth),
 *    drawn strictly BEHIND content so text, numbers, and icons remain crystal clear with zero obscuration.
 * 3. Soft specular beveled perimeter rim catching ambient light.
 * 4. Zero flat white circle overlays.
 * 5. Tactile concave depression physics on press.
 */
fun Modifier.claymorphic(
    shape: Shape = RoundedCornerShape(24.dp),
    baseColor: Color,
    isPressed: Boolean = false
): Modifier = composed {
    val isDark = baseColor.isDarkColor()

    val elevation by animateDpAsState(
        targetValue = if (isPressed) 2.dp else 9.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "ClayElevation"
    )

    // Diffuse ambient + directional spot shadows
    val shadowAmbient = if (isDark) Color(0xFF000000).copy(alpha = 0.55f) else Color(0xFF64748B).copy(alpha = 0.16f)
    val shadowSpot = if (isDark) Color(0xFF000000).copy(alpha = 0.70f) else Color(0xFF334155).copy(alpha = 0.22f)

    // Volumetric clay gradient lighting
    val topLight = if (isDark) baseColor.blend(Color.White, 0.16f) else baseColor.blend(Color.White, 0.45f)
    val bottomDark = if (isDark) baseColor.blend(Color.Black, 0.28f) else baseColor.blend(Color(0xFF94A3B8), 0.20f)

    // Beveled rim gradient catching top-left specular highlight
    val rimLight = if (isDark) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.85f)
    val rimShadow = if (isDark) Color.Black.copy(alpha = 0.50f) else Color(0xFF94A3B8).copy(alpha = 0.35f)

    val borderBrush = Brush.linearGradient(
        colors = if (isPressed) listOf(rimShadow, Color.Transparent, rimLight)
                 else listOf(rimLight, Color.Transparent, rimShadow),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = shadowAmbient,
            spotColor = shadowSpot
        )
        .clip(shape)
        .drawBehind {
            // 1. Volumetric surface gradient from top-left illumination to bottom-right clay body
            val surfaceBrush = Brush.linearGradient(
                colors = if (isPressed) listOf(bottomDark, baseColor, topLight)
                         else listOf(topLight, baseColor, bottomDark),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
            drawRect(brush = surfaceBrush)

            // 2. Soft inner radial glow at illuminated corner (gives the soft inflated puffy bulge)
            val glowColor = if (isDark) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.50f)
            val innerGlowBrush = Brush.radialGradient(
                colors = listOf(glowColor, Color.Transparent),
                center = if (isPressed) Offset(size.width, size.height) else Offset(0f, 0f),
                radius = (size.width + size.height) * 0.45f
            )
            drawRect(brush = innerGlowBrush)
        }
        .border(BorderStroke(1.5.dp, borderBrush), shape)
}

/**
 * Neumorphism: soft dual-light source bevel extrusions and soft corners.
 */
fun Modifier.neumorphic(
    shape: Shape = RoundedCornerShape(22.dp),
    baseColor: Color,
    isPressed: Boolean = false
): Modifier = composed {
    val isDark = baseColor.isDarkColor()
    val lightShadow = if (isDark) {
        Color.White.copy(alpha = if (isPressed) 0.05f else 0.12f)
    } else {
        Color.White.copy(alpha = if (isPressed) 0.35f else 0.80f)
    }
    val darkShadow = if (isDark) {
        Color.Black.copy(alpha = if (isPressed) 0.50f else 0.35f)
    } else {
        Color(0xFF64748B).copy(alpha = if (isPressed) 0.14f else 0.24f)
    }
    val elevation = if (isPressed) 1.dp else 5.dp

    this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = darkShadow,
            spotColor = darkShadow
        )
        .clip(shape)
        .background(baseColor)
        .border(
            BorderStroke(
                1.dp,
                Brush.linearGradient(
                    colors = listOf(lightShadow, darkShadow)
                )
            ),
            shape
        )
}

/**
 * Monochrome Soft: Pure high-contrast typographical surface with soft corners and gentle border.
 */
fun Modifier.monochromeSoft(
    shape: Shape = RoundedCornerShape(22.dp),
    baseColor: Color,
    borderAlpha: Float = 0.15f
): Modifier = composed {
    val softBorder = MaterialTheme.colorScheme.onSurface.copy(alpha = borderAlpha)

    this
        .clip(shape)
        .background(baseColor)
        .border(BorderStroke(1.dp, softBorder), shape)
}
