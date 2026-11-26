package com.drnitz.youcan.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.ThemeStyle
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimarySage,
    onPrimary = DarkBackground,
    primaryContainer = DarkPrimarySageContainer,
    onPrimaryContainer = DarkTextPrimary,
    secondary = DarkAccentHoney,
    onSecondary = DarkBackground,
    tertiary = DarkAccentTerracotta,
    onTertiary = DarkBackground,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkDivider,
    outlineVariant = DarkSurfaceHighlight
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimarySage,
    onPrimary = Color.White,
    primaryContainer = LightPrimarySageContainer,
    onPrimaryContainer = LightPrimarySage,
    secondary = LightAccentHoney,
    onSecondary = Color.White,
    tertiary = LightAccentTerracotta,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightDivider,
    outlineVariant = LightSurfaceHighlight
)

data class ExtendedThemeColors(
    val surfaceHighlight: Color,
    val textTertiary: Color,
    val phaseFocus: Color,
    val phaseShortBreak: Color,
    val phaseLongBreak: Color,
    val isAmoled: Boolean = false
)

val LocalExtendedColors = staticCompositionLocalOf {
    ExtendedThemeColors(
        surfaceHighlight = DarkSurfaceHighlight,
        textTertiary = DarkTextTertiary,
        phaseFocus = PhaseFocusColor,
        phaseShortBreak = PhaseShortBreakColor,
        phaseLongBreak = PhaseLongBreakColor
    )
}

internal fun Color.blendWith(other: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * f,
        green = green + (other.green - green) * f,
        blue = blue + (other.blue - blue) * f,
        alpha = alpha + (other.alpha - alpha) * f
    )
}

private fun Color.wcagLuminance(): Float {
    fun linearize(c: Float): Float = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * linearize(red) + 0.7152f * linearize(green) + 0.0722f * linearize(blue)
}

private fun wcagContrast(a: Color, b: Color): Float {
    val la = a.wcagLuminance()
    val lb = b.wcagLuminance()
    return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
}

private fun accessibleOnColor(
    background: Color,
    darkCandidate: Color = Color(0xFF101318),
    lightCandidate: Color = Color(0xFFFFFFFF)
): Color = if (wcagContrast(lightCandidate, background) >= wcagContrast(darkCandidate, background)) {
    lightCandidate
} else {
    darkCandidate
}

private fun paletteDarkScheme(
    primary: Color,
    primaryContainer: Color,
    secondary: Color,
    tertiary: Color,
    background: Color,
    surface: Color,
    surfaceElevated: Color
): ColorScheme {
    val onBg = Color(0xFFF3F4F6)
    val onContainer = accessibleOnColor(
        primaryContainer,
        darkCandidate = Color(0xFF101318),
        lightCandidate = Color(0xFFF8FAFC)
    )
    return DarkColorScheme.copy(
        primary = primary,
        onPrimary = accessibleOnColor(primary),
        primaryContainer = primaryContainer,
        onPrimaryContainer = onContainer,
        secondary = secondary,
        onSecondary = accessibleOnColor(secondary),
        tertiary = tertiary,
        onTertiary = accessibleOnColor(tertiary),
        background = background,
        onBackground = onBg,
        surface = surface,
        onSurface = onBg,
        surfaceVariant = surfaceElevated,
        onSurfaceVariant = onBg.blendWith(background, 0.34f),
        surfaceContainerLowest = background.blendWith(Color.Black, 0.30f),
        surfaceContainerLow = surface,
        surfaceContainer = surfaceElevated,
        surfaceContainerHigh = surfaceElevated.blendWith(Color.White, 0.08f),
        surfaceContainerHighest = surfaceElevated.blendWith(Color.White, 0.16f),
        outline = primary.copy(alpha = 0.34f),
        outlineVariant = Color.White.copy(alpha = 0.14f)
    )
}

private fun paletteLightScheme(
    primary: Color,
    primaryContainer: Color,
    secondary: Color,
    tertiary: Color,
    background: Color,
    surface: Color,
    surfaceElevated: Color
): ColorScheme {
    val onBg = Color(0xFF14181F)
    val deepContainerInk = primary.blendWith(Color(0xFF0B0F17), 0.40f)
    return LightColorScheme.copy(
        primary = primary,
        onPrimary = accessibleOnColor(primary),
        primaryContainer = primaryContainer,
        onPrimaryContainer = accessibleOnColor(
            primaryContainer,
            darkCandidate = deepContainerInk,
            lightCandidate = Color.White
        ),
        secondary = secondary,
        onSecondary = accessibleOnColor(secondary),
        tertiary = tertiary,
        onTertiary = accessibleOnColor(tertiary),
        background = background,
        onBackground = onBg,
        surface = surface,
        onSurface = onBg,
        surfaceVariant = surfaceElevated,
        onSurfaceVariant = onBg.blendWith(Color(0xFF64748B), 0.48f),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = surfaceElevated.blendWith(Color.White, 0.42f),
        surfaceContainerHigh = surfaceElevated,
        surfaceContainerHighest = surfaceElevated.blendWith(Color(0xFF475569), 0.16f),
        outline = primary.copy(alpha = 0.28f),
        outlineVariant = Color(0xFF475569).copy(alpha = 0.18f)
    )
}

internal fun buildDarkColorScheme(theme: PomodoroTheme): ColorScheme = when (theme) {
    PomodoroTheme.FOREST_SAGE -> DarkColorScheme
    PomodoroTheme.EMBER_INK -> DarkColorScheme.copy(
        primary = EmberDarkPrimary,
        onPrimary = EmberDarkOnPrimary,
        primaryContainer = EmberDarkPrimaryContainer,
        onPrimaryContainer = EmberDarkOnPrimaryContainer,
        secondary = EmberDarkSecondary,
        onSecondary = EmberDarkBg,
        tertiary = EmberDarkTertiary,
        onTertiary = EmberDarkBg,
        background = EmberDarkBg,
        onBackground = EmberDarkTextPrimary,
        surface = EmberDarkSurface,
        onSurface = EmberDarkTextPrimary,
        surfaceVariant = EmberDarkSurfaceContainerHigh,
        onSurfaceVariant = EmberDarkTextSecondary,
        surfaceContainerLowest = EmberDarkSurfaceContainerLowest,
        surfaceContainerLow = EmberDarkSurfaceContainerLow,
        surfaceContainer = EmberDarkSurfaceContainer,
        surfaceContainerHigh = EmberDarkSurfaceContainerHigh,
        surfaceContainerHighest = EmberDarkSurfaceContainerHighest,
        outline = EmberDarkOutline,
        outlineVariant = EmberDarkOutlineVariant
    )
    PomodoroTheme.WARM_TERRACOTTA -> paletteDarkScheme(
        primary = TerracottaDarkPrimary,
        primaryContainer = TerracottaDarkPrimaryContainer,
        secondary = TerracottaDarkSecondary,
        tertiary = TerracottaDarkTertiary,
        background = TerracottaDarkBg,
        surface = TerracottaDarkSurface,
        surfaceElevated = TerracottaDarkSurfaceElevated
    )
    PomodoroTheme.NORDIC_SLATE -> paletteDarkScheme(
        primary = NordicDarkPrimary,
        primaryContainer = NordicDarkPrimaryContainer,
        secondary = NordicDarkSecondary,
        tertiary = NordicDarkTertiary,
        background = NordicDarkBg,
        surface = NordicDarkSurface,
        surfaceElevated = NordicDarkSurfaceElevated
    )
    PomodoroTheme.ESPRESSO_HEARTH -> paletteDarkScheme(
        primary = EspressoDarkPrimary,
        primaryContainer = EspressoDarkPrimaryContainer,
        secondary = EspressoDarkSecondary,
        tertiary = EspressoDarkTertiary,
        background = EspressoDarkBg,
        surface = EspressoDarkSurface,
        surfaceElevated = EspressoDarkSurfaceElevated
    )
    PomodoroTheme.CYBER_AMBER -> paletteDarkScheme(
        primary = AmberDarkPrimary,
        primaryContainer = AmberDarkPrimaryContainer,
        secondary = AmberDarkSecondary,
        tertiary = AmberDarkTertiary,
        background = AmberDarkBg,
        surface = AmberDarkSurface,
        surfaceElevated = AmberDarkSurfaceElevated
    )
    PomodoroTheme.MINIMAL_MONO -> paletteDarkScheme(
        primary = MonoDarkPrimary,
        primaryContainer = MonoDarkPrimaryContainer,
        secondary = MonoDarkSecondary,
        tertiary = MonoDarkTertiary,
        background = MonoDarkBg,
        surface = MonoDarkSurface,
        surfaceElevated = MonoDarkSurfaceElevated
    )
    PomodoroTheme.DRACULA -> paletteDarkScheme(
        primary = DraculaDarkPrimary,
        primaryContainer = DraculaDarkPrimaryContainer,
        secondary = DraculaDarkSecondary,
        tertiary = DraculaDarkTertiary,
        background = DraculaDarkBg,
        surface = DraculaDarkSurface,
        surfaceElevated = DraculaDarkSurfaceElevated
    )
    PomodoroTheme.CATPPUCCIN_MOCHA -> paletteDarkScheme(
        primary = CatppuccinDarkPrimary,
        primaryContainer = CatppuccinDarkPrimaryContainer,
        secondary = CatppuccinDarkSecondary,
        tertiary = CatppuccinDarkTertiary,
        background = CatppuccinDarkBg,
        surface = CatppuccinDarkSurface,
        surfaceElevated = CatppuccinDarkSurfaceElevated
    )
    PomodoroTheme.TOKYO_NIGHT -> paletteDarkScheme(
        primary = TokyoDarkPrimary,
        primaryContainer = TokyoDarkPrimaryContainer,
        secondary = TokyoDarkSecondary,
        tertiary = TokyoDarkTertiary,
        background = TokyoDarkBg,
        surface = TokyoDarkSurface,
        surfaceElevated = TokyoDarkSurfaceElevated
    )
    PomodoroTheme.GRUVBOX_DARK -> paletteDarkScheme(
        primary = GruvboxDarkPrimary,
        primaryContainer = GruvboxDarkPrimaryContainer,
        secondary = GruvboxDarkSecondary,
        tertiary = GruvboxDarkTertiary,
        background = GruvboxDarkBg,
        surface = GruvboxDarkSurface,
        surfaceElevated = GruvboxDarkSurfaceElevated
    )
    PomodoroTheme.SOLARIZED_DARK -> paletteDarkScheme(
        primary = SolarizedDarkPrimary,
        primaryContainer = SolarizedDarkPrimaryContainer,
        secondary = SolarizedDarkSecondary,
        tertiary = SolarizedDarkTertiary,
        background = SolarizedDarkBg,
        surface = SolarizedDarkSurface,
        surfaceElevated = SolarizedDarkSurfaceElevated
    )
    PomodoroTheme.ROSE_PINE -> paletteDarkScheme(
        primary = RosePineDarkPrimary,
        primaryContainer = RosePineDarkPrimaryContainer,
        secondary = RosePineDarkSecondary,
        tertiary = RosePineDarkTertiary,
        background = RosePineDarkBg,
        surface = RosePineDarkSurface,
        surfaceElevated = RosePineDarkSurfaceElevated
    )
    PomodoroTheme.EVERFOREST -> paletteDarkScheme(
        primary = EverforestDarkPrimary,
        primaryContainer = EverforestDarkPrimaryContainer,
        secondary = EverforestDarkSecondary,
        tertiary = EverforestDarkTertiary,
        background = EverforestDarkBg,
        surface = EverforestDarkSurface,
        surfaceElevated = EverforestDarkSurfaceElevated
    )
    PomodoroTheme.KANAGAWA_WAVE -> paletteDarkScheme(
        primary = KanagawaDarkPrimary,
        primaryContainer = KanagawaDarkPrimaryContainer,
        secondary = KanagawaDarkSecondary,
        tertiary = KanagawaDarkTertiary,
        background = KanagawaDarkBg,
        surface = KanagawaDarkSurface,
        surfaceElevated = KanagawaDarkSurfaceElevated
    )
    PomodoroTheme.SYNTHWAVE_84 -> paletteDarkScheme(
        primary = SynthwaveDarkPrimary,
        primaryContainer = SynthwaveDarkPrimaryContainer,
        secondary = SynthwaveDarkSecondary,
        tertiary = SynthwaveDarkTertiary,
        background = SynthwaveDarkBg,
        surface = SynthwaveDarkSurface,
        surfaceElevated = SynthwaveDarkSurfaceElevated
    )
    PomodoroTheme.MONOKAI_PRO -> paletteDarkScheme(
        primary = MonokaiDarkPrimary,
        primaryContainer = MonokaiDarkPrimaryContainer,
        secondary = MonokaiDarkSecondary,
        tertiary = MonokaiDarkTertiary,
        background = MonokaiDarkBg,
        surface = MonokaiDarkSurface,
        surfaceElevated = MonokaiDarkSurfaceElevated
    )
    PomodoroTheme.GHIBLI_VALLEY -> paletteDarkScheme(
        primary = GhibliDarkPrimary,
        primaryContainer = GhibliDarkPrimaryContainer,
        secondary = GhibliDarkSecondary,
        tertiary = GhibliDarkTertiary,
        background = GhibliDarkBg,
        surface = GhibliDarkSurface,
        surfaceElevated = GhibliDarkSurfaceElevated
    )
    PomodoroTheme.SHINKAI_TWILIGHT -> paletteDarkScheme(
        primary = ShinkaiDarkPrimary,
        primaryContainer = ShinkaiDarkPrimaryContainer,
        secondary = ShinkaiDarkSecondary,
        tertiary = ShinkaiDarkTertiary,
        background = ShinkaiDarkBg,
        surface = ShinkaiDarkSurface,
        surfaceElevated = ShinkaiDarkSurfaceElevated
    )
    PomodoroTheme.NEON_CYBER -> paletteDarkScheme(
        primary = NeonCyberDarkPrimary,
        primaryContainer = NeonCyberDarkPrimaryContainer,
        secondary = NeonCyberDarkSecondary,
        tertiary = NeonCyberDarkTertiary,
        background = NeonCyberDarkBg,
        surface = NeonCyberDarkSurface,
        surfaceElevated = NeonCyberDarkSurfaceElevated
    )
    PomodoroTheme.EVANGELION_NERV -> paletteDarkScheme(
        primary = NervDarkPrimary,
        primaryContainer = NervDarkPrimaryContainer,
        secondary = NervDarkSecondary,
        tertiary = NervDarkTertiary,
        background = NervDarkBg,
        surface = NervDarkSurface,
        surfaceElevated = NervDarkSurfaceElevated
    )
}

internal fun buildLightColorScheme(theme: PomodoroTheme): ColorScheme = when (theme) {
    PomodoroTheme.FOREST_SAGE -> LightColorScheme
    PomodoroTheme.EMBER_INK -> LightColorScheme.copy(
        primary = EmberLightPrimary,
        onPrimary = EmberLightOnPrimary,
        primaryContainer = EmberLightPrimaryContainer,
        onPrimaryContainer = EmberLightOnPrimaryContainer,
        secondary = EmberLightSecondary,
        onSecondary = Color.White,
        tertiary = EmberLightTertiary,
        onTertiary = Color.White,
        background = EmberLightBg,
        onBackground = EmberLightTextPrimary,
        surface = EmberLightSurface,
        onSurface = EmberLightTextPrimary,
        surfaceVariant = EmberLightSurfaceContainerHigh,
        onSurfaceVariant = EmberLightTextSecondary,
        surfaceContainerLowest = EmberLightSurfaceContainerLowest,
        surfaceContainerLow = EmberLightSurfaceContainerLow,
        surfaceContainer = EmberLightSurfaceContainer,
        surfaceContainerHigh = EmberLightSurfaceContainerHigh,
        surfaceContainerHighest = EmberLightSurfaceContainerHighest,
        outline = EmberLightOutline,
        outlineVariant = EmberLightOutlineVariant
    )
    PomodoroTheme.WARM_TERRACOTTA -> paletteLightScheme(
        primary = TerracottaLightPrimary,
        primaryContainer = TerracottaLightPrimaryContainer,
        secondary = TerracottaLightSecondary,
        tertiary = TerracottaLightTertiary,
        background = TerracottaLightBg,
        surface = TerracottaLightSurface,
        surfaceElevated = TerracottaLightSurfaceElevated
    )
    PomodoroTheme.NORDIC_SLATE -> paletteLightScheme(
        primary = NordicLightPrimary,
        primaryContainer = NordicLightPrimaryContainer,
        secondary = NordicLightSecondary,
        tertiary = NordicLightTertiary,
        background = NordicLightBg,
        surface = NordicLightSurface,
        surfaceElevated = NordicLightSurfaceElevated
    )
    PomodoroTheme.ESPRESSO_HEARTH -> paletteLightScheme(
        primary = EspressoLightPrimary,
        primaryContainer = EspressoLightPrimaryContainer,
        secondary = EspressoLightSecondary,
        tertiary = EspressoLightTertiary,
        background = EspressoLightBg,
        surface = EspressoLightSurface,
        surfaceElevated = EspressoLightSurfaceElevated
    )
    PomodoroTheme.CYBER_AMBER -> paletteLightScheme(
        primary = AmberLightPrimary,
        primaryContainer = AmberLightPrimaryContainer,
        secondary = AmberLightSecondary,
        tertiary = AmberLightTertiary,
        background = AmberLightBg,
        surface = AmberLightSurface,
        surfaceElevated = AmberLightSurfaceElevated
    )
    PomodoroTheme.MINIMAL_MONO -> paletteLightScheme(
        primary = MonoLightPrimary,
        primaryContainer = MonoLightPrimaryContainer,
        secondary = MonoLightSecondary,
        tertiary = MonoLightTertiary,
        background = MonoLightBg,
        surface = MonoLightSurface,
        surfaceElevated = MonoLightSurfaceElevated
    )
    PomodoroTheme.DRACULA -> paletteLightScheme(
        primary = DraculaLightPrimary,
        primaryContainer = DraculaLightPrimaryContainer,
        secondary = DraculaLightSecondary,
        tertiary = DraculaLightTertiary,
        background = DraculaLightBg,
        surface = DraculaLightSurface,
        surfaceElevated = DraculaLightSurfaceElevated
    )
    PomodoroTheme.CATPPUCCIN_MOCHA -> paletteLightScheme(
        primary = CatppuccinLightPrimary,
        primaryContainer = CatppuccinLightPrimaryContainer,
        secondary = CatppuccinLightSecondary,
        tertiary = CatppuccinLightTertiary,
        background = CatppuccinLightBg,
        surface = CatppuccinLightSurface,
        surfaceElevated = CatppuccinLightSurfaceElevated
    )
    PomodoroTheme.TOKYO_NIGHT -> paletteLightScheme(
        primary = TokyoLightPrimary,
        primaryContainer = TokyoLightPrimaryContainer,
        secondary = TokyoLightSecondary,
        tertiary = TokyoLightTertiary,
        background = TokyoLightBg,
        surface = TokyoLightSurface,
        surfaceElevated = TokyoLightSurfaceElevated
    )
    PomodoroTheme.GRUVBOX_DARK -> paletteLightScheme(
        primary = GruvboxLightPrimary,
        primaryContainer = GruvboxLightPrimaryContainer,
        secondary = GruvboxLightSecondary,
        tertiary = GruvboxLightTertiary,
        background = GruvboxLightBg,
        surface = GruvboxLightSurface,
        surfaceElevated = GruvboxLightSurfaceElevated
    )
    PomodoroTheme.SOLARIZED_DARK -> paletteLightScheme(
        primary = SolarizedLightPrimary,
        primaryContainer = SolarizedLightPrimaryContainer,
        secondary = SolarizedLightSecondary,
        tertiary = SolarizedLightTertiary,
        background = SolarizedLightBg,
        surface = SolarizedLightSurface,
        surfaceElevated = SolarizedLightSurfaceElevated
    )
    PomodoroTheme.ROSE_PINE -> paletteLightScheme(
        primary = RosePineLightPrimary,
        primaryContainer = RosePineLightPrimaryContainer,
        secondary = RosePineLightSecondary,
        tertiary = RosePineLightTertiary,
        background = RosePineLightBg,
        surface = RosePineLightSurface,
        surfaceElevated = RosePineLightSurfaceElevated
    )
    PomodoroTheme.EVERFOREST -> paletteLightScheme(
        primary = EverforestLightPrimary,
        primaryContainer = EverforestLightPrimaryContainer,
        secondary = EverforestLightSecondary,
        tertiary = EverforestLightTertiary,
        background = EverforestLightBg,
        surface = EverforestLightSurface,
        surfaceElevated = EverforestLightSurfaceElevated
    )
    PomodoroTheme.KANAGAWA_WAVE -> paletteLightScheme(
        primary = KanagawaLightPrimary,
        primaryContainer = KanagawaLightPrimaryContainer,
        secondary = KanagawaLightSecondary,
        tertiary = KanagawaLightTertiary,
        background = KanagawaLightBg,
        surface = KanagawaLightSurface,
        surfaceElevated = KanagawaLightSurfaceElevated
    )
    PomodoroTheme.SYNTHWAVE_84 -> paletteLightScheme(
        primary = SynthwaveLightPrimary,
        primaryContainer = SynthwaveLightPrimaryContainer,
        secondary = SynthwaveLightSecondary,
        tertiary = SynthwaveLightTertiary,
        background = SynthwaveLightBg,
        surface = SynthwaveLightSurface,
        surfaceElevated = SynthwaveLightSurfaceElevated
    )
    PomodoroTheme.MONOKAI_PRO -> paletteLightScheme(
        primary = MonokaiLightPrimary,
        primaryContainer = MonokaiLightPrimaryContainer,
        secondary = MonokaiLightSecondary,
        tertiary = MonokaiLightTertiary,
        background = MonokaiLightBg,
        surface = MonokaiLightSurface,
        surfaceElevated = MonokaiLightSurfaceElevated
    )
    PomodoroTheme.GHIBLI_VALLEY -> paletteLightScheme(
        primary = GhibliLightPrimary,
        primaryContainer = GhibliLightPrimaryContainer,
        secondary = GhibliLightSecondary,
        tertiary = GhibliLightTertiary,
        background = GhibliLightBg,
        surface = GhibliLightSurface,
        surfaceElevated = GhibliLightSurfaceElevated
    )
    PomodoroTheme.SHINKAI_TWILIGHT -> paletteLightScheme(
        primary = ShinkaiLightPrimary,
        primaryContainer = ShinkaiLightPrimaryContainer,
        secondary = ShinkaiLightSecondary,
        tertiary = ShinkaiLightTertiary,
        background = ShinkaiLightBg,
        surface = ShinkaiLightSurface,
        surfaceElevated = ShinkaiLightSurfaceElevated
    )
    PomodoroTheme.NEON_CYBER -> paletteLightScheme(
        primary = NeonCyberLightPrimary,
        primaryContainer = NeonCyberLightPrimaryContainer,
        secondary = NeonCyberLightSecondary,
        tertiary = NeonCyberLightTertiary,
        background = NeonCyberLightBg,
        surface = NeonCyberLightSurface,
        surfaceElevated = NeonCyberLightSurfaceElevated
    )
    PomodoroTheme.EVANGELION_NERV -> paletteLightScheme(
        primary = NervLightPrimary,
        primaryContainer = NervLightPrimaryContainer,
        secondary = NervLightSecondary,
        tertiary = NervLightTertiary,
        background = NervLightBg,
        surface = NervLightSurface,
        surfaceElevated = NervLightSurfaceElevated
    )
}

@Composable
fun YoucanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    pomodoroTheme: PomodoroTheme = PomodoroTheme.EMBER_INK,
    themeStyle: ThemeStyle = ThemeStyle.CLAYMORPHISM,
    content: @Composable () -> Unit
) {
    val colorScheme = resolveThemeColorScheme(
        pomodoroTheme = pomodoroTheme,
        themeStyle = themeStyle,
        darkTheme = darkTheme,
        amoled = amoled
    )

    val extendedColors = ExtendedThemeColors(
        surfaceHighlight = colorScheme.surfaceContainerHigh,
        textTertiary = if (darkTheme) {
            colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
        } else {
            colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
        },
        phaseFocus = colorScheme.primary,
        phaseShortBreak = colorScheme.secondary,
        phaseLongBreak = colorScheme.tertiary,
        isAmoled = amoled && darkTheme
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalExtendedColors provides extendedColors,
        LocalThemeStyle provides themeStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = YoucanTypography,
            shapes = YoucanShapes,
            content = content
        )
    }
}

/**
 * Returns three signature preview colors (Primary, Accent/Secondary, Focus Phase)
 * used for visual theme swatches in dialogs and settings.
 */
fun PomodoroTheme.previewColors(): Triple<Color, Color, Color> = when (this) {
    PomodoroTheme.EMBER_INK -> Triple(EmberDarkPrimary, EmberDarkSecondary, EmberDarkTertiary)
    PomodoroTheme.FOREST_SAGE -> Triple(Color(0xFF7EB09B), Color(0xFFE2B774), Color(0xFF689FB8))
    PomodoroTheme.WARM_TERRACOTTA -> Triple(Color(0xFFE07A5F), Color(0xFFF2CC8F), Color(0xFF81B29A))
    PomodoroTheme.NORDIC_SLATE -> Triple(Color(0xFF58A6FF), Color(0xFF7EE787), Color(0xFFD2A8FF))
    PomodoroTheme.ESPRESSO_HEARTH -> Triple(Color(0xFFD4A373), Color(0xFF90A955), Color(0xFFB08968))
    PomodoroTheme.CYBER_AMBER -> Triple(Color(0xFFFFB000), Color(0xFFFFCC00), Color(0xFFE68A00))
    PomodoroTheme.MINIMAL_MONO -> Triple(Color(0xFFE5E5E5), Color(0xFFB0B0B0), Color(0xFF757575))
    PomodoroTheme.DRACULA -> Triple(DraculaDarkPrimary, DraculaDarkFocus, DraculaDarkSecondary)
    PomodoroTheme.CATPPUCCIN_MOCHA -> Triple(CatppuccinDarkPrimary, CatppuccinDarkSecondary, CatppuccinDarkTertiary)
    PomodoroTheme.TOKYO_NIGHT -> Triple(TokyoDarkPrimary, TokyoDarkSecondary, TokyoDarkTertiary)
    PomodoroTheme.GRUVBOX_DARK -> Triple(GruvboxDarkPrimary, GruvboxDarkSecondary, GruvboxDarkTertiary)
    PomodoroTheme.SOLARIZED_DARK -> Triple(SolarizedDarkPrimary, SolarizedDarkSecondary, SolarizedDarkFocus)
    PomodoroTheme.ROSE_PINE -> Triple(RosePineDarkPrimary, RosePineDarkSecondary, RosePineDarkTertiary)
    PomodoroTheme.EVERFOREST -> Triple(EverforestDarkPrimary, EverforestDarkSecondary, EverforestDarkTertiary)
    PomodoroTheme.KANAGAWA_WAVE -> Triple(KanagawaDarkPrimary, KanagawaDarkSecondary, KanagawaDarkTertiary)
    PomodoroTheme.SYNTHWAVE_84 -> Triple(SynthwaveDarkPrimary, SynthwaveDarkSecondary, SynthwaveDarkTertiary)
    PomodoroTheme.MONOKAI_PRO -> Triple(MonokaiDarkPrimary, MonokaiDarkSecondary, MonokaiDarkTertiary)
    PomodoroTheme.GHIBLI_VALLEY -> Triple(GhibliDarkPrimary, GhibliDarkSecondary, GhibliDarkTertiary)
    PomodoroTheme.SHINKAI_TWILIGHT -> Triple(ShinkaiDarkPrimary, ShinkaiDarkSecondary, ShinkaiDarkTertiary)
    PomodoroTheme.NEON_CYBER -> Triple(NeonCyberDarkPrimary, NeonCyberDarkSecondary, NeonCyberDarkTertiary)
    PomodoroTheme.EVANGELION_NERV -> Triple(NervDarkPrimary, NervDarkSecondary, NervDarkTertiary)
}
