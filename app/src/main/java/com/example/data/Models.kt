package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NavSection(val label: String, val shortLabel: String) {
    DASHBOARD("Dashboard", "Home"),
    STUDY("Study", "Study"),
    AGENTS("AI Agents", "Agents"),
    TASKS("Tasks", "Tasks"),
    GITHUB("GitHub", "GitHub"),
    INTEGRATIONS("Career Integrations", "Career"),
    CHAT("AI Chat", "Chat"),
    MEMORY("Memory", "Memory"),
    RESEARCH("Research", "Research"),
    ANALYTICS("Analytics", "Stats"),
    SETTINGS("Settings", "Settings"),
}

enum class AgentId(
    val displayName: String,
    val roleTitle: String,
    val shortDescription: String,
    val accentHex: Long,
    val starterPrompts: List<String>,
    val capabilities: List<String>,
    val requiresApprovalForExternal: Boolean,
) {
    MANAGER(
        displayName = "Manager Agent",
        roleTitle = "Central Orchestrator",
        shortDescription = "Coordinates all 5 specialist agents, prevents duplicate tasks, and builds your daily focus brief.",
        accentHex = 0xFF00E5FF,
        starterPrompts = listOf(
            "Give me today's prioritized plan based on my tasks.",
            "Coordinate Study and GitHub agents for my next milestone.",
            "Review my monthly cycle and suggest high-impact steps.",
        ),
        capabilities = listOf("Cross-agent routing", "Daily progress summary", "Duplicate check", "Goal alignment"),
        requiresApprovalForExternal = false,
    ),
    DAILY_TASK(
        displayName = "Daily Task Agent",
        roleTitle = "Habits & Execution",
        shortDescription = "Assigns achievable daily steps, guards your permanent streaks, and breaks down pending tasks.",
        accentHex = 0xFF3B82F6,
        starterPrompts = listOf(
            "Give me today's tasks.",
            "Break down my pending high-priority task into 15-min steps.",
            "Help me recover momentum on my paused habits.",
        ),
        capabilities = listOf("Daily task slicing", "Streak accountability", "Pending reminders", "Time-boxing"),
        requiresApprovalForExternal = false,
    ),
    STUDY(
        displayName = "Study Agent",
        roleTitle = "Interactive AI Tutor",
        shortDescription = "Acts as your Socratic tutor across Math, Python, DSA, AI/ML, Critical Thinking, and Systems Thinking.",
        accentHex = 0xFFA855F7,
        starterPrompts = listOf(
            "Explain gradient descent visually using a hill analogy.",
            "Quiz me on Python list comprehensions with step-by-step hints.",
            "Walk me through binary search time complexity interactively.",
        ),
        capabilities = listOf("Socratic hints", "Visual analogies", "Interactive quizzes", "Concept mastery"),
        requiresApprovalForExternal = false,
    ),
    GITHUB(
        displayName = "GitHub Agent",
        roleTitle = "Repos & Code Quality",
        shortDescription = "Drafts stronger README files, suggests portfolio projects, and prepares commit plans for your review.",
        accentHex = 0xFF10B981,
        starterPrompts = listOf(
            "Review my GitHub repository structure checklist.",
            "Draft a crisp README template for my learning app.",
            "Suggest 3 weekend AI portfolio projects.",
        ),
        capabilities = listOf("README drafting", "Project ideas", "PR/issue checklists", "Approval-gated prep"),
        requiresApprovalForExternal = true,
    ),
    CAREER(
        displayName = "Career Agent",
        roleTitle = "Profiles & Opportunities",
        shortDescription = "Drafts LinkedIn updates, prepares resumes, and plans Unstop/Devpost hackathon approaches for review.",
        accentHex = 0xFFF59E0B,
        starterPrompts = listOf(
            "Find hackathons on Unstop and give me a search strategy.",
            "Draft a concise LinkedIn project post for my review.",
            "Help me tailor my developer resume summary.",
        ),
        capabilities = listOf("LinkedIn post drafts", "Hackathon prep", "Resume bullets", "Application checklists"),
        requiresApprovalForExternal = true,
    ),
    RESEARCH(
        displayName = "Research Agent",
        roleTitle = "AI Trends & Synthesis",
        shortDescription = "Summarizes AI engineering concepts, evaluates free-tier tools, and curates structured study resources.",
        accentHex = 0xFFEC4899,
        starterPrompts = listOf(
            "Compare free-tier stacks for TypeScript + Postgres apps.",
            "Summarize key patterns behind multi-agent workflows.",
            "Find zero-cost resources to learn Kotlin & Compose.",
        ),
        capabilities = listOf("Zero-cost stack analysis", "AI trend briefs", "Topic synthesis", "Resource curation"),
        requiresApprovalForExternal = false,
    );

    companion object {
        fun fromRaw(raw: String?): AgentId =
            entries.firstOrNull { it.name == raw } ?: MANAGER
    }
}

enum class TaskCategory(val label: String) {
    PERMANENT("Permanent"),
    MONTHLY("Monthly");

    companion object {
        fun fromRaw(raw: String?): TaskCategory =
            entries.firstOrNull { it.name == raw } ?: PERMANENT
    }
}

enum class TaskRecurrence(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    CUSTOM("Custom"),
    NONE("One-time");

    companion object {
        fun fromRaw(raw: String?): TaskRecurrence =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

enum class TaskPriority(val label: String, val sortOrder: Int) {
    HIGH("High", 0),
    MEDIUM("Medium", 1),
    LOW("Low", 2);

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class MilestoneStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): MilestoneStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_STARTED
    }
}

enum class PlatformId(
    val displayName: String,
    val subtitle: String,
    val handlePlaceholder: String,
    val apiRequirementNote: String,
    val freeTierNote: String,
    val suggestedAgent: AgentId,
    val draftPrompt: String,
) {
    GITHUB(
        displayName = "GitHub",
        subtitle = "Repositories, READMEs, commits & issues",
        handlePlaceholder = "e.g. kabeesh-dev",
        apiRequirementNote = "Live repo mutations require GitHub OAuth / Personal Access Token via secure backend.",
        freeTierNote = "Free tier: public/private repos, REST API (5,000 req/hr auth).",
        suggestedAgent = AgentId.GITHUB,
        draftPrompt = "Draft a GitHub README checklist and commit plan for my Brilliant App original learning project (do not claim it is pushed).",
    ),
    LINKEDIN(
        displayName = "LinkedIn",
        subtitle = "Profile updates, project posts & networking",
        handlePlaceholder = "e.g. in/your-handle",
        apiRequirementNote = "Posting & profile edits require LinkedIn Marketing/Share OAuth 2.0 approval.",
        freeTierNote = "Free profile; automated posting requires approved OAuth app.",
        suggestedAgent = AgentId.CAREER,
        draftPrompt = "Draft a professional LinkedIn update about my current coding and study milestone for my manual review.",
    ),
    UNSTOP(
        displayName = "Unstop",
        subtitle = "Hackathons, competitions & internships",
        handlePlaceholder = "e.g. your-unstop-username",
        apiRequirementNote = "No public write API. Manual submission and official browsing required.",
        freeTierNote = "Free to browse and apply directly on unstop.com.",
        suggestedAgent = AgentId.CAREER,
        draftPrompt = "Create a focused Unstop hackathon search and application checklist tailored to student developers and AI projects.",
    ),
    DEVPOST(
        displayName = "Devpost",
        subtitle = "Global hackathons & project showcase",
        handlePlaceholder = "e.g. your-devpost-handle",
        apiRequirementNote = "No public OAuth submission API. Draft submissions here and publish manually.",
        freeTierNote = "Free account; showcase projects manually.",
        suggestedAgent = AgentId.CAREER,
        draftPrompt = "Draft a Devpost hackathon project pitch outline covering problem, original solution, stack, and demo flow.",
    ),
    DEV_TO(
        displayName = "Dev.to",
        subtitle = "Technical articles & build-in-public logs",
        handlePlaceholder = "e.g. @your-handle",
        apiRequirementNote = "Automated drafting requires Forem API key stored securely server-side; manual review always recommended.",
        freeTierNote = "Free Forem API for authenticated personal article drafts.",
        suggestedAgent = AgentId.RESEARCH,
        draftPrompt = "Draft an outline for a Dev.to article documenting what I learned studying interactive UX for my original learning app.",
    );

    companion object {
        fun fromRaw(raw: String?): PlatformId =
            entries.firstOrNull { it.name == raw } ?: GITHUB
    }
}

enum class IntegrationStatus(val label: String) {
    NOT_CONNECTED("Not connected"),
    PROFILE_LINKED_ONLY("Public handle saved"),
    OAUTH_REQUIRED("OAuth required");

    companion object {
        fun fromRaw(raw: String?): IntegrationStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_CONNECTED
    }
}

enum class MessageRole {
    USER,
    AGENT;

    companion object {
        fun fromRaw(raw: String?): MessageRole =
            entries.firstOrNull { it.name == raw } ?: USER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val activeMonthKey: String = currentMonthKey(),
    val approvalRequiredDefault: Boolean = true,
    val starterSeeded: Boolean = false,
    val memoryEnabled: Boolean = true,
    val preferredAiModel: String = AiModelProfile.AUTO_FREE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WorkspaceTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String? = null,
    val category: String = TaskCategory.PERMANENT.name,
    val recurrence: String = TaskRecurrence.DAILY.name,
    val customDays: String? = null,
    val priority: String = TaskPriority.MEDIUM.name,
    val completed: Boolean = false,
    val paused: Boolean = false,
    val archived: Boolean = false,
    val monthKey: String = "",
    val deadline: String? = null,
    val streakCount: Long = 0L,
    val bestStreak: Long = 0L,
    val lastCompletedDate: String? = null,
    val assignedAgent: String = AgentId.DAILY_TASK.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: TaskCategory get() = TaskCategory.fromRaw(category)
    val recurrenceEnum: TaskRecurrence get() = TaskRecurrence.fromRaw(recurrence)
    val priorityEnum: TaskPriority get() = TaskPriority.fromRaw(priority)
    val agentEnum: AgentId get() = AgentId.fromRaw(assignedAgent)
}

@Keep
@IgnoreExtraProperties
data class StudyMilestone(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = BRILLIANT_PROJECT_ID,
    val phaseNumber: Long = 1L,
    val title: String = "",
    val summary: String = "",
    val status: String = MilestoneStatus.NOT_STARTED.name,
    val notes: String = "",
    val deliverables: List<String> = emptyList(),
    val completedDeliverables: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: MilestoneStatus get() = MilestoneStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PlatformIntegration(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platform: String = PlatformId.GITHUB.name,
    val handle: String = "",
    val profileUrl: String? = null,
    val connectionStatus: String = IntegrationStatus.NOT_CONNECTED.name,
    val requireApproval: Boolean = true,
    val notes: String = "",
    val lastSyncedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val platformEnum: PlatformId get() = PlatformId.fromRaw(platform)
    val statusEnum: IntegrationStatus get() = IntegrationStatus.fromRaw(connectionStatus)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val agentId: String = AgentId.MANAGER.name,
    val role: String = MessageRole.USER.name,
    val content: String = "",
    val requiresApproval: Boolean = false,
    val approvalNote: String? = null,
    val threadId: String = "default",
    val attachmentLabel: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val agentEnum: AgentId get() = AgentId.fromRaw(agentId)
    val roleEnum: MessageRole get() = MessageRole.fromRaw(role)
}

enum class AiModelProfile(
    val displayName: String,
    val providerLabel: String,
    val detail: String,
    val allowsCloudAi: Boolean,
) {
    AUTO_FREE(
        displayName = "Gemini 4 Hydrogen (Auto Failover)",
        providerLabel = "Firebase AI Logic · Free Tier",
        detail = "Primary: gemini-4-hydrogen (LOW thinking). Auto-failover on timeout/quota to gemini-3.5-flash-lite (MINIMAL).",
        allowsCloudAi = true,
    ),
    FLASH_LITE(
        displayName = "Gemini 3.5 Flash-Lite (Fast)",
        providerLabel = "Firebase AI Logic · Free Tier",
        detail = "Low-latency gemini-3.5-flash-lite (MINIMAL thinking) for quick tasks and lighter free-tier usage.",
        allowsCloudAi = true,
    ),
    LOCAL_ONLY_OFF(
        displayName = "Cloud AI Disabled (Local-Only)",
        providerLabel = "On-Device Privacy Mode",
        detail = "Blocks all cloud AI calls. Local Room SQLite tasks, Study courses, and checklists keep working offline.",
        allowsCloudAi = false,
    );

    companion object {
        fun fromRaw(raw: String?): AiModelProfile =
            entries.firstOrNull { it.name == raw } ?: AUTO_FREE
    }
}

const val BRILLIANT_PROJECT_ID = "brilliant_re"

fun currentMonthKey(): String =
    SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

fun currentDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun nextMonthKey(monthKey: String): String {
    val parts = monthKey.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: return currentMonthKey()
    val month = parts.getOrNull(1)?.toIntOrNull() ?: return currentMonthKey()
    return if (month >= 12) {
        String.format(Locale.US, "%04d-%02d", year + 1, 1)
    } else {
        String.format(Locale.US, "%04d-%02d", year, month + 1)
    }
}

fun previousMonthKey(monthKey: String): String {
    val parts = monthKey.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: return currentMonthKey()
    val month = parts.getOrNull(1)?.toIntOrNull() ?: return currentMonthKey()
    return if (month <= 1) {
        String.format(Locale.US, "%04d-%02d", year - 1, 12)
    } else {
        String.format(Locale.US, "%04d-%02d", year, month - 1)
    }
}

object StarterTemplates {
    data class TaskSeed(
        val id: String,
        val title: String,
        val description: String,
        val category: TaskCategory,
        val recurrence: TaskRecurrence,
        val priority: TaskPriority,
        val agent: AgentId,
    )

    val permanentTasks = listOf(
        TaskSeed(
            id = "perm_daily_study",
            title = "Daily study for at least 30 minutes",
            description = "Deep focus block on CS fundamentals, math, or the Brilliant RE project.",
            category = TaskCategory.PERMANENT,
            recurrence = TaskRecurrence.DAILY,
            priority = TaskPriority.HIGH,
            agent = AgentId.STUDY,
        ),
        TaskSeed(
            id = "perm_coding_leetcode",
            title = "Practice coding and LeetCode",
            description = "Solve at least 1 problem and write down the time/space complexity.",
            category = TaskCategory.PERMANENT,
            recurrence = TaskRecurrence.DAILY,
            priority = TaskPriority.HIGH,
            agent = AgentId.DAILY_TASK,
        ),
        TaskSeed(
            id = "perm_github_profile",
            title = "Maintain GitHub profile",
            description = "Commit real progress, keep README files crisp, and organize open issues.",
            category = TaskCategory.PERMANENT,
            recurrence = TaskRecurrence.WEEKLY,
            priority = TaskPriority.MEDIUM,
            agent = AgentId.GITHUB,
        ),
        TaskSeed(
            id = "perm_ai_skills",
            title = "Improve AI and technical skills",
            description = "Read docs, test a small prototype, or study agent architecture patterns.",
            category = TaskCategory.PERMANENT,
            recurrence = TaskRecurrence.DAILY,
            priority = TaskPriority.MEDIUM,
            agent = AgentId.RESEARCH,
        ),
        TaskSeed(
            id = "perm_review_progress",
            title = "Review learning progress",
            description = "Summarize wins, blockers, and next week's study target.",
            category = TaskCategory.PERMANENT,
            recurrence = TaskRecurrence.WEEKLY,
            priority = TaskPriority.MEDIUM,
            agent = AgentId.MANAGER,
        ),
    )

    val monthlyTasks = listOf(
        TaskSeed(
            id = "month_hackathons",
            title = "Apply for hackathons",
            description = "Shortlist relevant student/AI hackathons on Unstop and Devpost.",
            category = TaskCategory.MONTHLY,
            recurrence = TaskRecurrence.NONE,
            priority = TaskPriority.HIGH,
            agent = AgentId.CAREER,
        ),
        TaskSeed(
            id = "month_portfolio_project",
            title = "Complete a portfolio project",
            description = "Ship one polished milestone with documentation and working demo.",
            category = TaskCategory.MONTHLY,
            recurrence = TaskRecurrence.NONE,
            priority = TaskPriority.HIGH,
            agent = AgentId.GITHUB,
        ),
        TaskSeed(
            id = "month_devto_article",
            title = "Publish a Dev.to article",
            description = "Write an original breakdown of what you built or learned this month.",
            category = TaskCategory.MONTHLY,
            recurrence = TaskRecurrence.NONE,
            priority = TaskPriority.MEDIUM,
            agent = AgentId.RESEARCH,
        ),
        TaskSeed(
            id = "month_update_linkedin",
            title = "Update LinkedIn",
            description = "Add recent project outcomes, skills, and verified milestones (review before posting).",
            category = TaskCategory.MONTHLY,
            recurrence = TaskRecurrence.NONE,
            priority = TaskPriority.MEDIUM,
            agent = AgentId.CAREER,
        ),
        TaskSeed(
            id = "month_explore_unstop",
            title = "Explore new opportunities on Unstop",
            description = "Review internships, fellowships, and coding challenges matching your skills.",
            category = TaskCategory.MONTHLY,
            recurrence = TaskRecurrence.NONE,
            priority = TaskPriority.LOW,
            agent = AgentId.CAREER,
        ),
    )

    data class MilestoneSeed(
        val id: String,
        val phaseNumber: Long,
        val title: String,
        val summary: String,
        val deliverables: List<String>,
    )

    val brilliantMilestones = listOf(
        MilestoneSeed(
            id = "brilliant_p1",
            phaseNumber = 1L,
            title = "Phase 1: Research",
            summary = "Study publicly observable learning philosophy, onboarding flow, and engagement loops.",
            deliverables = listOf(
                "Define target audience & learning goals",
                "Log publicly observable core user journeys",
                "Document ethical clean-room boundaries",
            ),
        ),
        MilestoneSeed(
            id = "brilliant_p2",
            phaseNumber = 2L,
            title = "Phase 2: UI/UX Analysis",
            summary = "Document publicly observable screens, navigation hierarchy, micro-feedback, and visual pacing.",
            deliverables = listOf(
                "Map screen-to-screen navigation graph",
                "Analyze interactive quiz feedback patterns",
                "Sketch original wireframes in your own style",
            ),
        ),
        MilestoneSeed(
            id = "brilliant_p3",
            phaseNumber = 3L,
            title = "Phase 3: Feature Documentation",
            summary = "Write clean specifications for your original interactive learning product.",
            deliverables = listOf(
                "List MVP interactive lesson types",
                "Document streak & mastery progress model",
                "Define accessibility and mobile usability rules",
            ),
        ),
        MilestoneSeed(
            id = "brilliant_p4",
            phaseNumber = 4L,
            title = "Phase 4: Architecture",
            summary = "Design an original modular codebase using free-first open-source technologies.",
            deliverables = listOf(
                "Choose frontend, backend & DB stack",
                "Design lesson & quiz data schema",
                "Plan state management and offline support",
            ),
        ),
        MilestoneSeed(
            id = "brilliant_p5",
            phaseNumber = 5L,
            title = "Phase 5: Development",
            summary = "Build the interactive learning experience using 100% original code and assets.",
            deliverables = listOf(
                "Implement home & course path screen",
                "Build interactive step-by-step lesson player",
                "Add original visual diagrams & feedback",
            ),
        ),
        MilestoneSeed(
            id = "brilliant_p6",
            phaseNumber = 6L,
            title = "Phase 6: Testing",
            summary = "Validate correctness, responsiveness, edge cases, and learner comprehension.",
            deliverables = listOf(
                "Add unit tests for scoring & state logic",
                "Test responsive phone & desktop layouts",
                "Fix accessibility & contrast issues",
            ),
        ),
        MilestoneSeed(
            id = "brilliant_p7",
            phaseNumber = 7L,
            title = "Phase 7: GitHub Publishing",
            summary = "Prepare clean documentation, screenshots, and publish with manual approval.",
            deliverables = listOf(
                "Write comprehensive original README",
                "Verify zero secrets or proprietary assets",
                "Review & push final build to GitHub",
            ),
        ),
    )
}
