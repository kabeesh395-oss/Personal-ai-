package com.example.local

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgentId
import com.example.data.MemoryCategory
import com.example.data.MemoryConfidence
import com.example.study.StudyCourse
import com.example.study.StudyLesson
import com.example.study.LessonStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MemoryViewModel(
    private val memoryRepo: Phase6MemoryRepository,
) : ViewModel() {

    val memories: StateFlow<List<LocalPersonalMemoryEntity>> = memoryRepo.observeMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val permissions: StateFlow<List<LocalAgentMemoryPermissionEntity>> = memoryRepo.observeAgentPermissions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studyMistakes: StateFlow<List<LocalStudyMistakeEntity>> = memoryRepo.observeStudyMistakes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _exportJsonPayload = MutableStateFlow<String?>(null)
    val exportJsonPayload: StateFlow<String?> = _exportJsonPayload.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            memoryRepo.ensureDefaultPermissions()
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun consumeExportPayload() {
        _exportJsonPayload.value = null
    }

    fun saveMemory(
        id: String? = null,
        category: MemoryCategory,
        title: String,
        content: String,
        confidence: MemoryConfidence = MemoryConfidence.CONFIRMED,
        source: String = "USER",
        tagsCsv: String = "",
        pinned: Boolean = false,
    ) {
        viewModelScope.launch {
            memoryRepo.saveMemory(
                id = id,
                category = category,
                title = title,
                content = content,
                confidence = confidence,
                source = source,
                tagsCsv = tagsCsv,
                pinned = pinned,
            ).fold(
                onSuccess = {
                    _snackbarMessage.value = if (id == null) "Memory saved locally." else "Memory updated."
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.message ?: "Could not save memory."
                },
            )
        }
    }

    fun togglePin(id: String) {
        viewModelScope.launch {
            memoryRepo.toggleMemoryPinned(id)
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            memoryRepo.deleteMemory(id).fold(
                onSuccess = { _snackbarMessage.value = "Memory deleted." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not delete memory." },
            )
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryRepo.clearAllMemories().fold(
                onSuccess = { _snackbarMessage.value = "All saved memories cleared." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not clear memories." },
            )
        }
    }

    fun updatePermission(
        agent: AgentId,
        canReadMemory: Boolean,
        allowedCategories: Set<String>,
        canReadChatHistory: Boolean,
        canReadStudyWeakness: Boolean,
        canReadProjects: Boolean,
    ) {
        viewModelScope.launch {
            memoryRepo.updateAgentPermission(
                agent = agent,
                canReadMemory = canReadMemory,
                allowedCategories = allowedCategories,
                canReadChatHistory = canReadChatHistory,
                canReadStudyWeakness = canReadStudyWeakness,
                canReadProjects = canReadProjects,
            ).onSuccess {
                _snackbarMessage.value = "Updated memory access for ${agent.displayName}."
            }
        }
    }

    fun recordStudyMistake(course: StudyCourse, lesson: StudyLesson, step: LessonStep) {
        viewModelScope.launch {
            memoryRepo.recordStudyMistake(
                lessonId = lesson.id,
                courseId = course.id,
                trackName = course.track.displayName,
                stepId = step.id,
                stepTitle = step.title,
                wrongExplanation = step.wrongExplanation.ifBlank { step.prompt.take(180) },
            )
        }
    }

    fun resolveMistake(id: String, resolved: Boolean) {
        viewModelScope.launch {
            memoryRepo.resolveMistake(id, resolved).onSuccess {
                _snackbarMessage.value = if (resolved) "Marked topic resolved." else "Reopened weak topic."
            }
        }
    }

    fun exportMemories() {
        viewModelScope.launch {
            memoryRepo.exportAllAsJson().fold(
                onSuccess = { json -> _exportJsonPayload.value = json },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Export failed." },
            )
        }
    }
}
