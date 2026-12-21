package com.example.local

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgentId
import com.example.data.AgentWorkspaceContext
import com.example.data.AiModelProfile
import com.example.data.DevToArticle
import com.example.data.DevToPublicRepository
import com.example.data.EligibilityMatcher
import com.example.data.GitHubPublicRepo
import com.example.data.GitHubPublicRepository
import com.example.data.GitHubRepoDetailsSnapshot
import com.example.data.MultiAgentAiRepository
import com.example.data.OfficialDiscoveryEntry
import com.example.data.PlatformId
import com.example.data.currentDateKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "HubAutomationVM"

sealed interface GitHubRepoDetailsState {
    data object Idle : GitHubRepoDetailsState
    data class Loading(val fullName: String) : GitHubRepoDetailsState
    data class Success(val snapshot: GitHubRepoDetailsSnapshot) : GitHubRepoDetailsState
    data class Error(val fullName: String, val message: String) : GitHubRepoDetailsState
}

sealed interface DevToFetchState {
    data object Idle : DevToFetchState
    data object Loading : DevToFetchState
    data class Success(val tag: String, val articles: List<DevToArticle>) : DevToFetchState
    data class Error(val message: String) : DevToFetchState
}

class HubAutomationViewModel(
    private val workspaceRepo: LocalWorkspaceRepository,
    private val hubRepo: Phase2And3Repository,
    private val aiRepository: MultiAgentAiRepository = MultiAgentAiRepository(),
    private val githubRepository: GitHubPublicRepository = GitHubPublicRepository(),
    private val devToRepository: DevToPublicRepository = DevToPublicRepository(),
) : ViewModel() {

    val taskHistory: StateFlow<List<LocalTaskHistoryEntity>> = hubRepo.observeTaskHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val agentConfigs: StateFlow<List<LocalAgentConfigEntity>> = hubRepo.observeAgentConfigs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val agentActivity: StateFlow<List<LocalAgentActivityEntity>> = hubRepo.observeAgentActivity()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val monitoredRepos: StateFlow<List<LocalMonitoredRepoEntity>> = hubRepo.observeMonitoredRepos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val opportunities: StateFlow<List<LocalSavedOpportunityEntity>> = hubRepo.observeOpportunities()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedArticles: StateFlow<List<LocalSavedArticleEntity>> = hubRepo.observeArticles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val eligibilityProfile: StateFlow<LocalEligibilityProfileEntity> = hubRepo.observeEligibilityProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalEligibilityProfileEntity())

    private val _repoDetailsState = MutableStateFlow<GitHubRepoDetailsState>(GitHubRepoDetailsState.Idle)
    val repoDetailsState: StateFlow<GitHubRepoDetailsState> = _repoDetailsState.asStateFlow()

    private val _devToFetchState = MutableStateFlow<DevToFetchState>(DevToFetchState.Idle)
    val devToFetchState: StateFlow<DevToFetchState> = _devToFetchState.asStateFlow()

    private val _isRunningAutomation = MutableStateFlow(false)
    val isRunningAutomation: StateFlow<Boolean> = _isRunningAutomation.asStateFlow()

    private val _isDraftingArticle = MutableStateFlow(false)
    val isDraftingArticle: StateFlow<Boolean> = _isDraftingArticle.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            hubRepo.ensureDefaults()
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    // ── Phase 2: Agent Controls & Real Execution ─────────────────────────────

    fun setAgentEnabled(agent: AgentId, enabled: Boolean) {
        viewModelScope.launch {
            hubRepo.setAgentEnabled(agent, enabled).onSuccess {
                _snackbarMessage.value = "${agent.displayName} ${if (enabled) "enabled" else "disabled"}."
            }
        }
    }

    fun setAgentApprovalRequired(agent: AgentId, required: Boolean) {
        viewModelScope.launch {
            hubRepo.setAgentApprovalRequired(agent, required)
        }
    }

    fun setAgentSchedule(agent: AgentId, scheduleMode: String) {
        viewModelScope.launch {
            hubRepo.setAgentSchedule(agent, scheduleMode).onSuccess {
                _snackbarMessage.value = "${agent.displayName} schedule: $scheduleMode."
            }
        }
    }

    fun approveOrRejectActivity(logId: String, approved: Boolean) {
        viewModelScope.launch {
            hubRepo.updateActivityApproval(logId, approved).onSuccess {
                _snackbarMessage.value = if (approved) {
                    "Approved locally. Complete the external action manually."
                } else {
                    "Action rejected — no external action performed."
                }
            }
        }
    }

    fun clearActivityLog() {
        viewModelScope.launch {
            hubRepo.clearActivityLog().onSuccess {
                _snackbarMessage.value = "Agent activity log cleared."
            }
        }
    }

    fun runAgentManually(
        agent: AgentId,
        workspaceContext: AgentWorkspaceContext,
        modelProfile: AiModelProfile,
        customPrompt: String? = null,
    ) {
        val cfg = agentConfigs.value.firstOrNull { it.agentId == agent.name }
        if (cfg != null && !cfg.enabled) {
            _snackbarMessage.value = "${agent.displayName} is disabled. Enable it first."
            return
        }
        val prompt = customPrompt?.trim()?.takeIf { it.isNotEmpty() } ?: defaultCheckInPrompt(agent)
        val dedupeKey = "manual_${agent.name}_${System.currentTimeMillis()}"

        viewModelScope.launch {
            _isRunningAutomation.value = true
            executeLoggedAgentRun(
                agent = agent,
                triggerType = "MANUAL",
                title = "Manual run: ${agent.displayName}",
                dedupeKey = dedupeKey,
                skipIfDuplicate = false,
                prompt = prompt,
                ctx = workspaceContext,
                modelProfile = modelProfile,
                forceApprovalFlag = cfg?.requireApproval ?: agent.requiresApprovalForExternal,
            )
            _isRunningAutomation.value = false
        }
    }

    fun runScheduledCheck(
        workspaceContext: AgentWorkspaceContext,
        modelProfile: AiModelProfile,
    ) {
        if (_isRunningAutomation.value) return
        viewModelScope.launch {
            _isRunningAutomation.value = true
            val configs = hubRepo.getAllAgentConfigs()
            val todayKey = currentDateKey()
            val weekKey = todayKey.take(7) + "_w" + ((todayKey.takeLast(2).toIntOrNull() ?: 1) / 7 + 1)

            val scheduled = configs.filter { it.enabled && it.scheduleMode != "MANUAL" }
            if (scheduled.isEmpty()) {
                _snackbarMessage.value = "No enabled agents have a DAILY or WEEKLY schedule yet."
                _isRunningAutomation.value = false
                return@launch
            }

            var executed = 0
            var skipped = 0
            for (cfg in scheduled) {
                val agent = AgentId.fromRaw(cfg.agentId)
                val windowKey = if (cfg.scheduleMode == "DAILY") todayKey else weekKey
                val dedupeKey = "sched_${agent.name}_${cfg.scheduleMode}_$windowKey"
                val ran = executeLoggedAgentRun(
                    agent = agent,
                    triggerType = "SCHEDULED",
                    title = "${cfg.scheduleMode} check: ${agent.displayName}",
                    dedupeKey = dedupeKey,
                    skipIfDuplicate = true,
                    prompt = defaultCheckInPrompt(agent),
                    ctx = workspaceContext,
                    modelProfile = modelProfile,
                    forceApprovalFlag = cfg.requireApproval || agent.requiresApprovalForExternal,
                )
                if (ran) executed++ else skipped++
            }
            _snackbarMessage.value = "Scheduled check done: $executed ran, $skipped skipped (duplicate guard)."
            _isRunningAutomation.value = false
        }
    }

    private suspend fun executeLoggedAgentRun(
        agent: AgentId,
        triggerType: String,
        title: String,
        dedupeKey: String,
        skipIfDuplicate: Boolean,
        prompt: String,
        ctx: AgentWorkspaceContext,
        modelProfile: AiModelProfile,
        forceApprovalFlag: Boolean,
    ): Boolean {
        val logId = hubRepo.beginAgentRun(
            agent = agent,
            triggerType = triggerType,
            title = title,
            dedupeKey = dedupeKey,
            skipIfDuplicate = skipIfDuplicate,
        ).getOrNull() ?: return false

        if (!modelProfile.allowsCloudAi) {
            hubRepo.finishAgentRunFailure(
                logId = logId,
                agent = agent,
                errorMessage = "Cloud AI disabled in Settings (Local-Only Privacy Mode). Switch model to run live AI.",
            )
            return true
        }

        return try {
            val reply = aiRepository.streamAgentReplyWithProfile(
                agent = agent,
                userMessage = prompt,
                history = emptyList(),
                workspaceContext = ctx,
                modelProfile = modelProfile,
                onChunk = {},
            )
            val needsApproval = forceApprovalFlag &&
                aiRepository.detectRequiresApproval(agent, prompt, reply) != null
            hubRepo.finishAgentRunSuccess(
                logId = logId,
                agent = agent,
                summary = reply,
                requiresApproval = needsApproval,
            )
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Agent run failed: ${agent.name}", e)
            hubRepo.finishAgentRunFailure(
                logId = logId,
                agent = agent,
                errorMessage = e.localizedMessage ?: "Agent execution failed. Check connection and App Check.",
            )
            true
        }
    }

    private fun defaultCheckInPrompt(agent: AgentId): String = when (agent) {
        AgentId.MANAGER -> "Give a concise 5-bullet coordination brief covering pending tasks, study progress, and next priority across agents."
        AgentId.DAILY_TASK -> "Review my active permanent and monthly tasks. Highlight top 3 achievable steps for today without inventing completions."
        AgentId.STUDY -> "Based on my current interactive study progress, recommend one focused 15-minute review topic and 1 practice question."
        AgentId.GITHUB -> "Suggest 3 practical repo polish/README checks based on my current profile status. Note approval is needed before any push or issue."
        AgentId.CAREER -> "Suggest 3 concrete preparation steps for hackathons, internships, or LinkedIn drafts. Note approval is required before publishing or applying."
        AgentId.RESEARCH -> "Suggest 2 free/open-source AI topics worth researching next and explain what official sources to verify."
    }

    // ── Phase 3: GitHub Inspection, Monitoring & Dev.to ──────────────────────

    fun inspectGitHubRepo(owner: String, repoName: String) {
        val fullName = "$owner/$repoName"
        viewModelScope.launch {
            _repoDetailsState.value = GitHubRepoDetailsState.Loading(fullName)
            githubRepository.fetchRepoDetails(owner, repoName).fold(
                onSuccess = { snap ->
                    _repoDetailsState.value = GitHubRepoDetailsState.Success(snap)
                    hubRepo.updateMonitoredRepoSnapshot(snap)
                    hubRepo.markIntegrationSynced(PlatformId.GITHUB)
                },
                onFailure = { err ->
                    _repoDetailsState.value = GitHubRepoDetailsState.Error(
                        fullName,
                        err.message ?: "Could not load repository activity.",
                    )
                },
            )
        }
    }

    fun toggleMonitorRepo(owner: String, repo: GitHubPublicRepo) {
        viewModelScope.launch {
            hubRepo.toggleMonitorRepo(owner, repo).fold(
                onSuccess = { added ->
                    _snackbarMessage.value = if (added) {
                        "Added ${owner}/${repo.name} to GitHub Agent watchlist."
                    } else {
                        "Removed ${owner}/${repo.name} from watchlist."
                    }
                },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not update watchlist." },
            )
        }
    }

    fun removeMonitoredRepo(fullName: String) {
        viewModelScope.launch {
            hubRepo.removeMonitoredRepo(fullName)
        }
    }

    fun disconnectIntegration(platform: PlatformId) {
        viewModelScope.launch {
            workspaceRepo.disconnectIntegration(platform).fold(
                onSuccess = { _snackbarMessage.value = "${platform.displayName} disconnected locally." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not disconnect." },
            )
        }
    }

    fun fetchDevToArticles(tag: String) {
        viewModelScope.launch {
            _devToFetchState.value = DevToFetchState.Loading
            devToRepository.fetchPublicArticles(tag).fold(
                onSuccess = { articles ->
                    _devToFetchState.value = DevToFetchState.Success(tag.trim(), articles)
                    hubRepo.markIntegrationSynced(PlatformId.DEV_TO)
                },
                onFailure = { err ->
                    _devToFetchState.value = DevToFetchState.Error(err.message ?: "Dev.to request failed.")
                },
            )
        }
    }

    fun saveDevToArticle(article: DevToArticle) {
        viewModelScope.launch {
            hubRepo.saveDevToArticle(article).onSuccess {
                _snackbarMessage.value = "Saved article to reading list."
            }
        }
    }

    fun draftDevToArticleWithAi(topic: String, modelProfile: AiModelProfile) {
        val clean = topic.trim()
        if (clean.isEmpty() || _isDraftingArticle.value) return
        if (!modelProfile.allowsCloudAi) {
            _snackbarMessage.value = "Cloud AI disabled in Settings (Local-Only mode)."
            return
        }
        viewModelScope.launch {
            _isDraftingArticle.value = true
            try {
                val body = aiRepository.streamAgentReplyWithProfile(
                    agent = AgentId.RESEARCH,
                    userMessage = "Draft a practical, well-structured Dev.to technical article outline and intro about \"$clean\". Use concise headings and bullet points. Do NOT claim it is published.",
                    history = emptyList(),
                    workspaceContext = AgentWorkspaceContext(emptyList(), emptyList(), emptyList(), emptyList(), currentDateKey().take(7)),
                    modelProfile = modelProfile,
                    onChunk = {},
                )
                hubRepo.saveDevToDraft(
                    title = "Draft: $clean",
                    tags = listOf("programming", "ai", "learning"),
                    body = body,
                ).onSuccess {
                    _snackbarMessage.value = "Draft saved locally (approval required before publishing)."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Failed to draft article."
            }
            _isDraftingArticle.value = false
        }
    }

    fun deleteSavedArticle(id: String) {
        viewModelScope.launch {
            hubRepo.deleteSavedArticle(id)
        }
    }

    // ── Phase 5: Eligibility Profile & Opportunity Tracker ───────────────────

    fun saveEligibilityProfile(profile: LocalEligibilityProfileEntity) {
        viewModelScope.launch {
            hubRepo.saveEligibilityProfile(profile).onSuccess {
                _snackbarMessage.value = "Eligibility profile & notification preferences saved."
            }
        }
    }

    fun saveOpportunity(
        platform: PlatformId,
        title: String,
        organizer: String,
        kind: String,
        deadline: String,
        eligibility: String,
        url: String,
        notes: String,
        category: String = "Hackathons",
    ) {
        viewModelScope.launch {
            hubRepo.saveOpportunity(
                platform = platform,
                title = title,
                organizer = organizer,
                kind = kind,
                deadline = deadline,
                eligibility = eligibility,
                url = url,
                notes = notes,
                category = category,
            ).fold(
                onSuccess = { added ->
                    _snackbarMessage.value = if (added) {
                        "Opportunity saved to tracker."
                    } else {
                        "Skipped duplicate — this opportunity is already saved."
                    }
                },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not save opportunity." },
            )
        }
    }

    fun saveOfficialProgram(entry: OfficialDiscoveryEntry) {
        viewModelScope.launch {
            hubRepo.saveOfficialProgram(entry).fold(
                onSuccess = { added ->
                    _snackbarMessage.value = if (added) {
                        "Added ${entry.title} to your tracker."
                    } else {
                        "${entry.title} is already in your tracker."
                    }
                },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Could not save program." },
            )
        }
    }

    fun updateOpportunityStatus(id: String, status: String) {
        viewModelScope.launch {
            hubRepo.updateOpportunityTrackerStatus(id, status).onSuccess {
                _snackbarMessage.value = "Status updated to $status."
            }
        }
    }

    fun updateOpportunityDetails(id: String, deadline: String, notes: String) {
        viewModelScope.launch {
            hubRepo.updateOpportunityDetails(id, deadline, notes).onSuccess {
                _snackbarMessage.value = "Opportunity details updated."
            }
        }
    }

    fun toggleOpportunityChecklist(id: String, item: String) {
        viewModelScope.launch {
            hubRepo.toggleOpportunityChecklistItem(id, item)
        }
    }

    fun deleteOpportunity(id: String) {
        viewModelScope.launch {
            hubRepo.deleteOpportunity(id).onSuccess {
                _snackbarMessage.value = "Opportunity removed."
            }
        }
    }

    fun draftOpportunityPitchWithAi(opp: LocalSavedOpportunityEntity, modelProfile: AiModelProfile) {
        if (!modelProfile.allowsCloudAi) {
            _snackbarMessage.value = "Cloud AI disabled in Settings (Local-Only mode)."
            return
        }
        viewModelScope.launch {
            try {
                val pitch = aiRepository.streamAgentReplyWithProfile(
                    agent = AgentId.CAREER,
                    userMessage = "Draft a crisp application checklist and project pitch outline for \"${opp.title}\" on ${opp.platform} (${opp.category}). Mark clearly that submission requires manual user approval and do not invent eligibility or deadlines.",
                    history = emptyList(),
                    workspaceContext = AgentWorkspaceContext(emptyList(), emptyList(), emptyList(), emptyList(), currentDateKey().take(7)),
                    modelProfile = modelProfile,
                    onChunk = {},
                )
                hubRepo.saveOpportunityPitch(opp.id, pitch).onSuccess {
                    _snackbarMessage.value = "AI pitch draft saved locally (review before submitting)."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Could not draft pitch."
            }
        }
    }
}
