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

// ── Phase 2 Entities: Task History, Agent Configs & Automation Log ───────────

@Entity(tableName = "local_task_history")
data class LocalTaskHistoryEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val taskTitle: String,
    val category: String,
    val action: String, // COMPLETED | UNCHECKED | ARCHIVED | PAUSED | RESUMED
    val dateKey: String,
    val createdAtMs: Long,
)

@Entity(tableName = "local_agent_configs")
data class LocalAgentConfigEntity(
    @PrimaryKey val agentId: String,
    val enabled: Boolean = true,
    val requireApproval: Boolean = true,
    val scheduleMode: String = "MANUAL", // MANUAL | DAILY | WEEKLY
    val scheduleTime: String = "09:00",
    val lastRunAtMs: Long = 0L,
    val lastStatus: String = "IDLE", // IDLE | PENDING | RUNNING | COMPLETED | FAILED
    val lastError: String? = null,
    val lastRunSummary: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_agent_activity_log")
data class LocalAgentActivityEntity(
    @PrimaryKey val id: String,
    val agentId: String,
    val triggerType: String, // MANUAL | SCHEDULED | CHAT | SYSTEM
    val dedupeKey: String,
    val title: String,
    val status: String, // PENDING | RUNNING | COMPLETED | FAILED
    val summary: String,
    val errorMessage: String? = null,
    val requiresApproval: Boolean = false,
    val approvalStatus: String = "NONE", // NONE | PENDING_APPROVAL | APPROVED | REJECTED
    val createdAtMs: Long,
    val finishedAtMs: Long = 0L,
)

// ── Phase 3 Entities: Monitored GitHub Repos, Opportunities & Dev.to ─────────

@Entity(tableName = "local_monitored_repos")
data class LocalMonitoredRepoEntity(
    @PrimaryKey val repoFullName: String,
    val owner: String,
    val name: String,
    val language: String,
    val description: String,
    val htmlUrl: String,
    val branchCount: Int = 0,
    val openIssuesCount: Int = 0,
    val openPrsCount: Int = 0,
    val lastCommitMessage: String = "",
    val lastCommitDate: String = "",
    val lastSyncedAtMs: Long = 0L,
)

@Entity(tableName = "local_saved_opportunities")
data class LocalSavedOpportunityEntity(
    @PrimaryKey val id: String,
    val platform: String, // UNSTOP | DEVPOST | OFFICIAL | AI_RESEARCH
    val title: String,
    val organizer: String,
    val kind: String, // Hackathon | Competition | Internship | Challenge | ...
    val deadline: String,
    val eligibility: String,
    val url: String,
    val notes: String,
    val checklistEncoded: String = "",
    val completedChecklistEncoded: String = "",
    val draftPitch: String = "",
    val savedAtMs: Long = System.currentTimeMillis(),
    val category: String = "Hackathons",
    val trackerStatus: String = "SAVED", // SAVED | INTERESTED | APPLIED | SHORTLISTED | REJECTED | ARCHIVED
    val verificationStatus: String = "USER_ADDED", // VERIFIED_OFFICIAL | AI_DISCOVERED_UNVERIFIED | USER_ADDED
    val costTerms: String = "Verify terms on official page",
    val requiredDocs: String = "",
    val applicationProcess: String = "",
    val durationNote: String = "",
    val renewalNote: String = "",
    val lastCheckedAtMs: Long = 0L,
    val previousDeadline: String = "",
) {
    val checklist: List<String> get() = LocalMilestoneEntity.decodeList(checklistEncoded)
    val completedChecklist: List<String> get() = LocalMilestoneEntity.decodeList(completedChecklistEncoded)
}

@Entity(tableName = "local_eligibility_profile")
data class LocalEligibilityProfileEntity(
    @PrimaryKey val id: String = "eligibility_profile",
    val educationLevel: String = "Undergraduate",
    val degree: String = "B.E. / B.Tech / B.Sc",
    val specialization: String = "Computer Science / AI",
    val studyYear: Int = 2,
    val age: Int = 20,
    val country: String = "India",
    val hasStudentEmail: Boolean = false,
    val hasGitHubProfile: Boolean = false,
    val skillsCsv: String = "Python, Kotlin, DSA",
    val notificationsEnabled: Boolean = true,
    val reminderDaysBefore: Int = 7,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface LocalEligibilityDao {
    @Query("SELECT * FROM local_eligibility_profile WHERE id = 'eligibility_profile' LIMIT 1")
    fun observeProfile(): Flow<LocalEligibilityProfileEntity?>

    @Query("SELECT * FROM local_eligibility_profile WHERE id = 'eligibility_profile' LIMIT 1")
    suspend fun getProfile(): LocalEligibilityProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: LocalEligibilityProfileEntity)
}

@Entity(tableName = "local_saved_articles")
data class LocalSavedArticleEntity(
    @PrimaryKey val id: String,
    val externalId: String,
    val title: String,
    val author: String,
    val tagsEncoded: String,
    val url: String,
    val readingTimeMin: Int,
    val publishedAt: String,
    val isDraft: Boolean = false,
    val draftBody: String = "",
    val requiresApproval: Boolean = true,
    val savedAtMs: Long = System.currentTimeMillis(),
) {
    val tags: List<String> get() = LocalMilestoneEntity.decodeList(tagsEncoded)
}

// ── Phase 4 Entity: Multi-Thread Conversations ───────────────────────────────

@Entity(tableName = "local_chat_threads")
data class LocalChatThreadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val defaultAgentId: String = "MANAGER",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface LocalChatThreadDao {
    @Query("SELECT * FROM local_chat_threads ORDER BY updatedAtMs DESC")
    fun observeThreads(): Flow<List<LocalChatThreadEntity>>

    @Query("SELECT COUNT(*) FROM local_chat_threads")
    suspend fun countThreads(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThread(thread: LocalChatThreadEntity)

    @Query("UPDATE local_chat_threads SET title = :title, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun renameThread(id: String, title: String, updatedAtMs: Long)

    @Query("UPDATE local_chat_threads SET updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun touchThread(id: String, updatedAtMs: Long)

    @Query("DELETE FROM local_chat_threads WHERE id = :id")
    suspend fun deleteThread(id: String)
}

// ── Phase 2 & 3 DAOs ─────────────────────────────────────────────────────────

@Dao
interface LocalTaskHistoryDao {
    @Query("SELECT * FROM local_task_history ORDER BY createdAtMs DESC LIMIT 100")
    fun observeRecentHistory(): Flow<List<LocalTaskHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: LocalTaskHistoryEntity)

    @Query("DELETE FROM local_task_history WHERE taskId = :taskId")
    suspend fun deleteForTask(taskId: String)
}

@Dao
interface LocalAgentControlDao {
    @Query("SELECT * FROM local_agent_configs")
    fun observeConfigs(): Flow<List<LocalAgentConfigEntity>>

    @Query("SELECT * FROM local_agent_configs WHERE agentId = :agentId LIMIT 1")
    suspend fun getConfig(agentId: String): LocalAgentConfigEntity?

    @Query("SELECT * FROM local_agent_configs")
    suspend fun getAllConfigs(): List<LocalAgentConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: LocalAgentConfigEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaultConfigs(configs: List<LocalAgentConfigEntity>)

    @Query("SELECT * FROM local_agent_activity_log ORDER BY createdAtMs DESC LIMIT 120")
    fun observeActivityLog(): Flow<List<LocalAgentActivityEntity>>

    @Query("SELECT COUNT(*) FROM local_agent_activity_log WHERE dedupeKey = :dedupeKey AND status IN ('PENDING','RUNNING','COMPLETED')")
    suspend fun countActiveOrCompletedByDedupe(dedupeKey: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivity(entry: LocalAgentActivityEntity)

    @Query("UPDATE local_agent_activity_log SET status = :status, summary = :summary, errorMessage = :errorMessage, requiresApproval = :requiresApproval, approvalStatus = :approvalStatus, finishedAtMs = :finishedAtMs WHERE id = :id")
    suspend fun finalizeActivity(
        id: String,
        status: String,
        summary: String,
        errorMessage: String?,
        requiresApproval: Boolean,
        approvalStatus: String,
        finishedAtMs: Long,
    )

    @Query("UPDATE local_agent_activity_log SET approvalStatus = :approvalStatus WHERE id = :id")
    suspend fun updateApprovalStatus(id: String, approvalStatus: String)

    @Query("DELETE FROM local_agent_activity_log")
    suspend fun clearActivityLog()
}

@Dao
interface LocalMonitoredRepoDao {
    @Query("SELECT * FROM local_monitored_repos ORDER BY lastSyncedAtMs DESC, repoFullName ASC")
    fun observeAll(): Flow<List<LocalMonitoredRepoEntity>>

    @Query("SELECT * FROM local_monitored_repos WHERE repoFullName = :fullName LIMIT 1")
    suspend fun getByFullName(fullName: String): LocalMonitoredRepoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(repo: LocalMonitoredRepoEntity)

    @Query("DELETE FROM local_monitored_repos WHERE repoFullName = :fullName")
    suspend fun delete(fullName: String)
}

@Dao
interface LocalOpportunityDao {
    @Query("SELECT * FROM local_saved_opportunities ORDER BY CASE WHEN deadline = '' THEN '9999-99-99' ELSE deadline END ASC, savedAtMs DESC")
    fun observeAll(): Flow<List<LocalSavedOpportunityEntity>>

    @Query("SELECT * FROM local_saved_opportunities WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocalSavedOpportunityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalSavedOpportunityEntity)

    @Query("DELETE FROM local_saved_opportunities WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface LocalArticleDao {
    @Query("SELECT * FROM local_saved_articles ORDER BY savedAtMs DESC")
    fun observeAll(): Flow<List<LocalSavedArticleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalSavedArticleEntity)

    @Query("DELETE FROM local_saved_articles WHERE id = :id")
    suspend fun delete(id: String)
}

// ── Safe Non-Destructive Migration 2 -> 3 ────────────────────────────────────

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `local_integrations` ADD COLUMN `lastSyncedAtMs` INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "ALTER TABLE `local_chat_messages` ADD COLUMN `threadId` TEXT NOT NULL DEFAULT 'default'"
        )
        db.execSQL(
            "ALTER TABLE `local_chat_messages` ADD COLUMN `attachmentLabel` TEXT"
        )
        db.execSQL(
            "ALTER TABLE `local_meta` ADD COLUMN `memoryEnabled` INTEGER NOT NULL DEFAULT 1"
        )
        db.execSQL(
            "ALTER TABLE `local_meta` ADD COLUMN `preferredAiModel` TEXT NOT NULL DEFAULT 'AUTO_FREE'"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_chat_threads` (
                `id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `defaultAgentId` TEXT NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_task_history` (
                `id` TEXT NOT NULL,
                `taskId` TEXT NOT NULL,
                `taskTitle` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `action` TEXT NOT NULL,
                `dateKey` TEXT NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_agent_configs` (
                `agentId` TEXT NOT NULL,
                `enabled` INTEGER NOT NULL,
                `requireApproval` INTEGER NOT NULL,
                `scheduleMode` TEXT NOT NULL,
                `scheduleTime` TEXT NOT NULL,
                `lastRunAtMs` INTEGER NOT NULL,
                `lastStatus` TEXT NOT NULL,
                `lastError` TEXT,
                `lastRunSummary` TEXT,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`agentId`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_agent_activity_log` (
                `id` TEXT NOT NULL,
                `agentId` TEXT NOT NULL,
                `triggerType` TEXT NOT NULL,
                `dedupeKey` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `summary` TEXT NOT NULL,
                `errorMessage` TEXT,
                `requiresApproval` INTEGER NOT NULL,
                `approvalStatus` TEXT NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                `finishedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_monitored_repos` (
                `repoFullName` TEXT NOT NULL,
                `owner` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `language` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `htmlUrl` TEXT NOT NULL,
                `branchCount` INTEGER NOT NULL,
                `openIssuesCount` INTEGER NOT NULL,
                `openPrsCount` INTEGER NOT NULL,
                `lastCommitMessage` TEXT NOT NULL,
                `lastCommitDate` TEXT NOT NULL,
                `lastSyncedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`repoFullName`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_saved_opportunities` (
                `id` TEXT NOT NULL,
                `platform` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `organizer` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `deadline` TEXT NOT NULL,
                `eligibility` TEXT NOT NULL,
                `url` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `checklistEncoded` TEXT NOT NULL,
                `completedChecklistEncoded` TEXT NOT NULL,
                `draftPitch` TEXT NOT NULL,
                `savedAtMs` INTEGER NOT NULL,
                `category` TEXT NOT NULL DEFAULT 'Hackathons',
                `trackerStatus` TEXT NOT NULL DEFAULT 'SAVED',
                `verificationStatus` TEXT NOT NULL DEFAULT 'USER_ADDED',
                `costTerms` TEXT NOT NULL DEFAULT 'Verify terms on official page',
                `requiredDocs` TEXT NOT NULL DEFAULT '',
                `applicationProcess` TEXT NOT NULL DEFAULT '',
                `durationNote` TEXT NOT NULL DEFAULT '',
                `renewalNote` TEXT NOT NULL DEFAULT '',
                `lastCheckedAtMs` INTEGER NOT NULL DEFAULT 0,
                `previousDeadline` TEXT NOT NULL DEFAULT '',
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_eligibility_profile` (
                `id` TEXT NOT NULL,
                `educationLevel` TEXT NOT NULL,
                `degree` TEXT NOT NULL,
                `specialization` TEXT NOT NULL,
                `studyYear` INTEGER NOT NULL,
                `age` INTEGER NOT NULL,
                `country` TEXT NOT NULL,
                `hasStudentEmail` INTEGER NOT NULL,
                `hasGitHubProfile` INTEGER NOT NULL,
                `skillsCsv` TEXT NOT NULL,
                `notificationsEnabled` INTEGER NOT NULL,
                `reminderDaysBefore` INTEGER NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_saved_articles` (
                `id` TEXT NOT NULL,
                `externalId` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `author` TEXT NOT NULL,
                `tagsEncoded` TEXT NOT NULL,
                `url` TEXT NOT NULL,
                `readingTimeMin` INTEGER NOT NULL,
                `publishedAt` TEXT NOT NULL,
                `isDraft` INTEGER NOT NULL,
                `draftBody` TEXT NOT NULL,
                `requiresApproval` INTEGER NOT NULL,
                `savedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
    }
}
