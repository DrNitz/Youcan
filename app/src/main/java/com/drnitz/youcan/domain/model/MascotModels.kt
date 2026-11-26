package com.drnitz.youcan.domain.model

import androidx.compose.runtime.Immutable

enum class MascotRelationship(
    val id: String,
    val label: String,
    val defaultName: String,
    val defaultTone: MascotTone
) {
    PREBUILT("prebuilt", "Coach", "Dr. Focus", MascotTone.WARM),
    SELF("self", "Future Me", "Future Me", MascotTone.CALM),
    MOM("mom", "Mom", "Mom", MascotTone.WARM),
    DAD("dad", "Dad", "Dad", MascotTone.STRICT),
    SIBLING("sibling", "Sibling", "Sis / Bro", MascotTone.PLAYFUL),
    PET("pet", "Pet", "Buddy", MascotTone.PLAYFUL),
    FRIEND("friend", "Friend", "Bestie", MascotTone.PLAYFUL),
    BOSS("boss", "Boss", "Boss", MascotTone.STRICT),
    TRAINER("trainer", "Trainer", "Coach", MascotTone.STRICT),
    OTHER("other", "Someone Else", "Mentor", MascotTone.WARM);

    companion object {
        fun fromId(id: String): MascotRelationship =
            entries.find { it.id == id } ?: OTHER
    }
}

enum class MascotTone(val id: String, val label: String, val subtitle: String) {
    WARM("warm", "Warm & Caring", "Gentle reminders that keep you grounded"),
    STRICT("strict", "Strict Coach", "No-excuses accountability to stay on schedule"),
    PLAYFUL("playful", "Playful Buddy", "Lighthearted nudges with real energy"),
    CALM("calm", "Calm & Stoic", "Quiet discipline and steady focus");

    companion object {
        fun fromId(id: String): MascotTone =
            entries.find { it.id == id } ?: WARM
    }
}

enum class MascotCartoonStyle(
    val id: String,
    val label: String,
    val subtitle: String
) {
    CLASSIC_CARTOON("classic_cartoon", "Cartoon", "White-box neural cartoon (people, pets & all)"),
    ANIME_PORTRAIT("anime_portrait", "Anime", "AnimeGANv2 portrait illustration"),
    COMIC_INK("comic_ink", "Comic Ink", "Instant bold cel-shaded ink filter"),
    STICKER_ORIGINAL("sticker_original", "Clean Cutout", "Transparent photo sticker only");

    companion object {
        fun fromId(id: String): MascotCartoonStyle =
            entries.find { it.id == id } ?: CLASSIC_CARTOON
    }
}

enum class MascotContext {
    TIMER_IDLE,
    TIMER_RUNNING,
    TIMER_BREAK,
    BLOCKER_SHIELD,
    REMINDER_ALERT
}

@Immutable
data class MascotItem(
    val id: Long,
    val name: String,
    val relationship: MascotRelationship,
    val tone: MascotTone,
    val customLine: String = "",
    val imagePath: String? = null,
    val thumbPath: String? = null,
    val isPrebuilt: Boolean = false,
    val stickerOutlineEnabled: Boolean = true,
    val createdAtMillis: Long = 0L
)

object MascotDialogueProvider {

    fun messageFor(
        mascot: MascotItem,
        context: MascotContext,
        subject: String = "",
        blockedAppName: String = "",
        reminderTitle: String = ""
    ): String {
        val cleanCustom = mascot.customLine.trim()
        if (cleanCustom.isNotEmpty() && (context == MascotContext.BLOCKER_SHIELD || context == MascotContext.TIMER_RUNNING)) {
            return cleanCustom
        }

        val topic = subject.trim().ifEmpty { "your session" }
        val app = blockedAppName.trim().ifEmpty { "that app" }
        val task = reminderTitle.trim().ifEmpty { "your scheduled block" }

        return when (context) {
            MascotContext.BLOCKER_SHIELD -> blockerLine(mascot, app, topic)
            MascotContext.TIMER_RUNNING -> runningLine(mascot, topic)
            MascotContext.TIMER_BREAK -> breakLine(mascot)
            MascotContext.TIMER_IDLE -> idleLine(mascot, topic)
            MascotContext.REMINDER_ALERT -> reminderLine(mascot, task)
        }
    }

    private fun blockerLine(mascot: MascotItem, app: String, topic: String): String {
        return when (mascot.relationship) {
            MascotRelationship.PET -> when (mascot.tone) {
                MascotTone.STRICT -> "Drop $app right now. Finish $topic first, treats later."
                else -> "Hey! Eyes back on $topic—close $app so we can play later."
            }
            MascotRelationship.MOM -> "Don't let $app steal your time. Finish $topic, I believe in you."
            MascotRelationship.DAD -> "Put $app away and stick to your schedule. $topic won't finish itself."
            MascotRelationship.BOSS -> "Is $app on the schedule? Close it and get back to $topic."
            MascotRelationship.TRAINER -> "Zero excuses. Close $app and finish this $topic rep!"
            MascotRelationship.SELF -> "Future you is counting on this hour. Leave $app and finish $topic."
            MascotRelationship.PREBUILT -> "Prescribed focus check: close $app and protect your $topic flow."
            else -> when (mascot.tone) {
                MascotTone.STRICT -> "Close $app now. Stay locked in on $topic."
                MascotTone.PLAYFUL -> "Busted! Step away from $app and wrap up $topic."
                MascotTone.CALM -> "Pause. Let $app go and return gently to $topic."
                MascotTone.WARM -> "Hey, stay on schedule—close $app and keep going with $topic."
            }
        }
    }

    private fun runningLine(mascot: MascotItem, topic: String): String {
        return when (mascot.relationship) {
            MascotRelationship.PREBUILT -> "Steady vitals, sharp mind. Stay locked on $topic."
            MascotRelationship.PET -> "Sitting right here beside you while you crush $topic."
            MascotRelationship.MOM -> "Proud of you for showing up today. Keep going with $topic!"
            MascotRelationship.DAD -> "Head down, phone away. Finish $topic strong."
            MascotRelationship.BOSS, MascotRelationship.TRAINER -> "Keep the pace up—stay on schedule for $topic."
            MascotRelationship.SELF -> "Every focused minute right now buys peace of mind later."
            else -> when (mascot.tone) {
                MascotTone.STRICT -> "Stay on task. No checking notifications until the bell."
                MascotTone.PLAYFUL -> "We're locked in on $topic—don't break the streak!"
                MascotTone.CALM -> "Breathe, focus, one step at a time on $topic."
                MascotTone.WARM -> "You're doing great—keep this momentum going."
            }
        }
    }

    private fun breakLine(mascot: MascotItem): String {
        return when (mascot.relationship) {
            MascotRelationship.PREBUILT -> "Doctor's orders: sip some water, rest your eyes, stretch."
            MascotRelationship.PET -> "Break time! Stretch your legs before the next round."
            else -> "Quick recharge—hydrate, breathe, then we go again."
        }
    }

    private fun idleLine(mascot: MascotItem, topic: String): String {
        return when (mascot.relationship) {
            MascotRelationship.PREBUILT -> "Ready for rounds? Let's start $topic on schedule."
            MascotRelationship.DAD, MascotRelationship.BOSS, MascotRelationship.TRAINER ->
                "Clock's waiting. Hit Start and knock out $topic."
            MascotRelationship.PET -> "Ready when you are! Tap Start to lock in."
            else -> "Ready to focus with you—hit Start whenever you're set."
        }
    }

    private fun reminderLine(mascot: MascotItem, task: String): String {
        return when (mascot.tone) {
            MascotTone.STRICT -> "${mascot.name}: Stay on schedule — time for $task."
            MascotTone.PLAYFUL -> "${mascot.name}: Knock-knock! It's time for $task!"
            MascotTone.CALM -> "${mascot.name}: Gentle nudge for $task."
            MascotTone.WARM -> "${mascot.name}: You've got this — time for $task."
        }
    }
}
