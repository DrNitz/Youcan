package com.drnitz.youcan.domain.model

import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

object CountdownRoadmapEngine {

    val PHASE_PALETTE_COLORS: List<Long> = listOf(
        0xFF7EB09B, // Sage
        0xFF689FB8, // Ocean
        0xFFE2B774, // Warm Amber
        0xFF9B87BA, // Lavender
        0xFFE07A5F, // Coral
        0xFF52B788  // Emerald
    )

    fun colorForPhaseIndex(index: Int): Long {
        return PHASE_PALETTE_COLORS[((index % PHASE_PALETTE_COLORS.size) + PHASE_PALETTE_COLORS.size) % PHASE_PALETTE_COLORS.size]
    }

    fun resolveActivePhase(
        startEpochMillis: Long,
        targetEpochMillis: Long,
        phases: List<CountdownPhaseItem>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ActivePhaseStatus? {
        if (phases.isEmpty()) return null
        val sortedPhases = phases.sortedBy { it.orderIndex }
        val startDate = Instant.ofEpochMilli(startEpochMillis).atZone(zoneId).toLocalDate()
        val rawOffset = ChronoUnit.DAYS.between(startDate, today).toInt()
        val dayOffset = rawOffset.coerceAtLeast(0)

        var cursor = 0
        for ((index, phase) in sortedPhases.withIndex()) {
            val safeDays = phase.durationDays.coerceAtLeast(1)
            val endOffset = cursor + safeDays - 1
            if (dayOffset <= endOffset) {
                return ActivePhaseStatus(
                    phase = phase,
                    phaseIndex = index,
                    totalPhases = sortedPhases.size,
                    dayInPhase = (dayOffset - cursor + 1).coerceIn(1, safeDays),
                    startDayOffset = cursor,
                    endDayOffset = endOffset
                )
            }
            cursor += safeDays
        }

        val lastIndex = sortedPhases.lastIndex
        val lastPhase = sortedPhases[lastIndex]
        val safeLastDays = lastPhase.durationDays.coerceAtLeast(1)
        return ActivePhaseStatus(
            phase = lastPhase,
            phaseIndex = lastIndex,
            totalPhases = sortedPhases.size,
            dayInPhase = safeLastDays,
            startDayOffset = (cursor - safeLastDays).coerceAtLeast(0),
            endDayOffset = (cursor - 1).coerceAtLeast(0)
        )
    }

    fun matchTagsForDay(
        countdown: CountdownItem,
        activePhase: ActivePhaseStatus?
    ): Set<String> {
        // Strict Option A:
        // If phases are defined, credit sessions matching the active phase title (or countdown subject fallback if same tag).
        // If no phases are defined, match countdown subject (or title if subject is blank).
        val tags = mutableSetOf<String>()
        if (activePhase != null) {
            val phaseTag = activePhase.phase.title.trim().lowercase()
            if (phaseTag.isNotEmpty()) tags.add(phaseTag)
        } else {
            val subjectTag = countdown.subject.trim().lowercase()
            if (subjectTag.isNotEmpty()) {
                tags.add(subjectTag)
            } else {
                val titleTag = countdown.title.trim().lowercase()
                if (titleTag.isNotEmpty()) tags.add(titleTag)
            }
        }
        return tags
    }

    fun allTrackedTags(countdown: CountdownItem): Set<String> {
        val tags = mutableSetOf<String>()
        countdown.phases.forEach { phase ->
            val t = phase.title.trim().lowercase()
            if (t.isNotEmpty()) tags.add(t)
        }
        val subj = countdown.subject.trim().lowercase()
        if (subj.isNotEmpty()) tags.add(subj)
        if (tags.isEmpty()) {
            val title = countdown.title.trim().lowercase()
            if (title.isNotEmpty()) tags.add(title)
        }
        return tags
    }

    fun calculateFocusedMinutesForDate(
        countdown: CountdownItem,
        activePhase: ActivePhaseStatus?,
        sessions: List<FocusSessionEntity>,
        date: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        val allowedTags = matchTagsForDay(countdown, activePhase)
        if (allowedTags.isEmpty()) return 0
        val totalSeconds = sessions.sumOf { session ->
            val sessionDate = Instant.ofEpochMilli(session.startTime).atZone(zoneId).toLocalDate()
            val subjectKey = session.subject.trim().lowercase()
            if (sessionDate == date && allowedTags.contains(subjectKey)) {
                session.durationSeconds
            } else {
                0
            }
        }
        return totalSeconds / 60
    }

    fun calculateTotalFocusedMinutes(
        countdown: CountdownItem,
        sessions: List<FocusSessionEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        val trackedTags = allTrackedTags(countdown)
        if (trackedTags.isEmpty()) return 0
        val startDate = Instant.ofEpochMilli(countdown.startEpochMillis).atZone(zoneId).toLocalDate()
        val targetDate = Instant.ofEpochMilli(countdown.targetEpochMillis).atZone(zoneId).toLocalDate()
        val totalSeconds = sessions.sumOf { session ->
            val sessionDate = Instant.ofEpochMilli(session.startTime).atZone(zoneId).toLocalDate()
            val withinWindow = !sessionDate.isBefore(startDate) && !sessionDate.isAfter(targetDate)
            if (withinWindow && trackedTags.contains(session.subject.trim().lowercase())) {
                session.durationSeconds
            } else {
                0
            }
        }
        return totalSeconds / 60
    }

    fun rebalancePhases(
        phases: List<CountdownPhaseItem>,
        totalAvailableDays: Int
    ): List<CountdownPhaseItem> {
        if (phases.isEmpty() || totalAvailableDays <= 0) return phases
        val currentSum = phases.sumOf { it.durationDays.coerceAtLeast(1) }.coerceAtLeast(1)
        val scaled = phases.mapIndexed { idx, phase ->
            val raw = ((phase.durationDays.coerceAtLeast(1).toFloat() / currentSum) * totalAvailableDays)
                .roundToInt()
                .coerceAtLeast(1)
            phase.copy(orderIndex = idx, durationDays = raw)
        }.toMutableList()

        // Adjust final phase or largest phase to hit totalAvailableDays when possible
        var diff = totalAvailableDays - scaled.sumOf { it.durationDays }
        if (diff != 0 && totalAvailableDays >= scaled.size) {
            var guard = 0
            while (diff != 0 && guard < 100) {
                val targetIdx = if (diff > 0) {
                    scaled.indices.maxByOrNull { scaled[it].durationDays } ?: 0
                } else {
                    scaled.indices.filter { scaled[it].durationDays > 1 }
                        .maxByOrNull { scaled[it].durationDays } ?: break
                }
                val step = if (diff > 0) 1 else -1
                scaled[targetIdx] = scaled[targetIdx].copy(durationDays = scaled[targetIdx].durationDays + step)
                diff -= step
                guard++
            }
        }
        return scaled
    }

    fun formatDurationShort(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }
}
