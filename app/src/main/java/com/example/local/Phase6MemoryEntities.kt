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

// ── Phase 6 Entities: Long-Term Personal Memory, Permissions & Study Mistakes ──

@Entity(tableName = "local_personal_memories")
data class LocalPersonalMemoryEntity(
    @PrimaryKey val id: String,
    val category: String, // MemoryCategory.name
    val title: String,
    val content: String,
    val confidence: String = "CONFIRMED", // CONFIRMED | ASSUMPTION
    val source: String = "USER", // USER | CHAT | STUDY | TASK | AGENT
    val tagsCsv: String = "",
    val pinned: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_agent_memory_permissions")
data class LocalAgentMemoryPermissionEntity(
    @PrimaryKey val agentId: String,
    val canReadMemory: Boolean = true,
    val allowedCategoriesCsv: String = "",
    val canReadChatHistory: Boolean = true,
    val canReadStudyWeakness: Boolean = false,
    val canReadProjects: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    val allowedCategories: Set<String>
        get() = allowedCategoriesCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
}

@Entity(tableName = "local_study_mistakes")
data class LocalStudyMistakeEntity(
    @PrimaryKey val id: String,
    val lessonId: String,
    val courseId: String,
    val trackName: String,
    val stepId: String,
    val stepTitle: String,
    val wrongExplanation: String,
    val mistakeCount: Int = 1,
    val resolved: Boolean = false,
    val lastMistakeAtMs: Long = System.currentTimeMillis(),
)

// ── Phase 6 DAOs ─────────────────────────────────────────────────────────────

@Dao
interface LocalPersonalMemoryDao {
    @Query("SELECT * FROM local_personal_memories ORDER BY pinned DESC, updatedAtMs DESC")
    fun observeAll(): Flow<List<LocalPersonalMemoryEntity>>

    @Query("SELECT * FROM local_personal_memories ORDER BY pinned DESC, updatedAtMs DESC")
    suspend fun getAll(): List<LocalPersonalMemoryEntity>

    @Query("SELECT * FROM local_personal_memories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocalPersonalMemoryEntity?

    @Query(
        "SELECT * FROM local_personal_memories " +
            "WHERE LOWER(title) LIKE '%' || LOWER(:query) || '%' " +
            "OR LOWER(content) LIKE '%' || LOWER(:query) || '%' " +
            "OR LOWER(tagsCsv) LIKE '%' || LOWER(:query) || '%' " +
            "ORDER BY pinned DESC, updatedAtMs DESC"
    )
    suspend fun search(query: String): List<LocalPersonalMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalPersonalMemoryEntity)

    @Query("DELETE FROM local_personal_memories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM local_personal_memories")
    suspend fun clearAll()
}

@Dao
interface LocalAgentMemoryPermissionDao {
    @Query("SELECT * FROM local_agent_memory_permissions")
    fun observeAll(): Flow<List<LocalAgentMemoryPermissionEntity>>

    @Query("SELECT * FROM local_agent_memory_permissions")
    suspend fun getAll(): List<LocalAgentMemoryPermissionEntity>

    @Query("SELECT * FROM local_agent_memory_permissions WHERE agentId = :agentId LIMIT 1")
    suspend fun getForAgent(agentId: String): LocalAgentMemoryPermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalAgentMemoryPermissionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaults(items: List<LocalAgentMemoryPermissionEntity>)
}

@Dao
interface LocalStudyMistakeDao {
    @Query("SELECT * FROM local_study_mistakes ORDER BY resolved ASC, lastMistakeAtMs DESC")
    fun observeAll(): Flow<List<LocalStudyMistakeEntity>>

    @Query("SELECT * FROM local_study_mistakes WHERE resolved = 0 ORDER BY mistakeCount DESC, lastMistakeAtMs DESC")
    suspend fun getUnresolved(): List<LocalStudyMistakeEntity>

    @Query("SELECT * FROM local_study_mistakes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocalStudyMistakeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalStudyMistakeEntity)

    @Query("UPDATE local_study_mistakes SET resolved = :resolved WHERE id = :id")
    suspend fun setResolved(id: String, resolved: Boolean)

    @Query("UPDATE local_study_mistakes SET resolved = 1 WHERE lessonId = :lessonId")
    suspend fun resolveAllForLesson(lessonId: String)

    @Query("DELETE FROM local_study_mistakes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM local_study_mistakes")
    suspend fun clearAll()
}

// ── Safe Non-Destructive Migration 3 -> 4 ────────────────────────────────────

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_personal_memories` (
                `id` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `content` TEXT NOT NULL,
                `confidence` TEXT NOT NULL,
                `source` TEXT NOT NULL,
                `tagsCsv` TEXT NOT NULL,
                `pinned` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_agent_memory_permissions` (
                `agentId` TEXT NOT NULL,
                `canReadMemory` INTEGER NOT NULL,
                `allowedCategoriesCsv` TEXT NOT NULL,
                `canReadChatHistory` INTEGER NOT NULL,
                `canReadStudyWeakness` INTEGER NOT NULL,
                `canReadProjects` INTEGER NOT NULL,
                `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`agentId`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `local_study_mistakes` (
                `id` TEXT NOT NULL,
                `lessonId` TEXT NOT NULL,
                `courseId` TEXT NOT NULL,
                `trackName` TEXT NOT NULL,
                `stepId` TEXT NOT NULL,
                `stepTitle` TEXT NOT NULL,
                `wrongExplanation` TEXT NOT NULL,
                `mistakeCount` INTEGER NOT NULL,
                `resolved` INTEGER NOT NULL,
                `lastMistakeAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
    }
}
