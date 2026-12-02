package com.drnitz.youcan.voice

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.drnitz.youcan.service.timer.FocusTimerService

object VoiceCommandHandler {

    sealed class VoiceAction {
        data class StartTimer(val minutes: Int = 25, val subject: String = "General Study") : VoiceAction()
        object PauseTimer : VoiceAction()
        object ResumeTimer : VoiceAction()
        object StopTimer : VoiceAction()
        object OpenTimer : VoiceAction()
        object AddCountdown : VoiceAction()
        object OpenCountdowns : VoiceAction()
        object AddReminder : VoiceAction()
        object OpenReminders : VoiceAction()
        object OpenTasks : VoiceAction()
        object AddTask : VoiceAction()
        object OpenStreaks : VoiceAction()
        object OpenUsage : VoiceAction()
        object OpenStats : VoiceAction()
        object OpenWidgetStudio : VoiceAction()
        object OpenBlocker : VoiceAction()
        object OpenSettings : VoiceAction()
        object OpenHome : VoiceAction()
        object None : VoiceAction()
    }

    fun parseUri(uriString: String?): VoiceAction {
        if (uriString.isNullOrBlank()) return VoiceAction.None
        val encoded = uriString.replace(" ", "%20")
        val uri = try { java.net.URI(encoded) } catch (_: Exception) { return VoiceAction.None }
        if (uri.scheme != "youcan") return VoiceAction.None

        val host = uri.host ?: ""
        val path = uri.path ?: ""
        val query = uri.rawQuery ?: ""
        val queryParams = query.split("&").mapNotNull {
            val idx = it.indexOf('=')
            if (idx > 0) it.substring(0, idx) to it.substring(idx + 1) else null
        }.toMap()

        return when {
            host == "timer" && (path.contains("start") || queryParams.containsKey("start")) -> {
                val minutes = queryParams["minutes"]?.toIntOrNull()?.coerceIn(1, 240) ?: 25
                val rawSubject = queryParams["subject"]
                val subject = if (rawSubject.isNullOrBlank()) {
                    "General Study"
                } else {
                    runCatching { java.net.URLDecoder.decode(rawSubject, "UTF-8") }
                        .getOrElse { rawSubject.replace("%20", " ").replace("+", " ") }
                        .ifBlank { "General Study" }
                }
                VoiceAction.StartTimer(minutes, subject)
            }
            host == "timer" && path.contains("pause") -> VoiceAction.PauseTimer
            host == "timer" && path.contains("resume") -> VoiceAction.ResumeTimer
            host == "timer" && path.contains("stop") -> VoiceAction.StopTimer
            host == "timer" -> VoiceAction.OpenTimer
            (host == "countdown" || host == "countdowns") && path.contains("add") -> VoiceAction.AddCountdown
            host == "countdown" || host == "countdowns" -> VoiceAction.OpenCountdowns
            (host == "reminder" || host == "reminders") && path.contains("add") -> VoiceAction.AddReminder
            host == "reminder" || host == "reminders" -> VoiceAction.OpenReminders
            (host == "task" || host == "tasks") && path.contains("add") -> VoiceAction.AddTask
            host == "tasks" || host == "task" -> VoiceAction.OpenTasks
            host == "streak" || host == "streaks" -> VoiceAction.OpenStreaks
            host == "usage" -> VoiceAction.OpenUsage
            host == "stats" || host == "analytics" -> VoiceAction.OpenStats
            host == "widget" || host == "widgets" || host == "studio" -> VoiceAction.OpenWidgetStudio
            host == "blocker" || host == "shield" -> VoiceAction.OpenBlocker
            host == "settings" || host == "setting" -> VoiceAction.OpenSettings
            host == "home" || host == "quote" || host == "quotes" -> VoiceAction.OpenHome
            else -> VoiceAction.None
        }
    }

    fun parseIntent(intent: Intent?): VoiceAction {
        return parseUri(intent?.dataString)
    }

    fun executeAction(context: Context, action: VoiceAction) {
        when (action) {
            is VoiceAction.StartTimer -> {
                FocusTimerService.startTimer(
                    context = context,
                    subject = action.subject,
                    customDurationMinutes = action.minutes.takeIf { it > 0 }
                )
            }
            is VoiceAction.PauseTimer -> {
                FocusTimerService.pauseTimer(context)
            }
            is VoiceAction.ResumeTimer -> {
                FocusTimerService.resumeTimer(context)
            }
            is VoiceAction.StopTimer -> {
                FocusTimerService.stopTimer(context)
            }
            else -> {}
        }
    }
}
