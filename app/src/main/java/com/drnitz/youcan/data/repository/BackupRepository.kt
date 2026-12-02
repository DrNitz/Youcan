package com.drnitz.youcan.data.repository

import androidx.room.withTransaction
import com.drnitz.youcan.data.local.YoucanDatabase
import com.drnitz.youcan.data.local.entity.CountdownDailyStarEntity
import com.drnitz.youcan.data.local.entity.CountdownPhaseEntity
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity
import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.data.local.entity.StreakFreezeEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.data.local.entity.UserMantraEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.io.InputStream
import java.io.OutputStream

data class BackupStats(
    val sessionCount: Int,
    val planCount: Int,
    val countdownCount: Int,
    val reminderCount: Int,
    val freezeCount: Int,
    val favoriteQuoteCount: Int,
    val userMantraCount: Int
)

class BackupRepository(
    private val database: YoucanDatabase,
    private val context: android.content.Context? = null
) {

    private val jsonEngine = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun getStats(): BackupStats = withContext(Dispatchers.IO) {
        val sessions = database.sessionDao().getAllSessionsSync().size
        val plans = database.dailyPlanDao().getAllPlansSync().size
        val countdowns = database.countdownDao().getAllCountdownsSync().size
        val reminders = database.reminderDao().getAllRemindersSync().size
        val freezes = database.streakFreezeDao().getAllFreezesSync().size
        val quotes = database.favoriteQuoteDao().getAllFavoritesSync().size
        val mantras = database.userMantraDao().getAllMantrasSync().size

        BackupStats(
            sessionCount = sessions,
            planCount = plans,
            countdownCount = countdowns,
            reminderCount = reminders,
            freezeCount = freezes,
            favoriteQuoteCount = quotes,
            userMantraCount = mantras
        )
    }

    suspend fun exportBackupJson(outputStream: OutputStream): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val sessions = database.sessionDao().getAllSessionsSync()
            val plans = database.dailyPlanDao().getAllPlansSync()
            val countdowns = database.countdownDao().getAllCountdownsSync()
            val allPhases = database.countdownDao().getAllPhasesSync().groupBy { it.countdownId }
            val allStars = database.countdownDao().getAllDailyStarsSync().groupBy { it.countdownId }
            val reminders = database.reminderDao().getAllRemindersSync()
            val freezes = database.streakFreezeDao().getAllFreezesSync()
            val quotes = database.favoriteQuoteDao().getAllFavoritesSync()
            val mantras = database.userMantraDao().getAllMantrasSync()

            val root = buildJsonObject {
                put("version", 1)
                put("exportedAt", System.currentTimeMillis())
                put("appName", "Youcan")

                put("sessions", buildJsonArray {
                    sessions.forEach { s ->
                        addJsonObject {
                            put("startTime", s.startTime)
                            put("endTime", s.endTime)
                            put("durationSeconds", s.durationSeconds)
                            put("subject", s.subject)
                            put("note", s.note)
                            put("isCompleted", s.isCompleted)
                            put("isManual", s.isManual)
                        }
                    }
                })

                put("plans", buildJsonArray {
                    plans.forEach { p ->
                        addJsonObject {
                            put("dateEpochDay", p.dateEpochDay)
                            put("task", p.task)
                            put("targetMinutes", p.targetMinutes)
                            put("isCompleted", p.isCompleted)
                            put("hasReminder", p.hasReminder)
                            if (p.reminderHour != null) put("reminderHour", p.reminderHour)
                            if (p.reminderMinute != null) put("reminderMinute", p.reminderMinute)
                            put("priority", p.priority)
                            put("estimatedMinutes", p.estimatedMinutes)
                            put("subtasksJson", p.subtasksJson)
                            if (p.startMinuteOfDay != null) put("startMinuteOfDay", p.startMinuteOfDay)
                            if (p.endMinuteOfDay != null) put("endMinuteOfDay", p.endMinuteOfDay)
                            put("categoryLabel", p.categoryLabel)
                            put("seriesKey", p.seriesKey)
                            if (p.movedToDateEpochDay != null) put("movedToDateEpochDay", p.movedToDateEpochDay)
                            if (p.movedFromDateEpochDay != null) put("movedFromDateEpochDay", p.movedFromDateEpochDay)
                        }
                    }
                })

                put("countdowns", buildJsonArray {
                    countdowns.forEach { c ->
                        val phases = allPhases[c.id].orEmpty()
                        val stars = allStars[c.id].orEmpty()
                        addJsonObject {
                            put("title", c.title)
                            put("subject", c.subject)
                            put("targetEpochMillis", c.targetEpochMillis)
                            put("reminderOffsetsMinutes", c.reminderOffsetsMinutes)
                            put("createdAtEpochMillis", c.createdAtEpochMillis)
                            put("dailyTargetMinutes", c.dailyTargetMinutes)
                            put("startEpochMillis", c.startEpochMillis)
                            put("phases", buildJsonArray {
                                phases.forEach { p ->
                                    addJsonObject {
                                        put("orderIndex", p.orderIndex)
                                        put("title", p.title)
                                        put("durationDays", p.durationDays)
                                        put("colorHex", p.colorHex)
                                    }
                                }
                            })
                            put("stars", buildJsonArray {
                                stars.forEach { s ->
                                    addJsonObject {
                                        put("dateEpochDay", s.dateEpochDay)
                                        put("focusedMinutes", s.focusedMinutes)
                                        put("targetMinutes", s.targetMinutes)
                                        put("phaseTitle", s.phaseTitle)
                                        put("earnedStar", s.earnedStar)
                                        put("updatedAtMillis", s.updatedAtMillis)
                                    }
                                }
                            })
                        }
                    }
                })

                put("reminders", buildJsonArray {
                    reminders.forEach { r ->
                        addJsonObject {
                            put("title", r.title)
                            put("hour", r.hour)
                            put("minute", r.minute)
                            put("daysOfWeek", r.daysOfWeek)
                            if (r.oneOffDateEpochDay != null) put("oneOffDateEpochDay", r.oneOffDateEpochDay)
                            put("isEnabled", r.isEnabled)
                            put("isCompleted", r.isCompleted)
                        }
                    }
                })

                put("freezes", buildJsonArray {
                    freezes.forEach { f ->
                        addJsonObject {
                            put("dateEpochDay", f.dateEpochDay)
                        }
                    }
                })

                put("favoriteQuotes", buildJsonArray {
                    quotes.forEach { q ->
                        addJsonObject {
                            put("quoteText", q.quoteText)
                            put("author", q.author)
                            put("category", q.category)
                            put("favoritedAt", q.favoritedAt)
                        }
                    }
                })

                put("userMantras", buildJsonArray {
                    mantras.forEach { m ->
                        addJsonObject {
                            put("text", m.text)
                            put("isActive", m.isActive)
                            put("createdAt", m.createdAt)
                        }
                    }
                })
            }

            val jsonString = jsonEngine.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), root)
            outputStream.use { it.write(jsonString.toByteArray(Charsets.UTF_8)) }

            val totalRecords = sessions.size + plans.size + countdowns.size +
                reminders.size + freezes.size + quotes.size + mantras.size

            Result.success(totalRecords)
        } catch (e: Exception) {
            runCatching { outputStream.close() }
            Result.failure(e)
        }
    }

    suspend fun importBackupJson(inputStream: InputStream): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val jsonString = inputStream.bufferedReader().use { it.readText() }
            val root = jsonEngine.parseToJsonElement(jsonString).jsonObject
            val hasKnownBackupKeys = listOf(
                "version", "sessions", "plans", "countdowns",
                "reminders", "freezes", "favoriteQuotes", "userMantras"
            ).any { root.containsKey(it) }
            if (!hasKnownBackupKeys) {
                return@withContext Result.failure(IllegalArgumentException("Unrecognized Youcan backup format"))
            }

            var restoredCount = 0

            database.withTransaction {
                // Restore Sessions
                root["sessions"]?.jsonArray?.forEach { element ->
                    val obj = element.jsonObject
                    database.sessionDao().insertSession(
                        FocusSessionEntity(
                            startTime = obj["startTime"]?.jsonPrimitive?.long ?: 0L,
                            endTime = obj["endTime"]?.jsonPrimitive?.long ?: 0L,
                            durationSeconds = obj["durationSeconds"]?.jsonPrimitive?.int ?: 0,
                            subject = obj["subject"]?.jsonPrimitive?.content ?: "",
                            note = obj["note"]?.jsonPrimitive?.content ?: "",
                            isCompleted = obj["isCompleted"]?.jsonPrimitive?.boolean ?: true,
                            isManual = obj["isManual"]?.jsonPrimitive?.boolean ?: false
                        )
                    )
                    restoredCount++
                }

                // Restore Plans
                root["plans"]?.jsonArray?.forEach { element ->
                    val obj = element.jsonObject
                    database.dailyPlanDao().insertPlan(
                        DailyPlanEntity(
                            dateEpochDay = obj["dateEpochDay"]?.jsonPrimitive?.long ?: 0L,
                            task = obj["task"]?.jsonPrimitive?.content ?: "",
                            targetMinutes = obj["targetMinutes"]?.jsonPrimitive?.int ?: 25,
                            isCompleted = obj["isCompleted"]?.jsonPrimitive?.boolean ?: false,
                            hasReminder = obj["hasReminder"]?.jsonPrimitive?.boolean ?: false,
                            reminderHour = obj["reminderHour"]?.jsonPrimitive?.int,
                            reminderMinute = obj["reminderMinute"]?.jsonPrimitive?.int,
                            priority = obj["priority"]?.jsonPrimitive?.content ?: "MEDIUM",
                            estimatedMinutes = obj["estimatedMinutes"]?.jsonPrimitive?.int ?: 0,
                            subtasksJson = obj["subtasksJson"]?.jsonPrimitive?.content ?: "",
                            startMinuteOfDay = obj["startMinuteOfDay"]?.let { el -> runCatching { el.jsonPrimitive.int }.getOrNull() },
                            endMinuteOfDay = obj["endMinuteOfDay"]?.let { el -> runCatching { el.jsonPrimitive.int }.getOrNull() },
                            categoryLabel = obj["categoryLabel"]?.let { el -> runCatching { el.jsonPrimitive.content }.getOrNull() } ?: "",
                            seriesKey = obj["seriesKey"]?.let { el -> runCatching { el.jsonPrimitive.content }.getOrNull() } ?: "",
                            movedToDateEpochDay = obj["movedToDateEpochDay"]?.let { el -> runCatching { el.jsonPrimitive.long }.getOrNull() },
                            movedFromDateEpochDay = obj["movedFromDateEpochDay"]?.let { el -> runCatching { el.jsonPrimitive.long }.getOrNull() }
                        )
                    )
                    restoredCount++
                }

                // Restore Countdowns (including phases & earned stars)
                root["countdowns"]?.jsonArray?.forEach { element ->
                    val obj = element.jsonObject
                    val created = obj["createdAtEpochMillis"]?.jsonPrimitive?.long ?: System.currentTimeMillis()
                    val insertedId = database.countdownDao().insertCountdown(
                        ExamCountdownEntity(
                            title = obj["title"]?.jsonPrimitive?.content ?: "",
                            subject = obj["subject"]?.jsonPrimitive?.content ?: "",
                            targetEpochMillis = obj["targetEpochMillis"]?.jsonPrimitive?.long ?: 0L,
                            reminderOffsetsMinutes = obj["reminderOffsetsMinutes"]?.jsonPrimitive?.content ?: "1440,120",
                            createdAtEpochMillis = created,
                            dailyTargetMinutes = obj["dailyTargetMinutes"]?.jsonPrimitive?.int ?: 0,
                            startEpochMillis = obj["startEpochMillis"]?.jsonPrimitive?.long ?: created
                        )
                    )
                    val restoredPhases = obj["phases"]?.jsonArray?.mapIndexed { idx, pEl ->
                        val pObj = pEl.jsonObject
                        CountdownPhaseEntity(
                            countdownId = insertedId,
                            orderIndex = pObj["orderIndex"]?.jsonPrimitive?.int ?: idx,
                            title = pObj["title"]?.jsonPrimitive?.content ?: "",
                            durationDays = pObj["durationDays"]?.jsonPrimitive?.int ?: 1,
                            colorHex = pObj["colorHex"]?.jsonPrimitive?.long ?: 0xFF7EB09B
                        )
                    }.orEmpty().filter { it.title.isNotEmpty() }
                    if (restoredPhases.isNotEmpty()) {
                        database.countdownDao().insertPhases(restoredPhases)
                    }
                    obj["stars"]?.jsonArray?.forEach { sEl ->
                        val sObj = sEl.jsonObject
                        database.countdownDao().upsertDailyStar(
                            CountdownDailyStarEntity(
                                countdownId = insertedId,
                                dateEpochDay = sObj["dateEpochDay"]?.jsonPrimitive?.long ?: 0L,
                                focusedMinutes = sObj["focusedMinutes"]?.jsonPrimitive?.int ?: 0,
                                targetMinutes = sObj["targetMinutes"]?.jsonPrimitive?.int ?: 0,
                                phaseTitle = sObj["phaseTitle"]?.jsonPrimitive?.content ?: "",
                                earnedStar = sObj["earnedStar"]?.jsonPrimitive?.boolean ?: false,
                                updatedAtMillis = sObj["updatedAtMillis"]?.jsonPrimitive?.long ?: System.currentTimeMillis()
                            )
                        )
                    }
                    restoredCount++
                }

                // Restore Reminders
                root["reminders"]?.jsonArray?.forEach { element ->
                    val obj = element.jsonObject
                    database.reminderDao().insertReminder(
                        StudyReminderEntity(
                            title = obj["title"]?.jsonPrimitive?.content ?: "",
                            hour = obj["hour"]?.jsonPrimitive?.int ?: 9,
                            minute = obj["minute"]?.jsonPrimitive?.int ?: 0,
                            daysOfWeek = obj["daysOfWeek"]?.jsonPrimitive?.content ?: "1,2,3,4,5,6,7",
                            oneOffDateEpochDay = obj["oneOffDateEpochDay"]?.jsonPrimitive?.long,
                            isEnabled = obj["isEnabled"]?.jsonPrimitive?.boolean ?: true,
                            isCompleted = obj["isCompleted"]?.jsonPrimitive?.boolean ?: false
                        )
                    )
                    restoredCount++
                }

                // Restore Freezes
                root["freezes"]?.jsonArray?.forEach { element ->
                    val obj = element.jsonObject
                    database.streakFreezeDao().insertFreeze(
                        StreakFreezeEntity(
                            dateEpochDay = obj["dateEpochDay"]?.jsonPrimitive?.long ?: 0L
                        )
                    )
                    restoredCount++
                }

                // Restore Quotes
                root["favoriteQuotes"]?.jsonArray?.forEach { element ->
                    val obj = element.jsonObject
                    database.favoriteQuoteDao().insertFavorite(
                        FavoriteQuoteEntity(
                            quoteText = obj["quoteText"]?.jsonPrimitive?.content ?: "",
                            author = obj["author"]?.jsonPrimitive?.content ?: "",
                            category = obj["category"]?.jsonPrimitive?.content ?: "GENERAL",
                            favoritedAt = obj["favoritedAt"]?.jsonPrimitive?.long ?: System.currentTimeMillis()
                        )
                    )
                    restoredCount++
                }

                // Restore Mantras
                root["userMantras"]?.jsonArray?.forEach { element ->
                    val obj = element.jsonObject
                    database.userMantraDao().insertMantra(
                        UserMantraEntity(
                            text = obj["text"]?.jsonPrimitive?.content ?: "",
                            isActive = obj["isActive"]?.jsonPrimitive?.boolean ?: true,
                            createdAt = obj["createdAt"]?.jsonPrimitive?.long ?: System.currentTimeMillis()
                        )
                    )
                    restoredCount++
                }
            }

            runCatching {
                val appContext = context?.applicationContext ?: com.drnitz.youcan.YoucanApplication.instance
                val reminderRepo = ReminderRepository(appContext, database.reminderDao(), database.dailyPlanDao())
                val planRepo = PlanRepository(appContext, database.dailyPlanDao(), database.reminderDao())
                reminderRepo.rescheduleAllEnabledReminders()
                planRepo.rescheduleAllReminders()
                CountdownRepository(appContext, database.countdownDao(), database.sessionDao())
                    .rescheduleAllCountdowns()
                com.drnitz.youcan.widget.WidgetUpdateHelper.updateAll(appContext)
            }
            Result.success(restoredCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
