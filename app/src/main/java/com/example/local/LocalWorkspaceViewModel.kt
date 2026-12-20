package com.example.local

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgentId
import com.example.data.MilestoneStatus
import com.example.data.StudyMilestone
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.UserProfile
import com.example.data.WorkspaceTask
import com.example.data.currentMonthKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LocalWorkspaceViewModel(
    private val repository: LocalWorkspaceRepository,
) : ViewModel() {

    val profile: StateFlow<UserProfile> = repository.observeProfile()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserProfile(userId = "local", displayName = "Kabeesh", activeMonthKey = currentMonthKey()),
        )

    val tasks: StateFlow<List<WorkspaceTask>> = repository.observeTasks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val milestones: StateFlow<List<StudyMilestone>> = repository.observeMilestones()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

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

    fun updateMilestone(
        milestone: StudyMilestone,
        status: MilestoneStatus,
        notes: String,
        completedDeliverables: List<String>,
    ) {
        viewModelScope.launch {
            repository.updateMilestone(milestone, status, notes, completedDeliverables).fold(
                onSuccess = { _snackbarMessage.value = "Saved ${milestone.title} locally." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not save milestone." },
            )
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            repository.updateDisplayName(name).fold(
                onSuccess = { _snackbarMessage.value = "Local workspace name saved." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not save name." },
            )
        }
    }
}
