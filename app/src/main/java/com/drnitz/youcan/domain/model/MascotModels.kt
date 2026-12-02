package com.drnitz.youcan.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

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
    WARM("warm", "Warm & Caring", "Short, steady nudges when focus slips"),
    STRICT("strict", "Strict Coach", "Direct accountability with zero excuses"),
    PLAYFUL("playful", "Playful Buddy", "Light nudges that still pull you back"),
    CALM("calm", "Calm & Stoic", "Quiet resets back to your work");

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

enum class MascotTapAnimation {
    BOUNCE_HOP,
    WIGGLE_TILT,
    PURR_DOUBLE_BOP,
    SPIN_SPARKLE
}

enum class MascotReactionIcon {
    PAW,
    BOLT,
    SPA,
    HEART,
    SHIELD,
    TIMER,
    CHAT,
    STRENGTH
}

@Immutable
data class MascotTapReaction(
    val bubbleLine: String,
    val popBadge: String,
    val popIcon: MascotReactionIcon,
    val animationStyle: MascotTapAnimation
)

object MascotPrebuiltAssets {
    const val CAT_URI = "prebuilt://cat"
}

/**
 * Encodes and decodes a mascot's list of custom bubble messages inside the existing
 * Room String column without breaking single-line legacy records.
 */
object MascotCustomMessageCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(messages: List<String>): String {
        val cleaned = messages.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return ""
        if (cleaned.size == 1 && !cleaned.first().startsWith("[")) return cleaned.first()
        return json.encodeToString(ListSerializer(String.serializer()), cleaned)
    }

    fun decode(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("[")) {
            val decoded = runCatching {
                json.decodeFromString(ListSerializer(String.serializer()), trimmed)
            }.getOrNull()
            if (decoded != null) {
                return decoded.map { it.trim() }.filter { it.isNotEmpty() }
            }
        }
        return listOf(trimmed)
    }
}

@Immutable
data class MascotItem(
    val id: Long,
    val name: String,
    val relationship: MascotRelationship,
    val tone: MascotTone,
    val customLine: String = "",
    val customMessages: List<String> = emptyList(),
    val imagePath: String? = null,
    val thumbPath: String? = null,
    val isPrebuilt: Boolean = false,
    val stickerOutlineEnabled: Boolean = true,
    val createdAtMillis: Long = 0L
) {
    val isCatMascot: Boolean
        get() = imagePath == MascotPrebuiltAssets.CAT_URI || relationship == MascotRelationship.PET

    val resolvedCustomMessages: List<String>
        get() = if (customMessages.isNotEmpty()) {
            customMessages.map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            MascotCustomMessageCodec.decode(customLine)
        }
}

object MascotDialogueProvider {

    fun messageFor(
        mascot: MascotItem,
        context: MascotContext,
        subject: String = "",
        blockedAppName: String = "",
        reminderTitle: String = "",
        variationSeed: Int = 0
    ): String {
        val topic = subject.trim().ifEmpty { "your plan" }
        val app = blockedAppName.trim().ifEmpty { "that app" }
        val task = reminderTitle.trim().ifEmpty { "your block" }

        val customList = mascot.resolvedCustomMessages
        if (customList.isNotEmpty() && (context == MascotContext.BLOCKER_SHIELD || context == MascotContext.TIMER_RUNNING)) {
            val idx = Math.floorMod(variationSeed, customList.size)
            return formatTemplate(customList[idx], app = app, topic = topic)
        }

        return when (context) {
            MascotContext.BLOCKER_SHIELD -> {
                val options = blockerLines(mascot, app, topic)
                val index = Math.floorMod(variationSeed, options.size)
                options[index]
            }
            MascotContext.TIMER_RUNNING -> runningLine(mascot, topic)
            MascotContext.TIMER_BREAK -> breakLine(mascot)
            MascotContext.TIMER_IDLE -> idleLine(mascot, topic)
            MascotContext.REMINDER_ALERT -> reminderLine(mascot, task)
        }
    }

    /**
     * Short clickable starter messages shown in Creator / Edit dialogs.
     */
    fun blockerPresetTemplates(
        relationship: MascotRelationship,
        tone: MascotTone
    ): List<String> {
        val specific = when (relationship) {
            MascotRelationship.MOM -> listOf(
                "Put {app} down. Finish {topic} first.",
                "Not {app} now. Back to {topic}.",
                "Finish this block, then rest."
            )
            MascotRelationship.DAD -> listOf(
                "Drop {app}. {topic} won't finish itself.",
                "Five minutes here turns into an hour.",
                "Finish {topic} first. {app} can wait."
            )
            MascotRelationship.SIBLING -> listOf(
                "Caught you on {app}. Back to {topic}.",
                "Nice try. Close {app}.",
                "Finish {topic}, then scroll."
            )
            MascotRelationship.PET -> listOf(
                "Hey. Leave {app} closed.",
                "Eyes on {topic}. {app} can wait.",
                "Not {app} yet. Finish this block."
            )
            MascotRelationship.FRIEND -> listOf(
                "Hey, you said you'd lock into {topic}.",
                "Skip {app} now. Scroll after {topic}.",
                "Close {app}. Don't break the streak."
            )
            MascotRelationship.BOSS -> listOf(
                "Is {app} on your list right now?",
                "Close {app}. Wrap up {topic}.",
                "No {app} until {topic} is done."
            )
            MascotRelationship.TRAINER -> listOf(
                "No excuses. Drop {app}.",
                "Don't quit mid-set for {app}.",
                "Off {app} until the timer ends."
            )
            MascotRelationship.SELF -> listOf(
                "One quick look never stays quick.",
                "Skip {app} now. Relax tonight.",
                "Close {app}. Do the work."
            )
            MascotRelationship.PREBUILT -> listOf(
                "Close {app}. Back to {topic}.",
                "Not {app} right now.",
                "Finish {topic} first. {app} can wait."
            )
            MascotRelationship.OTHER -> listOf(
                "Close {app}. Back to {topic}.",
                "Five minutes turns into forty. Drop it.",
                "Finish {topic} first."
            )
        }

        val toneExtra = when (tone) {
            MascotTone.STRICT -> "Close {app}. Do {topic}."
            MascotTone.PLAYFUL -> "Busted. Back to {topic}."
            MascotTone.CALM -> "Put {app} down. Back to {topic}."
            MascotTone.WARM -> "Almost there. Leave {app} closed."
        }

        return (specific + toneExtra).distinct()
    }

    private fun formatTemplate(template: String, app: String, topic: String): String {
        return template
            .replace("{app}", app, ignoreCase = true)
            .replace("{topic}", topic, ignoreCase = true)
    }

    /**
     * Produces a fresh interactive tap reaction each time the user taps the mascot or bubble.
     * Kept direct and human with zero cat-sound or roleplay clichés.
     */
    fun tapReactionFor(
        mascot: MascotItem,
        tapCount: Int,
        subject: String = "",
        blockedAppName: String = ""
    ): MascotTapReaction {
        val topic = subject.trim().ifEmpty { "your plan" }
        val app = blockedAppName.trim().ifEmpty { "that app" }
        val animations = MascotTapAnimation.entries
        val animStyle = animations[Math.floorMod(tapCount - 1, animations.size)]

        val customFormatted = mascot.resolvedCustomMessages
            .map { formatTemplate(it, app = app, topic = topic) }

        val entries: List<Triple<MascotReactionIcon, String, String>> = when {
            mascot.relationship == MascotRelationship.PREBUILT -> listOf(
                Triple(MascotReactionIcon.SHIELD, "Not now", "Close $app. Back to $topic."),
                Triple(MascotReactionIcon.BOLT, "Stay put", "Zero scrolling until $topic is done."),
                Triple(MascotReactionIcon.STRENGTH, "Keep at it", "Don't trade your block for $app."),
                Triple(MascotReactionIcon.TIMER, "Almost there", "Finish this round first.")
            )
            mascot.tone == MascotTone.STRICT -> listOf(
                Triple(MascotReactionIcon.BOLT, "Stop", "Drop $app. Finish $topic."),
                Triple(MascotReactionIcon.SHIELD, "Locked", "Clock is running. Close $app."),
                Triple(MascotReactionIcon.STRENGTH, "One rep", "Put $app away right now."),
                Triple(MascotReactionIcon.TIMER, "Focus", "Eyes on $topic, not $app.")
            )
            mascot.tone == MascotTone.CALM -> listOf(
                Triple(MascotReactionIcon.SPA, "Breathe", "Put $app down. Back to $topic."),
                Triple(MascotReactionIcon.SPA, "Steady", "Nothing urgent lives in $app."),
                Triple(MascotReactionIcon.TIMER, "Reset", "Let $app go and keep going."),
                Triple(MascotReactionIcon.HEART, "One step", "Just open $topic again.")
            )
            else -> listOf(
                Triple(MascotReactionIcon.CHAT, "Nope", "Nice try. Close $app and finish $topic."),
                Triple(MascotReactionIcon.BOLT, "Back in", "Five minutes left in you. Skip $app."),
                Triple(MascotReactionIcon.STRENGTH, "Hold on", "Don't break your run for $app."),
                Triple(MascotReactionIcon.HEART, "Stick with it", "Finish $topic first. Scroll later.")
            )
        }

        val combined = if (customFormatted.isNotEmpty()) {
            val customEntries = customFormatted.mapIndexed { i, line ->
                val label = if (customFormatted.size == 1) "Your line" else "Line ${i + 1}"
                Triple(MascotReactionIcon.CHAT, label, line)
            }
            customEntries + entries
        } else {
            entries
        }

        val idx = Math.floorMod(tapCount - 1, combined.size)
        val (icon, badge, line) = combined[idx]
        return MascotTapReaction(
            bubbleLine = line,
            popBadge = badge,
            popIcon = icon,
            animationStyle = animStyle
        )
    }

    private fun blockerLines(mascot: MascotItem, app: String, topic: String): List<String> {
        return when (mascot.relationship) {
            MascotRelationship.PET -> when (mascot.tone) {
                MascotTone.STRICT -> listOf(
                    "Drop $app. Finish $topic first.",
                    "No $app. Eyes on $topic.",
                    "Close $app right now."
                )
                else -> listOf(
                    "Not $app right now. Back to $topic.",
                    "$app can wait. Wrap up $topic.",
                    "Close $app. Twenty minutes on $topic.",
                    "You picked $topic, not $app."
                )
            }
            MascotRelationship.MOM -> listOf(
                "Put $app away. Finish $topic first.",
                "Don't waste your block on $app.",
                "Opening $app won't help. Back to $topic.",
                "Not $app again. Take a real break after."
            )
            MascotRelationship.DAD -> listOf(
                "Put $app down. $topic won't finish itself.",
                "Five minutes on $app turns into an hour.",
                "Close $app. Knock out $topic first.",
                "Finish $topic. $app isn't going anywhere."
            )
            MascotRelationship.SIBLING -> listOf(
                "Caught you on $app. Close it.",
                "Nice try sneaking onto $app.",
                "Finish $topic first, then scroll.",
                "Seriously, $app again? Back to $topic."
            )
            MascotRelationship.FRIEND -> listOf(
                "Wait, weren't you doing $topic?",
                "Skip $app now. Scroll after $topic.",
                "Don't waste your block on $app.",
                "Close $app. You'll thank yourself tonight."
            )
            MascotRelationship.BOSS -> listOf(
                "Is $app on your schedule? Close it.",
                "Cut the tab-switching. Back to $topic.",
                "No $app until $topic is done.",
                "Clock's moving. Wrap up $topic."
            )
            MascotRelationship.TRAINER -> listOf(
                "No excuses. Drop $app.",
                "Don't quit mid-set for $app.",
                "No $app until the timer ends.",
                "Close $app and finish $topic."
            )
            MascotRelationship.SELF -> listOf(
                "One quick check never stays quick.",
                "Skip $app now so tonight is yours.",
                "Close $app. Stick with $topic.",
                "Future you wants $topic done."
            )
            MascotRelationship.PREBUILT -> listOf(
                "Close $app. Back to $topic.",
                "Five minutes on $app breaks your run.",
                "Step out of $app right now.",
                "Leave $app closed until $topic is done."
            )
            MascotRelationship.OTHER -> when (mascot.tone) {
                MascotTone.STRICT -> listOf(
                    "Close $app now. Do $topic.",
                    "Put $app away. Finish $topic.",
                    "Get off $app and stick to the plan."
                )
                MascotTone.PLAYFUL -> listOf(
                    "Busted. Step away from $app.",
                    "Wrong app. Back to $topic.",
                    "Nice try. Close $app."
                )
                MascotTone.CALM -> listOf(
                    "Put $app down. Return to $topic.",
                    "Nothing urgent waits in $app.",
                    "Skip $app and continue $topic."
                )
                MascotTone.WARM -> listOf(
                    "Close $app. Keep going with $topic.",
                    "You started $topic. Stick with it.",
                    "Finish $topic first, then take a real break."
                )
            }
        }
    }

    private fun runningLine(mascot: MascotItem, topic: String): String {
        return when (mascot.relationship) {
            MascotRelationship.PREBUILT -> "Head down. Keep working on $topic."
            MascotRelationship.PET -> "Stay with $topic. Almost there."
            MascotRelationship.MOM -> "You showed up today. Keep going on $topic."
            MascotRelationship.DAD -> "Phone away. Finish $topic strong."
            MascotRelationship.BOSS, MascotRelationship.TRAINER -> "Keep pace. Finish $topic clean."
            MascotRelationship.SELF -> "This hour buys peace tonight."
            else -> when (mascot.tone) {
                MascotTone.STRICT -> "Stay on task until the bell."
                MascotTone.PLAYFUL -> "Locked onto $topic. Hold the run."
                MascotTone.CALM -> "One step at a time on $topic."
                MascotTone.WARM -> "Keep this pace going."
            }
        }
    }

    private fun breakLine(mascot: MascotItem): String {
        return when (mascot.relationship) {
            MascotRelationship.PREBUILT -> "Drink water. Rest your eyes for a bit."
            MascotRelationship.PET -> "Step away for a minute. Stretch."
            else -> "Grab water, stand up, breathe."
        }
    }

    private fun idleLine(mascot: MascotItem, topic: String): String {
        return when (mascot.relationship) {
            MascotRelationship.PREBUILT -> "Ready when you are. Let's do $topic."
            MascotRelationship.DAD, MascotRelationship.BOSS, MascotRelationship.TRAINER ->
                "Clock's waiting. Start $topic."
            MascotRelationship.PET -> "Hit Start whenever you're set."
            else -> "Hit Start and lock into $topic."
        }
    }

    private fun reminderLine(mascot: MascotItem, task: String): String {
        return when (mascot.tone) {
            MascotTone.STRICT -> "${mascot.name}: Time for $task. Start now."
            MascotTone.PLAYFUL -> "${mascot.name}: Up next, $task."
            MascotTone.CALM -> "${mascot.name}: Time for $task."
            MascotTone.WARM -> "${mascot.name}: Ready for $task."
        }
    }
}

/**
 * Pure Kotlin alpha-mask segment brush with soft outer feathering so fast touch swipes erase
 * or restore continuously without dotted gaps.
 */
object MascotMaskBrush {
    fun applySegment(
        mask: FloatArray,
        size: Int,
        fromNormX: Float,
        fromNormY: Float,
        toNormX: Float,
        toNormY: Float,
        radiusNorm: Float,
        erase: Boolean
    ) {
        if (mask.size < size * size || size <= 0) return
        val xStart = fromNormX.coerceIn(0f, 1f) * size
        val yStart = fromNormY.coerceIn(0f, 1f) * size
        val xEnd = toNormX.coerceIn(0f, 1f) * size
        val yEnd = toNormY.coerceIn(0f, 1f) * size
        val r = (radiusNorm.coerceIn(0.015f, 0.20f) * size).coerceAtLeast(4f)
        val targetVal = if (erase) 0f else 1f

        val segDist = kotlin.math.hypot((xEnd - xStart).toDouble(), (yEnd - yStart).toDouble()).toFloat()
        val stepPx = (r * 0.30f).coerceAtLeast(1.5f)
        val steps = kotlin.math.max(1, kotlin.math.ceil((segDist / stepPx).toDouble()).toInt())

        for (s in 0..steps) {
            val t = if (steps == 0) 1f else s.toFloat() / steps.toFloat()
            val cx = xStart + (xEnd - xStart) * t
            val cy = yStart + (yEnd - yStart) * t
            stampCircle(mask, size, cx, cy, r, targetVal)
        }
    }

    private fun stampCircle(
        mask: FloatArray,
        size: Int,
        cx: Float,
        cy: Float,
        r: Float,
        targetVal: Float
    ) {
        val x0 = kotlin.math.max(0, kotlin.math.floor((cx - r).toDouble()).toInt())
        val x1 = kotlin.math.min(size - 1, kotlin.math.ceil((cx + r).toDouble()).toInt())
        val y0 = kotlin.math.max(0, kotlin.math.floor((cy - r).toDouble()).toInt())
        val y1 = kotlin.math.min(size - 1, kotlin.math.ceil((cy + r).toDouble()).toInt())
        val coreRatio = 0.65f
        for (y in y0..y1) {
            val dy = y - cy
            val rowOffset = y * size
            for (x in x0..x1) {
                val dist = kotlin.math.hypot((x - cx).toDouble(), dy.toDouble()).toFloat()
                if (dist <= r) {
                    val normD = dist / r
                    val strength = if (normD <= coreRatio) {
                        0.96f
                    } else {
                        ((1f - normD) / (1f - coreRatio)).coerceIn(0f, 1f) * 0.90f
                    }
                    val idx = rowOffset + x
                    mask[idx] = (mask[idx] + (targetVal - mask[idx]) * strength).coerceIn(0f, 1f)
                }
            }
        }
    }
}
