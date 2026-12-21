package com.example.local

import com.example.data.AgentId
import com.example.data.DefaultAgentMemoryPermissions
import com.example.data.MemoryCategory
import com.example.data.MemoryConfidence
import com.example.data.MemoryExporter
import com.example.data.MemorySecretGuard
import com.example.data.SecretScanResult
import com.example.data.currentDateKey
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Local SQLite repository for Phase 6 personal memory, agent sharing permissions,
 * and study mistake/weak-topic persistence.
 *
 * Security guarantee:
 * - Every create/update passes through MemorySecretGuard to block passwords/API keys/tokens.
 * - All SQL queries are parameterized Room queries.
 * - Stored strictly on-device in Room SQLite; never silently uploaded to third parties.
 */
class Phase6MemoryRepository(
    private val db: KabeeshLocalDatabase,
) {
    private val memoryDao = db.personalMemoryDao()
    private val permissionDao = db.agentMemoryPermissionDao()
    private val mistakeDao = db.studyMistakeDao()

    fun observeMemories(): Flow<List<LocalPersonalMemoryEntity>> = memoryDao.observeAll()

    fun observeAgentPermissions(): Flow<List<LocalAgentMemoryPermissionEntity>> = permissionDao.observeAll()

    fun observeStudyMistakes(): Flow<List<LocalStudyMistakeEntity>> = mistakeDao.observeAll()

    suspend fun ensureDefaultPermissions() {
        permissionDao.insertDefaults(DefaultAgentMemoryPermissions.allDefaults())
    }

    suspend fun getAllMemories(): List<LocalPersonalMemoryEntity> = memoryDao.getAll()

    suspend fun searchMemories(query: String): List<LocalPersonalMemoryEntity> {
        val clean = query.trim()
        return if (clean.isEmpty()) memoryDao.getAll() else memoryDao.search(clean)
    }

    suspend fun getPermissionForAgent(agent: AgentId): LocalAgentMemoryPermissionEntity {
        ensureDefaultPermissions()
        return permissionDao.getForAgent(agent.name) ?: DefaultAgentMemoryPermissions.defaultFor(agent)
    }

    suspend fun getUnresolvedMistakes(): List<LocalStudyMistakeEntity> = mistakeDao.getUnresolved()

    suspend fun saveMemory(
        id: String? = null,
        category: MemoryCategory,
        title: String,
        content: String,
        confidence: MemoryConfidence = MemoryConfidence.CONFIRMED,
        source: String = "USER",
        tagsCsv: String = "",
        pinned: Boolean = false,
    ): Result<String> = runCatching {
        val cleanTitle = title.trim().take(120)
        val cleanContent = content.trim().take(1200)
        val cleanTags = tagsCsv.trim().take(200)
        require(cleanTitle.isNotEmpty()) { "Memory title cannot be empty." }
        require(cleanContent.isNotEmpty()) { "Memory content cannot be empty." }

        when (val scan = MemorySecretGuard.scan(cleanTitle, cleanContent, cleanTags)) {
            is SecretScanResult.Blocked -> throw SecurityException(scan.reason)
            is SecretScanResult.Warning, SecretScanResult.Safe -> Unit
        }

        val now = System.currentTimeMillis()
        val existing = id?.let { memoryDao.getById(it) }
        val finalId = existing?.id ?: UUID.randomUUID().toString()
        memoryDao.upsert(
            LocalPersonalMemoryEntity(
                id = finalId,
                category = category.name,
                title = cleanTitle,
                content = cleanContent,
                confidence = confidence.name,
                source = existing?.source ?: source,
                tagsCsv = cleanTags,
                pinned = pinned,
                createdAtMs = existing?.createdAtMs ?: now,
                updatedAtMs = now,
            )
        )
        val syncMeta = db.memorySyncMetaDao().getForMemory(finalId)
        val hash = com.example.data.MemorySecretGuard.contentHash(category.name, cleanTitle, cleanContent, cleanTags)
        if (syncMeta != null && syncMeta.userApprovedSync) {
            db.memorySyncMetaDao().upsert(
                syncMeta.copy(
                    syncState = "PENDING_UPLOAD",
                    contentHash = hash,
                    deletedLocally = false,
                )
            )
        }
        finalId
    }

    suspend fun toggleMemoryPinned(id: String): Result<Unit> = runCatching {
        val existing = memoryDao.getById(id) ?: return@runCatching
        memoryDao.upsert(existing.copy(pinned = !existing.pinned, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun deleteMemory(id: String): Result<Unit> = runCatching {
        val syncMeta = db.memorySyncMetaDao().getForMemory(id)
        if (syncMeta != null && syncMeta.userApprovedSync && syncMeta.lastSyncedAtMs > 0L) {
            db.memorySyncMetaDao().upsert(
                syncMeta.copy(
                    syncState = "PENDING_DELETE",
                    deletedLocally = true,
                )
            )
        } else {
            db.memorySyncMetaDao().deleteById(id)
        }
        memoryDao.deleteById(id)
    }

    suspend fun clearAllMemories(): Result<Unit> = runCatching {
        db.memorySyncMetaDao().clearAll()
        memoryDao.clearAll()
    }

    suspend fun updateAgentPermission(
        agent: AgentId,
        canReadMemory: Boolean,
        allowedCategories: Set<String>,
        canReadChatHistory: Boolean,
        canReadStudyWeakness: Boolean,
        canReadProjects: Boolean,
    ): Result<Unit> = runCatching {
        val validCats = allowedCategories
            .filter { cat -> MemoryCategory.entries.any { it.name == cat } }
            .sorted()
            .joinToString(",")
        permissionDao.upsert(
            LocalAgentMemoryPermissionEntity(
                agentId = agent.name,
                canReadMemory = canReadMemory,
                allowedCategoriesCsv = validCats,
                canReadChatHistory = canReadChatHistory,
                canReadStudyWeakness = canReadStudyWeakness,
                canReadProjects = canReadProjects,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun recordStudyMistake(
        lessonId: String,
        courseId: String,
        trackName: String,
        stepId: String,
        stepTitle: String,
        wrongExplanation: String,
    ): Result<Unit> = runCatching {
        val key = "${lessonId}__${stepId}"
        val existing = mistakeDao.getById(key)
        val now = System.currentTimeMillis()
        mistakeDao.upsert(
            LocalStudyMistakeEntity(
                id = key,
                lessonId = lessonId,
                courseId = courseId,
                trackName = trackName.take(60),
                stepId = stepId,
                stepTitle = stepTitle.take(140),
                wrongExplanation = wrongExplanation.take(400),
                mistakeCount = (existing?.mistakeCount ?: 0) + 1,
                resolved = false,
                lastMistakeAtMs = now,
            )
        )
    }

    suspend fun resolveMistake(id: String, resolved: Boolean): Result<Unit> = runCatching {
        mistakeDao.setResolved(id, resolved)
    }

    suspend fun resolveLessonMistakesIfMastered(lessonId: String, scorePercent: Int) {
        if (scorePercent >= 80) {
            mistakeDao.resolveAllForLesson(lessonId)
        }
    }

    suspend fun exportAllAsJson(): Result<String> = runCatching {
        ensureDefaultPermissions()
        MemoryExporter.toJson(
            memories = memoryDao.getAll(),
            permissions = permissionDao.getAll(),
            mistakes = mistakeDao.getUnresolved(),
            exportedAtDate = currentDateKey(),
        )
    }
}
