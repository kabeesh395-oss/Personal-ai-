package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgentId
import com.example.data.AgentWorkspaceContext
import com.example.data.ChatMessage
import com.example.data.MessageRole
import com.example.data.MilestoneStatus
import com.example.data.MultiAgentAiRepository
import com.example.data.PlatformId
import com.example.data.PlatformIntegration
import com.example.data.StudyMilestone
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.UserProfile
import com.example.data.WorkspaceRepository
import com.example.data.WorkspaceTask
import com.example.data.currentMonthKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "WorkspaceViewModel"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface ChatStreamState {
    data object Idle : ChatStreamState
    data class Loading(val agent: AgentId) : ChatStreamState
    data class Streaming(val agent: AgentId, val text: String) : ChatStreamState
    data class Error(val message: String, val retryText: String? = null) : ChatStreamState
    data class UnsavedReply(val agent: AgentId, val text: String) : ChatStreamState
}

class WorkspaceViewModel(
    private val repository: WorkspaceRepository,
    private val aiRepository: MultiAgentAiRepository = MultiAgentAiRepository(),
) : ViewModel() {

    private fun <T> Flow<T>.asUiState(): StateFlow<DataUiState<T>> =
        map<T, DataUiState<T>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(DataUiState.Error(rootError.message ?: "Failed to load workspace data."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataUiState.Loading,
            )

    val profileState: StateFlow<DataUiState<UserProfile?>> = repository.observeProfile().asUiState()
    val tasksState: StateFlow<DataUiState<List<WorkspaceTask>>> = repository.observeTasks().asUiState()
    val milestonesState: StateFlow<DataUiState<List<StudyMilestone>>> = repository.observeStudyMilestones().asUiState()
    val integrationsState: StateFlow<DataUiState<List<PlatformIntegration>>> = repository.observeIntegrations().asUiState()
    val chatMessagesState: StateFlow<DataUiState<List<ChatMessage>>> = repository.observeChatMessages().asUiState()

    private val _selectedAgent = MutableStateFlow(AgentId.MANAGER)
    val selectedAgent: StateFlow<AgentId> = _selectedAgent.asStateFlow()

    private val _chatStreamState = MutableStateFlow<ChatStreamState>(ChatStreamState.Idle)
    val chatStreamState: StateFlow<ChatStreamState> = _chatStreamState.asStateFlow()

    private val _pendingChatPrompt = MutableStateFlow<String?>(null)
    val pendingChatPrompt: StateFlow<String?> = _pendingChatPrompt.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isSeeding = MutableStateFlow(false)
    val isSeeding: StateFlow<Boolean> = _isSeeding.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfile()
            result.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Unable to initialize workspace profile."
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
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

    fun activeMonthKey(): String =
        (profileState.value as? DataUiState.Success)?.data?.activeMonthKey?.takeIf { it.isNotBlank() }
            ?: currentMonthKey()

    fun seedStarterTemplates() {
        if (_isSeeding.value) return
        viewModelScope.launch {
            _isSeeding.value = true
            val result = repository.seedStarterTemplates(activeMonthKey())
            result.fold(
                onSuccess = { count ->
                    _snackbarMessage.value = if (count > 0) {
                        "Added $count starter workspace items (no fake progress)."
                    } else {
                        "Starter templates are already set up."
                    }
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.message ?: "Failed to load starter templates."
                },
            )
            _isSeeding.value = false
        }
    }

    fun createTask(
        title: String,
        description: String?,
        category: TaskCategory,
        recurrence: TaskRecurrence,
        customDays: String?,
        priority: TaskPriority,
        deadline: String?,
        assignedAgent: AgentId,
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
                assignedAgent = assignedAgent,
            ).fold(
                onSuccess = { _snackbarMessage.value = "${category.label} task added." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to create task." },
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
        assignedAgent: AgentId,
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
                assignedAgent = assignedAgent,
            ).fold(
                onSuccess = { _snackbarMessage.value = "Task updated." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to update task." },
            )
        }
    }

    fun toggleTaskCompleted(task: WorkspaceTask) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(task).onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to update task status."
            }
        }
    }

    fun toggleTaskPaused(task: WorkspaceTask) {
        viewModelScope.launch {
            repository.toggleTaskPaused(task).fold(
                onSuccess = {
                    _snackbarMessage.value = if (task.paused) "Task resumed." else "Task paused."
                },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to pause task." },
            )
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId).fold(
                onSuccess = { _snackbarMessage.value = "Task deleted." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to delete task." },
            )
        }
    }

    fun archiveMonthAndRollOver(targetMonthKey: String, createStarterMonthlyTasks: Boolean) {
        viewModelScope.launch {
            repository.archiveMonthAndStartNewCycle(
                currentMonthKey = activeMonthKey(),
                targetMonthKey = targetMonthKey,
                createTemplateTasksForNewMonth = createStarterMonthlyTasks,
            ).fold(
                onSuccess = { archivedCount ->
                    _snackbarMessage.value =
                        "Archived $archivedCount monthly task(s). Permanent tasks untouched. Cycle set to $targetMonthKey."
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.message ?: "Failed to rotate monthly cycle."
                },
            )
        }
    }

    fun updateMilestone(
        milestone: StudyMilestone,
        status: MilestoneStatus,
        notes: String,
        completedDeliverables: List<String>,
    ) {
        viewModelScope.launch {
            repository.updateMilestone(milestone, status, notes, completedDeliverables).fold(
                onSuccess = { _snackbarMessage.value = "Saved ${milestone.title}." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to save milestone." },
            )
        }
    }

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
                        "${platform.displayName} public handle saved (API/OAuth still separate)."
                    } else {
                        "${platform.displayName} marked not connected."
                    }
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.message ?: "Failed to save ${platform.displayName}."
                },
            )
        }
    }

    fun updateProfilePreferences(displayName: String, approvalRequiredDefault: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(displayName, approvalRequiredDefault).fold(
                onSuccess = { _snackbarMessage.value = "Workspace preferences saved." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to save preferences." },
            )
        }
    }

    fun sendMessage(
        rawText: String,
        agent: AgentId = _selectedAgent.value,
        personalizedMemoryContext: String = "",
    ) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        if (_chatStreamState.value is ChatStreamState.Loading || _chatStreamState.value is ChatStreamState.Streaming ||
            _chatStreamState.value is ChatStreamState.UnsavedReply) {
            return
        }

        val currentHistory = (chatMessagesState.value as? DataUiState.Success)?.data.orEmpty()
        val tasks = (tasksState.value as? DataUiState.Success)?.data.orEmpty()
        val milestones = (milestonesState.value as? DataUiState.Success)?.data.orEmpty()
        val integrations = (integrationsState.value as? DataUiState.Success)?.data.orEmpty()

        val ctx = AgentWorkspaceContext(
            permanentTasks = tasks.filter { it.categoryEnum == TaskCategory.PERMANENT },
            monthlyTasks = tasks.filter { it.categoryEnum == TaskCategory.MONTHLY && !it.archived },
            milestones = milestones,
            integrations = integrations,
            activeMonthKey = activeMonthKey(),
            personalizedMemoryContext = personalizedMemoryContext,
        )

        viewModelScope.launch {
            _chatStreamState.value = ChatStreamState.Loading(agent)
            // Persist user message first
            try {
                repository.requireActiveOwner()
                val savedQuestion = repository.saveChatMessage(
                    agentId = agent,
                    role = MessageRole.USER,
                    content = text,
                    requiresApproval = false,
                    approvalNote = null,
                )
                if (savedQuestion.isFailure) {
                    _chatStreamState.value = ChatStreamState.Error(
                        "Could not save your question to cloud history. Edit it and try again.", text
                    )
                    return@launch
                }
                repository.requireActiveOwner()
                val fullReply = aiRepository.streamAgentReply(
                    agent = agent,
                    userMessage = text,
                    history = currentHistory,
                    workspaceContext = ctx,
                    onChunk = { partial ->
                        repository.requireActiveOwner()
                        _chatStreamState.value = ChatStreamState.Streaming(agent, partial)
                    },
                )
                repository.requireActiveOwner()
                val approvalNote = aiRepository.detectRequiresApproval(agent, text, fullReply)
                val savedReply = repository.saveChatMessage(
                    agentId = agent,
                    role = MessageRole.AGENT,
                    content = fullReply,
                    requiresApproval = approvalNote != null,
                    approvalNote = approvalNote,
                )
                // A failed persistence operation must not make a valid AI response disappear.
                _chatStreamState.value = if (savedReply.isSuccess) ChatStreamState.Idle
                    else ChatStreamState.UnsavedReply(agent, fullReply)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out after fallback", e)
                _chatStreamState.value = ChatStreamState.Error("AI response timed out. Please try again.", text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AI generation failed (${e.javaClass.simpleName})")
                _chatStreamState.value = ChatStreamState.Error(
                    com.example.data.chatFailureMessage(e), text
                )
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChatHistory().fold(
                onSuccess = { _snackbarMessage.value = "Chat history cleared." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to clear chat." },
            )
        }
    }
}
