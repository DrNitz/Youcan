package com.drnitz.youcan

import com.drnitz.youcan.core.backgrounds.LiveWallpaperDownloadState
import com.drnitz.youcan.core.backgrounds.LiveWallpaperManager
import com.drnitz.youcan.data.preferences.BackgroundType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveWallpaperManagerTest {

    @Test
    fun testCuratedPresetsAreValidAndOnlyNightRainWindow() {
        val presets = LiveWallpaperManager.PRESETS
        assertEquals(1, presets.size)
        assertEquals("rain_night_window", presets.first().id)
        assertEquals("Night Rain Window", presets.first().title)
        assertTrue(presets.all { it.url.startsWith("https://") })
        assertTrue(presets.all { it.expectedBytes > 100_000L })
        assertTrue(presets.any { it.category == "Calm" })
        assertEquals("rain_night_window", LiveWallpaperManager.findPreset("missing_id").id)
    }

    @Test
    fun testBackgroundTypesIncludeLiveAndCustomVideo() {
        assertTrue(BackgroundType.entries.contains(BackgroundType.LIVE_VIDEO))
        assertTrue(BackgroundType.entries.contains(BackgroundType.CUSTOM_VIDEO))
        val downloading = LiveWallpaperDownloadState.Downloading(0.5f, 500L, 1000L)
        assertEquals(0.5f, downloading.progress, 0.001f)
    }
}
