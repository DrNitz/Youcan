package com.drnitz.youcan.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.drnitz.youcan.data.local.dao.BreakPassDao
import com.drnitz.youcan.data.local.dao.CountdownDao
import com.drnitz.youcan.data.local.dao.DailyPlanDao
import com.drnitz.youcan.data.local.dao.DistractingAppDao
import com.drnitz.youcan.data.local.dao.FavoriteQuoteDao
import com.drnitz.youcan.data.local.dao.MascotDao
import com.drnitz.youcan.data.local.dao.ReminderDao
import com.drnitz.youcan.data.local.dao.SessionDao
import com.drnitz.youcan.data.local.dao.StreakFreezeDao
import com.drnitz.youcan.data.local.dao.UserMantraDao
import com.drnitz.youcan.data.local.entity.BreakPassEntity
import com.drnitz.youcan.data.local.entity.CountdownDailyStarEntity
import com.drnitz.youcan.data.local.entity.CountdownPhaseEntity
import com.drnitz.youcan.data.local.entity.DailyPlanEntity
import com.drnitz.youcan.data.local.entity.DistractingAppEntity
import com.drnitz.youcan.data.local.entity.ExamCountdownEntity
import com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity
import com.drnitz.youcan.data.local.entity.FocusSessionEntity
import com.drnitz.youcan.data.local.entity.MascotEntity
import com.drnitz.youcan.data.local.entity.StreakFreezeEntity
import com.drnitz.youcan.data.local.entity.StudyReminderEntity
import com.drnitz.youcan.data.local.entity.UserMantraEntity

@Database(
    entities = [
        FocusSessionEntity::class,
        ExamCountdownEntity::class,
        CountdownPhaseEntity::class,
        CountdownDailyStarEntity::class,
        StudyReminderEntity::class,
        DailyPlanEntity::class,
        DistractingAppEntity::class,
        StreakFreezeEntity::class,
        FavoriteQuoteEntity::class,
        UserMantraEntity::class,
        MascotEntity::class,
        BreakPassEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class YoucanDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun countdownDao(): CountdownDao
    abstract fun reminderDao(): ReminderDao
    abstract fun dailyPlanDao(): DailyPlanDao
    abstract fun distractingAppDao(): DistractingAppDao
    abstract fun streakFreezeDao(): StreakFreezeDao
    abstract fun favoriteQuoteDao(): FavoriteQuoteDao
    abstract fun userMantraDao(): UserMantraDao
    abstract fun mascotDao(): MascotDao
    abstract fun breakPassDao(): BreakPassDao

    companion object {
        @Volatile
        private var INSTANCE: YoucanDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exam_countdowns ADD COLUMN dailyTargetMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exam_countdowns ADD COLUMN startEpochMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE exam_countdowns SET startEpochMillis = createdAtEpochMillis WHERE startEpochMillis = 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `countdown_phases` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `countdownId` INTEGER NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `durationDays` INTEGER NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        FOREIGN KEY(`countdownId`) REFERENCES `exam_countdowns`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_countdown_phases_countdownId` ON `countdown_phases` (`countdownId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `countdown_daily_stars` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `countdownId` INTEGER NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `focusedMinutes` INTEGER NOT NULL,
                        `targetMinutes` INTEGER NOT NULL,
                        `phaseTitle` TEXT NOT NULL,
                        `earnedStar` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        FOREIGN KEY(`countdownId`) REFERENCES `exam_countdowns`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_countdown_daily_stars_countdownId_dateEpochDay` ON `countdown_daily_stars` (`countdownId`, `dateEpochDay`)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE distracting_apps ADD COLUMN isProductive INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_plans ADD COLUMN startMinuteOfDay INTEGER")
                db.execSQL("ALTER TABLE daily_plans ADD COLUMN endMinuteOfDay INTEGER")
                db.execSQL("ALTER TABLE daily_plans ADD COLUMN categoryLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE daily_plans ADD COLUMN seriesKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE daily_plans ADD COLUMN movedToDateEpochDay INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_plans_dateEpochDay` ON `daily_plans` (`dateEpochDay`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mascots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `relationshipId` TEXT NOT NULL,
                        `toneId` TEXT NOT NULL,
                        `customLine` TEXT NOT NULL,
                        `imagePath` TEXT,
                        `thumbPath` TEXT,
                        `isPrebuilt` INTEGER NOT NULL,
                        `stickerOutlineEnabled` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `mascots` (
                        `id`, `name`, `relationshipId`, `toneId`, `customLine`,
                        `imagePath`, `thumbPath`, `isPrebuilt`, `stickerOutlineEnabled`, `createdAtMillis`
                    ) VALUES (1, 'Dr. Focus', 'prebuilt', 'warm', '', NULL, NULL, 1, 0, 0)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_plans ADD COLUMN movedFromDateEpochDay INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE daily_plans ADD COLUMN linkedReminderId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE study_reminders ADD COLUMN linkedPlanId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE study_reminders ADD COLUMN isCompleted INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `break_passes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `startedAtMillis` INTEGER NOT NULL,
                        `endedAtMillis` INTEGER NOT NULL,
                        `grantedSeconds` INTEGER NOT NULL,
                        `actualSeconds` INTEGER NOT NULL,
                        `endedEarly` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_break_passes_startedAtMillis` ON `break_passes` (`startedAtMillis`)")
            }
        }

        fun getInstance(context: Context): YoucanDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    YoucanDatabase::class.java,
                    "youcan_database.db"
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1, 2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
