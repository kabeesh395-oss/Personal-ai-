package com.example.local

import androidx.room.withTransaction

import com.example.data.AgentId
import com.example.data.BRILLIANT_PROJECT_ID
import com.example.data.ChatMessage
import com.example.data.GeneratedResearchBrief
import com.example.data.IntegrationStatus
import com.example.data.MessageRole
import com.example.data.MilestoneStatus
import com.example.data.PlatformId
import com.example.data.PlatformIntegration
import com.example.data.StarterTemplates
import com.example.data.StudyMilestone
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.UserProfile
import com.example.data.WorkspaceTask
import com.example.data.currentDateKey
import com.example.study.LessonProgress
import com.example.study.StudyProfileSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

class LocalWorkspaceRepository(
    private val db: KabeeshLocalDatabase,
) {
    private val taskDao = db.taskDao()
    private val milestoneDao = db.milestoneDao()
    private val metaDao = db.metaDao()
    private val studyDao = db.studyDao()
    private val chatDao = db.chatDao()
    private val researchDao = db.researchDao()
    private val integrationDao = db.integrationDao()
    private val githubDao = db.githubDao()

    // ── Observers ────────────────────────────────────────────────────────────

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
                memoryEnabled = current.memoryEnabled,
                preferredAiModel = current.preferredAiModel,
            )
        }

    fun observeChatThreads(): Flow<List<LocalChatThreadEntity>> =
        db.chatThreadDao().observeThreads()

    fun observeTasks(): Flow<List<WorkspaceTask>> =
        taskDao.observeAllTasks().map { list -> list.map { it.toDomain() } }

    fun observeMilestones(): Flow<List<StudyMilestone>> =
        milestoneDao.observeAllMilestones().map { list -> list.map { it.toDomain() } }

    fun observeStudyProgress(): Flow<Map<String, LessonProgress>> =
        studyDao.observeAllProgress().map { list ->
            list.associate { it.lessonId to it.toDomain() }
        }

    fun observeStudyStats(): Flow<StudyProfileSummary> =
        studyDao.observeStats().map { stats ->
            val current = stats ?: defaultStudyStats()
            val today = currentDateKey()
            // Display 0 lessons completed today when the saved date is from a previous day
            val todayCount = if (current.lastStudyDate == today) current.lessonsCompletedToday else 0
            current.toDomain().copy(lessonsCompletedToday = todayCount)
        }

    fun observeGithubUsername(): Flow<String> =
        studyDao.observeStats().map { it?.githubUsername.orEmpty() }

    fun observeChatMessages(): Flow<List<ChatMessage>> =
        chatDao.observeAllMessages().map { list -> list.map { it.toDomain() } }

    fun observeResearchBriefs(): Flow<List<LocalResearchBriefEntity>> =
        researchDao.observeAllBriefs()

    fun observeIntegrations(): Flow<List<PlatformIntegration>> =
        integrationDao.observeAllIntegrations().map { list -> list.map { it.toDomain() } }

    fun observeGitHubChecklist(): Flow<List<LocalGitHubChecklistEntity>> =
        githubDao.observeChecklist()

    // ── Initialization & Starters ────────────────────────────────────────────

    suspend fun ensureInitialized(): Result<Unit> = runCatching {
        if (metaDao.getMeta() == null) {
            metaDao.upsertMeta(defaultMeta())
        }
        if (studyDao.getStats() == null) {
            studyDao.upsertStats(defaultStudyStats())
        }
        if (db.chatThreadDao().countThreads() == 0) {
            val now = System.currentTimeMillis()
            db.chatThreadDao().upsertThread(
                LocalChatThreadEntity(
                    id = "default",
                    title = "General Chat",
                    defaultAgentId = AgentId.MANAGER.name,
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            )
        }
        if (githubDao.countChecklist() == 0) {
            val now = System.currentTimeMillis()
            val defaults = listOf(
                "Add clear README overview, features & setup steps",
                "Include screenshots or demo instructions",
                "Add .gitignore and verify zero hardcoded secrets",
                "Organize folders and meaningful commit messages",
                "Write unit tests covering core logic",
            ).mapIndexed { index, title ->
                LocalGitHubChecklistEntity(
                    id = "gh_check_$index",
                    title = title,
                    completed = false,
                    createdAtMs = now + index,
                )
            }
            githubDao.upsertAll(defaults)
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

    // ── Tasks ────────────────────────────────────────────────────────────────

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
        val task = LocalTaskEntity(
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
        // Treat a repeat of the same unfinished task as a retry without collapsing
        // different task details or preventing users from recreating completed tasks.
        db.withTransaction {
            if (!taskDao.hasMatchingUnfinishedTask(
                    title = task.title,
                    description = task.description,
                    category = task.category,
                    recurrence = task.recurrence,
                    customDays = task.customDays,
                    priority = task.priority,
                    monthKey = task.monthKey,
                    deadline = task.deadline,
                    assignedAgent = task.assignedAgent,
                )
            ) {
                taskDao.upsertTask(task)
            }
        }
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
        db.withTransaction {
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

            val now = System.currentTimeMillis()
            taskDao.updateTask(
                existing.copy(
                    completed = newCompleted,
                    streakCount = newStreak,
                    bestStreak = newBest,
                    lastCompletedDate = newLastDate,
                    updatedAtMs = now,
                )
            )
            db.taskHistoryDao().insert(
                LocalTaskHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = existing.id,
                    taskTitle = existing.title,
                    category = existing.category,
                    action = if (newCompleted) "COMPLETED" else "UNCHECKED",
                    dateKey = today,
                    createdAtMs = now,
                )
            )
        }
    }

    suspend fun toggleTaskPaused(task: WorkspaceTask): Result<Unit> = runCatching {
        db.withTransaction {
            val existing = taskDao.getTaskById(task.id) ?: error("Task not found.")
            val now = System.currentTimeMillis()
            val newPaused = !existing.paused
            taskDao.updateTask(
                existing.copy(
                    paused = newPaused,
                    updatedAtMs = now,
                )
            )
            db.taskHistoryDao().insert(
                LocalTaskHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = existing.id,
                    taskTitle = existing.title,
                    category = existing.category,
                    action = if (newPaused) "PAUSED" else "RESUMED",
                    dateKey = currentDateKey(),
                    createdAtMs = now,
                )
            )
        }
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
            // Check the persisted cycle under the same write lock as archival.
            // A second tap or a retried request must never archive the new tasks.
            val currentMeta = metaDao.getMeta() ?: defaultMeta()
            if (targetMonthKey == currentMeta.activeMonthKey) return@withTransaction 0
            require(targetMonthKey > currentMeta.activeMonthKey) {
                "Cannot roll over to a previous month."
            }
            val activeMonthlyBefore = taskDao.getActiveTasksByCategory(TaskCategory.MONTHLY.name)
            val archivedCount = taskDao.archiveActiveMonthlyTasks(now)

            activeMonthlyBefore.forEach { task ->
                db.taskHistoryDao().insert(
                    LocalTaskHistoryEntity(
                        id = UUID.randomUUID().toString(),
                        taskId = task.id,
                        taskTitle = task.title,
                        category = task.category,
                        action = "ARCHIVED",
                        dateKey = currentDateKey(),
                        createdAtMs = now,
                    )
                )
            }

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

            metaDao.upsertMeta(currentMeta.copy(activeMonthKey = targetMonthKey, updatedAtMs = now))
            archivedCount
        }
    }

    // ── Legacy Milestone Support (Preserved for Existing Tests) ─────────────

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

    // ── Interactive Study Platform ───────────────────────────────────────────

    suspend fun recordLessonStepProgress(
        lessonId: String,
        courseId: String,
        completedStepsCount: Int,
        totalSteps: Int,
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val today = currentDateKey()
        val existing = studyDao.getLessonProgress(lessonId)
        studyDao.upsertLessonProgress(
            LocalLessonProgressEntity(
                lessonId = lessonId,
                courseId = courseId,
                completedStepsCount = maxOf(existing?.completedStepsCount ?: 0, completedStepsCount),
                totalSteps = totalSteps,
                isCompleted = existing?.isCompleted ?: false,
                bestScorePercent = existing?.bestScorePercent ?: 0,
                attempts = existing?.attempts ?: 0,
                xpEarned = existing?.xpEarned ?: 0,
                lastStudiedDate = today,
                updatedAtMs = now,
            )
        )
    }

    suspend fun completeLesson(
        lessonId: String,
        courseId: String,
        totalSteps: Int,
        scorePercent: Int,
        xpEarnedNow: Int,
        todayOverride: String? = null,
    ): Result<Int> = runCatching {
        val now = System.currentTimeMillis()
        val today = todayOverride ?: currentDateKey()
        val existing = studyDao.getLessonProgress(lessonId)
        val firstCompletion = existing?.isCompleted != true
        val xpToGrant = if (firstCompletion) {
            xpEarnedNow
        } else {
            // Re-studying rewards smaller honest review XP
            (xpEarnedNow / 4).coerceAtLeast(5)
        }

        studyDao.upsertLessonProgress(
            LocalLessonProgressEntity(
                lessonId = lessonId,
                courseId = courseId,
                completedStepsCount = totalSteps,
                totalSteps = totalSteps,
                isCompleted = true,
                bestScorePercent = maxOf(existing?.bestScorePercent ?: 0, scorePercent.coerceIn(0, 100)),
                attempts = (existing?.attempts ?: 0) + 1,
                xpEarned = (existing?.xpEarned ?: 0) + xpToGrant,
                lastStudiedDate = today,
                updatedAtMs = now,
            )
        )

        val stats = studyDao.getStats() ?: defaultStudyStats()
        val isNewDay = stats.lastStudyDate != today
        val daysGap = computeDaysGap(stats.lastStudyDate, today)

        var newStreak = stats.currentStreak
        var newCharges = stats.streakCharges
        val newTodayLessons = if (isNewDay) 1 else stats.lessonsCompletedToday + 1

        if (isNewDay) {
            when {
                stats.lastStudyDate == null -> newStreak = 1
                daysGap == 1 -> {
                    newStreak = stats.currentStreak + 1
                    // Reward a streak charge every 5 consecutive study days (max 2)
                    if (newStreak % 5 == 0 && newCharges < 2) newCharges += 1
                }
                daysGap == 2 && stats.streakCharges > 0 -> {
                    // Honest 1-day streak charge protection
                    newStreak = stats.currentStreak + 1
                    newCharges -= 1
                }
                else -> newStreak = 1
            }
        }

        studyDao.upsertStats(
            stats.copy(
                totalXp = stats.totalXp + xpToGrant,
                lessonsCompletedToday = newTodayLessons,
                currentStreak = newStreak,
                bestStreak = maxOf(stats.bestStreak, newStreak),
                streakCharges = newCharges,
                lastStudyDate = today,
                updatedAtMs = now,
            )
        )
        xpToGrant
    }

    suspend fun updateDailyStudyGoal(goalLessons: Int): Result<Unit> = runCatching {
        val current = studyDao.getStats() ?: defaultStudyStats()
        studyDao.upsertStats(
            current.copy(
                dailyGoalLessons = goalLessons.coerceIn(1, 10),
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    // ── Local AI Chat Persistence ────────────────────────────────────────────

    suspend fun createChatThread(title: String, defaultAgent: AgentId): Result<String> = runCatching {
        val clean = title.trim().take(80).ifBlank { "New Chat" }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        db.chatThreadDao().upsertThread(
            LocalChatThreadEntity(
                id = id,
                title = clean,
                defaultAgentId = defaultAgent.name,
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        id
    }

    suspend fun renameChatThread(threadId: String, title: String): Result<Unit> = runCatching {
        val clean = title.trim().take(80)
        require(clean.isNotEmpty()) { "Chat title cannot be empty." }
        db.chatThreadDao().renameThread(threadId, clean, System.currentTimeMillis())
    }

    suspend fun deleteChatThread(threadId: String): Result<Unit> = runCatching {
        chatDao.clearMessagesInThread(threadId)
        db.chatThreadDao().deleteThread(threadId)
        if (db.chatThreadDao().countThreads() == 0) {
            val now = System.currentTimeMillis()
            db.chatThreadDao().upsertThread(
                LocalChatThreadEntity(
                    id = "default",
                    title = "General Chat",
                    defaultAgentId = AgentId.MANAGER.name,
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            )
        }
    }

    suspend fun saveChatMessage(
        agentId: AgentId,
        role: MessageRole,
        content: String,
        requiresApproval: Boolean,
        approvalNote: String?,
        threadId: String = "default",
        attachmentLabel: String? = null,
    ): Result<Unit> = runCatching {
        db.withTransaction {
            val now = System.currentTimeMillis()
            chatDao.insertMessage(
                LocalChatMessageEntity(
                    id = UUID.randomUUID().toString(),
                    agentId = agentId.name,
                    role = role.name,
                    content = content.trim().take(10000),
                    requiresApproval = requiresApproval,
                    approvalNote = approvalNote,
                    createdAtMs = now,
                    threadId = threadId,
                    attachmentLabel = attachmentLabel?.take(120),
                )
            )
            db.chatThreadDao().touchThread(threadId, now)
        }
    }

    suspend fun clearChatHistory(threadId: String? = null): Result<Unit> = runCatching {
        if (threadId.isNullOrBlank()) {
            chatDao.clearAllMessages()
        } else {
            chatDao.clearMessagesInThread(threadId)
        }
    }

    // ── Research Briefs ──────────────────────────────────────────────────────

    suspend fun saveResearchBrief(
        topic: String,
        tag: String,
        brief: GeneratedResearchBrief,
    ): Result<Unit> = runCatching {
        researchDao.upsertBrief(
            LocalResearchBriefEntity(
                id = UUID.randomUUID().toString(),
                topic = topic.trim().take(200),
                tag = tag.trim().take(40),
                title = brief.title.trim().take(160),
                summary = brief.summary.trim().take(2000),
                keyConceptsEncoded = LocalMilestoneEntity.encodeList(brief.keyConcepts.take(10)),
                freeToolsEncoded = LocalMilestoneEntity.encodeList(brief.freeTools.take(10)),
                projectIdeasEncoded = LocalMilestoneEntity.encodeList(brief.projectIdeas.take(8)),
                nextStep = brief.nextStep.trim().take(500),
                createdAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteResearchBrief(id: String): Result<Unit> = runCatching {
        researchDao.deleteBriefById(id)
    }

    // ── Career Integrations ──────────────────────────────────────────────────

    suspend fun saveIntegrationConfig(
        platform: PlatformId,
        handle: String,
        profileUrl: String?,
        requireApproval: Boolean,
        notes: String,
    ): Result<Unit> = runCatching {
        val cleanHandle = handle.trim().take(120)
        val cleanUrl = profileUrl?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
        val status = if (cleanHandle.isNotEmpty() || cleanUrl != null) {
            IntegrationStatus.PROFILE_LINKED_ONLY
        } else {
            IntegrationStatus.NOT_CONNECTED
        }
        val existing = integrationDao.getIntegration(platform.name)
        integrationDao.upsertIntegration(
            LocalIntegrationEntity(
                platform = platform.name,
                handle = cleanHandle,
                profileUrl = cleanUrl,
                connectionStatus = status.name,
                requireApproval = requireApproval,
                notes = notes.trim().take(1000),
                updatedAtMs = System.currentTimeMillis(),
                lastSyncedAtMs = existing?.lastSyncedAtMs ?: 0L,
            )
        )
        if (platform == PlatformId.GITHUB) {
            saveGithubUsername(cleanHandle)
        }
    }

    suspend fun disconnectIntegration(platform: PlatformId): Result<Unit> = runCatching {
        integrationDao.upsertIntegration(
            LocalIntegrationEntity(
                platform = platform.name,
                handle = "",
                profileUrl = null,
                connectionStatus = IntegrationStatus.NOT_CONNECTED.name,
                requireApproval = true,
                notes = "",
                updatedAtMs = System.currentTimeMillis(),
                lastSyncedAtMs = 0L,
            )
        )
        if (platform == PlatformId.GITHUB) {
            saveGithubUsername("")
        }
    }

    // ── GitHub Workspace ─────────────────────────────────────────────────────

    suspend fun saveGithubUsername(username: String): Result<Unit> = runCatching {
        val clean = username.trim().removePrefix("@").take(39)
        val current = studyDao.getStats() ?: defaultStudyStats()
        studyDao.upsertStats(current.copy(githubUsername = clean, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun toggleGitHubChecklistItem(id: String, completed: Boolean): Result<Unit> = runCatching {
        githubDao.setCompleted(id, completed)
    }

    suspend fun addGitHubChecklistItem(title: String): Result<Unit> = runCatching {
        val clean = title.trim().take(140)
        require(clean.isNotEmpty()) { "Checklist item cannot be empty." }
        githubDao.upsertItem(
            LocalGitHubChecklistEntity(
                id = UUID.randomUUID().toString(),
                title = clean,
                completed = false,
                createdAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteGitHubChecklistItem(id: String): Result<Unit> = runCatching {
        githubDao.deleteById(id)
    }

    // ── Profile Name ─────────────────────────────────────────────────────────

    suspend fun updateDisplayName(displayName: String): Result<Unit> = runCatching {
        val clean = displayName.trim().take(120)
        require(clean.isNotEmpty()) { "Display name cannot be blank." }
        val currentMeta = metaDao.getMeta() ?: defaultMeta()
        metaDao.upsertMeta(currentMeta.copy(displayName = clean, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun updateMemoryEnabled(enabled: Boolean): Result<Unit> = runCatching {
        val currentMeta = metaDao.getMeta() ?: defaultMeta()
        metaDao.upsertMeta(currentMeta.copy(memoryEnabled = enabled, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun updatePreferredAiModel(modelKey: String): Result<Unit> = runCatching {
        val currentMeta = metaDao.getMeta() ?: defaultMeta()
        metaDao.upsertMeta(currentMeta.copy(preferredAiModel = modelKey, updatedAtMs = System.currentTimeMillis()))
    }

    private fun computeDaysGap(previousDate: String?, todayDate: String): Int {
        if (previousDate.isNullOrBlank()) return 999
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("UTC")
            }
            val d1 = fmt.parse(previousDate) ?: return 999
            val d2 = fmt.parse(todayDate) ?: return 999
            val diffMs = d2.time - d1.time
            (diffMs / (1000L * 60L * 60L * 24L)).toInt()
        } catch (_: Exception) {
            999
        }
    }
}
