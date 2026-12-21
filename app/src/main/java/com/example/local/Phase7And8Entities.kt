package com.example.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

// ── Phase 7 Entities: Cloud Memory Sync Meta, Notification Prefs & History ───

@Entity(tableName = "local_memory_sync_meta")
data class LocalMemorySyncMetaEntity(
    @PrimaryKey val memoryId: String,
    val userApprovedSync: Boolean = false,
    val syncState: String = "LOCAL_ONLY", // LOCAL_ONLY | PENDING_UPLOAD | SYNCED | CONFLICT | PENDING_DELETE
    val contentHash: String = "",
    val cloudUpdatedAtMs: Long = 0L,
    val lastSyncedAtMs: Long = 0L,
    val deletedLocally: Boolean = false,
    val conflictNote: String = "",
)

@Entity(tableName = "local_notification_prefs")
data class LocalNotificationPrefsEntity(
    @PrimaryKey val id: String = "default_prefs",
    val notificationsEnabled: Boolean = true,
    val deadlinesEnabled: Boolean = true,
    val pendingTasksEnabled: Boolean = true,
    val studyRemindersEnabled: Boolean = true,
    val opportunitiesEnabled: Boolean = true,
    val agentFailuresEnabled: Boolean = true,
    val projectUpdatesEnabled: Boolean = true,
    val studyReminderHour: Int = 19,
    val studyReminderMinute: Int = 0,
    val dailyBriefHour: Int = 8,
    val dailyBriefMinute: Int = 30,
    val backgroundAutomationEnabled: Boolean = true,
    val lastSyncAtMs: Long = 0L,
    val lastSyncSummary: String = "Not synced yet",
    val lastBriefGeneratedDate: String = "",
    val lastAutomationRunAtMs: Long = 0L,
    val lastAutomationSummary: String = "No background run yet",
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_notification_history")
data class LocalNotificationHistoryEntity(
    @PrimaryKey val id: String,
    val category: String, // DEADLINE | TASK | STUDY | OPPORTUNITY | FAILURE | PROJECT | DAILY_BRIEF
    val title: String,
    val body: String,
    val createdAtMs: Long,
    val deliveredToSystem: Boolean,
    val deliveryNote: String = "",
)

// ── Phase 8 Entity: Persisted AI Execution Plans ─────────────────────────────

@Entity(tableName = "local_execution_plans")
data class LocalExecutionPlanEntity(
    @PrimaryKey val id: String,
    val goal: String,
    val status: String, // DRAFT | RUNNING | COMPLETED | PARTIAL_FAILURE | CANCELLED
    val planJson: String,
    val approvedByUser: Boolean = false,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

// ── Phase 7 & 8 DAOs ─────────────────────────────────────────────────────────

@Dao
interface LocalMemorySyncMetaDao {
    @Query("SELECT * FROM local_memory_sync_meta")
    fun observeAll(): Flow<List<LocalMemorySyncMetaEntity>>

    @Query("SELECT * FROM local_memory_sync_meta")
    suspend fun getAll(): List<LocalMemorySyncMetaEntity>

    @Query("SELECT * FROM local_memory_sync_meta WHERE memoryId = :memoryId LIMIT 1")
    suspend fun getForMemory(memoryId: String): LocalMemorySyncMetaEntity?

    @Query("SELECT * FROM local_memory_sync_meta WHERE userApprovedSync = 1 AND syncState IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    suspend fun getPendingMutations(): List<LocalMemorySyncMetaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalMemorySyncMetaEntity)

    @Query("DELETE FROM local_memory_sync_meta WHERE memoryId = :memoryId")
    suspend fun deleteById(memoryId: String)

    @Query("DELETE FROM local_memory_sync_meta")
    suspend fun clearAll()
}

@Dao
interface LocalNotificationPrefsDao {
    @Query("SELECT * FROM local_notification_prefs WHERE id = 'default_prefs' LIMIT 1")
    fun observePrefs(): Flow<LocalNotificationPrefsEntity?>

    @Query("SELECT * FROM local_notification_prefs WHERE id = 'default_prefs' LIMIT 1")
    suspend fun getPrefs(): LocalNotificationPrefsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalNotificationPrefsEntity)
}

@Dao
interface LocalNotificationHistoryDao {
    @Query("SELECT * FROM local_notification_history ORDER BY createdAtMs DESC LIMIT 100")
    fun observeRecent(): Flow<List<LocalNotificationHistoryEntity>>

    @Query("SELECT * FROM local_notification_history ORDER BY createdAtMs DESC LIMIT 100")
    suspend fun getRecent(): List<LocalNotificationHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LocalNotificationHistoryEntity)

    @Query("DELETE FROM local_notification_history")
    suspend fun clearAll()
}

@Dao
interface LocalExecutionPlanDao {
    @Query("SELECT * FROM local_execution_plans ORDER BY updatedAtMs DESC LIMIT 30")
    fun observeRecent(): Flow<List<LocalExecutionPlanEntity>>

    @Query("SELECT * FROM local_execution_plans WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocalExecutionPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalExecutionPlanEntity)

    @Query("DELETE FROM local_execution_plans WHERE id = :id")
    suspend fun deleteById(id: String)
}

// ── Safe Non-Destructive Migration 4 -> 5 ────────────────────────────────────

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_memory_sync_meta` (
                `memoryId` TEXT NOT NULL,
                `userApprovedSync` INTEGER NOT NULL,
                `syncState` TEXT NOT NULL,
                `contentHash` TEXT NOT NULL,
                `cloudUpdatedAtMs` INTEGER NOT NULL,
                `lastSyncedAtMs` INTEGER NOT NULL,
                `deletedLocally` INTEGER NOT NULL,
                `conflictNote` TEXT NOT NULL,
                PRIMARY KEY(`memoryId`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_notification_prefs` (
                `id` TEXT NOT NULL,
                `notificationsEnabled` INTEGER NOT NULL,
                `deadlinesEnabled` INTEGER NOT NULL,
                `pendingTasksEnabled` INTEGER NOT NULL,
                `studyRemindersEnabled` INTEGER NOT NULL,
                `opportunitiesEnabled` INTEGER NOT NULL,
                `agentFailuresEnabled` INTEGER NOT NULL,
                `projectUpdatesEnabled` INTEGER NOT NULL,
                `studyReminderHour` INTEGER NOT NULL,
                `studyReminderMinute` INTEGER NOT NULL,
                `dailyBriefHour` INTEGER NOT NULL,
                `dailyBriefMinute` INTEGER NOT NULL,
                `backgroundAutomationEnabled` INTEGER NOT NULL,
                `lastSyncAtMs` INTEGER NOT NULL,
                `lastSyncSummary` TEXT NOT NULL,
                `lastBriefGeneratedDate` TEXT NOT NULL,
                `lastAutomationRunAtMs` INTEGER NOT NULL,
                `lastAutomationSummary` TEXT NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_notification_history` (
                `id` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `body` TEXT NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                `deliveredToSystem` INTEGER NOT NULL,
                `deliveryNote` TEXT NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_execution_plans` (
                `id` TEXT NOT NULL,
                `goal` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `planJson` TEXT NOT NULL,
                `approvedByUser` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
    }
}
