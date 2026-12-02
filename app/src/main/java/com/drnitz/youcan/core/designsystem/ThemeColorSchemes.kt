package com.drnitz.youcan.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.ThemeStyle

/**
 * Pure grayscale anchor ColorSchemes for Monochrome Surface Physics canvas surfaces.
 */
val MonochromeDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF262930),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFD1D5DB),
    onSecondary = Color(0xFF000000),
    tertiary = Color(0xFF9CA3AF),
    onTertiary = Color(0xFF000000),
    background = Color(0xFF090A0C),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF0F1013),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF181A1E),
    onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainerLowest = Color(0xFF050607),
    surfaceContainerLow = Color(0xFF131518),
    surfaceContainer = Color(0xFF181A1E),
    surfaceContainerHigh = Color(0xFF202328),
    surfaceContainerHighest = Color(0xFF2A2D34),
    outline = Color(0x33FFFFFF),
    outlineVariant = Color(0x18FFFFFF)
)

val MonochromeLightColorScheme = lightColorScheme(
    primary = Color(0xFF111827),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5E7EB),
    onPrimaryContainer = Color(0xFF111827),
    secondary = Color(0xFF374151),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF4B5563),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF8F9FA),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE5E7EB),
    onSurfaceVariant = Color(0xFF6B7280),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF1F3F5),
    surfaceContainerHigh = Color(0xFFE5E7EB),
    surfaceContainerHighest = Color(0xFFD1D5DB),
    outline = Color(0x1F000000),
    outlineVariant = Color(0x12000000)
)

/**
 * Resolves the effective Material 3 [ColorScheme] by combining the user's selected
 * [PomodoroTheme] color palette with the active [ThemeStyle] surface physics and
 * light/dark/AMOLED mode.
 */
fun resolveThemeColorScheme(
    pomodoroTheme: PomodoroTheme = PomodoroTheme.EMBER_INK,
    themeStyle: ThemeStyle = ThemeStyle.CLAYMORPHISM,
    darkTheme: Boolean,
    amoled: Boolean = false
): ColorScheme {
    val paletteScheme = if (darkTheme) {
        buildDarkColorScheme(pomodoroTheme)
    } else {
        buildLightColorScheme(pomodoroTheme)
    }

    val styled = when (themeStyle) {
        ThemeStyle.CLAYMORPHISM -> if (darkTheme) {
            paletteScheme
        } else {
            // Light clay surfaces use crisp white cards floating over the palette-tinted canvas
            paletteScheme.copy(
                surface = Color.White,
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = Color.White,
                surfaceContainer = paletteScheme.surface.blendWith(paletteScheme.surfaceContainer, 0.25f)
            )
        }

        ThemeStyle.NEUMORPHISM -> {
            // Extruded dual-bevel surfaces share the canvas background tone while keeping palette accents
            val extrudedSurface = paletteScheme.background
            val raisedStep = if (darkTheme) {
                extrudedSurface.blendWith(Color.White, 0.06f)
            } else {
                extrudedSurface.blendWith(Color.Black, 0.05f)
            }
            val highestStep = if (darkTheme) {
                extrudedSurface.blendWith(Color.White, 0.12f)
            } else {
                extrudedSurface.blendWith(Color.Black, 0.10f)
            }
            paletteScheme.copy(
                surface = extrudedSurface,
                surfaceContainerLowest = extrudedSurface,
                surfaceContainerLow = extrudedSurface,
                surfaceContainer = extrudedSurface,
                surfaceContainerHigh = raisedStep,
                surfaceContainerHighest = highestStep,
                surfaceVariant = raisedStep
            )
        }

        ThemeStyle.MONOCHROME -> {
            // Neutral obsidian/paper canvas with crisp borders while honoring palette accent colors
            val monoCanvas = if (darkTheme) MonochromeDarkColorScheme else MonochromeLightColorScheme
            monoCanvas.copy(
                primary = paletteScheme.primary,
                onPrimary = paletteScheme.onPrimary,
                primaryContainer = paletteScheme.primaryContainer,
                onPrimaryContainer = paletteScheme.onPrimaryContainer,
                secondary = paletteScheme.secondary,
                onSecondary = paletteScheme.onSecondary,
                tertiary = paletteScheme.tertiary,
                onTertiary = paletteScheme.onTertiary
            )
        }
    }

    return if (amoled && darkTheme) {
        styled.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0A0A),
            surfaceContainer = Color(0xFF121212),
            surfaceContainerHigh = Color(0xFF161616),
            surfaceContainerHighest = Color(0xFF1E1E1E),
            outlineVariant = Color(0xFF262626)
        )
    } else {
        styled
    }
}
