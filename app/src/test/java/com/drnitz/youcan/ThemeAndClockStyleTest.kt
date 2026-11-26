package com.drnitz.youcan

import com.drnitz.youcan.core.designsystem.previewColors
import com.drnitz.youcan.core.designsystem.resolveThemeColorScheme
import com.drnitz.youcan.data.preferences.BackgroundType
import com.drnitz.youcan.data.preferences.ClockStyle
import com.drnitz.youcan.data.preferences.NavPosition
import com.drnitz.youcan.data.preferences.PomodoroTheme
import com.drnitz.youcan.data.preferences.ThemeStyle
import com.drnitz.youcan.data.preferences.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAndClockStyleTest {

    @Test
    fun allClockStylesHaveUniqueIdsAndDescriptions() {
        val styles = ClockStyle.entries
        assertEquals(8, styles.size)

        val ids = styles.map { it.id }.toSet()
        assertEquals(styles.size, ids.size)

        styles.forEach { style ->
            assertTrue(style.displayName.isNotBlank())
            assertTrue(style.description.isNotBlank())
        }
    }

    @Test
    fun allPomodoroThemesHaveUniqueIdsAndDescriptions() {
        val themes = PomodoroTheme.entries
        assertEquals(21, themes.size)

        val ids = themes.map { it.id }.toSet()
        assertEquals(themes.size, ids.size)

        themes.forEach { theme ->
            assertTrue(theme.displayName.isNotBlank())
            assertTrue(theme.description.isNotBlank())
        }
    }

    @Test
    fun allBackgroundTypesHaveUniqueIdsAndDisplayNames() {
        val bgs = BackgroundType.entries
        assertEquals(13, bgs.size)

        val ids = bgs.map { it.id }.toSet()
        assertEquals(bgs.size, ids.size)

        bgs.forEach { bg ->
            assertTrue(bg.displayName.isNotBlank())
        }

        // Verify remaining procedural and live video themes exist and removed ones do not
        assertNotNull(bgs.find { it == BackgroundType.PINE_FOREST })
        assertNotNull(bgs.find { it == BackgroundType.ZEN_BAMBOO })
        assertNotNull(bgs.find { it == BackgroundType.WARM_HEARTH })
        assertNotNull(bgs.find { it == BackgroundType.MATRIX_DIGITAL_RAIN })
        assertNotNull(bgs.find { it == BackgroundType.VORTEX_SINGULARITY })
        assertNotNull(bgs.find { it == BackgroundType.DEEP_SEA_BIOLUMINESCENCE })
        assertNotNull(bgs.find { it == BackgroundType.LIVE_VIDEO })
        assertNotNull(bgs.find { it == BackgroundType.CUSTOM_VIDEO })
        assertTrue(bgs.none { it.id in setOf("aurora", "lissajous", "crt_arcade", "solid_sage") })
    }

    @Test
    fun userPreferencesDefaultsAreSensibleAndAntiSlop() {
        val prefs = UserPreferences()
        assertEquals(ClockStyle.MINIMAL_ZEN, prefs.clockStyle)
        assertEquals(PomodoroTheme.EMBER_INK, prefs.pomodoroTheme)
        assertEquals(BackgroundType.GENTLE_WAVES, prefs.backgroundType)
        assertEquals(ThemeStyle.CLAYMORPHISM, prefs.themeStyle)
        assertEquals(25, prefs.focusDurationMinutes)
        assertEquals(5, prefs.shortBreakMinutes)
        assertEquals(15, prefs.longBreakMinutes)
        assertEquals(4, prefs.cyclesBeforeLongBreak)
        assertEquals(120, prefs.dailyStudyGoalMinutes)
        assertEquals(NavPosition.AUTO, prefs.navPosition)
        assertTrue(prefs.focusScreensaverEnabled)
    }

    @Test
    fun themeStylesExcludeGradientSolid() {
        assertEquals(3, ThemeStyle.entries.size)
        assertTrue(ThemeStyle.entries.none { it.id == "gradient_solid" })
    }

    @Test
    fun resolveThemeColorSchemeAppliesSelectedPomodoroPalette() {
        val emberDark = resolveThemeColorScheme(
            pomodoroTheme = PomodoroTheme.EMBER_INK,
            themeStyle = ThemeStyle.CLAYMORPHISM,
            darkTheme = true
        )
        val draculaDark = resolveThemeColorScheme(
            pomodoroTheme = PomodoroTheme.DRACULA,
            themeStyle = ThemeStyle.CLAYMORPHISM,
            darkTheme = true
        )
        val nordicLight = resolveThemeColorScheme(
            pomodoroTheme = PomodoroTheme.NORDIC_SLATE,
            themeStyle = ThemeStyle.CLAYMORPHISM,
            darkTheme = false
        )
        val terracottaLight = resolveThemeColorScheme(
            pomodoroTheme = PomodoroTheme.WARM_TERRACOTTA,
            themeStyle = ThemeStyle.CLAYMORPHISM,
            darkTheme = false
        )

        assertNotEquals(emberDark.primary, draculaDark.primary)
        assertNotEquals(emberDark.background, draculaDark.background)
        assertNotEquals(nordicLight.primary, terracottaLight.primary)
        assertNotEquals(nordicLight.background, terracottaLight.background)
    }

    @Test
    fun allNavPositionsHaveUniqueIdsAndDescriptions() {
        val positions = NavPosition.entries
        assertEquals(4, positions.size)

        val ids = positions.map { it.id }.toSet()
        assertEquals(positions.size, ids.size)

        positions.forEach { pos ->
            assertTrue(pos.displayName.isNotBlank())
            assertTrue(pos.description.isNotBlank())
        }

        assertEquals(NavPosition.AUTO, NavPosition.entries.find { it.id == "auto" })
        assertEquals(NavPosition.LEFT, NavPosition.entries.find { it.id == "left" })
        assertEquals(NavPosition.RIGHT, NavPosition.entries.find { it.id == "right" })
        assertEquals(NavPosition.BOTTOM, NavPosition.entries.find { it.id == "bottom" })
    }

    @Test
    fun clockStylesCanBeResolvedFromId() {
        assertEquals(ClockStyle.MINIMAL_ZEN, ClockStyle.entries.find { it.id == "minimal_zen" })
        assertEquals(ClockStyle.TECHNICAL_STUDIO, ClockStyle.entries.find { it.id == "technical_studio" })
        assertEquals(ClockStyle.CLASSIC_ANALOG, ClockStyle.entries.find { it.id == "classic_analog" })
        assertEquals(ClockStyle.RETRO_FLIP, ClockStyle.entries.find { it.id == "retro_flip" })
        assertEquals(ClockStyle.HOURGLASS_FLOW, ClockStyle.entries.find { it.id == "hourglass_flow" })
        assertEquals(ClockStyle.CYBER_HUD, ClockStyle.entries.find { it.id == "cyber_hud" })
        assertEquals(ClockStyle.PLANETARY_ORBIT, ClockStyle.entries.find { it.id == "planetary_orbit" })
        assertEquals(ClockStyle.BINARY_MATRIX, ClockStyle.entries.find { it.id == "binary_matrix" })
        assertTrue(ClockStyle.entries.none { it.id == "fluid_sandglass" })
    }

    @Test
    fun pomodoroThemesCanBeResolvedFromId() {
        assertEquals(PomodoroTheme.FOREST_SAGE, PomodoroTheme.entries.find { it.id == "forest_sage" })
        assertEquals(PomodoroTheme.WARM_TERRACOTTA, PomodoroTheme.entries.find { it.id == "warm_terracotta" })
        assertEquals(PomodoroTheme.NORDIC_SLATE, PomodoroTheme.entries.find { it.id == "nordic_slate" })
        assertEquals(PomodoroTheme.ESPRESSO_HEARTH, PomodoroTheme.entries.find { it.id == "espresso_hearth" })
        assertEquals(PomodoroTheme.CYBER_AMBER, PomodoroTheme.entries.find { it.id == "cyber_amber" })
        assertEquals(PomodoroTheme.MINIMAL_MONO, PomodoroTheme.entries.find { it.id == "minimal_mono" })
        assertEquals(PomodoroTheme.DRACULA, PomodoroTheme.entries.find { it.id == "dracula" })
        assertEquals(PomodoroTheme.CATPPUCCIN_MOCHA, PomodoroTheme.entries.find { it.id == "catppuccin_mocha" })
        assertEquals(PomodoroTheme.TOKYO_NIGHT, PomodoroTheme.entries.find { it.id == "tokyo_night" })
        assertEquals(PomodoroTheme.GRUVBOX_DARK, PomodoroTheme.entries.find { it.id == "gruvbox_dark" })
        assertEquals(PomodoroTheme.SOLARIZED_DARK, PomodoroTheme.entries.find { it.id == "solarized_dark" })
        assertEquals(PomodoroTheme.ROSE_PINE, PomodoroTheme.entries.find { it.id == "rose_pine" })
        assertEquals(PomodoroTheme.EVERFOREST, PomodoroTheme.entries.find { it.id == "everforest" })
        assertEquals(PomodoroTheme.KANAGAWA_WAVE, PomodoroTheme.entries.find { it.id == "kanagawa_wave" })
        assertEquals(PomodoroTheme.SYNTHWAVE_84, PomodoroTheme.entries.find { it.id == "synthwave_84" })
        assertEquals(PomodoroTheme.MONOKAI_PRO, PomodoroTheme.entries.find { it.id == "monokai_pro" })
        assertEquals(PomodoroTheme.GHIBLI_VALLEY, PomodoroTheme.entries.find { it.id == "ghibli_valley" })
        assertEquals(PomodoroTheme.SHINKAI_TWILIGHT, PomodoroTheme.entries.find { it.id == "shinkai_twilight" })
        assertEquals(PomodoroTheme.NEON_CYBER, PomodoroTheme.entries.find { it.id == "neon_cyber" })
        assertEquals(PomodoroTheme.EVANGELION_NERV, PomodoroTheme.entries.find { it.id == "evangelion_nerv" })
    }

    @Test
    fun allPomodoroThemesProvidePreviewColors() {
        for (theme in PomodoroTheme.entries) {
            val (c1, c2, c3) = theme.previewColors()
            assertNotNull(c1)
            assertNotNull(c2)
            assertNotNull(c3)
        }
    }
}
