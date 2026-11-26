package com.drnitz.youcan.domain.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Breakdown of remaining time to a countdown target:
 * Months, Days, Hours, Minutes, Seconds.
 */
data class CountdownTimeRemaining(
    val months: Long,
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val seconds: Long,
    val totalSeconds: Long,
    val isPast: Boolean
) {
    /**
     * Compact human-readable summary, e.g. "2mo 14d left", "5d 12h left", "3h 25m left", "45s left"
     */
    fun toCompactString(): String {
        if (isPast) return "Passed"
        return when {
            months > 0 && days > 0 -> "${months}mo ${days}d left"
            months > 0 -> "${months}mo left"
            days > 0 && hours > 0 -> "${days}d ${hours}h left"
            days > 0 -> "${days}d left"
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m left"
            hours > 0 -> "${hours}h left"
            minutes > 0 -> "${minutes}m left"
            else -> "${seconds}s left"
        }
    }

    /**
     * Detailed human-readable phrase, e.g. "2 months, 14 days, 6 hours"
     */
    fun toFullString(): String {
        if (isPast) return "Deadline has passed"
        val parts = mutableListOf<String>()
        if (months > 0) parts.add("$months ${if (months == 1L) "month" else "months"}")
        if (days > 0) parts.add("$days ${if (days == 1L) "day" else "days"}")
        if (hours > 0) parts.add("$hours ${if (hours == 1L) "hour" else "hours"}")
        if (minutes > 0 && months == 0L) parts.add("$minutes ${if (minutes == 1L) "min" else "mins"}")
        if (parts.isEmpty()) parts.add("$seconds secs")
        return parts.joinToString(", ") + " remaining"
    }
}

object CountdownTimeCalculator {

    fun calculate(
        targetEpochMillis: Long,
        currentEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): CountdownTimeRemaining {
        if (currentEpochMillis >= targetEpochMillis) {
            return CountdownTimeRemaining(
                months = 0,
                days = 0,
                hours = 0,
                minutes = 0,
                seconds = 0,
                totalSeconds = 0,
                isPast = true
            )
        }

        val totalSeconds = (targetEpochMillis - currentEpochMillis) / 1000

        val now = LocalDateTime.ofInstant(Instant.ofEpochMilli(currentEpochMillis), zoneId)
        val target = LocalDateTime.ofInstant(Instant.ofEpochMilli(targetEpochMillis), zoneId)

        var temp = now

        // 1. Months
        val months = ChronoUnit.MONTHS.between(temp, target)
        if (months > 0) {
            temp = temp.plusMonths(months)
        }

        // 2. Days
        val days = ChronoUnit.DAYS.between(temp, target)
        if (days > 0) {
            temp = temp.plusDays(days)
        }

        // 3. Hours
        val hours = ChronoUnit.HOURS.between(temp, target)
        if (hours > 0) {
            temp = temp.plusHours(hours)
        }

        // 4. Minutes
        val minutes = ChronoUnit.MINUTES.between(temp, target)
        if (minutes > 0) {
            temp = temp.plusMinutes(minutes)
        }

        // 5. Seconds
        val seconds = ChronoUnit.SECONDS.between(temp, target)

        return CountdownTimeRemaining(
            months = months,
            days = days,
            hours = hours,
            minutes = minutes,
            seconds = seconds.coerceAtLeast(0),
            totalSeconds = totalSeconds,
            isPast = false
        )
    }
}
