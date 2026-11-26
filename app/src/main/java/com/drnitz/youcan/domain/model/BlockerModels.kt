package com.drnitz.youcan.domain.model

import androidx.compose.runtime.Immutable

/**
 * Presets for categorizing and quickly toggling distracting applications.
 */
enum class DistractionPreset(val id: String, val displayName: String, val keywords: List<String>) {
    SOCIAL(
        id = "social",
        displayName = "Social Media",
        keywords = listOf(
            "instagram", "twitter", "x.corp", "facebook", "katana", "orca",
            "snapchat", "reddit", "tiktok", "musically", "pinterest", "threads", "discord"
        )
    ),
    BROWSERS(
        id = "browsers",
        displayName = "Web Browsers",
        keywords = listOf(
            "chrome", "browser", "firefox", "brave", "opera", "edge", "heytap.browser",
            "coloros.browser", "sbrowser", "duckduckgo", "safari"
        )
    ),
    ENTERTAINMENT(
        id = "entertainment",
        displayName = "Entertainment",
        keywords = listOf(
            "youtube", "netflix", "twitch", "primevideo", "disney", "hotstar", "hulu"
        )
    ),
    GAMES(
        id = "games",
        displayName = "Games",
        keywords = listOf(
            "game", "roblox", "candycrush", "pubg", "freefire", "clashofclans", "supercell", "genshin"
        )
    )
}

/**
 * Represents an installed app's blocker status for the UI list.
 */
@Immutable
data class BlockedAppItem(
    val packageName: String,
    val appName: String,
    val isBlocked: Boolean = false,
    val preset: DistractionPreset? = null
)
