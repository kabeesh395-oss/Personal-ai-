package com.example.local

import com.example.data.AgentId
import com.example.data.DevToArticle
import com.example.data.EligibilityMatcher
import com.example.data.GitHubPublicRepo
import com.example.data.GitHubRepoDetailsSnapshot
import com.example.data.OfficialDiscoveryEntry
import com.example.data.PlatformId
import com.example.data.TRACKER_STATUSES
import com.example.data.currentDateKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Dedicated local SQLite repository for Phase 2 (Task history, Agent controls, Central activity log)
 * and Phase 3 (Monitored GitHub repos, Unstop/Devpost opportunities, Dev.to articles & drafts).
 */
class Phase2And3Repository(
    private val db: KabeeshLocalDatabase,
) {
    private val taskHistoryDao = db.taskHistoryDao()
    private val agentControlDao = db.agentControlDao()
    private val monitoredRepoDao = db.monitoredRepoDao()
    private val opportunityDao = db.opportunityDao()
    private val articleDao = db.articleDao()
    private val integrationDao = db.integrationDao()

    // ── Observers ────────────────────────────────────────────────────────────

    fun observeTaskHistory(): Flow<List<LocalTaskHistoryEntity>> = taskHistoryDao.observeRecentHistory()

    fun observeAgentConfigs(): Flow<List<LocalAgentConfigEntity>> = agentControlDao.observeConfigs()

    fun observeAgentActivity(): Flow<List<LocalAgentActivityEntity>> = agentControlDao.observeActivityLog()

    fun observeMonitoredRepos(): Flow<List<LocalMonitoredRepoEntity>> = monitoredRepoDao.observeAll()

    fun observeOpportunities(): Flow<List<LocalSavedOpportunityEntity>> = opportunityDao.observeAll()

    fun observeArticles(): Flow<List<LocalSavedArticleEntity>> = articleDao.observeAll()

    fun observeEligibilityProfile(): Flow<LocalEligibilityProfileEntity> =
        db.eligibilityDao().observeProfile().map { it ?: LocalEligibilityProfileEntity() }

    suspend fun saveEligibilityProfile(profile: LocalEligibilityProfileEntity): Result<Unit> = runCatching {
        db.eligibilityDao().upsertProfile(
            profile.copy(
                id = "eligibility_profile",
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    // ── Initialization ───────────────────────────────────────────────────────

    suspend fun ensureDefaults() {
        val now = System.currentTimeMillis()
        val defaults = AgentId.entries.map { agent ->
            LocalAgentConfigEntity(
                agentId = agent.name,
                enabled = true,
                requireApproval = agent.requiresApprovalForExternal,
                scheduleMode = "MANUAL",
                scheduleTime = "09:00",
                lastRunAtMs = 0L,
                lastStatus = "IDLE",
                lastError = null,
                lastRunSummary = null,
                updatedAtMs = now,
            )
        }
        agentControlDao.insertDefaultConfigs(defaults)
    }

    // ── Agent Controls & Central Activity Log ────────────────────────────────

    suspend fun setAgentEnabled(agent: AgentId, enabled: Boolean): Result<Unit> = runCatching {
        ensureDefaults()
        val current = agentControlDao.getConfig(agent.name) ?: LocalAgentConfigEntity(agentId = agent.name)
        agentControlDao.upsertConfig(current.copy(enabled = enabled, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun setAgentApprovalRequired(agent: AgentId, requireApproval: Boolean): Result<Unit> = runCatching {
        ensureDefaults()
        val current = agentControlDao.getConfig(agent.name) ?: LocalAgentConfigEntity(agentId = agent.name)
        agentControlDao.upsertConfig(current.copy(requireApproval = requireApproval, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun setAgentSchedule(agent: AgentId, scheduleMode: String, scheduleTime: String = "09:00"): Result<Unit> =
        runCatching {
            require(scheduleMode in setOf("MANUAL", "DAILY", "WEEKLY")) { "Invalid schedule mode." }
            ensureDefaults()
            val current = agentControlDao.getConfig(agent.name) ?: LocalAgentConfigEntity(agentId = agent.name)
            agentControlDao.upsertConfig(
                current.copy(
                    scheduleMode = scheduleMode,
                    scheduleTime = scheduleTime.trim().take(10).ifBlank { "09:00" },
                    updatedAtMs = System.currentTimeMillis(),
                )
            )
        }

    /**
     * Prevents duplicate scheduled runs for the same agent + window key.
     * Returns null if skipped due to duplicate guard, otherwise returns the created log entry ID.
     */
    suspend fun beginAgentRun(
        agent: AgentId,
        triggerType: String,
        title: String,
        dedupeKey: String,
        skipIfDuplicate: Boolean,
    ): Result<String?> = runCatching {
        ensureDefaults()
        if (skipIfDuplicate && dedupeKey.isNotBlank()) {
            val existingCount = agentControlDao.countActiveOrCompletedByDedupe(dedupeKey)
            if (existingCount > 0) {
                return@runCatching null
            }
        }
        val now = System.currentTimeMillis()
        val logId = UUID.randomUUID().toString()
        agentControlDao.upsertActivity(
            LocalAgentActivityEntity(
                id = logId,
                agentId = agent.name,
                triggerType = triggerType,
                dedupeKey = dedupeKey,
                title = title.take(160),
                status = "RUNNING",
                summary = "Executing…",
                errorMessage = null,
                requiresApproval = false,
                approvalStatus = "NONE",
                createdAtMs = now,
                finishedAtMs = 0L,
            )
        )
        val current = agentControlDao.getConfig(agent.name) ?: LocalAgentConfigEntity(agentId = agent.name)
        agentControlDao.upsertConfig(
            current.copy(
                lastStatus = "RUNNING",
                lastError = null,
                updatedAtMs = now,
            )
        )
        logId
    }

    suspend fun recordPendingRun(
        agent: AgentId,
        triggerType: String,
        title: String,
        dedupeKey: String,
        reason: String,
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        agentControlDao.upsertActivity(
            LocalAgentActivityEntity(
                id = UUID.randomUUID().toString(),
                agentId = agent.name,
                triggerType = triggerType,
                dedupeKey = dedupeKey,
                title = title.take(160),
                status = "PENDING",
                summary = reason.take(500),
                errorMessage = null,
                requiresApproval = true,
                approvalStatus = "PENDING_APPROVAL",
                createdAtMs = now,
                finishedAtMs = 0L,
            )
        )
    }

    suspend fun finishAgentRunSuccess(
        logId: String,
        agent: AgentId,
        summary: String,
        requiresApproval: Boolean,
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val cleanSummary = summary.trim().take(2000)
        val approvalStatus = if (requiresApproval) "PENDING_APPROVAL" else "NONE"
        agentControlDao.finalizeActivity(
            id = logId,
            status = "COMPLETED",
            summary = cleanSummary,
            errorMessage = null,
            requiresApproval = requiresApproval,
            approvalStatus = approvalStatus,
            finishedAtMs = now,
        )
        val current = agentControlDao.getConfig(agent.name) ?: LocalAgentConfigEntity(agentId = agent.name)
        agentControlDao.upsertConfig(
            current.copy(
                lastRunAtMs = now,
                lastStatus = "COMPLETED",
                lastError = null,
                lastRunSummary = cleanSummary.take(400),
                updatedAtMs = now,
            )
        )
    }

    suspend fun finishAgentRunFailure(
        logId: String,
        agent: AgentId,
        errorMessage: String,
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val cleanErr = errorMessage.trim().take(600).ifBlank { "Execution failed." }
        agentControlDao.finalizeActivity(
            id = logId,
            status = "FAILED",
            summary = "Run failed — no action claimed complete.",
            errorMessage = cleanErr,
            requiresApproval = false,
            approvalStatus = "NONE",
            finishedAtMs = now,
        )
        val current = agentControlDao.getConfig(agent.name) ?: LocalAgentConfigEntity(agentId = agent.name)
        agentControlDao.upsertConfig(
            current.copy(
                lastRunAtMs = now,
                lastStatus = "FAILED",
                lastError = cleanErr,
                updatedAtMs = now,
            )
        )
    }

    suspend fun updateActivityApproval(logId: String, approved: Boolean): Result<Unit> = runCatching {
        agentControlDao.updateApprovalStatus(
            id = logId,
            approvalStatus = if (approved) "APPROVED" else "REJECTED",
        )
    }

    suspend fun clearActivityLog(): Result<Unit> = runCatching {
        agentControlDao.clearActivityLog()
    }

    suspend fun getAllAgentConfigs(): List<LocalAgentConfigEntity> {
        ensureDefaults()
        return agentControlDao.getAllConfigs()
    }

    // ── Phase 3: Integration Sync Timestamp & Monitored GitHub Repos ─────────

    suspend fun markIntegrationSynced(platform: PlatformId): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val existing = integrationDao.getIntegration(platform.name)
        if (existing != null) {
            integrationDao.upsertIntegration(existing.copy(lastSyncedAtMs = now, updatedAtMs = now))
        } else {
            integrationDao.upsertIntegration(
                LocalIntegrationEntity(
                    platform = platform.name,
                    handle = "",
                    profileUrl = null,
                    connectionStatus = "NOT_CONNECTED",
                    requireApproval = true,
                    notes = "",
                    updatedAtMs = now,
                    lastSyncedAtMs = now,
                )
            )
        }
    }

    suspend fun toggleMonitorRepo(owner: String, repo: GitHubPublicRepo): Result<Boolean> = runCatching {
        val fullName = "${owner.trim()}/${repo.name.trim()}"
        val existing = monitoredRepoDao.getByFullName(fullName)
        if (existing != null) {
            monitoredRepoDao.delete(fullName)
            false
        } else {
            monitoredRepoDao.upsert(
                LocalMonitoredRepoEntity(
                    repoFullName = fullName,
                    owner = owner.trim(),
                    name = repo.name.trim(),
                    language = repo.language,
                    description = repo.description,
                    htmlUrl = repo.htmlUrl,
                    openIssuesCount = repo.openIssues,
                    lastSyncedAtMs = 0L,
                )
            )
            true
        }
    }

    suspend fun updateMonitoredRepoSnapshot(snapshot: GitHubRepoDetailsSnapshot): Result<Unit> = runCatching {
        val existing = monitoredRepoDao.getByFullName(snapshot.fullName) ?: return@runCatching
        val latest = snapshot.commits.firstOrNull()
        monitoredRepoDao.upsert(
            existing.copy(
                branchCount = snapshot.branches.size,
                openIssuesCount = snapshot.issues.size,
                openPrsCount = snapshot.pullRequests.size,
                lastCommitMessage = latest?.message.orEmpty().take(180),
                lastCommitDate = latest?.date.orEmpty(),
                lastSyncedAtMs = snapshot.fetchedAtMs,
            )
        )
    }

    suspend fun removeMonitoredRepo(fullName: String): Result<Unit> = runCatching {
        monitoredRepoDao.delete(fullName)
    }

    // ── Phase 3: Unstop & Devpost Opportunities ──────────────────────────────

    suspend fun saveOpportunity(
        platform: PlatformId,
        title: String,
        organizer: String,
        kind: String,
        deadline: String,
        eligibility: String,
        url: String,
        notes: String,
        initialChecklist: List<String> = emptyList(),
        category: String = "Hackathons",
        verificationStatus: String = "USER_ADDED",
        costTerms: String = "Verify terms on official page",
        requiredDocs: String = "",
        applicationProcess: String = "",
        durationNote: String = "",
        renewalNote: String = "",
    ): Result<Boolean> = runCatching {
        val cleanTitle = title.trim().take(160)
        require(cleanTitle.isNotEmpty()) { "Opportunity title cannot be empty." }

        val dedupeKey = EligibilityMatcher.normalizeDedupeKey(cleanTitle, url)
        val existing = opportunityDao.observeAll().first()
        if (existing.any { EligibilityMatcher.normalizeDedupeKey(it.title, it.url) == dedupeKey }) {
            return@runCatching false
        }

        val defaultChecklist = if (initialChecklist.isNotEmpty()) {
            initialChecklist
        } else {
            listOf(
                "Verify eligibility criteria and deadline on official site",
                "Confirm free/paid terms before registering",
                "Prepare required documents / repo link",
                "Review submission before sending (manual approval required)",
            )
        }
        val now = System.currentTimeMillis()
        opportunityDao.upsert(
            LocalSavedOpportunityEntity(
                id = UUID.randomUUID().toString(),
                platform = platform.name,
                title = cleanTitle,
                organizer = organizer.trim().take(120),
                kind = kind.trim().take(40).ifBlank { "Hackathon" },
                deadline = deadline.trim().take(20),
                eligibility = eligibility.trim().take(240),
                url = url.trim().take(300),
                notes = notes.trim().take(1000),
                checklistEncoded = LocalMilestoneEntity.encodeList(defaultChecklist),
                completedChecklistEncoded = "",
                draftPitch = "",
                savedAtMs = now,
                category = category,
                trackerStatus = "SAVED",
                verificationStatus = verificationStatus,
                costTerms = costTerms.take(240),
                requiredDocs = requiredDocs.take(400),
                applicationProcess = applicationProcess.take(400),
                durationNote = durationNote.take(200),
                renewalNote = renewalNote.take(200),
                lastCheckedAtMs = now,
            )
        )
        true
    }

    suspend fun saveOfficialProgram(entry: OfficialDiscoveryEntry): Result<Boolean> {
        val platform = when (entry.platform) {
            "UNSTOP" -> PlatformId.UNSTOP
            "DEVPOST" -> PlatformId.DEVPOST
            else -> PlatformId.GITHUB
        }
        val savedResult = saveOpportunity(
            platform = platform,
            title = entry.title,
            organizer = entry.organizer,
            kind = entry.category,
            deadline = "",
            eligibility = entry.eligibilitySummary,
            url = entry.url,
            notes = "",
            category = entry.category,
            verificationStatus = "VERIFIED_OFFICIAL",
            costTerms = entry.costTerms,
            requiredDocs = entry.requiredDocs,
            applicationProcess = entry.applicationProcess,
            durationNote = entry.durationNote,
            renewalNote = entry.renewalNote,
        )
        return savedResult
    }

    suspend fun updateOpportunityTrackerStatus(id: String, status: String): Result<Unit> = runCatching {
        require(status in TRACKER_STATUSES) { "Invalid tracker status." }
        val current = opportunityDao.getById(id) ?: error("Opportunity not found.")
        opportunityDao.upsert(current.copy(trackerStatus = status, lastCheckedAtMs = System.currentTimeMillis()))
    }

    suspend fun updateOpportunityDetails(
        id: String,
        deadline: String,
        notes: String,
    ): Result<Unit> = runCatching {
        val current = opportunityDao.getById(id) ?: error("Opportunity not found.")
        val cleanDeadline = deadline.trim().take(20)
        val prevDeadline = if (current.deadline.isNotBlank() && current.deadline != cleanDeadline) {
            current.deadline
        } else {
            current.previousDeadline
        }
        opportunityDao.upsert(
            current.copy(
                deadline = cleanDeadline,
                previousDeadline = prevDeadline,
                notes = notes.trim().take(1000),
                lastCheckedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun toggleOpportunityChecklistItem(id: String, item: String): Result<Unit> = runCatching {
        val current = opportunityDao.getById(id) ?: error("Opportunity not found.")
        val done = current.completedChecklist.toMutableList()
        if (item in done) done.remove(item) else done.add(item)
        opportunityDao.upsert(
            current.copy(completedChecklistEncoded = LocalMilestoneEntity.encodeList(done))
        )
    }

    suspend fun saveOpportunityPitch(id: String, pitch: String): Result<Unit> = runCatching {
        val current = opportunityDao.getById(id) ?: error("Opportunity not found.")
        opportunityDao.upsert(current.copy(draftPitch = pitch.trim().take(3000)))
    }

    suspend fun deleteOpportunity(id: String): Result<Unit> = runCatching {
        opportunityDao.delete(id)
    }

    // ── Phase 3: Dev.to Articles & Drafts ────────────────────────────────────

    suspend fun saveDevToArticle(article: DevToArticle): Result<Unit> = runCatching {
        articleDao.upsert(
            LocalSavedArticleEntity(
                id = "devto_${article.externalId}",
                externalId = article.externalId,
                title = article.title.take(200),
                author = article.author.take(100),
                tagsEncoded = LocalMilestoneEntity.encodeList(article.tags.take(6)),
                url = article.url.take(300),
                readingTimeMin = article.readingTimeMin,
                publishedAt = article.publishedAt,
                isDraft = false,
                draftBody = "",
                requiresApproval = false,
                savedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun saveDevToDraft(
        title: String,
        tags: List<String>,
        body: String,
    ): Result<Unit> = runCatching {
        val cleanTitle = title.trim().take(180)
        require(cleanTitle.isNotEmpty()) { "Draft title cannot be empty." }
        articleDao.upsert(
            LocalSavedArticleEntity(
                id = "draft_${UUID.randomUUID()}",
                externalId = "",
                title = cleanTitle,
                author = "Draft (Local)",
                tagsEncoded = LocalMilestoneEntity.encodeList(tags.take(5)),
                url = "",
                readingTimeMin = ((body.split(Regex("\\s+")).size) / 200).coerceAtLeast(1),
                publishedAt = currentDateKey(),
                isDraft = true,
                draftBody = body.trim().take(8000),
                requiresApproval = true,
                savedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteSavedArticle(id: String): Result<Unit> = runCatching {
        articleDao.delete(id)
    }
}
