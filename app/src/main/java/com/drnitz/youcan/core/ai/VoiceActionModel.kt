package com.drnitz.youcan.core.ai

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class VoiceIntentType {
    COUNTDOWN,
    TASK,
    REMINDER,
    FOCUS_TIMER,
    READ_AGENDA,
    QUERY_COUNTDOWN,
    CONTROL_TIMER,
    UNKNOWN
}

enum class TimerControlAction {
    START,
    PAUSE,
    RESUME,
    STOP,
    NONE
}

data class SpeechCandidate(
    val text: String,
    val confidence: Float? = null
)

data class VoiceContext(
    val countdownTitles: List<String> = emptyList(),
    val subjects: List<String> = emptyList(),
    val taskTitles: List<String> = emptyList()
)

data class ParsedVoiceAction(
    val rawTranscript: String,
    val intent: VoiceIntentType,
    val title: String,
    val targetDateTime: LocalDateTime?,
    val durationMinutes: Int = 25,
    val priority: String = "MEDIUM",
    val timerControlAction: TimerControlAction = TimerControlAction.NONE,
    val confidence: Float = 1.0f,
    val subject: String = "",
    val matchedAlternatives: List<String> = emptyList(),
    val missingSlotPrompt: String? = null,
    val hasExplicitDate: Boolean = false,
    val hasExplicitTime: Boolean = false,
    val hasExplicitDuration: Boolean = false
) {
    fun isCompleteForAutoSave(): Boolean {
        val hasTitle = title.isNotBlank() &&
            !title.equals("Untitled", ignoreCase = true) &&
            !title.equals("Milestone", ignoreCase = true)
        if (!hasTitle || confidence < 0.75f || missingSlotPrompt != null) return false

        return when (intent) {
            VoiceIntentType.COUNTDOWN -> hasExplicitDate
            VoiceIntentType.TASK,
            VoiceIntentType.REMINDER -> hasExplicitDate && hasExplicitTime
            VoiceIntentType.FOCUS_TIMER -> hasExplicitDuration && durationMinutes > 0
            VoiceIntentType.READ_AGENDA,
            VoiceIntentType.QUERY_COUNTDOWN,
            VoiceIntentType.CONTROL_TIMER,
            VoiceIntentType.UNKNOWN -> false
        }
    }
    val targetEpochMillis: Long
        get() = targetDateTime?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
            ?: (System.currentTimeMillis() + 86_400_000L * 7)

    val targetEpochDay: Long
        get() = targetDateTime?.toLocalDate()?.toEpochDay()
            ?: LocalDate.now().toEpochDay()

    val hour: Int
        get() = targetDateTime?.hour ?: 9

    val minute: Int
        get() = targetDateTime?.minute ?: 0

    fun formattedDateSummary(): String {
        val dt = targetDateTime ?: return "Not specified"
        val formatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy • h:mm a")
        return dt.format(formatter)
    }
}
