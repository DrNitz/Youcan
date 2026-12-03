package com.drnitz.youcan.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.drnitz.youcan.domain.model.AppFeatureModule
import com.drnitz.youcan.domain.model.QuoteCategory
import com.drnitz.youcan.domain.model.ResolvedWorkspace
import com.drnitz.youcan.domain.model.WorkspacePreset
import com.drnitz.youcan.domain.model.resolveWorkspaceState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "youcan_prefs")

enum class BackgroundType(val id: String, val displayName: String) {
    GENTLE_WAVES("waves", "Gentle Waves"),
    SOFT_RAIN("rain", "Soft Rain"),
    DRIFTING_STARS("stars", "Drifting Stars"),
    PINE_FOREST("pine_forest", "Misty Pine Forest"),
    ZEN_BAMBOO("zen_bamboo", "Zen Bamboo Grove"),
    WARM_HEARTH("warm_hearth", "Cozy Hearth Embers"),
    MATRIX_DIGITAL_RAIN("matrix_rain", "Matrix Digital Rain"),
    VORTEX_SINGULARITY("vortex", "Cosmic Singularity"),
    DEEP_SEA_BIOLUMINESCENCE("deep_sea", "Bioluminescent Abyssal"),
    AMOLED("amoled", "True Black AMOLED"),
    LIVE_VIDEO("live_video", "Live Video"),
    CUSTOM_VIDEO("custom_video", "My Video"),
    CUSTOM("custom", "Custom Photo")
}

enum class ClockStyle(val id: String, val displayName: String, val description: String) {
    MINIMAL_ZEN("minimal_zen", "Minimal Zen", "Clean typography with subtle breathing focus pulse"),
    TECHNICAL_STUDIO("technical_studio", "Technical Studio", "Precision 60-tick dial with cycle gauge"),
    CLASSIC_ANALOG("classic_analog", "Classic Analog", "Watchmaker sweep hand with mechanical markers"),
    RETRO_FLIP("retro_flip", "Retro Flip", "Tactile split-flap mechanical numeral cards"),
    HOURGLASS_FLOW("hourglass_flow", "Hourglass Flow", "Organic fluid reservoir with dynamic sand level"),
    CYBER_HUD("cyber_hud", "Cyber HUD", "Tactical sci-fi anime HUD with cycle brackets and angular telemetry"),
    PLANETARY_ORBIT("planetary_orbit", "Planetary Orbit", "Celestial orbital clock with orbiting focus moon and sun dial"),
    BINARY_MATRIX("binary_matrix", "Dot Matrix", "LED dot matrix digital chronograph with luminous segments")
}

enum class PomodoroTheme(val id: String, val displayName: String, val description: String) {
    EMBER_INK("ember_ink", "Ember Ink", "Warm graphite ink with a single amber accent: calm, tactile, no purple"),
    FOREST_SAGE("forest_sage", "Kyoto Sage", "Calming deep pine, sage green, and warm honey"),
    WARM_TERRACOTTA("warm_terracotta", "Tuscan Clay", "Earthen terracotta, warm cinnamon, and sandstone"),
    NORDIC_SLATE("nordic_slate", "Nordic Slate", "Subdued midnight steel, ice cyan, and glacial mist"),
    ESPRESSO_HEARTH("espresso_hearth", "Artisan Roast", "Roasted espresso, creamy caramel, and warm brass"),
    CYBER_AMBER("cyber_amber", "Amber Terminal", "Warm CRT phosphor amber with tactical dark charcoal"),
    MINIMAL_MONO("minimal_mono", "Zen Monochrome", "High-contrast graphite, pure ink, and stark parchment"),
    DRACULA("dracula", "Dracula", "Gothic vampire high-contrast slate with neon purple, cyan, and emerald green (MIT)"),
    CATPPUCCIN_MOCHA("catppuccin_mocha", "Catppuccin Mocha", "Soothing warm pastel dark cocoa with lavender, sapphire, and peach (MIT)"),
    TOKYO_NIGHT("tokyo_night", "Tokyo Night", "Midnight cyberpunk downtown Tokyo in deep indigo, electric cyan, and neon magenta (MIT)"),
    GRUVBOX_DARK("gruvbox_dark", "Gruvbox Retro", "Earthy 1970s warm retro groove with aged parchment, burnt orange, and olive green (MIT)"),
    SOLARIZED_DARK("solarized_dark", "Solarized Precision", "Mathematically balanced CIELAB color space with iconic solarized cyan, blue, and amber (MIT)"),
    ROSE_PINE("rose_pine", "Rosé Pine", "Vintage natural minimalism with pine needles, wild strawberry bougainvillea, and warm gold (MIT)"),
    EVERFOREST("everforest", "Everforest Grove", "Calm natural moss green, warm timber, and soothing earth tones (MIT)"),
    KANAGAWA_WAVE("kanagawa_wave", "Kanagawa Wave", "Classical Japanese Ukiyo-e aesthetic with sumi ink, wave blue, and autumn maple crimson (MIT)"),
    SYNTHWAVE_84("synthwave_84", "Synthwave '84", "High-voltage 1980s retro grid with neon fuchsia, laser cyan, and electric sunset orange (MIT)"),
    MONOKAI_PRO("monokai_pro", "Monokai Pro", "Sublime sharp studio palette with warm charcoal, electric lime, sky blue, and radiant sun yellow (MIT)"),
    GHIBLI_VALLEY("ghibli_valley", "Ghibli Meadow", "Studio Ghibli lush moss, watercolor cloud white, and meadow amber"),
    SHINKAI_TWILIGHT("shinkai_twilight", "Shinkai Twilight", "Makoto Shinkai twilight indigo, sunset coral, and shooting star cyan"),
    NEON_CYBER("neon_cyber", "Cyberpunk Neon", "High-voltage neon vermilion, tactical electric cyan, and deep onyx"),
    EVANGELION_NERV("evangelion_nerv", "NERV Tactical", "Evangelion emergency amber-orange, warning scarlet, and tactical slate")
}

enum class NavPosition(val id: String, val displayName: String, val description: String) {
    AUTO("auto", "Adaptive Auto", "Side rail on wide screens, bottom dock on phones"),
    LEFT("left", "Left Rail", "Side navigation rail docked on the left"),
    RIGHT("right", "Right Rail", "Side navigation rail docked on the right"),
    BOTTOM("bottom", "Bottom Dock", "Floating navigation dock along the bottom")
}

enum class ThemeStyle(val id: String, val title: String, val description: String) {
    MONOCHROME("monochrome", "Monochrome", "Obsidian & paper white with soft borders and soft corners"),
    CLAYMORPHISM("claymorphism", "Claymorphism", "3D soft inflated surfaces with inner highlights"),
    NEUMORPHISM("neumorphism", "Neumorphism", "Soft-corner dual light-source bevel extrusions")
}

data class UserPreferences(
    val focusDurationMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val cyclesBeforeLongBreak: Int = 4,
    val dailyStudyGoalMinutes: Int = 120,
    val backgroundType: BackgroundType = BackgroundType.GENTLE_WAVES,
    val customWallpaperUri: String = "",
    val customVideoUri: String = "",
    val liveWallpaperId: String = "rain_night_window",
    val wallpaperBlurRadius: Float = 10f,
    val wallpaperDimAlpha: Float = 0.4f,
    val soundAlertEnabled: Boolean = true,
    val vibrationAlertEnabled: Boolean = true,
    val floatingDockEnabled: Boolean = false,
    val islandPillEnabled: Boolean = false,
    val amoledModeEnabled: Boolean = false,
    val reducedMotionOverride: Boolean = false,
    val focusScreensaverEnabled: Boolean = true,
    val clockStyle: ClockStyle = ClockStyle.MINIMAL_ZEN,
    val pomodoroTheme: PomodoroTheme = PomodoroTheme.EMBER_INK,
    val quoteCategory: QuoteCategory = QuoteCategory.GENERAL,
    val navPosition: NavPosition = NavPosition.AUTO,
    val appBlockerEnabled: Boolean = false,
    val blockDuringFocusOnly: Boolean = false,
    val emergencyPassEnabled: Boolean = true,
    val emergencyPassMinutes: Int = 1,
    val floatingBreakTimerEnabled: Boolean = true,
    val showQuoteOnBlock: Boolean = true,
    val themeStyle: ThemeStyle = ThemeStyle.CLAYMORPHISM,
    val darkMode: String = "system",
    val neuralAsrEnabled: Boolean = true,
    val selectedMascotId: Long = 1L,
    val hasCompletedMascotOnboarding: Boolean = false,
    val showMascotOnTimer: Boolean = false,
    val showMascotOnBlocker: Boolean = true,
    val showMascotInNotifications: Boolean = false,
    val workspacePresetId: String = WorkspacePreset.FULL.id,
    val enabledFeatureModuleIds: Set<String> = AppFeatureModule.entries.map { it.id }.toSet(),
    val featureModuleOrderIds: List<String> = AppFeatureModule.entries.map { it.id },
    val reviewPromptState: String = "NONE",
    val reviewLastPromptMillis: Long = 0L,
    val reviewFirstSeenMillis: Long = 0L,
    val reviewNotNowCount: Int = 0
) {
    val isDarkMode: Boolean?
        get() = when (darkMode) {
            "dark" -> true
            "light" -> false
            else -> null
        }

    fun resolveWorkspace(): ResolvedWorkspace = resolveWorkspaceState(
        presetId = workspacePresetId,
        enabledIds = enabledFeatureModuleIds,
        orderIds = featureModuleOrderIds
    )
}

class AppPreferences(private val context: Context) {

    private object Keys {
        val FOCUS_MINUTES = intPreferencesKey("focus_minutes")
        val SHORT_BREAK_MINUTES = intPreferencesKey("short_break_minutes")
        val LONG_BREAK_MINUTES = intPreferencesKey("long_break_minutes")
        val CYCLES = intPreferencesKey("cycles")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val BACKGROUND_TYPE = stringPreferencesKey("background_type")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val CUSTOM_VIDEO_URI = stringPreferencesKey("custom_video_uri")
        val LIVE_WALLPAPER_ID = stringPreferencesKey("live_wallpaper_id")
        val WALLPAPER_BLUR = floatPreferencesKey("wallpaper_blur")
        val WALLPAPER_DIM = floatPreferencesKey("wallpaper_dim")
        val SOUND_ALERT = booleanPreferencesKey("sound_alert")
        val VIBRATION_ALERT = booleanPreferencesKey("vibration_alert")
        val FLOATING_DOCK = booleanPreferencesKey("floating_dock")
        val ISLAND_PILL = booleanPreferencesKey("island_pill")
        val AMOLED_MODE = booleanPreferencesKey("amoled_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val FOCUS_SCREENSAVER = booleanPreferencesKey("focus_screensaver")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val POMODORO_THEME = stringPreferencesKey("pomodoro_theme")
        val QUOTE_CATEGORY = stringPreferencesKey("quote_category")
        val NAV_POSITION = stringPreferencesKey("nav_position")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val DESIGN_REFRESH_EMBER = booleanPreferencesKey("design_refresh_ember")
        val APP_BLOCKER_ENABLED = booleanPreferencesKey("app_blocker_enabled")
        val BLOCK_DURING_FOCUS_ONLY = booleanPreferencesKey("block_during_focus_only")
        val EMERGENCY_PASS_ENABLED = booleanPreferencesKey("emergency_pass_enabled")
        val EMERGENCY_PASS_MINUTES = intPreferencesKey("emergency_pass_minutes")
        val FLOATING_BREAK_TIMER = booleanPreferencesKey("floating_break_timer_enabled")
        val SHOW_QUOTE_ON_BLOCK = booleanPreferencesKey("show_quote_on_block")
        val BLOCKER_DEFAULTS_MIGRATED = booleanPreferencesKey("blocker_defaults_migrated_v2")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val NEURAL_ASR_ENABLED = booleanPreferencesKey("neural_asr_enabled")
        val WHISPER_DEFAULT_MIGRATED = booleanPreferencesKey("whisper_default_migrated_v1")
        val SELECTED_MASCOT_ID = longPreferencesKey("selected_mascot_id")
        val MASCOT_ONBOARDING_DONE = booleanPreferencesKey("mascot_onboarding_done")
        val SHOW_MASCOT_ON_TIMER = booleanPreferencesKey("show_mascot_on_timer")
        val SHOW_MASCOT_ON_BLOCKER = booleanPreferencesKey("show_mascot_on_blocker")
        val SHOW_MASCOT_IN_NOTIFICATIONS = booleanPreferencesKey("show_mascot_in_notifications")
        val WORKSPACE_PRESET = stringPreferencesKey("workspace_preset")
        val ENABLED_FEATURE_MODULES = androidx.datastore.preferences.core.stringSetPreferencesKey("enabled_feature_modules")
        val FEATURE_MODULE_ORDER = stringPreferencesKey("feature_module_order")
        val REVIEW_PROMPT_STATE = stringPreferencesKey("review_prompt_state")
        val REVIEW_LAST_PROMPT_MILLIS = longPreferencesKey("review_last_prompt_millis")
        val REVIEW_FIRST_SEEN_MILLIS = longPreferencesKey("review_first_seen_millis")
        val REVIEW_NOT_NOW_COUNT = intPreferencesKey("review_not_now_count")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val bgTypeStr = prefs[Keys.BACKGROUND_TYPE] ?: BackgroundType.GENTLE_WAVES.id
        val bgType = BackgroundType.entries.find { it.id == bgTypeStr } ?: BackgroundType.GENTLE_WAVES
        val clockStyleStr = prefs[Keys.CLOCK_STYLE] ?: ClockStyle.MINIMAL_ZEN.id
        val clockStyle = ClockStyle.entries.find { it.id == clockStyleStr } ?: ClockStyle.MINIMAL_ZEN
        val pomoThemeStr = prefs[Keys.POMODORO_THEME] ?: PomodoroTheme.EMBER_INK.id
        val pomoTheme = PomodoroTheme.entries.find { it.id == pomoThemeStr } ?: PomodoroTheme.EMBER_INK
        val quoteCategoryStr = prefs[Keys.QUOTE_CATEGORY] ?: QuoteCategory.GENERAL.id
        val quoteCategory = QuoteCategory.fromId(quoteCategoryStr)
        val navPositionStr = prefs[Keys.NAV_POSITION] ?: NavPosition.AUTO.id
        val navPosition = NavPosition.entries.find { it.id == navPositionStr } ?: NavPosition.AUTO
        val themeStyleStr = prefs[Keys.THEME_STYLE] ?: ThemeStyle.CLAYMORPHISM.id
        val themeStyle = ThemeStyle.entries.find { it.id == themeStyleStr } ?: ThemeStyle.CLAYMORPHISM

        UserPreferences(
            focusDurationMinutes = prefs[Keys.FOCUS_MINUTES] ?: 25,
            shortBreakMinutes = prefs[Keys.SHORT_BREAK_MINUTES] ?: 5,
            longBreakMinutes = prefs[Keys.LONG_BREAK_MINUTES] ?: 15,
            cyclesBeforeLongBreak = prefs[Keys.CYCLES] ?: 4,
            dailyStudyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 120,
            backgroundType = bgType,
            customWallpaperUri = prefs[Keys.CUSTOM_WALLPAPER_URI] ?: "",
            customVideoUri = prefs[Keys.CUSTOM_VIDEO_URI] ?: "",
            liveWallpaperId = prefs[Keys.LIVE_WALLPAPER_ID] ?: "rain_night_window",
            wallpaperBlurRadius = prefs[Keys.WALLPAPER_BLUR] ?: 10f,
            wallpaperDimAlpha = prefs[Keys.WALLPAPER_DIM] ?: 0.4f,
            soundAlertEnabled = prefs[Keys.SOUND_ALERT] ?: true,
            vibrationAlertEnabled = prefs[Keys.VIBRATION_ALERT] ?: true,
            floatingDockEnabled = prefs[Keys.FLOATING_DOCK] ?: false,
            islandPillEnabled = prefs[Keys.ISLAND_PILL] ?: false,
            amoledModeEnabled = prefs[Keys.AMOLED_MODE] ?: false,
            reducedMotionOverride = prefs[Keys.REDUCED_MOTION] ?: false,
            focusScreensaverEnabled = prefs[Keys.FOCUS_SCREENSAVER] ?: true,
            clockStyle = clockStyle,
            pomodoroTheme = pomoTheme,
            quoteCategory = quoteCategory,
            navPosition = navPosition,
            appBlockerEnabled = prefs[Keys.APP_BLOCKER_ENABLED] ?: false,
            blockDuringFocusOnly = prefs[Keys.BLOCK_DURING_FOCUS_ONLY] ?: false,
            emergencyPassEnabled = prefs[Keys.EMERGENCY_PASS_ENABLED] ?: true,
            emergencyPassMinutes = (prefs[Keys.EMERGENCY_PASS_MINUTES] ?: 1).coerceIn(1, 5),
            floatingBreakTimerEnabled = prefs[Keys.FLOATING_BREAK_TIMER] ?: true,
            showQuoteOnBlock = prefs[Keys.SHOW_QUOTE_ON_BLOCK] ?: true,
            themeStyle = themeStyle,
            darkMode = prefs[Keys.DARK_MODE] ?: "system",
            neuralAsrEnabled = if (prefs[Keys.WHISPER_DEFAULT_MIGRATED] == true) {
                prefs[Keys.NEURAL_ASR_ENABLED] ?: true
            } else {
                true
            },
            selectedMascotId = prefs[Keys.SELECTED_MASCOT_ID] ?: 1L,
            hasCompletedMascotOnboarding = prefs[Keys.MASCOT_ONBOARDING_DONE] ?: false,
            showMascotOnTimer = prefs[Keys.SHOW_MASCOT_ON_TIMER] ?: false,
            showMascotOnBlocker = prefs[Keys.SHOW_MASCOT_ON_BLOCKER] ?: true,
            showMascotInNotifications = prefs[Keys.SHOW_MASCOT_IN_NOTIFICATIONS] ?: false,
            workspacePresetId = prefs[Keys.WORKSPACE_PRESET] ?: WorkspacePreset.FULL.id,
            enabledFeatureModuleIds = prefs[Keys.ENABLED_FEATURE_MODULES]
                ?: AppFeatureModule.entries.map { it.id }.toSet(),
            featureModuleOrderIds = prefs[Keys.FEATURE_MODULE_ORDER]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: AppFeatureModule.entries.map { it.id },
            reviewPromptState = prefs[Keys.REVIEW_PROMPT_STATE] ?: "NONE",
            reviewLastPromptMillis = prefs[Keys.REVIEW_LAST_PROMPT_MILLIS] ?: 0L,
            reviewFirstSeenMillis = prefs[Keys.REVIEW_FIRST_SEEN_MILLIS] ?: 0L,
            reviewNotNowCount = prefs[Keys.REVIEW_NOT_NOW_COUNT] ?: 0
        )
    }

    suspend fun setDarkMode(mode: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = mode
        }
    }

    suspend fun setDarkMode(isDark: Boolean) {
        setDarkMode(if (isDark) "dark" else "light")
    }

    suspend fun setNeuralAsrEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NEURAL_ASR_ENABLED] = enabled
            prefs[Keys.WHISPER_DEFAULT_MIGRATED] = true
        }
    }

    suspend fun setSelectedMascotId(mascotId: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_MASCOT_ID] = mascotId
        }
    }

    suspend fun setMascotOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MASCOT_ONBOARDING_DONE] = completed
        }
    }

    suspend fun setShowMascotOnTimer(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_MASCOT_ON_TIMER] = enabled
        }
    }

    suspend fun setShowMascotOnBlocker(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_MASCOT_ON_BLOCKER] = enabled
        }
    }

    suspend fun setShowMascotInNotifications(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_MASCOT_IN_NOTIFICATIONS] = enabled
        }
    }

    suspend fun updateTimerDurations(focus: Int, shortBreak: Int, longBreak: Int, cycles: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FOCUS_MINUTES] = focus
            prefs[Keys.SHORT_BREAK_MINUTES] = shortBreak
            prefs[Keys.LONG_BREAK_MINUTES] = longBreak
            prefs[Keys.CYCLES] = cycles
        }
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateAll(context) }
    }

    suspend fun updateDailyGoal(goalMinutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DAILY_GOAL_MINUTES] = goalMinutes
        }
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateAll(context) }
    }

    suspend fun updateBackground(
        type: BackgroundType,
        customUri: String = "",
        blur: Float = 10f,
        dim: Float = 0.4f
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_TYPE] = type.id
            if (customUri.isNotEmpty()) {
                if (type == BackgroundType.CUSTOM_VIDEO) {
                    prefs[Keys.CUSTOM_VIDEO_URI] = customUri
                } else {
                    prefs[Keys.CUSTOM_WALLPAPER_URI] = customUri
                }
            }
            prefs[Keys.WALLPAPER_BLUR] = blur
            prefs[Keys.WALLPAPER_DIM] = dim
        }
    }

    suspend fun selectLiveWallpaper(presetId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_TYPE] = BackgroundType.LIVE_VIDEO.id
            prefs[Keys.LIVE_WALLPAPER_ID] = presetId
        }
    }

    suspend fun updateAlerts(sound: Boolean, vibration: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SOUND_ALERT] = sound
            prefs[Keys.VIBRATION_ALERT] = vibration
        }
    }

    suspend fun setFloatingDockEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FLOATING_DOCK] = enabled
        }
    }

    suspend fun setIslandPillEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ISLAND_PILL] = enabled
        }
    }

    suspend fun setAmoledMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AMOLED_MODE] = enabled
        }
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateAll(context) }
    }

    suspend fun setFocusScreensaverEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FOCUS_SCREENSAVER] = enabled
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REDUCED_MOTION] = enabled
        }
    }

    suspend fun setClockStyle(style: ClockStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CLOCK_STYLE] = style.id
        }
    }

    suspend fun setPomodoroTheme(theme: PomodoroTheme) {
        context.dataStore.edit { prefs ->
            prefs[Keys.POMODORO_THEME] = theme.id
        }
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateAll(context) }
    }

    suspend fun setQuoteCategory(category: QuoteCategory) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUOTE_CATEGORY] = category.id
        }
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateAll(context) }
    }

    suspend fun setNavPosition(position: NavPosition) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NAV_POSITION] = position.id
        }
    }

    suspend fun setThemeStyle(style: ThemeStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_STYLE] = style.id
        }
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateAll(context) }
    }

    suspend fun setAppBlockerEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_BLOCKER_ENABLED] = enabled
        }
    }

    suspend fun setBlockDuringFocusOnly(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BLOCK_DURING_FOCUS_ONLY] = enabled
        }
    }

    suspend fun setEmergencyPassEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_PASS_ENABLED] = enabled
        }
    }

    suspend fun setEmergencyPassMinutes(minutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_PASS_MINUTES] = minutes.coerceIn(1, 5)
        }
    }

    suspend fun setFloatingBreakTimerEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FLOATING_BREAK_TIMER] = enabled
        }
    }

    suspend fun setShowQuoteOnBlock(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_QUOTE_ON_BLOCK] = enabled
        }
    }

    suspend fun applyWorkspacePreset(preset: WorkspacePreset) {
        val enabledIds = preset.enabledModules().map { it.id }.toSet()
        val orderedIds = preset.preferredOrder().joinToString(",") { it.id }
        context.dataStore.edit { prefs ->
            prefs[Keys.WORKSPACE_PRESET] = preset.id
            prefs[Keys.ENABLED_FEATURE_MODULES] = enabledIds
            prefs[Keys.FEATURE_MODULE_ORDER] = orderedIds
        }
    }

    suspend fun setFeatureModuleOrder(order: List<AppFeatureModule>) {
        val normalized = AppFeatureModule.normalizeOrder(order.map { it.id })
        context.dataStore.edit { prefs ->
            prefs[Keys.FEATURE_MODULE_ORDER] = normalized.joinToString(",") { it.id }
            prefs[Keys.WORKSPACE_PRESET] = WorkspacePreset.CUSTOM.id
        }
    }

    suspend fun setFeatureModuleEnabled(module: AppFeatureModule, enabled: Boolean) {
        val defaultIds = AppFeatureModule.entries.map { it.id }.toSet()
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.ENABLED_FEATURE_MODULES] ?: defaultIds).toMutableSet()
            if (enabled) {
                current.add(module.id)
            } else {
                current.remove(module.id)
            }
            prefs[Keys.ENABLED_FEATURE_MODULES] = current
            prefs[Keys.WORKSPACE_PRESET] = WorkspacePreset.CUSTOM.id
        }
    }

    /**
     * One-shot refresh of the visual identity: devices that were sitting on one of the
     * loud "AI purple" palettes get moved to Ember Ink once, then never again.
     */
    suspend fun applyEmberRefreshIfNeeded() {
        context.dataStore.edit { prefs ->
            if (prefs[Keys.DESIGN_REFRESH_EMBER] == true) return@edit
            prefs[Keys.DESIGN_REFRESH_EMBER] = true
        }
        runCatching { com.drnitz.youcan.widget.WidgetUpdateHelper.updateAll(context) }
    }

    suspend fun applyBlockerDefaultsMigrationIfNeeded() {
        context.dataStore.edit { prefs ->
            if (prefs[Keys.BLOCKER_DEFAULTS_MIGRATED] == true) return@edit
            // Ensure Distraction Shield blocks whenever enabled without requiring a study timer
            prefs[Keys.BLOCK_DURING_FOCUS_ONLY] = false
            prefs[Keys.BLOCKER_DEFAULTS_MIGRATED] = true
        }
    }

    suspend fun ensureReviewFirstSeenTimestamp(nowMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            if ((prefs[Keys.REVIEW_FIRST_SEEN_MILLIS] ?: 0L) <= 0L) {
                prefs[Keys.REVIEW_FIRST_SEEN_MILLIS] = nowMillis
            }
        }
    }

    suspend fun recordReviewRated() {
        context.dataStore.edit { prefs ->
            prefs[Keys.REVIEW_PROMPT_STATE] = "RATED"
            prefs[Keys.REVIEW_LAST_PROMPT_MILLIS] = System.currentTimeMillis()
        }
    }

    suspend fun recordReviewRemindLater(nowMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REVIEW_PROMPT_STATE] = "REMIND_LATER"
            prefs[Keys.REVIEW_LAST_PROMPT_MILLIS] = nowMillis
        }
    }

    suspend fun recordReviewNotNow(nowMillis: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REVIEW_PROMPT_STATE] = "NOT_NOW"
            prefs[Keys.REVIEW_LAST_PROMPT_MILLIS] = nowMillis
            prefs[Keys.REVIEW_NOT_NOW_COUNT] = (prefs[Keys.REVIEW_NOT_NOW_COUNT] ?: 0) + 1
        }
    }

    private companion object {
        val LEGACY_PURPLE_THEMES = setOf(
            "catppuccin_mocha",
            "dracula",
            "tokyo_night",
            "synthwave_84",
            "shinkai_twilight"
        )
    }
}
