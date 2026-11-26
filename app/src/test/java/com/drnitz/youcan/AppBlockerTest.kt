package com.drnitz.youcan

import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.domain.model.DistractionPreset
import com.drnitz.youcan.ui.blocker.BlockOverlayManager
import com.drnitz.youcan.voice.VoiceCommandHandler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBlockerTest {

    @Test
    fun presets_matchKeywordsCorrectly() {
        // Social Media
        val instagramPkg = "com.instagram.android"
        val twitterPkg = "com.twitter.android"
        val facebookPkg = "com.facebook.katana"
        val redditPkg = "com.reddit.frontpage"

        assertTrue(DistractionPreset.SOCIAL.keywords.any { instagramPkg.contains(it) })
        assertTrue(DistractionPreset.SOCIAL.keywords.any { twitterPkg.contains(it) })
        assertTrue(DistractionPreset.SOCIAL.keywords.any { facebookPkg.contains(it) })
        assertTrue(DistractionPreset.SOCIAL.keywords.any { redditPkg.contains(it) })

        // Web Browsers
        val chromePkg = "com.android.chrome"
        val firefoxPkg = "org.mozilla.firefox"
        val heytapPkg = "com.heytap.browser"
        val bravePkg = "com.brave.browser"

        assertTrue(DistractionPreset.BROWSERS.keywords.any { chromePkg.contains(it) })
        assertTrue(DistractionPreset.BROWSERS.keywords.any { firefoxPkg.contains(it) })
        assertTrue(DistractionPreset.BROWSERS.keywords.any { heytapPkg.contains(it) })
        assertTrue(DistractionPreset.BROWSERS.keywords.any { bravePkg.contains(it) })

        // Entertainment
        val youtubePkg = "com.google.android.youtube"
        val netflixPkg = "com.netflix.mediaclient"

        assertTrue(DistractionPreset.ENTERTAINMENT.keywords.any { youtubePkg.contains(it) })
        assertTrue(DistractionPreset.ENTERTAINMENT.keywords.any { netflixPkg.contains(it) })

        // Safe apps should not match
        val studyNotesPkg = "com.example.studynotes"
        val calculatorPkg = "com.android.calculator2"

        assertFalse(DistractionPreset.SOCIAL.keywords.any { studyNotesPkg.contains(it) })
        assertFalse(DistractionPreset.BROWSERS.keywords.any { calculatorPkg.contains(it) })
    }

    @Test
    fun blockOverlayManager_emergencyPassLifecycle() {
        assertFalse(BlockOverlayManager.isEmergencyPassActive())

        // Grant 60s emergency pass
        BlockOverlayManager.grantEmergencyPass(60L)
        assertTrue(BlockOverlayManager.isEmergencyPassActive())
        assertTrue(BlockOverlayManager.emergencyPassUntilEpochMillis > System.currentTimeMillis())
    }

    @Test
    fun userPreferences_blockerDefaultsAreSensible() {
        val prefs = UserPreferences()
        assertFalse(prefs.appBlockerEnabled)
        assertFalse(prefs.blockDuringFocusOnly)
        assertTrue(prefs.emergencyPassEnabled)
        assertTrue(prefs.showQuoteOnBlock)
    }

    @Test
    fun voiceCommandHandler_parsesBlockerDeepLinks() {
        val action1 = VoiceCommandHandler.parseUri("youcan://blocker")
        assertEquals(VoiceCommandHandler.VoiceAction.OpenBlocker, action1)

        val action2 = VoiceCommandHandler.parseUri("youcan://shield")
        assertEquals(VoiceCommandHandler.VoiceAction.OpenBlocker, action2)
    }
}
