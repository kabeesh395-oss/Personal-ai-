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
import com.example.data.AgentId
import com.example.data.BRILLIANT_PROJECT_ID
import com.example.data.MilestoneStatus
import com.example.data.StudyMilestone
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.WorkspaceTask
import com.example.data.currentMonthKey
import kotlinx.coroutines.flow.Flow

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
)

@Dao
interface LocalTaskDao {
    @Query("SELECT * FROM local_tasks ORDER BY createdAtMs ASC")
    fun observeAllTasks(): Flow<List<LocalTaskEntity>>

    @Query("SELECT * FROM local_tasks WHERE category = :category AND archived = 0")
    suspend fun getActiveTasksByCategory(category: String): List<LocalTaskEntity>

    @Query("SELECT id FROM local_tasks")
    suspend fun getAllIds(): List<String>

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

@Database(
    entities = [LocalTaskEntity::class, LocalMilestoneEntity::class, LocalMetaEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class KabeeshLocalDatabase : RoomDatabase() {
    abstract fun taskDao(): LocalTaskDao
    abstract fun milestoneDao(): LocalMilestoneDao
    abstract fun metaDao(): LocalMetaDao

    companion object {
        @Volatile
        private var INSTANCE: KabeeshLocalDatabase? = null

        fun getInstance(context: Context): KabeeshLocalDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KabeeshLocalDatabase::class.java,
                    "kabeesh_local.db",
                ).build().also { INSTANCE = it }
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

@Suppress("unused")
private fun keepEnumsReferenced() {
    TaskCategory.PERMANENT
    TaskRecurrence.DAILY
    TaskPriority.MEDIUM
    MilestoneStatus.NOT_STARTED
    AgentId.MANAGER
}
