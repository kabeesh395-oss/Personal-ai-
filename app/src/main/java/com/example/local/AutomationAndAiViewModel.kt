package com.example.local

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ExecutionPlan
import com.example.ai.MultimodalAiRepository
import com.example.ai.MultimodalAnalysisResult
import com.example.ai.NaturalLanguageRouter
import com.example.ai.PersonalizedQuizSet
import com.example.ai.PlanStepStatus
import com.example.ai.StudyIntelligenceService
import com.example.automation.WorkspaceScheduler
import com.example.data.AgentId
import com.example.data.AgentWorkspaceContext
import com.example.data.CloudMemorySyncRepository
import com.example.data.MemoryContextRetriever
import com.example.data.MemorySecretGuard
import com.example.data.MultiAgentAiRepository
import com.example.data.currentMonthKey
import com.example.notifications.KabeeshNotificationManager
import com.example.notifications.NotificationCategory
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface QuizUiState {
    data object Idle : QuizUiState
    data object Loading : QuizUiState
    data class Ready(val quiz: PersonalizedQuizSet) : QuizUiState
    data class Error(val message: String) : QuizUiState
}

sealed interface MultimodalUiState {
    data object Idle : MultimodalUiState
    data object Loading : MultimodalUiState
    data class Success(val result: MultimodalAnalysisResult) : MultimodalUiState
    data class Error(val message: String) : MultimodalUiState
}

/**
 * Coordinates Phase 7 (Cloud Memory Sync, WorkManager Automation, Android Notifications)
 * and Phase 8 (Multi-Agent Execution Plans with cancellation, Multimodal Analysis, AI Study Studio).
 */
class AutomationAndAiViewModel(
    private val appContext: Context,
    private val db: KabeeshLocalDatabase,
    private val aiRepo: MultiAgentAiRepository = MultiAgentAiRepository(),
    private val multimodalRepo: MultimodalAiRepository = MultimodalAiRepository(),
) : ViewModel() {

    private val prefsDao = db.notificationPrefsDao()
    private val historyDao = db.notificationHistoryDao()
    private val syncDao = db.memorySyncMetaDao()
    private val planDao = db.executionPlanDao()

    val notificationPrefs: StateFlow<LocalNotificationPrefsEntity> = prefsDao.observePrefs()
        .map { it ?: LocalNotificationPrefsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocalNotificationPrefsEntity())

    val notificationHistory: StateFlow<List<LocalNotificationHistoryEntity>> = historyDao.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val syncMetaMap: StateFlow<Map<String, LocalMemorySyncMetaEntity>> = syncDao.observeAll()
        .map { list -> list.associateBy { it.memoryId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val recentPlans: StateFlow<List<ExecutionPlan>> = planDao.observeRecent()
        .map { list -> list.mapNotNull { ExecutionPlan.fromJson(it.planJson) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isSyncingMemories = MutableStateFlow(false)
    val isSyncingMemories: StateFlow<Boolean> = _isSyncingMemories.asStateFlow()

    private val _activePlan = MutableStateFlow<ExecutionPlan?>(null)
    val activePlan: StateFlow<ExecutionPlan?> = _activePlan.asStateFlow()

    private val _isRunningPlan = MutableStateFlow(false)
    val isRunningPlan: StateFlow<Boolean> = _isRunningPlan.asStateFlow()

    private val _quizState = MutableStateFlow<QuizUiState>(QuizUiState.Idle)
    val quizState: StateFlow<QuizUiState> = _quizState.asStateFlow()

    private val _multimodalState = MutableStateFlow<MultimodalUiState>(MultimodalUiState.Idle)
    val multimodalState: StateFlow<MultimodalUiState> = _multimodalState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var activePlanJob: Job? = null

    init {
        viewModelScope.launch {
            if (prefsDao.getPrefs() == null) {
                prefsDao.upsert(LocalNotificationPrefsEntity())
            }
            KabeeshNotificationManager.ensureChannels(appContext)
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    // ── Phase 7: Notification & Background Automation Controls ───────────────

    fun updateNotificationPrefs(transform: (LocalNotificationPrefsEntity) -> LocalNotificationPrefsEntity) {
        viewModelScope.launch {
            val current = prefsDao.getPrefs() ?: LocalNotificationPrefsEntity()
            val updated = transform(current).copy(updatedAtMs = System.currentTimeMillis())
            prefsDao.upsert(updated)
            if (updated.backgroundAutomationEnabled) {
                WorkspaceScheduler.schedulePeriodicJobs(
                    context = appContext,
                    dailyBriefHour = updated.dailyBriefHour,
                    dailyBriefMinute = updated.dailyBriefMinute,
                    replaceExisting = (updated.dailyBriefHour != current.dailyBriefHour || updated.dailyBriefMinute != current.dailyBriefMinute),
                )
            } else {
                WorkspaceScheduler.cancelPeriodicJobs(appContext)
            }
        }
    }

    fun sendTestNotification() {
        viewModelScope.launch {
            val delivered = KabeeshNotificationManager.sendNotification(
                context = appContext,
                db = db,
                category = NotificationCategory.DAILY_BRIEF,
                title = "Personal AI Test Alert",
                body = "Notification delivery is active and respecting your category preferences.",
            )
            _statusBanner.value = if (delivered) {
                "Test notification sent to Android notification shade."
            } else {
                "Notification logged only — check Android 13+ permission or category toggle."
            }
        }
    }

    fun clearNotificationHistory() {
        viewModelScope.launch {
            historyDao.clearAll()
            _statusBanner.value = "Notification history cleared."
        }
    }

    fun triggerManualBackgroundCheck() {
        WorkspaceScheduler.runManualMaintenanceNow(appContext)
        _statusBanner.value = "Scheduled immediate Daily Brief & maintenance check via WorkManager."
    }

    fun triggerManualResearchSync() {
        WorkspaceScheduler.runManualResearchSyncNow(appContext)
        _statusBanner.value = "Scheduled Research & Cloud Sync check (requires network)."
    }

    // ── Phase 7: Cross-Device Cloud Memory Sync ──────────────────────────────

    fun toggleMemorySyncApproval(memory: LocalPersonalMemoryEntity, approved: Boolean) {
        viewModelScope.launch {
            val existing = syncDao.getForMemory(memory.id)
            val hash = MemorySecretGuard.contentHash(memory.category, memory.title, memory.content, memory.tagsCsv)
            syncDao.upsert(
                (existing ?: LocalMemorySyncMetaEntity(memoryId = memory.id)).copy(
                    userApprovedSync = approved,
                    syncState = if (approved) "PENDING_UPLOAD" else "LOCAL_ONLY",
                    contentHash = hash,
                    deletedLocally = false,
                    conflictNote = "",
                )
            )
            _statusBanner.value = if (approved) {
                "Approved \"${memory.title}\" for encrypted Firestore sync on next sync."
            } else {
                "\"${memory.title}\" kept device-local only."
            }
        }
    }

    fun syncMemoriesNow() {
        if (_isSyncingMemories.value) return
        val user = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (user == null) {
            _statusBanner.value = "Cloud sync unavailable in Local-Only mode. Sign in with Google first."
            return
        }
        viewModelScope.launch {
            _isSyncingMemories.value = true
            try {
                val repo = CloudMemorySyncRepository(appContext, db)
                val res = repo.syncNow()
                _statusBanner.value = if (res.isSuccess) {
                    "Memory sync complete: ${res.getOrThrow().summary}"
                } else {
                    "Memory sync failed: ${res.exceptionOrNull()?.localizedMessage ?: "Check connection & rules."}"
                }
            } finally {
                _isSyncingMemories.value = false
            }
        }
    }

    // ── Phase 8: Planning & Multi-Agent Collaboration ────────────────────────

    fun createPlanForGoal(goal: String) {
        val clean = goal.trim()
        if (clean.isEmpty()) return
        val plan = NaturalLanguageRouter.buildExecutionPlan(clean)
        _activePlan.value = plan
        viewModelScope.launch {
            persistPlan(plan)
            _statusBanner.value = "Execution plan ready for review (${plan.steps.size} step(s)). Tap Approve & Run to execute."
        }
    }

    fun dismissActivePlan() {
        stopActivePlan()
        _activePlan.value = null
    }

    fun stopActivePlan() {
        activePlanJob?.cancel()
        activePlanJob = null
        val current = _activePlan.value
        if (current != null && _isRunningPlan.value) {
            val cancelled = current.copy(
                status = "CANCELLED",
                steps = current.steps.map {
                    if (it.status == PlanStepStatus.RUNNING || it.status == PlanStepStatus.PENDING) {
                        it.copy(status = PlanStepStatus.CANCELLED, resultSummary = "Stopped by user.")
                    } else it
                },
            )
            _activePlan.value = cancelled
            viewModelScope.launch { persistPlan(cancelled) }
            _statusBanner.value = "Workflow stopped safely by user."
        }
        _isRunningPlan.value = false
    }

    fun approveAndRunActivePlan(workspaceContext: AgentWorkspaceContext) {
        val draft = _activePlan.value ?: return
        if (_isRunningPlan.value) return
        val danger = NaturalLanguageRouter.detectDangerousCommand(draft.goal)
        if (danger != null) {
            _statusBanner.value = danger
            return
        }

        activePlanJob?.cancel()
        activePlanJob = viewModelScope.launch {
            _isRunningPlan.value = true
            var plan = draft.copy(approvedByUser = true, status = "RUNNING")
            _activePlan.value = plan
            persistPlan(plan)

            val memories = db.personalMemoryDao().getAll()
            val mistakes = db.studyMistakeDao().getUnresolved()
            val repos = db.monitoredRepoDao().observeAll().first()
            val meta = db.metaDao().getMeta()
            val memEnabled = meta?.memoryEnabled ?: true
            val priorResults = mutableListOf<String>()

            try {
                for (step in plan.steps) {
                    // Check if prerequisite failed/skipped -> skip honestly
                    val currentStep = plan.steps.first { it.id == step.id }
                    if (currentStep.status == PlanStepStatus.SKIPPED || currentStep.status == PlanStepStatus.CANCELLED) {
                        continue
                    }

                    plan = plan.copy(
                        steps = plan.steps.map {
                            if (it.id == step.id) it.copy(status = PlanStepStatus.RUNNING) else it
                        }
                    )
                    _activePlan.value = plan

                    val perm = db.agentMemoryPermissionDao().getForAgent(step.agent.name)
                    val bundle = MemoryContextRetriever.retrieve(
                        agent = step.agent,
                        query = "${plan.goal} ${step.title}",
                        memoryEnabled = memEnabled,
                        permission = perm,
                        allMemories = memories,
                        allChatMessages = emptyList(),
                        allTasks = workspaceContext.permanentTasks + workspaceContext.monthlyTasks,
                        unresolvedMistakes = mistakes,
                        monitoredRepos = repos,
                    )

                    val stepPrompt = buildString {
                        appendLine("PLAN GOAL: ${plan.goal}")
                        appendLine("YOUR STEP: ${step.title}")
                        appendLine("INSTRUCTION: ${step.detail}")
                        if (priorResults.isNotEmpty()) {
                            appendLine("\nPREVIOUS AGENT RESULTS:")
                            priorResults.forEach { appendLine(it) }
                        }
                        appendLine("\nRespond concisely (max 6 short bullets). Do not fabricate live data.")
                    }

                    val stepCtx = workspaceContext.copy(
                        activeMonthKey = workspaceContext.activeMonthKey.ifBlank { currentMonthKey() },
                        personalizedMemoryContext = bundle.formattedPromptBlock,
                    )

                    val stepResult = runCatching {
                        aiRepo.streamAgentReply(
                            agent = step.agent,
                            userMessage = stepPrompt,
                            history = emptyList(),
                            workspaceContext = stepCtx,
                            onChunk = {},
                        )
                    }

                    if (stepResult.isSuccess) {
                        val reply = stepResult.getOrThrow().trim()
                        priorResults.add("[${step.agent.displayName}] ${reply.take(400)}")
                        plan = plan.copy(
                            steps = plan.steps.map {
                                if (it.id == step.id) {
                                    it.copy(status = PlanStepStatus.COMPLETED, resultSummary = reply)
                                } else it
                            }
                        )
                        db.agentControlDao().upsertActivity(
                            LocalAgentActivityEntity(
                                id = UUID.randomUUID().toString(),
                                agentId = step.agent.name,
                                triggerType = "CHAT",
                                dedupeKey = "plan_${plan.id}_${step.id}",
                                title = "Plan step: ${step.title}",
                                status = "COMPLETED",
                                summary = reply.take(180),
                                requiresApproval = step.requiresApproval,
                                approvalStatus = if (step.requiresApproval) "APPROVED" else "NONE",
                                createdAtMs = System.currentTimeMillis(),
                                finishedAtMs = System.currentTimeMillis(),
                            )
                        )
                    } else {
                        val errMsg = stepResult.exceptionOrNull()?.localizedMessage ?: "Agent call failed."
                        plan = NaturalLanguageRouter.adjustPlanAfterFailure(plan, step.id, errMsg)
                        db.agentControlDao().upsertActivity(
                            LocalAgentActivityEntity(
                                id = UUID.randomUUID().toString(),
                                agentId = step.agent.name,
                                triggerType = "CHAT",
                                dedupeKey = "plan_${plan.id}_${step.id}",
                                title = "Plan step failed: ${step.title}",
                                status = "FAILED",
                                summary = errMsg,
                                errorMessage = errMsg,
                                createdAtMs = System.currentTimeMillis(),
                                finishedAtMs = System.currentTimeMillis(),
                            )
                        )
                    }
                    _activePlan.value = plan
                    persistPlan(plan)
                }

                if (plan.status == "RUNNING") {
                    val lastSummary = priorResults.lastOrNull().orEmpty()
                    plan = plan.copy(
                        status = "COMPLETED",
                        combinedSummary = lastSummary,
                    )
                    _activePlan.value = plan
                    persistPlan(plan)
                    _statusBanner.value = "Multi-agent plan completed (${plan.completedCount}/${plan.steps.size} steps)."
                } else if (plan.status == "PARTIAL_FAILURE") {
                    _statusBanner.value = "Plan finished with failures — dependent steps were skipped safely."
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _isRunningPlan.value = false
            }
        }
    }

    private suspend fun persistPlan(plan: ExecutionPlan) {
        val now = System.currentTimeMillis()
        planDao.upsert(
            LocalExecutionPlanEntity(
                id = plan.id,
                goal = plan.goal,
                status = plan.status,
                planJson = plan.toJson(),
                approvedByUser = plan.approvedByUser,
                createdAtMs = plan.createdAtMs,
                updatedAtMs = now,
            )
        )
    }

    // ── Phase 8: Multimodal Assistant ────────────────────────────────────────

    fun analyzeImage(uri: Uri, prompt: String) {
        viewModelScope.launch {
            _multimodalState.value = MultimodalUiState.Loading
            val res = multimodalRepo.analyzeImageUri(appContext, uri, prompt)
            _multimodalState.value = res.fold(
                onSuccess = { MultimodalUiState.Success(it) },
                onFailure = { MultimodalUiState.Error(it.localizedMessage ?: "Image analysis failed.") },
            )
        }
    }

    fun analyzeDocument(uri: Uri, prompt: String) {
        viewModelScope.launch {
            _multimodalState.value = MultimodalUiState.Loading
            val res = multimodalRepo.analyzeDocumentOrCodeUri(appContext, uri, prompt)
            _multimodalState.value = res.fold(
                onSuccess = { MultimodalUiState.Success(it) },
                onFailure = { MultimodalUiState.Error(it.localizedMessage ?: "Document analysis failed.") },
            )
        }
    }

    fun clearMultimodalResult() {
        _multimodalState.value = MultimodalUiState.Idle
    }

    // ── Phase 8: Advanced Study Intelligence ─────────────────────────────────

    fun generatePersonalizedQuiz(topic: String, level: String, languageLabel: String = "English") {
        viewModelScope.launch {
            _quizState.value = QuizUiState.Loading
            val weak = db.studyMistakeDao().getUnresolved()
            val res = StudyIntelligenceService.generatePersonalizedQuiz(
                topic = topic.ifBlank { "AI & Computer Science Fundamentals" },
                level = level,
                weakTopics = weak,
                languageLabel = languageLabel,
            )
            _quizState.value = res.fold(
                onSuccess = { QuizUiState.Ready(it) },
                onFailure = { QuizUiState.Error(it.localizedMessage ?: "Could not generate personalized quiz.") },
            )
        }
    }

    fun clearQuiz() {
        _quizState.value = QuizUiState.Idle
    }
}
