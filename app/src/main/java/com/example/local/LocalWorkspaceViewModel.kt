package com.example.local

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgentId
import com.example.data.AgentWorkspaceContext
import com.example.data.AiModelProfile
import com.example.data.ChatMessage
import com.example.data.GeneratedResearchBrief
import com.example.data.GitHubFetchSnapshot
import com.example.data.GitHubPublicRepository
import com.example.data.MemoryContextRetriever
import com.example.data.MessageRole
import com.example.data.MilestoneStatus
import com.example.data.MultiAgentAiRepository
import com.example.data.MultiAgentOrchestrator
import com.example.data.PlatformId
import com.example.data.PlatformIntegration
import com.example.data.StudyMilestone
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.UserProfile
import com.example.data.WorkspaceTask
import com.example.data.currentMonthKey
import com.example.study.LessonProgress
import com.example.study.LessonStep
import com.example.study.StudyCatalog
import com.example.study.StudyCourse
import com.example.study.StudyLesson
import com.example.study.StudyProfileSummary
import com.example.viewmodel.ChatStreamState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "LocalWorkspaceVM"

sealed interface TutorStreamState {
    data object Idle : TutorStreamState
    data object Loading : TutorStreamState
    data class Streaming(val text: String) : TutorStreamState
    data class Success(val text: String) : TutorStreamState
    data class Error(val message: String) : TutorStreamState
}

sealed interface ResearchGenState {
    data object Idle : ResearchGenState
    data object Loading : ResearchGenState
    data class Success(val topic: String, val tag: String, val brief: GeneratedResearchBrief) : ResearchGenState
    data class Error(val message: String) : ResearchGenState
}

sealed interface GitHubFetchState {
    data object Idle : GitHubFetchState
    data object Loading : GitHubFetchState
    data class Success(val snapshot: GitHubFetchSnapshot) : GitHubFetchState
    data class Error(val message: String) : GitHubFetchState
}

class LocalWorkspaceViewModel(
    private val repository: LocalWorkspaceRepository,
    private val aiRepository: MultiAgentAiRepository = MultiAgentAiRepository(),
    private val githubRepository: GitHubPublicRepository = GitHubPublicRepository(),
    private val orchestrator: MultiAgentOrchestrator = MultiAgentOrchestrator(aiRepository),
    private val hubRepo: Phase2And3Repository? = null,
    private val memoryRepo: Phase6MemoryRepository? = null,
) : ViewModel() {

    val profile: StateFlow<UserProfile> = repository.observeProfile()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserProfile(userId = "local", displayName = "Kabeesh", activeMonthKey = currentMonthKey()),
        )

    val tasks: StateFlow<List<WorkspaceTask>> = repository.observeTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val milestones: StateFlow<List<StudyMilestone>> = repository.observeMilestones()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studyProgress: StateFlow<Map<String, LessonProgress>> = repository.observeStudyProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val studyStats: StateFlow<StudyProfileSummary> = repository.observeStudyStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StudyProfileSummary())

    val chatMessages: StateFlow<List<ChatMessage>> = repository.observeChatMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatThreads: StateFlow<List<LocalChatThreadEntity>> = repository.observeChatThreads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val monitoredReposSnapshot: StateFlow<List<LocalMonitoredRepoEntity>> =
        hubRepo?.observeMonitoredRepos()
            ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
            ?: MutableStateFlow(emptyList())

    private val _activeThreadId = MutableStateFlow("default")
    val activeThreadId: StateFlow<String> = _activeThreadId.asStateFlow()

    val researchBriefs: StateFlow<List<LocalResearchBriefEntity>> = repository.observeResearchBriefs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val integrations: StateFlow<List<PlatformIntegration>> = repository.observeIntegrations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val githubUsername: StateFlow<String> = repository.observeGithubUsername()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    val githubChecklist: StateFlow<List<LocalGitHubChecklistEntity>> = repository.observeGitHubChecklist()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedAgent = MutableStateFlow(AgentId.MANAGER)
    val selectedAgent: StateFlow<AgentId> = _selectedAgent.asStateFlow()

    private val _chatStreamState = MutableStateFlow<ChatStreamState>(ChatStreamState.Idle)
    val chatStreamState: StateFlow<ChatStreamState> = _chatStreamState.asStateFlow()

    private val _pendingChatPrompt = MutableStateFlow<String?>(null)
    val pendingChatPrompt: StateFlow<String?> = _pendingChatPrompt.asStateFlow()

    private val _tutorState = MutableStateFlow<TutorStreamState>(TutorStreamState.Idle)
    val tutorState: StateFlow<TutorStreamState> = _tutorState.asStateFlow()

    private val _researchState = MutableStateFlow<ResearchGenState>(ResearchGenState.Idle)
    val researchState: StateFlow<ResearchGenState> = _researchState.asStateFlow()

    private val _githubFetchState = MutableStateFlow<GitHubFetchState>(GitHubFetchState.Idle)
    val githubFetchState: StateFlow<GitHubFetchState> = _githubFetchState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isSeeding = MutableStateFlow(false)
    val isSeeding: StateFlow<Boolean> = _isSeeding.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    fun activeMonthKey(): String =
        profile.value.activeMonthKey.takeIf { it.isNotBlank() } ?: currentMonthKey()

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun clearTutorState() {
        _tutorState.value = TutorStreamState.Idle
    }

    fun selectAgent(agent: AgentId) {
        _selectedAgent.value = agent
    }

    fun queueAgentPrompt(agent: AgentId, prompt: String) {
        _selectedAgent.value = agent
        _pendingChatPrompt.value = prompt
    }

    fun consumePendingPrompt(): String? {
        val value = _pendingChatPrompt.value
        _pendingChatPrompt.value = null
        return value
    }

    fun clearChatError() {
        if (_chatStreamState.value is ChatStreamState.Error || _chatStreamState.value is ChatStreamState.UnsavedReply) {
            _chatStreamState.value = ChatStreamState.Idle
        }
    }

    fun seedStarterTemplates() {
        if (_isSeeding.value) return
        viewModelScope.launch {
            _isSeeding.value = true
            repository.seedStarterTemplates(activeMonthKey()).fold(
                onSuccess = { count ->
                    _snackbarMessage.value = if (count > 0) {
                        "Loaded $count starter items into local SQLite database (0% progress)."
                    } else {
                        "Starter templates are already saved locally."
                    }
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.message ?: "Failed to load starter templates."
                },
            )
            _isSeeding.value = false
        }
    }

    // ── Tasks ────────────────────────────────────────────────────────────────

    fun createTask(
        title: String,
        description: String?,
        category: TaskCategory,
        recurrence: TaskRecurrence,
        customDays: String?,
        priority: TaskPriority,
        deadline: String?,
        agent: AgentId,
    ) {
        viewModelScope.launch {
            repository.createTask(
                title = title,
                description = description,
                category = category,
                recurrence = recurrence,
                customDays = customDays,
                priority = priority,
                monthKey = activeMonthKey(),
                deadline = deadline,
                assignedAgent = agent,
            ).fold(
                onSuccess = { _snackbarMessage.value = "${category.label} task saved locally." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not save task." },
            )
        }
    }

    fun updateTask(
        taskId: String,
        title: String,
        description: String?,
        recurrence: TaskRecurrence,
        customDays: String?,
        priority: TaskPriority,
        deadline: String?,
        agent: AgentId,
    ) {
        viewModelScope.launch {
            repository.updateTask(
                taskId = taskId,
                title = title,
                description = description,
                recurrence = recurrence,
                customDays = customDays,
                priority = priority,
                deadline = deadline,
                assignedAgent = agent,
            ).fold(
                onSuccess = { _snackbarMessage.value = "Task updated locally." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not update task." },
            )
        }
    }

    fun toggleTaskCompleted(task: WorkspaceTask) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(task).onFailure { err ->
                _snackbarMessage.value = err.message ?: "Could not update task."
            }
        }
    }

    fun toggleTaskPaused(task: WorkspaceTask) {
        viewModelScope.launch {
            repository.toggleTaskPaused(task).fold(
                onSuccess = {
                    _snackbarMessage.value = if (task.paused) "Habit resumed." else "Habit paused."
                },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not pause task." },
            )
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId).fold(
                onSuccess = { _snackbarMessage.value = "Task deleted." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not delete task." },
            )
        }
    }

    fun archiveMonthAndRollOver(targetMonthKey: String, createStarterTasks: Boolean) {
        viewModelScope.launch {
            repository.archiveMonthAndRollOver(targetMonthKey, createStarterTasks).fold(
                onSuccess = { archived ->
                    _snackbarMessage.value =
                        "Archived $archived monthly task(s). Permanent tasks untouched. Cycle: $targetMonthKey."
                },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Rollover failed." },
            )
        }
    }

    // ── Legacy Milestones ────────────────────────────────────────────────────

    fun updateMilestone(
        milestone: StudyMilestone,
        status: MilestoneStatus,
        notes: String,
        completedDeliverables: List<String>,
    ) {
        viewModelScope.launch {
            repository.updateMilestone(milestone, status, notes, completedDeliverables).fold(
                onSuccess = { _snackbarMessage.value = "Saved ${milestone.title}." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not save milestone." },
            )
        }
    }

    // ── Interactive Study Platform ───────────────────────────────────────────

    fun recordStepProgress(lesson: StudyLesson, completedStepsCount: Int) {
        viewModelScope.launch {
            repository.recordLessonStepProgress(
                lessonId = lesson.id,
                courseId = lesson.courseId,
                completedStepsCount = completedStepsCount,
                totalSteps = lesson.steps.size,
            )
        }
    }

    fun completeLesson(
        lesson: StudyLesson,
        scorePercent: Int,
        xpEarned: Int,
        onAwarded: (Int) -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.completeLesson(
                lessonId = lesson.id,
                courseId = lesson.courseId,
                totalSteps = lesson.steps.size,
                scorePercent = scorePercent,
                xpEarnedNow = xpEarned,
            ).fold(
                onSuccess = { granted ->
                    if (scorePercent >= 80) {
                        memoryRepo?.resolveLessonMistakesIfMastered(lesson.id, scorePercent)
                    }
                    onAwarded(granted)
                    _snackbarMessage.value = "Lesson complete! +$granted XP saved locally."
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.message ?: "Could not save lesson progress."
                },
            )
        }
    }

    fun updateDailyStudyGoal(goalLessons: Int) {
        viewModelScope.launch {
            repository.updateDailyStudyGoal(goalLessons).onSuccess {
                _snackbarMessage.value = "Daily study goal updated to $goalLessons lesson(s)/day."
            }
        }
    }

    fun askLessonTutor(
        course: StudyCourse,
        lesson: StudyLesson,
        step: LessonStep,
        question: String,
        lastFeedbackCorrect: Boolean?,
    ) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        if (_tutorState.value is TutorStreamState.Loading || _tutorState.value is TutorStreamState.Streaming) return

        viewModelScope.launch {
            _tutorState.value = TutorStreamState.Loading
            try {
                val reply = aiRepository.streamTutorReply(
                    courseTitle = course.title,
                    lessonTitle = lesson.title,
                    stepTitle = step.title,
                    stepPrompt = step.prompt,
                    userQuestion = clean,
                    lastFeedbackCorrect = lastFeedbackCorrect,
                    onChunk = { partial ->
                        _tutorState.value = TutorStreamState.Streaming(partial)
                    },
                )
                _tutorState.value = TutorStreamState.Success(reply)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Tutor timed out", e)
                _tutorState.value = TutorStreamState.Error("AI Tutor timed out. Check connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Tutor failed", e)
                _tutorState.value = TutorStreamState.Error(
                    com.example.data.chatFailureMessage(e)
                )
            }
        }
    }

    // ── Multi-Agent AI Chat (Real Firebase.ai + Room SQLite History) ─────────

    private fun buildStudyContextSummary(): String {
        val stats = studyStats.value
        val prog = studyProgress.value
        val completedLessons = prog.values.count { it.isCompleted }
        val totalLessons = StudyCatalog.allLessons().size
        val courseLines = StudyCatalog.courses.joinToString("; ") { c ->
            val done = c.lessons.count { prog[it.id]?.isCompleted == true }
            "${c.track.shortLabel}: $done/${c.lessons.size}"
        }
        return "Completed $completedLessons/$totalLessons lessons | XP: ${stats.totalXp} | Streak: ${stats.currentStreak}d (goal ${stats.lessonsCompletedToday}/${stats.dailyGoalLessons} today) | Tracks: $courseLines"
    }

    fun selectChatThread(threadId: String) {
        _activeThreadId.value = threadId
    }

    fun createChatThread(title: String = "New Chat") {
        viewModelScope.launch {
            repository.createChatThread(title, _selectedAgent.value).onSuccess { newId ->
                _activeThreadId.value = newId
                _snackbarMessage.value = "Created chat \"$title\"."
            }
        }
    }

    fun renameChatThread(threadId: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameChatThread(threadId, newTitle).onSuccess {
                _snackbarMessage.value = "Chat renamed."
            }
        }
    }

    fun deleteChatThread(threadId: String) {
        viewModelScope.launch {
            repository.deleteChatThread(threadId).onSuccess {
                if (_activeThreadId.value == threadId) {
                    _activeThreadId.value = chatThreads.value.firstOrNull { it.id != threadId }?.id ?: "default"
                }
                _snackbarMessage.value = "Chat deleted."
            }
        }
    }

    fun updateMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateMemoryEnabled(enabled).onSuccess {
                _snackbarMessage.value = if (enabled) "Workspace memory enabled." else "Workspace memory paused for AI calls."
            }
        }
    }

    fun updatePreferredAiModel(profile: AiModelProfile) {
        viewModelScope.launch {
            repository.updatePreferredAiModel(profile.name).onSuccess {
                _snackbarMessage.value = "AI model set to ${profile.displayName}."
            }
        }
    }

    fun buildWorkspaceContext(): AgentWorkspaceContext {
        val currentTasks = tasks.value
        val useMemory = profile.value.memoryEnabled
        return if (useMemory) {
            AgentWorkspaceContext(
                permanentTasks = currentTasks.filter { it.categoryEnum == TaskCategory.PERMANENT },
                monthlyTasks = currentTasks.filter { it.categoryEnum == TaskCategory.MONTHLY && !it.archived },
                milestones = milestones.value,
                integrations = integrations.value,
                activeMonthKey = activeMonthKey(),
                studyProgressSummary = buildStudyContextSummary(),
                githubUsername = githubUsername.value,
                savedResearchCount = researchBriefs.value.size,
            )
        } else {
            AgentWorkspaceContext(
                permanentTasks = emptyList(),
                monthlyTasks = emptyList(),
                milestones = emptyList(),
                integrations = emptyList(),
                activeMonthKey = activeMonthKey(),
                studyProgressSummary = "Workspace memory disabled by user.",
                githubUsername = "",
                savedResearchCount = 0,
            )
        }
    }

    fun sendMessage(
        rawText: String,
        agent: AgentId = _selectedAgent.value,
        attachmentLabel: String? = null,
        attachmentPreview: String? = null,
        enabledAgents: Set<AgentId> = AgentId.entries.toSet(),
        useOrchestratorForManager: Boolean = true,
    ) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val streamState = _chatStreamState.value
        if (streamState is ChatStreamState.Loading || streamState is ChatStreamState.Streaming ||
            streamState is ChatStreamState.UnsavedReply) {
            return
        }
        val modelProfile = AiModelProfile.fromRaw(profile.value.preferredAiModel)
        if (!modelProfile.allowsCloudAi) {
            _chatStreamState.value = ChatStreamState.Error("Cloud AI is disabled in Settings (Local-Only Privacy Mode).", text)
            return
        }

        val threadId = _activeThreadId.value
        val currentHistory = if (profile.value.memoryEnabled) {
            chatMessages.value.filter { it.threadId == threadId }
        } else {
            emptyList()
        }
        val baseCtx = buildWorkspaceContext()
        val effectivePrompt = if (!attachmentPreview.isNullOrBlank()) {
            "$text\n\n[Attached file: ${attachmentLabel ?: "document"}]\n${attachmentPreview.take(4000)}"
        } else {
            text
        }

        viewModelScope.launch {
            _chatStreamState.value = ChatStreamState.Loading(agent)
            try {
                val personalizedBlock = if (memoryRepo != null && profile.value.memoryEnabled) {
                    val perm = memoryRepo.getPermissionForAgent(agent)
                    val allMems = memoryRepo.getAllMemories()
                    val mistakes = memoryRepo.getUnresolvedMistakes()
                    val repos = monitoredReposSnapshot.value
                    MemoryContextRetriever.retrieve(
                        agent = agent,
                        query = text,
                        memoryEnabled = true,
                        permission = perm,
                        allMemories = allMems,
                        allChatMessages = chatMessages.value,
                        allTasks = tasks.value,
                        unresolvedMistakes = mistakes,
                        monitoredRepos = repos,
                    ).formattedPromptBlock
                } else {
                    ""
                }
                val ctx = baseCtx.copy(personalizedMemoryContext = personalizedBlock)
                repository.saveChatMessage(
                    agentId = agent,
                    role = MessageRole.USER,
                    content = text,
                    requiresApproval = false,
                    approvalNote = null,
                    threadId = threadId,
                    attachmentLabel = attachmentLabel,
                ).onFailure { error ->
                    reportFailedChatSave(error, retryText = text)
                    return@launch
                }

                if (agent == AgentId.MANAGER && useOrchestratorForManager) {
                    val report = orchestrator.executeOrchestration(
                        userRequest = effectivePrompt,
                        history = currentHistory,
                        workspaceContext = ctx,
                        modelProfile = modelProfile,
                        enabledAgents = enabledAgents,
                        onProgressStatus = { partial ->
                            _chatStreamState.value = ChatStreamState.Streaming(agent, partial)
                        },
                        onSubtaskStart = { subAgent, instruction ->
                            hubRepo?.beginAgentRun(
                                agent = subAgent,
                                triggerType = "DELEGATED",
                                title = "Manager → ${subAgent.displayName}: ${instruction.take(80)}",
                                dedupeKey = "deleg_${subAgent.name}_${System.currentTimeMillis()}_${instruction.hashCode()}",
                                skipIfDuplicate = false,
                            )?.getOrNull()
                        },
                        onSubtaskFinish = { logId, subAgent, succeeded, output, error, needsApproval ->
                            if (logId != null) {
                                if (succeeded) {
                                    hubRepo?.finishAgentRunSuccess(
                                        logId = logId,
                                        agent = subAgent,
                                        summary = output,
                                        requiresApproval = needsApproval,
                                    )
                                } else {
                                    hubRepo?.finishAgentRunFailure(
                                        logId = logId,
                                        agent = subAgent,
                                        errorMessage = error ?: "Subtask execution failed.",
                                    )
                                }
                            }
                        },
                    )
                    repository.saveChatMessage(
                        agentId = agent,
                        role = MessageRole.AGENT,
                        content = report.finalReply,
                        requiresApproval = report.requiresApproval,
                        approvalNote = report.approvalNote,
                        threadId = threadId,
                    ).onFailure { error ->
                        reportFailedChatSave(error, agent, report.finalReply)
                        return@launch
                    }
                } else {
                    val fullReply = aiRepository.streamAgentReplyWithProfile(
                        agent = agent,
                        userMessage = effectivePrompt,
                        history = currentHistory,
                        workspaceContext = ctx,
                        modelProfile = modelProfile,
                        onChunk = { partial ->
                            _chatStreamState.value = ChatStreamState.Streaming(agent, partial)
                        },
                    )
                    val approvalNote = aiRepository.detectRequiresApproval(agent, text, fullReply)
                    repository.saveChatMessage(
                        agentId = agent,
                        role = MessageRole.AGENT,
                        content = fullReply,
                        requiresApproval = approvalNote != null,
                        approvalNote = approvalNote,
                        threadId = threadId,
                    ).onFailure { error ->
                        reportFailedChatSave(error, agent, fullReply)
                        return@launch
                    }
                }
                _chatStreamState.value = ChatStreamState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat AI timed out", e)
                _chatStreamState.value = ChatStreamState.Error("AI response timed out. Please try again.", text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Chat AI failed (${e.javaClass.simpleName})")
                _chatStreamState.value = ChatStreamState.Error(
                    com.example.data.chatFailureMessage(e), text
                )
            }
        }
    }

    private fun reportFailedChatSave(error: Throwable, agent: AgentId = _selectedAgent.value, unsavedReply: String? = null, retryText: String? = null) {
        if (error is CancellationException) throw error
        Log.w(TAG, "Local chat save failed (${error.javaClass.simpleName})")
        _chatStreamState.value = if (unsavedReply == null) {
            ChatStreamState.Error("Your question could not be saved. No AI request was sent. Edit it and try again.", retryText)
        } else {
            ChatStreamState.UnsavedReply(agent, unsavedReply)
        }
    }

    fun clearChatHistory(threadId: String? = null) {
        viewModelScope.launch {
            repository.clearChatHistory(threadId).onSuccess {
                _snackbarMessage.value = "Chat history cleared."
            }
        }
    }

    // ── AI Research Workbench ────────────────────────────────────────────────

    fun generateResearch(topic: String, tag: String) {
        val clean = topic.trim()
        if (clean.isEmpty()) return
        if (_researchState.value is ResearchGenState.Loading) return

        viewModelScope.launch {
            _researchState.value = ResearchGenState.Loading
            try {
                val brief = aiRepository.generateResearchBrief(clean, tag)
                _researchState.value = ResearchGenState.Success(clean, tag, brief)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Research generation timed out", e)
                _researchState.value = ResearchGenState.Error("Research request timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Research generation failed", e)
                _researchState.value = ResearchGenState.Error(
                    e.localizedMessage ?: "Research Agent unavailable. Check network and App Check."
                )
            }
        }
    }

    fun saveCurrentResearch(topic: String, tag: String, brief: GeneratedResearchBrief) {
        viewModelScope.launch {
            repository.saveResearchBrief(topic, tag, brief).fold(
                onSuccess = { _snackbarMessage.value = "Saved \"${brief.title}\" to Research Library." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to save brief." },
            )
        }
    }

    fun deleteResearchBrief(id: String) {
        viewModelScope.launch {
            repository.deleteResearchBrief(id).onSuccess {
                _snackbarMessage.value = "Research brief removed."
            }
        }
    }

    fun clearResearchError() {
        if (_researchState.value is ResearchGenState.Error) {
            _researchState.value = ResearchGenState.Idle
        }
    }

    // ── Career Integrations ──────────────────────────────────────────────────

    fun saveIntegrationConfig(
        platform: PlatformId,
        handle: String,
        profileUrl: String?,
        requireApproval: Boolean,
        notes: String,
    ) {
        viewModelScope.launch {
            repository.saveIntegrationConfig(platform, handle, profileUrl, requireApproval, notes).fold(
                onSuccess = {
                    _snackbarMessage.value = if (handle.isNotBlank() || !profileUrl.isNullOrBlank()) {
                        "${platform.displayName} public handle saved locally."
                    } else {
                        "${platform.displayName} marked not connected."
                    }
                },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not save integration." },
            )
        }
    }

    // ── GitHub Public REST API & Checklist ───────────────────────────────────

    fun fetchGitHubPublicProfile(username: String) {
        val clean = username.trim().removePrefix("@")
        if (clean.isEmpty()) {
            _githubFetchState.value = GitHubFetchState.Error("Enter a public GitHub username first.")
            return
        }
        viewModelScope.launch {
            repository.saveGithubUsername(clean)
            _githubFetchState.value = GitHubFetchState.Loading
            githubRepository.fetchPublicSnapshot(clean).fold(
                onSuccess = { snapshot ->
                    _githubFetchState.value = GitHubFetchState.Success(snapshot)
                },
                onFailure = { err ->
                    _githubFetchState.value = GitHubFetchState.Error(
                        err.message ?: "Unable to fetch GitHub profile."
                    )
                },
            )
        }
    }

    fun toggleGitHubChecklist(id: String, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleGitHubChecklistItem(id, completed)
        }
    }

    fun addGitHubChecklistItem(title: String) {
        viewModelScope.launch {
            repository.addGitHubChecklistItem(title).onFailure { err ->
                _snackbarMessage.value = err.message ?: "Could not add item."
            }
        }
    }

    fun deleteGitHubChecklistItem(id: String) {
        viewModelScope.launch {
            repository.deleteGitHubChecklistItem(id)
        }
    }

    // ── Profile Name ─────────────────────────────────────────────────────────

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            repository.updateDisplayName(name).fold(
                onSuccess = { _snackbarMessage.value = "Workspace name saved." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not save name." },
            )
        }
    }
}
