package com.focusforge.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.focusforge.app.data.local.dao.ActivityDao
import com.focusforge.app.data.local.dao.BlockRunDao
import com.focusforge.app.data.local.dao.BlockedAppAttemptDao
import com.focusforge.app.data.local.dao.BlockedAppDao
import com.focusforge.app.data.local.dao.CustomBlockCategoryDao
import com.focusforge.app.data.local.dao.EmergencyBypassLogDao
import com.focusforge.app.data.local.dao.SessionDao
import com.focusforge.app.data.local.dao.TaskDao
import com.focusforge.app.data.local.dao.TimeBlockDao
import com.focusforge.app.data.local.entity.ActivityEntity
import com.focusforge.app.data.local.entity.ActivityGoalHistoryEntity
import com.focusforge.app.data.local.entity.ActivityLogEntity
import com.focusforge.app.data.local.entity.BlockRunEntity
import com.focusforge.app.data.local.entity.BlockedAppAttemptEntity
import com.focusforge.app.data.local.entity.BlockedAppEntity
import com.focusforge.app.data.local.entity.CustomBlockCategoryEntity
import com.focusforge.app.data.local.entity.EmergencyBypassLogEntity
import com.focusforge.app.data.local.entity.SessionEntity
import com.focusforge.app.data.local.entity.SleepLogEntity
import com.focusforge.app.data.local.entity.TaskEntity
import com.focusforge.app.data.local.entity.TaskUpdateEntity
import com.focusforge.app.data.local.entity.TimeBlockEntity

/**
 * Main Room Database for FocusForge.
 * Strictly local-first.
 */
@Database(
    entities = [
        SessionEntity::class,
        BlockedAppEntity::class,
        EmergencyBypassLogEntity::class,
        BlockedAppAttemptEntity::class,
        TimeBlockEntity::class,
        CustomBlockCategoryEntity::class,
        BlockRunEntity::class,
        SleepLogEntity::class,
        TaskEntity::class,
        TaskUpdateEntity::class,
        ActivityEntity::class,
        ActivityLogEntity::class,
        ActivityGoalHistoryEntity::class
    ],
    version = 11,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun blockedAppDao(): BlockedAppDao
    abstract fun emergencyBypassLogDao(): EmergencyBypassLogDao
    abstract fun blockedAppAttemptDao(): BlockedAppAttemptDao
    abstract fun timeBlockDao(): TimeBlockDao
    abstract fun customBlockCategoryDao(): CustomBlockCategoryDao
    abstract fun blockRunDao(): BlockRunDao
    abstract fun taskDao(): TaskDao
    abstract fun activityDao(): ActivityDao

    companion object {
        const val DATABASE_NAME = "focusforge_db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `blocked_apps` (
                        `packageName` TEXT NOT NULL PRIMARY KEY,
                        `appName` TEXT NOT NULL,
                        `isBlocked` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `emergency_bypass_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `blocked_app_attempts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `profiles` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `activeProfile` TEXT NOT NULL DEFAULT 'OFF',
                        `updatedAt` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `profiles` (`id`, `activeProfile`, `updatedAt`)
                    VALUES ('default', 'OFF', ${System.currentTimeMillis()})
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `domain_block_categories` (
                        `category` TEXT NOT NULL PRIMARY KEY,
                        `isEnabled` INTEGER NOT NULL DEFAULT 1,
                        `profileId` TEXT NOT NULL DEFAULT 'default'
                    )
                    """.trimIndent()
                )
                db.execSQL("INSERT OR IGNORE INTO `domain_block_categories` (`category`, `isEnabled`, `profileId`) VALUES ('ADULT', 1, 'default')")
                db.execSQL("INSERT OR IGNORE INTO `domain_block_categories` (`category`, `isEnabled`, `profileId`) VALUES ('DOH_ENDPOINTS', 1, 'default')")
                db.execSQL("INSERT OR IGNORE INTO `domain_block_categories` (`category`, `isEnabled`, `profileId`) VALUES ('DISTRACTION', 0, 'default')")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_domains` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `listType` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `dns_block_log` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `wasBlocked` INTEGER NOT NULL DEFAULT 1
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `profiles`")
                db.execSQL("DROP TABLE IF EXISTS `domain_block_categories`")
                db.execSQL("DROP TABLE IF EXISTS `custom_domains`")
                db.execSQL("DROP TABLE IF EXISTS `dns_block_log`")
                // Note: VACUUM cannot run inside Room's migration transaction.
                // It is executed outside the transaction in AppModule's RoomDatabase.Callback.onOpen().
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `time_blocks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `purpose` TEXT NOT NULL DEFAULT '',
                        `tasks` TEXT NOT NULL DEFAULT '',
                        `blockType` TEXT NOT NULL,
                        `daysOfWeek` TEXT NOT NULL,
                        `startMinuteOfDay` INTEGER NOT NULL,
                        `endMinuteOfDay` INTEGER NOT NULL,
                        `overrideShieldProfile` TEXT,
                        `overrideDnsDistraction` INTEGER,
                        `overrideDnsAdultExtended` INTEGER,
                        `overrideTimerAutoSuggest` INTEGER,
                        `overrideDndEnabled` INTEGER,
                        `isEnabled` INTEGER NOT NULL DEFAULT 1,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Extend time_blocks with Phase 4.5 / sync-ready columns
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `activityId` INTEGER")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `customCategoryId` INTEGER")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `reminderMinuteOfDay` INTEGER")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `uuid` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `deviceId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `deleted` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_block_categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `defaultShieldProfile` TEXT NOT NULL,
                        `defaultDnsDistraction` INTEGER NOT NULL,
                        `defaultTimerAutoSuggest` INTEGER NOT NULL,
                        `defaultDndEnabled` INTEGER NOT NULL,
                        `uuid` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `block_runs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `blockId` INTEGER NOT NULL,
                        `date` TEXT NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `endedAt` INTEGER,
                        `attendance` TEXT NOT NULL,
                        `uuid` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sleep_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `blockRunId` INTEGER,
                        `date` TEXT NOT NULL,
                        `completedAsScheduled` INTEGER NOT NULL,
                        `asleepTimeMillis` INTEGER NOT NULL,
                        `awakeTimeMillis` INTEGER NOT NULL,
                        `sleepMinutes` INTEGER NOT NULL,
                        `uuid` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `dueDate` TEXT,
                        `scheduledBlockId` INTEGER,
                        `scheduledDate` TEXT,
                        `activityId` INTEGER,
                        `status` TEXT NOT NULL,
                        `reminderAtMillis` INTEGER,
                        `doneAt` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `uuid` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `task_updates` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `taskId` INTEGER NOT NULL,
                        `progressNote` TEXT,
                        `status` TEXT NOT NULL,
                        `nextAction` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `uuid` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `activities` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `goalType` TEXT NOT NULL,
                        `goalValue` INTEGER,
                        `archived` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `uuid` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `activity_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `activityId` INTEGER NOT NULL,
                        `date` TEXT NOT NULL,
                        `minutes` INTEGER,
                        `source` TEXT NOT NULL,
                        `blockRunId` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `uuid` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `activity_goal_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `activityId` INTEGER NOT NULL,
                        `weekStart` TEXT NOT NULL,
                        `goalValue` INTEGER NOT NULL,
                        `nextGoalValue` INTEGER,
                        `dismissedAt` INTEGER,
                        `uuid` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `specificDate` TEXT")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `focusType` TEXT NOT NULL DEFAULT 'DEEP_WORK'")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `activityIdsCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `blockedAppsCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `focusIntervalMin` INTEGER")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `breakIntervalMin` INTEGER")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `reminderSoundMode` TEXT NOT NULL DEFAULT 'DEFAULT'")
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `reminderSoundUri` TEXT")

                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `focusType` TEXT NOT NULL DEFAULT 'DEEP_WORK'")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `activityIdsCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `blockedAppsCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `nextSteps` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `activities` ADD COLUMN `focusType` TEXT NOT NULL DEFAULT 'DEEP_WORK'")
                db.execSQL("ALTER TABLE `activities` ADD COLUMN `blockedAppsCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `activities` ADD COLUMN `nextSteps` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `activities` ADD COLUMN `location` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `time_blocks` ADD COLUMN `location` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `location` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sleep_logs` ADD COLUMN `qualityRating` INTEGER NOT NULL DEFAULT 4")
                db.execSQL("ALTER TABLE `sleep_logs` ADD COLUMN `qualityNote` TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
