package com.drnitz.youcan

import com.drnitz.youcan.data.repository.UsageRepository
import com.drnitz.youcan.domain.model.AppUsageCategory
import com.drnitz.youcan.domain.model.AppUsageInfo
import com.drnitz.youcan.ui.usage.UsageFilter
import com.drnitz.youcan.ui.usage.UsageViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageRedesignTest {

    @Test
    fun formatReadablePackageNameProducesCleanHumanLabels() {
        assertEquals("YouTube", UsageRepository.formatReadablePackageName("com.google.android.youtube"))
        assertEquals("Instagram", UsageRepository.formatReadablePackageName("com.instagram.android"))
        assertEquals("TikTok", UsageRepository.formatReadablePackageName("com.zhiliaoapp.musically"))
        assertEquals("Spotify", UsageRepository.formatReadablePackageName("com.spotify.music"))
        assertEquals("Study Planner", UsageRepository.formatReadablePackageName("com.acme.study_planner"))
    }

    @Test
    fun filterAndSearchUsageAppliesCategoryAndQueryFilters() {
        val sample = listOf(
            AppUsageInfo("com.google.android.youtube", "YouTube", totalTimeMillis = 3_600_000L, inSessionTimeMillis = 300_000L, isDistracting = true),
            AppUsageInfo("md.obsidian", "Obsidian", totalTimeMillis = 2_400_000L, inSessionTimeMillis = 0L, isDistracting = false, isProductive = true),
            AppUsageInfo("com.slack", "Slack", totalTimeMillis = 900_000L, inSessionTimeMillis = 180_000L, isDistracting = false, isProductive = false)
        )

        assertEquals(3, UsageViewModel.filterAndSearchUsage(sample, UsageFilter.ALL, "").size)
        assertEquals(listOf("Obsidian"), UsageViewModel.filterAndSearchUsage(sample, UsageFilter.PRODUCTIVE, "").map { it.appName })
        assertEquals(listOf("YouTube"), UsageViewModel.filterAndSearchUsage(sample, UsageFilter.DISTRACTING, "").map { it.appName })
        assertEquals(listOf("YouTube", "Slack"), UsageViewModel.filterAndSearchUsage(sample, UsageFilter.IN_FOCUS, "").map { it.appName })
        assertEquals(listOf("Obsidian"), UsageViewModel.filterAndSearchUsage(sample, UsageFilter.ALL, "obs").map { it.appName })
    }

    @Test
    fun appUsageCategoryAndProductiveBalanceCombineFocusAndProductiveApps() {
        val neutral = AppUsageInfo("com.weather", "Weather", totalTimeMillis = 60_000L)
        val productive = neutral.copy(isProductive = true, isDistracting = false)
        val distracting = neutral.copy(isProductive = false, isDistracting = true)

        assertEquals(AppUsageCategory.NEUTRAL, neutral.category)
        assertEquals(AppUsageCategory.PRODUCTIVE, productive.category)
        assertEquals(AppUsageCategory.DISTRACTING, distracting.category)

        // 30m focus + 30m productive apps = 60m combined productive vs 20m distracting -> 75%
        val balance = UsageViewModel.computeProductiveBalance(
            focusMinutes = 30L,
            productiveAppMinutes = 30L,
            distractingMinutes = 20L
        )
        assertEquals(60L, balance.combinedProductiveMinutes)
        assertEquals(75, balance.productivePercent)
    }
}
