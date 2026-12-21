package com.example.local

import androidx.room.withTransaction
import com.example.data.AgentId
import com.example.data.BRILLIANT_PROJECT_ID
import com.example.data.MilestoneStatus
import com.example.data.StarterTemplates
import com.example.data.StudyMilestone
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.UserProfile
import com.example.data.WorkspaceTask
import com.example.data.currentDateKey
import com.example.data.currentMonthKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LocalWorkspaceRepository(
    private val db: KabeeshLocalDatabase,
) {
    private val taskDao = db.taskDao()
    private val milestoneDao = db.milestoneDao()
    private val metaDao = db.metaDao()

    fun observeProfile(): Flow<UserProfile> =
        metaDao.observeMeta().map { meta ->
            val current = meta ?: defaultMeta()
            UserProfile(
                id = current.id,
                userId = "local",
                displayName = current.displayName,
                email = null,
                activeMonthKey = current.activeMonthKey,
                approvalRequiredDefault = true,
                starterSeeded = current.starterSeeded,
            )
        }

    fun observeTasks(): Flow<List<WorkspaceTask>> =
        taskDao.observeAllTasks().map { list -> list.map { it.toDomain() } }

    fun observeMilestones(): Flow<List<StudyMilestone>> =
        milestoneDao.observeAllMilestones().map { list -> list.map { it.toDomain() } }

    suspend fun ensureInitialized(): Result<Unit> = runCatching {
        if (metaDao.getMeta() == null) {
            metaDao.upsertMeta(defaultMeta())
        }
    }

    suspend fun seedStarterTemplates(activeMonthKey: String): Result<Int> = runCatching {
        val now = System.currentTimeMillis()
        val existingTaskIds = taskDao.getAllIds().toSet()
        val existingMilestoneIds = milestoneDao.getAllIds().toSet()

        val newTasks = mutableListOf<LocalTaskEntity>()
        StarterTemplates.permanentTasks.forEach { seed ->
            if (seed.id !in existingTaskIds) {
                newTasks.add(
                    LocalTaskEntity(
                        id = seed.id,
                        title = seed.title,
                        description = seed.description,
                        category = seed.category.name,
                        recurrence = seed.recurrence.name,
                        customDays = null,
                        priority = seed.priority.name,
                        completed = false,
                        paused = false,
                        archived = false,
                        monthKey = "",
                        deadline = null,
                        streakCount = 0L,
                        bestStreak = 0L,
                        lastCompletedDate = null,
                        assignedAgent = seed.agent.name,
                        createdAtMs = now,
                        updatedAtMs = now,
                    )
                )
            }
        }
        StarterTemplates.monthlyTasks.forEach { seed ->
            val id = "${seed.id}_${activeMonthKey.replace("-", "_")}"
            if (id !in existingTaskIds) {
                newTasks.add(
                    LocalTaskEntity(
                        id = id,
                        title = seed.title,
                        description = seed.description,
                        category = seed.category.name,
                        recurrence = TaskRecurrence.NONE.name,
                        customDays = null,
                        priority = seed.priority.name,
                        completed = false,
                        paused = false,
                        archived = false,
                        monthKey = activeMonthKey,
                        deadline = null,
                        streakCount = 0L,
                        bestStreak = 0L,
                        lastCompletedDate = null,
                        assignedAgent = seed.agent.name,
                        createdAtMs = now,
                        updatedAtMs = now,
                    )
                )
            }
        }

        val newMilestones = StarterTemplates.brilliantMilestones
            .filter { it.id !in existingMilestoneIds }
            .map { seed ->
                LocalMilestoneEntity(
                    id = seed.id,
                    projectId = BRILLIANT_PROJECT_ID,
                    phaseNumber = seed.phaseNumber,
                    title = seed.title,
                    summary = seed.summary,
                    status = MilestoneStatus.NOT_STARTED.name,
                    notes = "",
                    deliverablesEncoded = LocalMilestoneEntity.encodeList(seed.deliverables),
                    completedDeliverablesEncoded = "",
                    updatedAtMs = now,
                )
            }

        if (newTasks.isNotEmpty()) taskDao.upsertAll(newTasks)
        if (newMilestones.isNotEmpty()) milestoneDao.upsertAll(newMilestones)

        val currentMeta = metaDao.getMeta() ?: defaultMeta()
        metaDao.upsertMeta(currentMeta.copy(starterSeeded = true, updatedAtMs = now))

        newTasks.size + newMilestones.size
    }

    suspend fun createTask(
        title: String,
        description: String?,
        category: TaskCategory,
        recurrence: TaskRecurrence,
        customDays: String?,
        priority: TaskPriority,
        monthKey: String,
        deadline: String?,
        assignedAgent: AgentId,
    ): Result<Unit> = runCatching {
        val cleanTitle = title.trim().take(160)
        require(cleanTitle.isNotEmpty()) { "Task title cannot be empty." }
        val now = System.currentTimeMillis()
        taskDao.upsertTask(
            LocalTaskEntity(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                description = description?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                category = category.name,
                recurrence = if (category == TaskCategory.MONTHLY) TaskRecurrence.NONE.name else recurrence.name,
                customDays = customDays?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
                priority = priority.name,
                completed = false,
                paused = false,
                archived = false,
                monthKey = if (category == TaskCategory.MONTHLY) monthKey.take(7) else "",
                deadline = deadline?.trim()?.take(20)?.takeIf { it.isNotEmpty() },
                streakCount = 0L,
                bestStreak = 0L,
                lastCompletedDate = null,
                assignedAgent = assignedAgent.name,
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
    }

    suspend fun updateTask(
        taskId: String,
        title: String,
        description: String?,
        recurrence: TaskRecurrence,
        customDays: String?,
        priority: TaskPriority,
        deadline: String?,
        assignedAgent: AgentId,
    ): Result<Unit> = runCatching {
        val existing = taskDao.getTaskById(taskId) ?: error("Task not found.")
        val cleanTitle = title.trim().take(160)
        require(cleanTitle.isNotEmpty()) { "Task title cannot be empty." }
        taskDao.updateTask(
            existing.copy(
                title = cleanTitle,
                description = description?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                recurrence = if (existing.category == TaskCategory.MONTHLY.name) TaskRecurrence.NONE.name else recurrence.name,
                customDays = customDays?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
                priority = priority.name,
                deadline = deadline?.trim()?.take(20)?.takeIf { it.isNotEmpty() },
                assignedAgent = assignedAgent.name,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun toggleTaskCompleted(task: WorkspaceTask): Result<Unit> = runCatching {
        val existing = taskDao.getTaskById(task.id) ?: error("Task not found.")
        val newCompleted = !existing.completed
        val today = currentDateKey()
        val isPermanent = existing.category == TaskCategory.PERMANENT.name
        val newStreak: Long
        val newBest: Long
        val newLastDate: String?

        if (isPermanent) {
            if (newCompleted) {
                val alreadyCountedToday = existing.lastCompletedDate == today
                newStreak = if (alreadyCountedToday) existing.streakCount else existing.streakCount + 1L
                newBest = maxOf(existing.bestStreak, newStreak)
                newLastDate = today
            } else {
                newStreak = if (existing.lastCompletedDate == today) maxOf(0L, existing.streakCount - 1L) else existing.streakCount
                newBest = existing.bestStreak
                newLastDate = if (existing.lastCompletedDate == today) null else existing.lastCompletedDate
            }
        } else {
            newStreak = existing.streakCount
            newBest = existing.bestStreak
            newLastDate = if (newCompleted) today else existing.lastCompletedDate
        }

        taskDao.updateTask(
            existing.copy(
                completed = newCompleted,
                streakCount = newStreak,
                bestStreak = newBest,
                lastCompletedDate = newLastDate,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun toggleTaskPaused(task: WorkspaceTask): Result<Unit> = runCatching {
        val existing = taskDao.getTaskById(task.id) ?: error("Task not found.")
        taskDao.updateTask(
            existing.copy(
                paused = !existing.paused,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteTask(taskId: String): Result<Unit> = runCatching {
        taskDao.deleteTaskById(taskId)
    }

    /**
     * Archives ONLY active MONTHLY tasks and moves activeMonthKey forward.
     * PERMANENT tasks are strictly untouched.
     */
    suspend fun archiveMonthAndRollOver(
        targetMonthKey: String,
        createStarterTasks: Boolean,
    ): Result<Int> = runCatching {
        require(Regex("^[0-9]{4}-(0[1-9]|1[0-2])$").matches(targetMonthKey)) {
            "Month cycle must use a valid YYYY-MM format."
        }
        db.withTransaction {
            val now = System.currentTimeMillis()
            val archivedCount = taskDao.archiveActiveMonthlyTasks(now)

            if (createStarterTasks) {
                val newMonthly = StarterTemplates.monthlyTasks.map { seed ->
                    LocalTaskEntity(
                        id = "${seed.id}_${targetMonthKey.replace("-", "_")}_${UUID.randomUUID().toString().take(6)}",
                        title = seed.title,
                        description = seed.description,
                        category = TaskCategory.MONTHLY.name,
                        recurrence = TaskRecurrence.NONE.name,
                        customDays = null,
                        priority = seed.priority.name,
                        completed = false,
                        paused = false,
                        archived = false,
                        monthKey = targetMonthKey,
                        deadline = null,
                        streakCount = 0L,
                        bestStreak = 0L,
                        lastCompletedDate = null,
                        assignedAgent = seed.agent.name,
                        createdAtMs = now,
                        updatedAtMs = now,
                    )
                }
                taskDao.upsertAll(newMonthly)
            }

            val currentMeta = metaDao.getMeta() ?: defaultMeta()
            metaDao.upsertMeta(currentMeta.copy(activeMonthKey = targetMonthKey, updatedAtMs = now))
            archivedCount

        }
    }

    suspend fun updateMilestone(
        milestone: StudyMilestone,
        status: MilestoneStatus,
        notes: String,
        completedDeliverables: List<String>,
    ): Result<Unit> = runCatching {
        milestoneDao.updateMilestone(
            id = milestone.id,
            status = status.name,
            notes = notes.take(4000),
            completedEncoded = LocalMilestoneEntity.encodeList(completedDeliverables.take(20)),
            nowMs = System.currentTimeMillis(),
        )
    }

    suspend fun updateDisplayName(displayName: String): Result<Unit> = runCatching {
        val clean = displayName.trim().take(120)
        require(clean.isNotEmpty()) { "Display name cannot be blank." }
        val currentMeta = metaDao.getMeta() ?: defaultMeta()
        metaDao.upsertMeta(currentMeta.copy(displayName = clean, updatedAtMs = System.currentTimeMillis()))
    }
}
