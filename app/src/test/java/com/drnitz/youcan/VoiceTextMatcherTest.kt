package com.drnitz.youcan

import com.drnitz.youcan.core.ai.VoiceModelDownloadState
import com.drnitz.youcan.core.ai.VoiceTextMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTextMatcherTest {

    @Test
    fun testExactAndFuzzyEntityMatching() {
        val candidates = listOf("Final Anatomy Exam", "Biochemistry Quiz", "Physics Lab")

        val exact = VoiceTextMatcher.bestEntityMatch("anatomy", candidates)
        assertNotNull(exact)
        assertEquals("Final Anatomy Exam", exact?.first)

        val fuzzy = VoiceTextMatcher.bestEntityMatch("anna tomy", candidates)
        assertNotNull(fuzzy)
        assertEquals("Final Anatomy Exam", fuzzy?.first)

        val unrelated = VoiceTextMatcher.bestEntityMatch("history essay", candidates)
        assertNull(unrelated)
    }

    @Test
    fun testSimilarityBounds() {
        assertEquals(1f, VoiceTextMatcher.similarity("Countdown", "countdown"), 0.001f)
        assertTrue(VoiceTextMatcher.similarity("countdown", "count down") > 0.8f)
        assertEquals(0f, VoiceTextMatcher.similarity("", "anatomy"), 0.001f)
    }

    @Test
    fun testDownloadStateProgressBounds() {
        val downloading = VoiceModelDownloadState.Downloading(
            progress = 0.5f,
            downloadedBytes = 35_000_000L,
            totalBytes = 70_000_000L,
            currentFileName = "encoder.onnx"
        )
        assertEquals(0.5f, downloading.progress, 0.001f)
    }
}
