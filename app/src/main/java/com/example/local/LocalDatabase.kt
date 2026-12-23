package com.example.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.AgentId
import com.example.data.BRILLIANT_PROJECT_ID
import com.example.data.ChatMessage
import com.example.data.MilestoneStatus
import com.example.data.PlatformIntegration
import com.example.data.StudyMilestone
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.WorkspaceTask
import com.example.data.currentMonthKey
import com.example.study.LessonProgress
import com.example.study.StudyProfileSummary
import kotlinx.coroutines.flow.Flow

// ── Phase 1 Existing Entities (Preserved) ───────────────────────────────────

@Entity(tableName = "local_tasks")
data class LocalTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String?,
    val category: String,
    val recurrence: String,
    val customDays: String?,
    val priority: String,
    val completed: Boolean,
    val paused: Boolean,
    val archived: Boolean,
    val monthKey: String,
    val deadline: String?,
    val streakCount: Long,
    val bestStreak: Long,
    val lastCompletedDate: String?,
    val assignedAgent: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
) {
    fun toDomain(): WorkspaceTask = WorkspaceTask(
        id = id,
        userId = "local",
        title = title,
        description = description,
        category = category,
        recurrence = recurrence,
        customDays = customDays,
        priority = priority,
        completed = completed,
        paused = paused,
        archived = archived,
        monthKey = monthKey,
        deadline = deadline,
        streakCount = streakCount,
        bestStreak = bestStreak,
        lastCompletedDate = lastCompletedDate,
        assignedAgent = assignedAgent,
    )
}

@Entity(tableName = "local_milestones")
data class LocalMilestoneEntity(
    @PrimaryKey val id: String,
    val projectId: String = BRILLIANT_PROJECT_ID,
    val phaseNumber: Long,
    val title: String,
    val summary: String,
    val status: String,
    val notes: String,
    val deliverablesEncoded: String,
    val completedDeliverablesEncoded: String,
    val updatedAtMs: Long,
) {
    fun toDomain(): StudyMilestone = StudyMilestone(
        id = id,
        userId = "local",
        projectId = projectId,
        phaseNumber = phaseNumber,
        title = title,
        summary = summary,
        status = status,
        notes = notes,
        deliverables = decodeList(deliverablesEncoded),
        completedDeliverables = decodeList(completedDeliverablesEncoded),
    )

    companion object {
        private const val DELIM = "\u001F"
        fun encodeList(items: List<String>): String = items.joinToString(DELIM)
        fun decodeList(raw: String): List<String> =
            if (raw.isEmpty()) emptyList() else raw.split(DELIM)
    }
}

@Entity(tableName = "local_meta")
data class LocalMetaEntity(
    @PrimaryKey val id: String = "workspace_meta",
    val displayName: String = "Kabeesh",
    val activeMonthKey: String = currentMonthKey(),
    val starterSeeded: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val memoryEnabled: Boolean = true,
    val preferredAiModel: String = "AUTO_FREE",
)

// ── Phase 2 New Entities: Interactive Study, Chat, Research, Career, GitHub ─

@Entity(tableName = "local_lesson_progress")
data class LocalLessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val courseId: String,
    val completedStepsCount: Int,
    val totalSteps: Int,
    val isCompleted: Boolean,
    val bestScorePercent: Int,
    val attempts: Int,
    val xpEarned: Int,
    val lastStudiedDate: String?,
    val updatedAtMs: Long,
) {
    fun toDomain(): LessonProgress = LessonProgress(
        lessonId = lessonId,
        courseId = courseId,
        completedStepsCount = completedStepsCount,
        totalSteps = totalSteps,
        isCompleted = isCompleted,
        bestScorePercent = bestScorePercent,
        attempts = attempts,
        xpEarned = xpEarned,
        lastStudiedDate = lastStudiedDate,
    )
}

@Entity(tableName = "local_study_stats")
data class LocalStudyStatsEntity(
    @PrimaryKey val id: String = "study_stats",
    val totalXp: Int = 0,
    val dailyGoalLessons: Int = 2,
    val lessonsCompletedToday: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val streakCharges: Int = 1,
    val lastStudyDate: String? = null,
    val githubUsername: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    fun toDomain(): StudyProfileSummary = StudyProfileSummary(
        totalXp = totalXp,
        dailyGoalLessons = dailyGoalLessons.coerceIn(1, 10),
        lessonsCompletedToday = lessonsCompletedToday,
        currentStreak = currentStreak,
        bestStreak = bestStreak,
        streakCharges = streakCharges,
        lastStudyDate = lastStudyDate,
    )
}

@Entity(tableName = "local_chat_messages")
data class LocalChatMessageEntity(
    @PrimaryKey val id: String,
    val agentId: String,
    val role: String,
    val content: String,
    val requiresApproval: Boolean,
    val approvalNote: String?,
    val createdAtMs: Long,
    val threadId: String = "default",
    val attachmentLabel: String? = null,
) {
    fun toDomain(): ChatMessage = ChatMessage(
        id = id,
        userId = "local",
        agentId = agentId,
        role = role,
        content = content,
        requiresApproval = requiresApproval,
        approvalNote = approvalNote,
        threadId = threadId,
        attachmentLabel = attachmentLabel,
    )
}

@Entity(tableName = "local_research_briefs")
data class LocalResearchBriefEntity(
    @PrimaryKey val id: String,
    val topic: String,
    val tag: String,
    val title: String,
    val summary: String,
    val keyConceptsEncoded: String,
    val freeToolsEncoded: String,
    val projectIdeasEncoded: String,
    val nextStep: String,
    val createdAtMs: Long,
) {
    val keyConcepts: List<String> get() = LocalMilestoneEntity.decodeList(keyConceptsEncoded)
    val freeTools: List<String> get() = LocalMilestoneEntity.decodeList(freeToolsEncoded)
    val projectIdeas: List<String> get() = LocalMilestoneEntity.decodeList(projectIdeasEncoded)
}

@Entity(tableName = "local_integrations")
data class LocalIntegrationEntity(
    @PrimaryKey val platform: String,
    val handle: String,
    val profileUrl: String?,
    val connectionStatus: String,
    val requireApproval: Boolean,
    val notes: String,
    val updatedAtMs: Long,
    val lastSyncedAtMs: Long = 0L,
) {
    fun toDomain(): PlatformIntegration = PlatformIntegration(
        id = platform,
        userId = "local",
        platform = platform,
        handle = handle,
        profileUrl = profileUrl,
        connectionStatus = connectionStatus,
        requireApproval = requireApproval,
        notes = notes,
        lastSyncedAtMs = lastSyncedAtMs,
    )
}

@Entity(tableName = "local_github_checklist")
data class LocalGitHubChecklistEntity(
    @PrimaryKey val id: String,
    val title: String,
    val completed: Boolean,
    val createdAtMs: Long,
)

// ── DAOs ────────────────────────────────────────────────────────────────────

@Dao
interface LocalTaskDao {
    @Query("SELECT * FROM local_tasks ORDER BY createdAtMs ASC")
    fun observeAllTasks(): Flow<List<LocalTaskEntity>>

    @Query("SELECT * FROM local_tasks WHERE category = :category AND archived = 0")
    suspend fun getActiveTasksByCategory(category: String): List<LocalTaskEntity>

    @Query("SELECT id FROM local_tasks")
    suspend fun getAllIds(): List<String>

    @Query(
        """
        SELECT EXISTS(
          SELECT 1 FROM local_tasks
          WHERE completed = 0 AND archived = 0
            AND title = :title AND description IS :description
            AND category = :category AND recurrence = :recurrence
            AND customDays IS :customDays AND priority = :priority
            AND monthKey = :monthKey AND deadline IS :deadline
            AND assignedAgent = :assignedAgent
        )
        """
    )
    suspend fun hasMatchingUnfinishedTask(
        title: String,
        description: String?,
        category: String,
        recurrence: String,
        customDays: String?,
        priority: String,
        monthKey: String,
        deadline: String?,
        assignedAgent: String,
    ): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: LocalTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<LocalTaskEntity>)

    @Update
    suspend fun updateTask(task: LocalTaskEntity)

    @Query("SELECT * FROM local_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: String): LocalTaskEntity?

    @Query("UPDATE local_tasks SET archived = 1, updatedAtMs = :nowMs WHERE category = 'MONTHLY' AND archived = 0")
    suspend fun archiveActiveMonthlyTasks(nowMs: Long): Int

    @Query("DELETE FROM local_tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: String)
}

@Dao
interface LocalMilestoneDao {
    @Query("SELECT * FROM local_milestones ORDER BY phaseNumber ASC")
    fun observeAllMilestones(): Flow<List<LocalMilestoneEntity>>

    @Query("SELECT id FROM local_milestones")
    suspend fun getAllIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(milestones: List<LocalMilestoneEntity>)

    @Query(
        "UPDATE local_milestones SET status = :status, notes = :notes, " +
            "completedDeliverablesEncoded = :completedEncoded, updatedAtMs = :nowMs WHERE id = :id"
    )
    suspend fun updateMilestone(
        id: String,
        status: String,
        notes: String,
        completedEncoded: String,
        nowMs: Long,
    )
}

@Dao
interface LocalMetaDao {
    @Query("SELECT * FROM local_meta WHERE id = 'workspace_meta' LIMIT 1")
    fun observeMeta(): Flow<LocalMetaEntity?>

    @Query("SELECT * FROM local_meta WHERE id = 'workspace_meta' LIMIT 1")
    suspend fun getMeta(): LocalMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: LocalMetaEntity)
}

@Dao
interface LocalStudyDao {
    @Query("SELECT * FROM local_lesson_progress")
    fun observeAllProgress(): Flow<List<LocalLessonProgressEntity>>

    @Query("SELECT * FROM local_lesson_progress WHERE lessonId = :lessonId LIMIT 1")
    suspend fun getLessonProgress(lessonId: String): LocalLessonProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessonProgress(entity: LocalLessonProgressEntity)

    @Query("SELECT * FROM local_study_stats WHERE id = 'study_stats' LIMIT 1")
    fun observeStats(): Flow<LocalStudyStatsEntity?>

    @Query("SELECT * FROM local_study_stats WHERE id = 'study_stats' LIMIT 1")
    suspend fun getStats(): LocalStudyStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStats(stats: LocalStudyStatsEntity)
}

@Dao
interface LocalChatDao {
    @Query("SELECT * FROM local_chat_messages ORDER BY createdAtMs ASC")
    fun observeAllMessages(): Flow<List<LocalChatMessageEntity>>

    @Query("SELECT * FROM local_chat_messages WHERE threadId = :threadId ORDER BY createdAtMs ASC")
    fun observeMessagesByThread(threadId: String): Flow<List<LocalChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(entity: LocalChatMessageEntity)

    @Query("DELETE FROM local_chat_messages WHERE threadId = :threadId")
    suspend fun clearMessagesInThread(threadId: String)

    @Query("DELETE FROM local_chat_messages")
    suspend fun clearAllMessages()
}

@Dao
interface LocalResearchDao {
    @Query("SELECT * FROM local_research_briefs ORDER BY createdAtMs DESC")
    fun observeAllBriefs(): Flow<List<LocalResearchBriefEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBrief(entity: LocalResearchBriefEntity)

    @Query("DELETE FROM local_research_briefs WHERE id = :id")
    suspend fun deleteBriefById(id: String)
}

@Dao
interface LocalIntegrationDao {
    @Query("SELECT * FROM local_integrations")
    fun observeAllIntegrations(): Flow<List<LocalIntegrationEntity>>

    @Query("SELECT * FROM local_integrations WHERE platform = :platform LIMIT 1")
    suspend fun getIntegration(platform: String): LocalIntegrationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIntegration(entity: LocalIntegrationEntity)

    @Query("DELETE FROM local_integrations WHERE platform = :platform")
    suspend fun deleteIntegration(platform: String)
}

@Dao
interface LocalGitHubDao {
    @Query("SELECT * FROM local_github_checklist ORDER BY createdAtMs ASC")
    fun observeChecklist(): Flow<List<LocalGitHubChecklistEntity>>

    @Query("SELECT COUNT(*) FROM local_github_checklist")
    suspend fun countChecklist(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: LocalGitHubChecklistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<LocalGitHubChecklistEntity>)

    @Query("UPDATE local_github_checklist SET completed = :completed WHERE id = :id")
    suspend fun setCompleted(id: String, completed: Boolean)

    @Query("DELETE FROM local_github_checklist WHERE id = :id")
    suspend fun deleteById(id: String)
}

// ── Database & Safe Migration 1 -> 2 ────────────────────────────────────────

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_lesson_progress` (
                `lessonId` TEXT NOT NULL,
                `courseId` TEXT NOT NULL,
                `completedStepsCount` INTEGER NOT NULL,
                `totalSteps` INTEGER NOT NULL,
                `isCompleted` INTEGER NOT NULL,
                `bestScorePercent` INTEGER NOT NULL,
                `attempts` INTEGER NOT NULL,
                `xpEarned` INTEGER NOT NULL,
                `lastStudiedDate` TEXT,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`lessonId`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_study_stats` (
                `id` TEXT NOT NULL,
                `totalXp` INTEGER NOT NULL,
                `dailyGoalLessons` INTEGER NOT NULL,
                `lessonsCompletedToday` INTEGER NOT NULL,
                `currentStreak` INTEGER NOT NULL,
                `bestStreak` INTEGER NOT NULL,
                `streakCharges` INTEGER NOT NULL,
                `lastStudyDate` TEXT,
                `githubUsername` TEXT NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_chat_messages` (
                `id` TEXT NOT NULL,
                `agentId` TEXT NOT NULL,
                `role` TEXT NOT NULL,
                `content` TEXT NOT NULL,
                `requiresApproval` INTEGER NOT NULL,
                `approvalNote` TEXT,
                `createdAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_research_briefs` (
                `id` TEXT NOT NULL,
                `topic` TEXT NOT NULL,
                `tag` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `summary` TEXT NOT NULL,
                `keyConceptsEncoded` TEXT NOT NULL,
                `freeToolsEncoded` TEXT NOT NULL,
                `projectIdeasEncoded` TEXT NOT NULL,
                `nextStep` TEXT NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_integrations` (
                `platform` TEXT NOT NULL,
                `handle` TEXT NOT NULL,
                `profileUrl` TEXT,
                `connectionStatus` TEXT NOT NULL,
                `requireApproval` INTEGER NOT NULL,
                `notes` TEXT NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`platform`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_github_checklist` (
                `id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `completed` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
    }
}

@Database(
    entities = [
        LocalTaskEntity::class,
        LocalMilestoneEntity::class,
        LocalMetaEntity::class,
        LocalLessonProgressEntity::class,
        LocalStudyStatsEntity::class,
        LocalChatMessageEntity::class,
        LocalResearchBriefEntity::class,
        LocalIntegrationEntity::class,
        LocalGitHubChecklistEntity::class,
        LocalTaskHistoryEntity::class,
        LocalAgentConfigEntity::class,
        LocalAgentActivityEntity::class,
        LocalMonitoredRepoEntity::class,
        LocalSavedOpportunityEntity::class,
        LocalSavedArticleEntity::class,
        LocalChatThreadEntity::class,
        LocalEligibilityProfileEntity::class,
        LocalPersonalMemoryEntity::class,
        LocalAgentMemoryPermissionEntity::class,
        LocalStudyMistakeEntity::class,
        LocalMemorySyncMetaEntity::class,
        LocalNotificationPrefsEntity::class,
        LocalNotificationHistoryEntity::class,
        LocalExecutionPlanEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class KabeeshLocalDatabase : RoomDatabase() {
    abstract fun taskDao(): LocalTaskDao
    abstract fun milestoneDao(): LocalMilestoneDao
    abstract fun metaDao(): LocalMetaDao
    abstract fun studyDao(): LocalStudyDao
    abstract fun chatDao(): LocalChatDao
    abstract fun chatThreadDao(): LocalChatThreadDao
    abstract fun researchDao(): LocalResearchDao
    abstract fun integrationDao(): LocalIntegrationDao
    abstract fun githubDao(): LocalGitHubDao
    abstract fun taskHistoryDao(): LocalTaskHistoryDao
    abstract fun agentControlDao(): LocalAgentControlDao
    abstract fun monitoredRepoDao(): LocalMonitoredRepoDao
    abstract fun opportunityDao(): LocalOpportunityDao
    abstract fun articleDao(): LocalArticleDao
    abstract fun eligibilityDao(): LocalEligibilityDao
    abstract fun personalMemoryDao(): LocalPersonalMemoryDao
    abstract fun agentMemoryPermissionDao(): LocalAgentMemoryPermissionDao
    abstract fun studyMistakeDao(): LocalStudyMistakeDao
    abstract fun memorySyncMetaDao(): LocalMemorySyncMetaDao
    abstract fun notificationPrefsDao(): LocalNotificationPrefsDao
    abstract fun notificationHistoryDao(): LocalNotificationHistoryDao
    abstract fun executionPlanDao(): LocalExecutionPlanDao

    companion object {
        @Volatile
        private var INSTANCE: KabeeshLocalDatabase? = null

        fun getInstance(context: Context): KabeeshLocalDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KabeeshLocalDatabase::class.java,
                    "kabeesh_local.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}

fun defaultMeta() = LocalMetaEntity(
    id = "workspace_meta",
    displayName = "Kabeesh",
    activeMonthKey = currentMonthKey(),
    starterSeeded = false,
    updatedAtMs = System.currentTimeMillis(),
)

fun defaultStudyStats() = LocalStudyStatsEntity(
    id = "study_stats",
    totalXp = 0,
    dailyGoalLessons = 2,
    lessonsCompletedToday = 0,
    currentStreak = 0,
    bestStreak = 0,
    streakCharges = 1,
    lastStudyDate = null,
    githubUsername = "",
    updatedAtMs = System.currentTimeMillis(),
)

@Suppress("unused")
private fun keepEnumsReferenced() {
    TaskCategory.PERMANENT
    TaskRecurrence.DAILY
    TaskPriority.MEDIUM
    MilestoneStatus.NOT_STARTED
    AgentId.MANAGER
}
