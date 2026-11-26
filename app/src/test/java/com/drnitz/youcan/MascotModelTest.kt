package com.drnitz.youcan

import com.drnitz.youcan.data.repository.MascotRepository
import com.drnitz.youcan.domain.model.MascotCartoonStyle
import com.drnitz.youcan.domain.model.MascotContext
import com.drnitz.youcan.domain.model.MascotDialogueProvider
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.domain.model.MascotRelationship
import com.drnitz.youcan.domain.model.MascotTone
import org.junit.Assert.assertEquals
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
    fun enumLookupsFallbackSafely() {
        assertEquals(MascotRelationship.OTHER, MascotRelationship.fromId("unknown_rel"))
        assertEquals(MascotTone.WARM, MascotTone.fromId("unknown_tone"))
        assertEquals(MascotCartoonStyle.CLASSIC_CARTOON, MascotCartoonStyle.fromId("unknown_style"))
    }
}
