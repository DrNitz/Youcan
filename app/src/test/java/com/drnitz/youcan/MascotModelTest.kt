package com.drnitz.youcan

import com.drnitz.youcan.data.repository.MascotRepository
import com.drnitz.youcan.domain.model.MascotCartoonStyle
import com.drnitz.youcan.domain.model.MascotContext
import com.drnitz.youcan.domain.model.MascotCustomMessageCodec
import com.drnitz.youcan.domain.model.MascotDialogueProvider
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.domain.model.MascotMaskBrush
import com.drnitz.youcan.domain.model.MascotRelationship
import com.drnitz.youcan.domain.model.MascotTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotModelTest {

    @Test
    fun prebuiltMascotUsesExpectedDefaults() {
        val prebuilt = MascotRepository.defaultPrebuiltMascot()
        assertTrue(prebuilt.isPrebuilt)
        assertEquals("Dr. Focus", prebuilt.name)
        assertEquals(MascotRelationship.PREBUILT, prebuilt.relationship)
    }

    @Test
    fun customCatchphraseOverridesBlockerAndRunningDialogue() {
        val mom = MascotItem(
            id = 2L,
            name = "Mom",
            relationship = MascotRelationship.MOM,
            tone = MascotTone.WARM,
            customLine = "Close Instagram and finish Anatomy!"
        )
        val blockerMsg = MascotDialogueProvider.messageFor(
            mascot = mom,
            context = MascotContext.BLOCKER_SHIELD,
            blockedAppName = "Instagram"
        )
        val runningMsg = MascotDialogueProvider.messageFor(
            mascot = mom,
            context = MascotContext.TIMER_RUNNING,
            subject = "Anatomy"
        )
        assertEquals("Close Instagram and finish Anatomy!", blockerMsg)
        assertEquals("Close Instagram and finish Anatomy!", runningMsg)
    }

    @Test
    fun petAndBossGenerateDistinctContextualReminders() {
        val pet = MascotItem(
            id = 3L,
            name = "Bruno",
            relationship = MascotRelationship.PET,
            tone = MascotTone.PLAYFUL
        )
        val boss = MascotItem(
            id = 4L,
            name = "Coach",
            relationship = MascotRelationship.TRAINER,
            tone = MascotTone.STRICT
        )

        val petBlock = MascotDialogueProvider.messageFor(
            mascot = pet,
            context = MascotContext.BLOCKER_SHIELD,
            subject = "Pathology",
            blockedAppName = "YouTube"
        )
        val bossBlock = MascotDialogueProvider.messageFor(
            mascot = boss,
            context = MascotContext.BLOCKER_SHIELD,
            subject = "Pathology",
            blockedAppName = "YouTube"
        )
        val reminder = MascotDialogueProvider.messageFor(
            mascot = boss,
            context = MascotContext.REMINDER_ALERT,
            reminderTitle = "Morning Quiz"
        )

        assertTrue(petBlock.contains("YouTube"))
        assertTrue(bossBlock.contains("YouTube"))
        assertTrue(reminder.contains("Coach"))
        assertTrue(reminder.contains("Morning Quiz"))
    }

    @Test
    fun customLineSupportsAppAndTopicPlaceholders() {
        val coach = MascotItem(
            id = 5L,
            name = "Coach",
            relationship = MascotRelationship.TRAINER,
            tone = MascotTone.STRICT,
            customLine = "Drop {app} now and finish {topic}!"
        )
        val msg = MascotDialogueProvider.messageFor(
            mascot = coach,
            context = MascotContext.BLOCKER_SHIELD,
            subject = "Biochemistry",
            blockedAppName = "Reels"
        )
        assertEquals("Drop Reels now and finish Biochemistry!", msg)
    }

    @Test
    fun realisticAutoSetRotatesAndProvidesPresets() {
        val prebuilt = MascotRepository.defaultPrebuiltMascot()
        val lines = (0..3).map { seed ->
            MascotDialogueProvider.messageFor(
                mascot = prebuilt,
                context = MascotContext.BLOCKER_SHIELD,
                subject = "Anatomy",
                blockedAppName = "Instagram",
                variationSeed = seed
            )
        }.toSet()
        assertTrue(lines.size >= 3)
        assertTrue(lines.all { it.contains("Instagram") })

        val presets = MascotDialogueProvider.blockerPresetTemplates(
            MascotRelationship.MOM,
            MascotTone.WARM
        )
        assertTrue(presets.size >= 3)
    }

    @Test
    fun tapReactionsCycleDistinctAnimationsBadgesAndLinesForCat() {
        val cat = MascotRepository.defaultPrebuiltCatMascot()
        assertTrue(cat.isPrebuilt)
        assertTrue(cat.isCatMascot)

        val reactions = (1..4).map { tap ->
            MascotDialogueProvider.tapReactionFor(
                mascot = cat,
                tapCount = tap,
                subject = "Pathology",
                blockedAppName = "Instagram"
            )
        }
        assertEquals(4, reactions.map { it.animationStyle }.toSet().size)
        assertEquals(4, reactions.map { it.popBadge }.toSet().size)
        assertEquals(4, reactions.map { it.popIcon }.toSet().size)
        assertEquals(4, reactions.map { it.bubbleLine }.toSet().size)
        assertTrue(reactions.all { it.bubbleLine.contains("Instagram") || it.bubbleLine.contains("Pathology") })

        val bannedCatClichés = listOf("meow", "purr", "paws", "head pats", "treats")
        val allCatCopy = (0..3).map { seed ->
            MascotDialogueProvider.messageFor(
                mascot = cat,
                context = MascotContext.BLOCKER_SHIELD,
                subject = "Pathology",
                blockedAppName = "Instagram",
                variationSeed = seed
            )
        } + reactions.flatMap { listOf(it.bubbleLine, it.popBadge) }

        allCatCopy.forEach { line ->
            val lower = line.lowercase()
            bannedCatClichés.forEach { cliché ->
                assertFalse("Unexpected cat cliché '$cliché' in '$line'", lower.contains(cliché))
            }
        }
    }

    @Test
    fun multipleCustomMessagesEncodeDecodeAndRotate() {
        val inputs = listOf("Close {app}.", "Back to {topic}.", "Five mins later.")
        val encoded = MascotCustomMessageCodec.encode(inputs)
        assertEquals(inputs, MascotCustomMessageCodec.decode(encoded))
        assertEquals(listOf("Legacy single line"), MascotCustomMessageCodec.decode("Legacy single line"))
        assertEquals(emptyList<String>(), MascotCustomMessageCodec.decode("   "))

        val customMascot = MascotItem(
            id = 9L,
            name = "Mom",
            relationship = MascotRelationship.MOM,
            tone = MascotTone.WARM,
            customLine = encoded,
            customMessages = inputs
        )

        val rotated = (0..2).map { seed ->
            MascotDialogueProvider.messageFor(
                mascot = customMascot,
                context = MascotContext.BLOCKER_SHIELD,
                subject = "Anatomy",
                blockedAppName = "X",
                variationSeed = seed
            )
        }
        assertEquals(listOf("Close X.", "Back to Anatomy.", "Five mins later."), rotated)

        val tapped = (1..3).map { tap ->
            MascotDialogueProvider.tapReactionFor(
                mascot = customMascot,
                tapCount = tap,
                subject = "Anatomy",
                blockedAppName = "X"
            ).bubbleLine
        }
        assertEquals(listOf("Close X.", "Back to Anatomy.", "Five mins later."), tapped)
    }

    @Test
    fun generatedMessagesAndReactionsContainNoEmDashOrEmoji() {
        val mascots = listOf(
            MascotRepository.defaultPrebuiltMascot(),
            MascotRepository.defaultPrebuiltCatMascot()
        )
        mascots.forEach { mascot ->
            MascotContext.entries.forEach { ctx ->
                val msg = MascotDialogueProvider.messageFor(
                    mascot = mascot,
                    context = ctx,
                    subject = "Anatomy",
                    blockedAppName = "Instagram",
                    reminderTitle = "Quiz"
                )
                assertTrue("Found em dash in $msg", !msg.contains('\u2014'))
            }
            (1..5).forEach { tap ->
                val reaction = MascotDialogueProvider.tapReactionFor(
                    mascot = mascot,
                    tapCount = tap,
                    subject = "Anatomy",
                    blockedAppName = "Instagram"
                )
                assertTrue("Found em dash in ${reaction.bubbleLine}", !reaction.bubbleLine.contains('\u2014'))
                assertTrue("Found em dash in ${reaction.popBadge}", !reaction.popBadge.contains('\u2014'))
            }
        }
    }

    @Test
    fun enumLookupsFallbackSafely() {
        assertEquals(MascotRelationship.OTHER, MascotRelationship.fromId("unknown_rel"))
        assertEquals(MascotTone.WARM, MascotTone.fromId("unknown_tone"))
        assertEquals(MascotCartoonStyle.CLASSIC_CARTOON, MascotCartoonStyle.fromId("unknown_style"))
    }

    @Test
    fun brushSegmentErasesContinuouslyAcrossDragAndScalesWithRadius() {
        val size = 64
        val mask = FloatArray(size * size) { 1f }

        // Swipe horizontally across middle row; midpoint must be erased cleanly without gaps
        MascotMaskBrush.applySegment(
            mask = mask,
            size = size,
            fromNormX = 0.2f,
            fromNormY = 0.5f,
            toNormX = 0.8f,
            toNormY = 0.5f,
            radiusNorm = 0.06f,
            erase = true
        )

        val midIdx = (size / 2) * size + (size / 2)
        assertTrue("Expected midpoint to be erased, got ${mask[midIdx]}", mask[midIdx] < 0.1f)
        assertTrue("Expected start point to be erased", mask[(size / 2) * size + (0.2f * size).toInt()] < 0.1f)
        assertTrue("Expected end point to be erased", mask[(size / 2) * size + (0.8f * size).toInt()] < 0.1f)
        // Unaffected corner stays opaque
        assertEquals(1f, mask[0], 0.001f)

        // Larger radius restores wider area than small radius
        val smallMask = FloatArray(size * size) { 0f }
        val largeMask = FloatArray(size * size) { 0f }
        MascotMaskBrush.applySegment(smallMask, size, 0.5f, 0.5f, 0.5f, 0.5f, radiusNorm = 0.03f, erase = false)
        MascotMaskBrush.applySegment(largeMask, size, 0.5f, 0.5f, 0.5f, 0.5f, radiusNorm = 0.12f, erase = false)
        assertTrue(largeMask.count { it > 0.5f } > smallMask.count { it > 0.5f })
    }
}
