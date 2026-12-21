package com.example.data

import com.example.local.LocalAgentMemoryPermissionEntity
import com.example.local.LocalMonitoredRepoEntity
import com.example.local.LocalPersonalMemoryEntity
import com.example.local.LocalStudyMistakeEntity
import org.json.JSONArray
import org.json.JSONObject

enum class MemoryCategory(
    val displayName: String,
    val shortLabel: String,
    val description: String,
) {
    PREFERENCES("Personal Preferences", "Prefs", "Communication style, schedule, and UI/workflow habits"),
    LEARNING_GOALS("Learning Goals", "Learning", "Target courses, mastery goals, and study deadlines"),
    TECHNICAL_SKILLS("Technical Skills", "Skills", "Languages, frameworks, and tools you know or practice"),
    ACTIVE_PROJECTS("Active Projects", "Projects", "Current apps, repos, hackathons, and deliverables"),
    CAREER_GOALS("Career Goals", "Career", "Internships, roles, competitions, and portfolio targets"),
    STUDY_PROGRESS("Study Progress", "Study", "Milestones, mastered concepts, and topics needing review"),
    TASK_PREFERENCES("Task Preferences", "Tasks", "Recurring cadence, focus blocks, and priority rules"),
    DECISIONS("Important Decisions", "Decisions", "Architecture choices, trade-offs, and confirmed commitments"),
    AGENT_INTERACTIONS("Agent Interaction History", "Agents", "Key takeaways from previous multi-agent collaborations");

    companion object {
        fun fromRaw(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name == raw } ?: PREFERENCES
    }
}

enum class MemoryConfidence(val label: String) {
    CONFIRMED("Confirmed"),
    ASSUMPTION("Assumption");

    companion object {
        fun fromRaw(raw: String?): MemoryConfidence =
            entries.firstOrNull { it.name == raw } ?: CONFIRMED
    }
}

sealed interface SecretScanResult {
    data object Safe : SecretScanResult
    data class Warning(val reason: String) : SecretScanResult
    data class Blocked(val reason: String) : SecretScanResult
}

/**
 * Blocks accidental storage of passwords, API keys, OAuth tokens, JWTs, or private keys
 * inside long-term AI memory so credentials never leak into prompts, cloud sync, or exports.
 *
 * Honest security note: Pattern-based detection catches common formats, not every
 * arbitrary or obfuscated secret. Never paste sensitive credentials into notes.
 */
object MemorySecretGuard {
    private val HARD_BLOCK_PATTERNS: List<Pair<Regex, String>> = listOf(
        Regex("-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----") to "Private key block detected.",
        Regex("\\bAIza[0-9A-Za-z\\-_]{20,}\\b") to "Google API key pattern detected.",
        Regex("\\bsk-[A-Za-z0-9\\-_]{16,}\\b") to "API secret key pattern detected.",
        Regex("\\bAKIA[0-9A-Z]{16}\\b") to "Cloud access key ID pattern detected.",
        Regex("\\b(ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{20,}\\b") to "GitHub token pattern detected.",
        Regex("\\bgithub_pat_[A-Za-z0-9_]{20,}\\b") to "GitHub fine-grained token detected.",
        Regex("\\bglpat-[A-Za-z0-9\\-_]{16,}\\b") to "GitLab token pattern detected.",
        Regex("\\bxox[baprs]-[A-Za-z0-9\\-]{16,}\\b") to "Workspace bot/API token detected.",
        Regex("\\bBearer\\s+[A-Za-z0-9\\-_.]{20,}\\b") to "Bearer token detected.",
        Regex("\\beyJ[A-Za-z0-9_\\-]{10,}\\.eyJ[A-Za-z0-9_\\-]{10,}\\.[A-Za-z0-9_\\-]{10,}\\b") to "JWT bearer token detected.",
        Regex("(?i)\\b(password|passwd|pwd|api[ _-]?key|access[ _-]?token|auth[ _-]?token|refresh[ _-]?token|client[ _-]?secret|private[ _-]?key)\\s*[:=]\\s*\\S+") to "Credential/token assignment detected.",
    )

    private val WARNING_PATTERNS: List<Pair<Regex, String>> = listOf(
        Regex("(?i)\\b(secret|credential|otp|recovery code|seed phrase|mnemonic)\\b") to "Contains sensitive-sounding keywords. Double-check this is not a credential.",
        Regex("https://hooks\\.(slack|discord)\\.com/\\S+") to "Webhook URL detected. Treat webhook URLs as private secrets.",
        Regex("\\b[0-9a-fA-F]{40,64}\\b") to "Long hex string detected — verify it is not a personal token or key.",
        Regex("(?i)\\b(login|signin)\\s+with\\s+\\S+@\\S+") to "Possible account login details detected.",
    )

    /** Hard-block scan (backwards compatible). Returns Blocked only for high-confidence credentials. */
    fun scan(title: String, content: String, tagsCsv: String = ""): SecretScanResult {
        val combined = "$title\n$content\n$tagsCsv"
        for ((regex, reason) in HARD_BLOCK_PATTERNS) {
            if (regex.containsMatchIn(combined)) {
                return SecretScanResult.Blocked(
                    "$reason Passwords, API keys, and tokens are never allowed in AI memory."
                )
            }
        }
        return SecretScanResult.Safe
    }

    /** Full scan returning Blocked for credentials, Warning for suspicious text, or Safe. */
    fun scanWithWarnings(title: String, content: String, tagsCsv: String = ""): SecretScanResult {
        val hard = scan(title, content, tagsCsv)
        if (hard is SecretScanResult.Blocked) return hard
        val combined = "$title\n$content\n$tagsCsv"
        for ((regex, reason) in WARNING_PATTERNS) {
            if (regex.containsMatchIn(combined)) {
                return SecretScanResult.Warning(
                    "$reason Pattern checks cannot guarantee 100% secret detection."
                )
            }
        }
        return SecretScanResult.Safe
    }

    /** Deterministic SHA-256 content fingerprint used for cloud deduplication. */
    fun contentHash(category: String, title: String, content: String, tagsCsv: String = ""): String {
        val normalized = "${category.trim()}|${title.trim().lowercase()}|${content.trim()}|${tagsCsv.trim().lowercase()}"
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Default least-privilege shared memory boundaries per specialist agent.
 */
object DefaultAgentMemoryPermissions {
    fun defaultFor(agent: AgentId): LocalAgentMemoryPermissionEntity = when (agent) {
        AgentId.MANAGER -> LocalAgentMemoryPermissionEntity(
            agentId = agent.name,
            canReadMemory = true,
            allowedCategoriesCsv = MemoryCategory.entries.joinToString(",") { it.name },
            canReadChatHistory = true,
            canReadStudyWeakness = true,
            canReadProjects = true,
        )
        AgentId.DAILY_TASK -> LocalAgentMemoryPermissionEntity(
            agentId = agent.name,
            canReadMemory = true,
            allowedCategoriesCsv = listOf(
                MemoryCategory.TASK_PREFERENCES,
                MemoryCategory.PREFERENCES,
                MemoryCategory.DECISIONS,
                MemoryCategory.ACTIVE_PROJECTS,
            ).joinToString(",") { it.name },
            canReadChatHistory = true,
            canReadStudyWeakness = false,
            canReadProjects = true,
        )
        AgentId.STUDY -> LocalAgentMemoryPermissionEntity(
            agentId = agent.name,
            canReadMemory = true,
            allowedCategoriesCsv = listOf(
                MemoryCategory.LEARNING_GOALS,
                MemoryCategory.STUDY_PROGRESS,
                MemoryCategory.TECHNICAL_SKILLS,
                MemoryCategory.PREFERENCES,
            ).joinToString(",") { it.name },
            canReadChatHistory = true,
            canReadStudyWeakness = true,
            canReadProjects = false,
        )
        AgentId.GITHUB -> LocalAgentMemoryPermissionEntity(
            agentId = agent.name,
            canReadMemory = true,
            allowedCategoriesCsv = listOf(
                MemoryCategory.ACTIVE_PROJECTS,
                MemoryCategory.TECHNICAL_SKILLS,
                MemoryCategory.DECISIONS,
            ).joinToString(",") { it.name },
            canReadChatHistory = false,
            canReadStudyWeakness = false,
            canReadProjects = true,
        )
        AgentId.CAREER -> LocalAgentMemoryPermissionEntity(
            agentId = agent.name,
            canReadMemory = true,
            allowedCategoriesCsv = listOf(
                MemoryCategory.CAREER_GOALS,
                MemoryCategory.TECHNICAL_SKILLS,
                MemoryCategory.ACTIVE_PROJECTS,
                MemoryCategory.DECISIONS,
            ).joinToString(",") { it.name },
            canReadChatHistory = false,
            canReadStudyWeakness = false,
            canReadProjects = true,
        )
        AgentId.RESEARCH -> LocalAgentMemoryPermissionEntity(
            agentId = agent.name,
            canReadMemory = true,
            allowedCategoriesCsv = listOf(
                MemoryCategory.PREFERENCES,
                MemoryCategory.LEARNING_GOALS,
                MemoryCategory.CAREER_GOALS,
                MemoryCategory.TECHNICAL_SKILLS,
            ).joinToString(",") { it.name },
            canReadChatHistory = false,
            canReadStudyWeakness = false,
            canReadProjects = false,
        )
    }

    fun allDefaults(): List<LocalAgentMemoryPermissionEntity> =
        AgentId.entries.map { defaultFor(it) }
}

data class RetrievedContextBundle(
    val memories: List<LocalPersonalMemoryEntity>,
    val pastSnippets: List<ChatMessage>,
    val relatedTasks: List<WorkspaceTask>,
    val weakTopics: List<LocalStudyMistakeEntity>,
    val selectedProjects: List<LocalMonitoredRepoEntity>,
    val formattedPromptBlock: String,
)

/**
 * Deterministic, permission-scoped context retrieval engine.
 * Never leaks categories or sources that an agent is not authorized to read,
 * and explicitly labels CONFIRMED facts vs ASSUMPTIONS.
 */
object MemoryContextRetriever {
    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "what", "how", "why",
        "can", "you", "your", "are", "was", "have", "has", "about", "into", "help",
        "give", "tell", "make", "need", "want", "please", "today", "just",
    )

    fun tokenize(text: String): Set<String> = text.lowercase()
        .split(Regex("[^a-z0-9+#]+"))
        .map { it.trim() }
        .filter { it.length >= 3 && it !in STOP_WORDS }
        .toSet()

    fun retrieve(
        agent: AgentId,
        query: String,
        memoryEnabled: Boolean,
        permission: LocalAgentMemoryPermissionEntity?,
        allMemories: List<LocalPersonalMemoryEntity>,
        allChatMessages: List<ChatMessage>,
        allTasks: List<WorkspaceTask>,
        unresolvedMistakes: List<LocalStudyMistakeEntity>,
        monitoredRepos: List<LocalMonitoredRepoEntity>,
        maxMemories: Int = 8,
        maxSnippets: Int = 4,
    ): RetrievedContextBundle {
        val perm = permission ?: DefaultAgentMemoryPermissions.defaultFor(agent)
        if (!memoryEnabled || !perm.canReadMemory) {
            return RetrievedContextBundle(
                memories = emptyList(),
                pastSnippets = emptyList(),
                relatedTasks = emptyList(),
                weakTopics = emptyList(),
                selectedProjects = emptyList(),
                formattedPromptBlock = "Personal long-term memory is disabled or not permitted for ${agent.displayName}.",
            )
        }

        val queryTokens = tokenize(query)
        val allowedCats = perm.allowedCategories

        // 1. Score & filter authorized long-term memories (never expose unauthorized categories)
        val scoredMemories = allMemories
            .filter { it.category in allowedCats }
            .map { mem ->
                val memTokens = tokenize("${mem.title} ${mem.content} ${mem.tagsCsv}")
                val overlap = queryTokens.count { it in memTokens }
                var score = overlap * 10
                if (mem.pinned) score += 15
                if (mem.category == MemoryCategory.DECISIONS.name) score += 6
                if (mem.confidence == MemoryConfidence.CONFIRMED.name) score += 4
                mem to score
            }
            .sortedWith(compareByDescending<Pair<LocalPersonalMemoryEntity, Int>> { it.second }.thenByDescending { it.first.updatedAtMs })
            .take(maxMemories)
            .map { it.first }

        // 2. Relevant past conversation snippets (if permitted)
        val relevantSnippets = if (perm.canReadChatHistory && queryTokens.isNotEmpty()) {
            allChatMessages
                .filter { it.content.length >= 16 }
                .map { msg ->
                    val tokens = tokenize(msg.content)
                    val overlap = queryTokens.count { it in tokens }
                    msg to overlap
                }
                .filter { it.second > 0 }
                .sortedByDescending { it.second }
                .take(maxSnippets)
                .map { it.first }
        } else {
            emptyList()
        }

        // 3. Related tasks & projects (if permitted)
        val relatedTasks = if (
            perm.canReadProjects ||
            MemoryCategory.TASK_PREFERENCES.name in allowedCats ||
            MemoryCategory.ACTIVE_PROJECTS.name in allowedCats
        ) {
            allTasks
                .filter { !it.archived && !it.completed }
                .map { task ->
                    val overlap = queryTokens.count { it in tokenize("${task.title} ${task.description.orEmpty()}") }
                    task to (overlap + if (task.priorityEnum == TaskPriority.HIGH) 1 else 0)
                }
                .sortedByDescending { it.second }
                .take(4)
                .map { it.first }
        } else {
            emptyList()
        }

        // 4. Study weak topics (only if permitted)
        val weakTopics = if (perm.canReadStudyWeakness) {
            unresolvedMistakes.filter { !it.resolved }.take(5)
        } else {
            emptyList()
        }

        // 5. Monitored projects (only if permitted)
        val projects = if (perm.canReadProjects) {
            monitoredRepos.take(4)
        } else {
            emptyList()
        }

        // Format transparent prompt section distinguishing CONFIRMED vs ASSUMPTION
        val sb = StringBuilder()
        sb.appendLine("AUTHORIZED PERSONAL MEMORY (${agent.displayName} scope: ${allowedCats.joinToString(", ") { MemoryCategory.fromRaw(it).shortLabel }}):")
        if (scoredMemories.isEmpty()) {
            sb.appendLine("- No saved personal memories in your permitted categories yet.")
        } else {
            scoredMemories.forEach { m ->
                val badge = if (m.confidence == MemoryConfidence.ASSUMPTION.name) "[ASSUMPTION]" else "[CONFIRMED]"
                val catLabel = MemoryCategory.fromRaw(m.category).shortLabel
                sb.appendLine("- $badge [$catLabel] ${m.title}: ${m.content}")
            }
        }
        if (relevantSnippets.isNotEmpty()) {
            sb.appendLine("\nRelevant Earlier Conversation Context:")
            relevantSnippets.forEach { s ->
                val role = if (s.roleEnum == MessageRole.USER) "User" else s.agentEnum.displayName
                sb.appendLine("- $role: ${s.content.replace("\n", " ").take(180)}")
            }
        }
        if (relatedTasks.isNotEmpty()) {
            sb.appendLine("\nRelated Active Tasks:")
            relatedTasks.forEach { t ->
                val due = t.deadline?.takeIf { it.isNotBlank() }?.let { " (due $it)" } ?: ""
                sb.appendLine("- [${t.priorityEnum.label}] ${t.title}$due")
            }
        }
        if (weakTopics.isNotEmpty()) {
            sb.appendLine("\nStudy Weak Topics / Recent Mistakes:")
            weakTopics.forEach { w ->
                sb.appendLine("- ${w.trackName} / ${w.stepTitle} (missed ${w.mistakeCount}x): ${w.wrongExplanation.take(140)}")
            }
        }
        if (projects.isNotEmpty()) {
            sb.appendLine("\nMonitored Projects (Public GitHub):")
            projects.forEach { p ->
                sb.appendLine("- ${p.repoFullName} (${p.language.ifBlank { "repo" }}, ${p.openIssuesCount} issues, ${p.openPrsCount} PRs)")
            }
        }
        return RetrievedContextBundle(
            memories = scoredMemories,
            pastSnippets = relevantSnippets,
            relatedTasks = relatedTasks,
            weakTopics = weakTopics,
            selectedProjects = projects,
            formattedPromptBlock = sb.toString().trim(),
        )
    }
}

/**
 * Generates a portable, secret-free JSON export of personal memories and agent permissions.
 */
object MemoryExporter {
    fun toJson(
        memories: List<LocalPersonalMemoryEntity>,
        permissions: List<LocalAgentMemoryPermissionEntity>,
        mistakes: List<LocalStudyMistakeEntity>,
        exportedAtDate: String,
    ): String {
        val root = JSONObject()
        root.put("app", "Kabeesh AI Workspace")
        root.put("schemaVersion", 4)
        root.put("exportedDate", exportedAtDate)
        root.put("note", "Contains user-managed local memory records only. Zero passwords, API keys, or tokens.")

        val memArr = JSONArray()
        memories.forEach { m ->
            memArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("category", m.category)
                    put("title", m.title)
                    put("content", m.content)
                    put("confidence", m.confidence)
                    put("source", m.source)
                    put("tags", m.tagsCsv)
                    put("pinned", m.pinned)
                    put("updatedAtMs", m.updatedAtMs)
                }
            )
        }
        root.put("memories", memArr)

        val permArr = JSONArray()
        permissions.forEach { p ->
            permArr.put(
                JSONObject().apply {
                    put("agentId", p.agentId)
                    put("canReadMemory", p.canReadMemory)
                    put("allowedCategories", p.allowedCategoriesCsv)
                    put("canReadChatHistory", p.canReadChatHistory)
                    put("canReadStudyWeakness", p.canReadStudyWeakness)
                    put("canReadProjects", p.canReadProjects)
                }
            )
        }
        root.put("agentMemoryPermissions", permArr)

        val mistakeArr = JSONArray()
        mistakes.forEach { mk ->
            mistakeArr.put(
                JSONObject().apply {
                    put("trackName", mk.trackName)
                    put("lessonId", mk.lessonId)
                    put("stepTitle", mk.stepTitle)
                    put("mistakeCount", mk.mistakeCount)
                    put("resolved", mk.resolved)
                }
            )
        }
        root.put("studyWeakTopics", mistakeArr)

        return root.toString(2)
    }
}
