package com.drnitz.youcan.data.repository

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.drnitz.youcan.data.local.YoucanDatabase
import com.drnitz.youcan.data.local.dao.CountdownDao
import com.drnitz.youcan.data.local.dao.SessionDao
import com.drnitz.youcan.data.local.entity.CountdownDailyStarEntity
import com.drnitz.youcan.data.local.entity.CountdownPhaseEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.domain.model.CountdownDailyStarItem
import com.drnitz.youcan.domain.model.CountdownItem
import com.drnitz.youcan.domain.model.CountdownPhaseItem
import com.drnitz.youcan.domain.model.CountdownRoadmapEngine
import com.drnitz.youcan.receiver.ExactAlarmReceiver
import com.drnitz.youcan.widget.WidgetUpdateHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CountdownRepository(
    private val context: Context,
    private val countdownDao: CountdownDao,
    private val sessionDao: SessionDao? = null
) {

    constructor(countdownDao: CountdownDao) : this(
        com.drnitz.youcan.YoucanApplication.instance,
        countdownDao,
        null
    )

    private val alarmManager by lazy { context.getSystemService(Context.ALARM_SERVICE) as AlarmManager }
    private val resolvedSessionDao: SessionDao by lazy {
        sessionDao ?: YoucanDatabase.getInstance(context).sessionDao()
    }

    val allCountdowns: Flow<List<CountdownItem>> = combine(
        countdownDao.getAllCountdowns(),
        countdownDao.getAllPhases(),
        countdownDao.getAllDailyStars(),
        resolvedSessionDao.getAllSessions()
    ) { countdowns, allPhases, allStars, sessions ->
        val phasesById = allPhases.groupBy { it.countdownId }
        val starsById = allStars.groupBy { it.countdownId }
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        countdowns.map { entity ->
            buildRichDomain(
                entity = entity,
                phaseEntities = phasesById[entity.id].orEmpty(),
                starEntities = starsById[entity.id].orEmpty(),
                sessions = sessions,
                today = today,
                zone = zone
            )
        }
    }

    fun observeNearestCountdown(): Flow<CountdownItem?> {
        return allCountdowns.map { list ->
            val now = System.currentTimeMillis()
            list.filter { it.targetEpochMillis >= now }.minByOrNull { it.targetEpochMillis }
        }
    }

    suspend fun getNearestCountdownSync(): CountdownItem? {
        val now = System.currentTimeMillis()
        val entity = countdownDao.getNearestUpcomingCountdownSync(now) ?: return null
        val phases = countdownDao.getPhasesForCountdownSync(entity.id)
        val stars = countdownDao.getDailyStarsForCountdownSync(entity.id)
        val sessions = resolvedSessionDao.getAllSessionsSync()
        return buildRichDomain(entity, phases, stars, sessions, LocalDate.now(), ZoneId.systemDefault())
    }

    suspend fun addCountdown(
        title: String,
        targetEpochMillis: Long,
        subject: String,
        offsets: List<Int>,
        dailyTargetMinutes: Int = 0,
        phases: List<CountdownPhaseItem> = emptyList(),
        startEpochMillis: Long = System.currentTimeMillis()
    ): Long {
        val now = System.currentTimeMillis()
        val entity = ExamCountdownEntity(
            title = title,
            targetEpochMillis = targetEpochMillis,
            subject = subject,
            reminderOffsetsMinutes = offsets.joinToString(","),
            createdAtEpochMillis = now,
            dailyTargetMinutes = dailyTargetMinutes.coerceAtLeast(0),
            startEpochMillis = startEpochMillis
        )
        val id = countdownDao.insertCountdown(entity)
        if (phases.isNotEmpty()) {
            val phaseEntities = phases.mapIndexed { idx, p ->
                CountdownPhaseEntity(
                    countdownId = id,
                    orderIndex = idx,
                    title = p.title.trim(),
                    durationDays = p.durationDays.coerceAtLeast(1),
                    colorHex = p.colorHex
                )
            }.filter { it.title.isNotEmpty() }
            if (phaseEntities.isNotEmpty()) {
                countdownDao.insertPhases(phaseEntities)
            }
        }
        syncStarsForDate(LocalDate.now())
        val savedItem = entity.copy(id = id).toBaseDomain()
        scheduleCountdownAlarms(savedItem)
        runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                WidgetUpdateHelper.updateWidgetsNow(
                    context,
                    com.drnitz.youcan.widget.CountdownGlanceWidget(),
                    com.drnitz.youcan.widget.DashboardGlanceWidget(),
                    com.drnitz.youcan.widget.YoucanGlanceWidget()
                )
            }
        }
        return id
    }

    suspend fun updateCountdown(item: CountdownItem) {
        countdownDao.updateCountdown(item.toEntity())
        countdownDao.deletePhasesForCountdown(item.id)
        if (item.phases.isNotEmpty()) {
            val phaseEntities = item.phases.mapIndexed { idx, p ->
                CountdownPhaseEntity(
                    countdownId = item.id,
                    orderIndex = idx,
                    title = p.title.trim(),
                    durationDays = p.durationDays.coerceAtLeast(1),
                    colorHex = p.colorHex
                )
            }.filter { it.title.isNotEmpty() }
            if (phaseEntities.isNotEmpty()) {
                countdownDao.insertPhases(phaseEntities)
            }
        }
        syncStarsForDate(LocalDate.now())
        scheduleCountdownAlarms(item)
        runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                WidgetUpdateHelper.updateWidgetsNow(
                    context,
                    com.drnitz.youcan.widget.CountdownGlanceWidget(),
                    com.drnitz.youcan.widget.DashboardGlanceWidget(),
                    com.drnitz.youcan.widget.YoucanGlanceWidget()
                )
            }
        }
    }

    suspend fun deleteCountdown(item: CountdownItem) {
        cancelCountdownAlarms(item)
        countdownDao.deleteCountdown(item.toEntity())
        runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                WidgetUpdateHelper.updateWidgetsNow(
                    context,
                    com.drnitz.youcan.widget.CountdownGlanceWidget(),
                    com.drnitz.youcan.widget.DashboardGlanceWidget(),
                    com.drnitz.youcan.widget.YoucanGlanceWidget()
                )
            }
        }
    }

    suspend fun syncStarsForDate(
        date: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ) {
        val allCountdowns = countdownDao.getAllCountdownsSync()
        if (allCountdowns.isEmpty()) return
        val allPhases = countdownDao.getAllPhasesSync().groupBy { it.countdownId }
        val sessions = resolvedSessionDao.getAllSessionsSync()
        val epochDay = date.toEpochDay()
        val nowMillis = System.currentTimeMillis()

        for (entity in allCountdowns) {
            if (entity.dailyTargetMinutes <= 0) continue
            val startDate = Instant.ofEpochMilli(entity.startEpochMillis).atZone(zoneId).toLocalDate()
            val targetDate = Instant.ofEpochMilli(entity.targetEpochMillis).atZone(zoneId).toLocalDate()
            if (date.isBefore(startDate) || date.isAfter(targetDate)) continue

            val phaseItems = allPhases[entity.id].orEmpty().map { it.toDomain() }
            val activePhase = CountdownRoadmapEngine.resolveActivePhase(
                startEpochMillis = entity.startEpochMillis,
                targetEpochMillis = entity.targetEpochMillis,
                phases = phaseItems,
                today = date,
                zoneId = zoneId
            )
            val baseItem = entity.toBaseDomain().copy(phases = phaseItems)
            val focusedMins = CountdownRoadmapEngine.calculateFocusedMinutesForDate(
                countdown = baseItem,
                activePhase = activePhase,
                sessions = sessions,
                date = date,
                zoneId = zoneId
            )
            val existing = countdownDao.getDailyStarSync(entity.id, epochDay)
            val earned = focusedMins >= entity.dailyTargetMinutes
            val resolvedPhaseTitle = activePhase?.phase?.title ?: entity.subject.ifBlank { entity.title }
            if (focusedMins > 0 || existing != null) {
                countdownDao.upsertDailyStar(
                    CountdownDailyStarEntity(
                        id = existing?.id ?: 0L,
                        countdownId = entity.id,
                        dateEpochDay = epochDay,
                        focusedMinutes = focusedMins,
                        targetMinutes = entity.dailyTargetMinutes,
                        phaseTitle = resolvedPhaseTitle,
                        earnedStar = earned,
                        updatedAtMillis = nowMillis
                    )
                )
            }
        }
    }

    suspend fun rescheduleAllCountdowns() {
        val upcoming = countdownDao.getAllUpcomingCountdownsSync(System.currentTimeMillis())
        for (entity in upcoming) {
            scheduleCountdownAlarms(entity.toBaseDomain())
        }
    }

    fun scheduleCountdownAlarms(item: CountdownItem) {
        val now = System.currentTimeMillis()
        for (offset in item.reminderOffsetsMinutes) {
            val triggerMillis = item.targetEpochMillis - (offset * 60 * 1000L)
            if (triggerMillis > now) {
                val requestCode = ExactAlarmReceiver.countdownRequestCode(item.id, offset)
                val intent = Intent(context, ExactAlarmReceiver::class.java).apply {
                    putExtra(ExactAlarmReceiver.EXTRA_REMINDER_ID, item.id)
                    val tag = item.subject.ifBlank { "Milestone" }
                    putExtra(ExactAlarmReceiver.EXTRA_REMINDER_TITLE, "${item.title} ($tag) is in ${formatOffset(offset)}")
                    putExtra(ExactAlarmReceiver.EXTRA_IS_COUNTDOWN, true)
                    putExtra(ExactAlarmReceiver.EXTRA_ALARM_TYPE, ExactAlarmReceiver.TYPE_COUNTDOWN)
                    putExtra(ExactAlarmReceiver.EXTRA_NOTIFICATION_ID, requestCode)
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            triggerMillis,
                            pendingIntent
                        )
                    } else {
                        alarmManager.setExact(
                            AlarmManager.RTC_WAKEUP,
                            triggerMillis,
                            pendingIntent
                        )
                    }
                } catch (_: SecurityException) {
                    // Degrade gracefully if exact alarm permission was revoked by user
                }
            }
        }
    }

    fun cancelCountdownAlarms(item: CountdownItem) {
        for (offset in item.reminderOffsetsMinutes) {
            val intent = Intent(context, ExactAlarmReceiver::class.java)
            val requestCode = ExactAlarmReceiver.countdownRequestCode(item.id, offset)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    private fun buildRichDomain(
        entity: ExamCountdownEntity,
        phaseEntities: List<CountdownPhaseEntity>,
        starEntities: List<CountdownDailyStarEntity>,
        sessions: List<FocusSessionEntity>,
        today: LocalDate,
        zone: ZoneId
    ): CountdownItem {
        val phases = phaseEntities.sortedBy { it.orderIndex }.map { it.toDomain() }
        val stars = starEntities.sortedBy { it.dateEpochDay }.map { it.toDomain() }
        val base = entity.toBaseDomain().copy(phases = phases, stars = stars)
        val activePhase = CountdownRoadmapEngine.resolveActivePhase(
            startEpochMillis = entity.startEpochMillis,
            targetEpochMillis = entity.targetEpochMillis,
            phases = phases,
            today = today,
            zoneId = zone
        )
        val todayFocus = CountdownRoadmapEngine.calculateFocusedMinutesForDate(
            countdown = base,
            activePhase = activePhase,
            sessions = sessions,
            date = today,
            zoneId = zone
        )
        val totalFocus = CountdownRoadmapEngine.calculateTotalFocusedMinutes(
            countdown = base,
            sessions = sessions,
            zoneId = zone
        )
        return base.copy(
            activePhase = activePhase,
            todayFocusedMinutes = todayFocus,
            totalFocusedMinutes = totalFocus
        )
    }

    private fun formatOffset(offsetMinutes: Int): String {
        return when {
            offsetMinutes >= 1440 -> "${offsetMinutes / 1440} day(s)"
            offsetMinutes >= 60 -> "${offsetMinutes / 60} hour(s)"
            else -> "$offsetMinutes minutes"
        }
    }

    private fun ExamCountdownEntity.toBaseDomain(): CountdownItem {
        val offsets = reminderOffsetsMinutes.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .ifEmpty { listOf(1440, 60) }
        return CountdownItem(
            id = id,
            title = title,
            targetEpochMillis = targetEpochMillis,
            subject = subject,
            reminderOffsetsMinutes = offsets,
            createdAtEpochMillis = createdAtEpochMillis,
            dailyTargetMinutes = dailyTargetMinutes,
            startEpochMillis = startEpochMillis
        )
    }

    private fun CountdownPhaseEntity.toDomain() = CountdownPhaseItem(
        id = id,
        countdownId = countdownId,
        orderIndex = orderIndex,
        title = title,
        durationDays = durationDays,
        colorHex = colorHex
    )

    private fun CountdownDailyStarEntity.toDomain() = CountdownDailyStarItem(
        id = id,
        countdownId = countdownId,
        dateEpochDay = dateEpochDay,
        focusedMinutes = focusedMinutes,
        targetMinutes = targetMinutes,
        phaseTitle = phaseTitle,
        earnedStar = earnedStar
    )

    private fun CountdownItem.toEntity(): ExamCountdownEntity {
        return ExamCountdownEntity(
            id = id,
            title = title,
            targetEpochMillis = targetEpochMillis,
            subject = subject,
            reminderOffsetsMinutes = reminderOffsetsMinutes.joinToString(","),
            createdAtEpochMillis = createdAtEpochMillis,
            dailyTargetMinutes = dailyTargetMinutes,
            startEpochMillis = startEpochMillis
        )
    }
}
