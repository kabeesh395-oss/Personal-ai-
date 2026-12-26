package com.example.ai

import com.example.data.AgentId
import com.example.data.TaskPriority
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class PlanStepStatus(val label: String) {
    PENDING("Pending"),
    RUNNING("Running"),
    COMPLETED("Done"),
    FAILED("Failed"),
    SKIPPED("Skipped"),
    CANCELLED("Cancelled"),
}

data class PlanStep(
    val id: String,
    val title: String,
    val detail: String,
    val agent: AgentId,
    val priority: TaskPriority,
    val dependsOnStepIds: List<String> = emptyList(),
    val requiresApproval: Boolean = false,
    val status: PlanStepStatus = PlanStepStatus.PENDING,
    val resultSummary: String = "",
)

data class ExecutionPlan(
    val id: String,
    val goal: String,
    val intentLabel: String,
    val steps: List<PlanStep>,
    val status: String = "DRAFT", // DRAFT | RUNNING | COMPLETED | PARTIAL_FAILURE | CANCELLED
    val approvedByUser: Boolean = false,
    val requiresUserReviewBeforeRun: Boolean = true,
    val combinedSummary: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
) {
    val completedCount: Int get() = steps.count { it.status == PlanStepStatus.COMPLETED }
    val failedCount: Int get() = steps.count { it.status == PlanStepStatus.FAILED }
    val progressFraction: Float
        get() = if (steps.isEmpty()) 0f else completedCount.toFloat() / steps.size.toFloat()

    fun toJson(): String {
        val arr = JSONArray()
        steps.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("detail", s.detail)
                    put("agent", s.agent.name)
                    put("priority", s.priority.name)
                    put("dependsOn", JSONArray(s.dependsOnStepIds))
                    put("requiresApproval", s.requiresApproval)
                    put("status", s.status.name)
                    put("resultSummary", s.resultSummary)
                }
            )
        }
        return JSONObject().apply {
            put("id", id)
            put("goal", goal)
            put("intentLabel", intentLabel)
            put("status", status)
            put("approvedByUser", approvedByUser)
            put("requiresUserReviewBeforeRun", requiresUserReviewBeforeRun)
            put("combinedSummary", combinedSummary)
            put("createdAtMs", createdAtMs)
            put("steps", arr)
        }.toString()
    }

    companion object {
        fun fromJson(jsonStr: String): ExecutionPlan? = runCatching {
            val obj = JSONObject(jsonStr)
            val arr = obj.optJSONArray("steps") ?: JSONArray()
            val steps = (0 until arr.length()).map { i ->
                val item = arr.getJSONObject(i)
                val depsArr = item.optJSONArray("dependsOn") ?: JSONArray()
                val deps = (0 until depsArr.length()).map { depsArr.getString(it) }
                PlanStep(
                    id = item.getString("id"),
                    title = item.getString("title"),
                    detail = item.optString("detail", ""),
                    agent = AgentId.entries.firstOrNull { it.name == item.optString("agent") } ?: AgentId.MANAGER,
                    priority = TaskPriority.entries.firstOrNull { it.name == item.optString("priority") } ?: TaskPriority.MEDIUM,
                    dependsOnStepIds = deps,
                    requiresApproval = item.optBoolean("requiresApproval", false),
                    status = PlanStepStatus.entries.firstOrNull { it.name == item.optString("status") } ?: PlanStepStatus.PENDING,
                    resultSummary = item.optString("resultSummary", ""),
                )
            }
            ExecutionPlan(
                id = obj.getString("id"),
                goal = obj.getString("goal"),
                intentLabel = obj.optString("intentLabel", "Custom Goal"),
                steps = steps,
                status = obj.optString("status", "DRAFT"),
                approvedByUser = obj.optBoolean("approvedByUser", false),
                requiresUserReviewBeforeRun = obj.optBoolean("requiresUserReviewBeforeRun", true),
                combinedSummary = obj.optString("combinedSummary", ""),
                createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
            )
        }.getOrNull()
    }
}

data class NaturalLanguageIntent(
    val label: String,
    val primaryAgent: AgentId,
    val collaborators: List<AgentId>,
    val isMultiStepPlan: Boolean,
    val safetyNote: String? = null,
)

/**
 * Deterministic natural-language command router + multi-agent collaborative planning engine.
 * Handles English & common Tamil/Tanglish keywords safely without executing dangerous commands.
 */
object NaturalLanguageRouter {

    private val DANGEROUS_COMMAND_PATTERNS = listOf(
        "rm -rf", "format ", "drop table", "delete all data", "wipe device",
        "force push", "git push --force", "reset --hard", "sudo ", "shell command",
    )

    fun detectDangerousCommand(prompt: String): String? {
        val lower = prompt.lowercase()
        val matched = DANGEROUS_COMMAND_PATTERNS.firstOrNull { it in lower }
        return matched?.let {
            "Blocked automatic execution: detected potentially destructive action (\"$it\"). Personal AI never runs destructive commands automatically."
        }
    }

    fun classifyIntent(prompt: String): NaturalLanguageIntent {
        val lower = prompt.lowercase()
        val danger = detectDangerousCommand(prompt)

        return when {
            // Complex multi-agent AI Hackathon preparation workflow
            ("hackathon" in lower || "competition" in lower && "prepare" in lower) ->
                NaturalLanguageIntent(
                    label = "AI Hackathon Preparation",
                    primaryAgent = AgentId.MANAGER,
                    collaborators = listOf(AgentId.RESEARCH, AgentId.CAREER, AgentId.STUDY, AgentId.DAILY_TASK, AgentId.MANAGER),
                    isMultiStepPlan = true,
                    safetyNote = danger ?: "External applications require your manual review before submitting.",
                )

            // Weekly learning report
            ("weekly" in lower && ("report" in lower || "learning" in lower || "summary" in lower)) ->
                NaturalLanguageIntent(
                    label = "Weekly Learning Report",
                    primaryAgent = AgentId.MANAGER,
                    collaborators = listOf(AgentId.STUDY, AgentId.DAILY_TASK, AgentId.GITHUB, AgentId.MANAGER),
                    isMultiStepPlan = true,
                    safetyNote = danger,
                )

            // Study planning / Tamil study keywords
            ("plan" in lower && "study" in lower) || "படிப்பு" in lower || "padippu" in lower || "quiz" in lower || "explain" in lower ->
                NaturalLanguageIntent(
                    label = "Study Plan & Practice",
                    primaryAgent = AgentId.STUDY,
                    collaborators = listOf(AgentId.STUDY, AgentId.DAILY_TASK),
                    isMultiStepPlan = "plan" in lower || "schedule" in lower,
                    safetyNote = danger,
                )

            // Free AI competitions / opportunities
            ("competition" in lower || "opportunity" in lower || "internship" in lower || "scholarship" in lower) ->
                NaturalLanguageIntent(
                    label = "Opportunity Discovery",
                    primaryAgent = AgentId.CAREER,
                    collaborators = listOf(AgentId.RESEARCH, AgentId.CAREER),
                    isMultiStepPlan = true,
                    safetyNote = danger,
                )

            // GitHub check / repo review
            ("github" in lower || "repo" in lower || "commit" in lower || "pull request" in lower || "readme" in lower) ->
                NaturalLanguageIntent(
                    label = "GitHub Repository Check",
                    primaryAgent = AgentId.GITHUB,
                    collaborators = listOf(AgentId.GITHUB),
                    isMultiStepPlan = false,
                    safetyNote = danger ?: "Read-only draft mode — manual approval required before any repo changes.",
                )

            // Pending tasks / daily schedule
            ("task" in lower || "pending" in lower || "todo" in lower || "வேலை" in lower || "streak" in lower) ->
                NaturalLanguageIntent(
                    label = "Pending Tasks Overview",
                    primaryAgent = AgentId.DAILY_TASK,
                    collaborators = listOf(AgentId.DAILY_TASK),
                    isMultiStepPlan = false,
                    safetyNote = danger,
                )

            // Research AI tools / news
            ("research" in lower || "ai tool" in lower || "trend" in lower || "free" in lower && "ai" in lower) ->
                NaturalLanguageIntent(
                    label = "AI Tools Research",
                    primaryAgent = AgentId.RESEARCH,
                    collaborators = listOf(AgentId.RESEARCH),
                    isMultiStepPlan = false,
                    safetyNote = danger,
                )

            else ->
                NaturalLanguageIntent(
                    label = "General Workspace Request",
                    primaryAgent = AgentId.MANAGER,
                    collaborators = listOf(AgentId.MANAGER),
                    isMultiStepPlan = lower.length > 80 && listOf("plan", "roadmap", "prepare", "build", "project").any { it in lower },
                    safetyNote = danger,
                )
        }
    }

    /**
     * Generates a structured, inspectable ExecutionPlan with explicit dependencies,
     * priorities, and approval gates before running multi-agent workflows.
     */
    fun buildExecutionPlan(goal: String): ExecutionPlan {
        val intent = classifyIntent(goal)
        val planId = "plan_${UUID.randomUUID().toString().take(10)}"

        val steps = when (intent.label) {
            "AI Hackathon Preparation" -> listOf(
                PlanStep(
                    id = "s1_research",
                    title = "Find matching free AI hackathons",
                    detail = "Research active public themes, tools, and official free-tier platforms relevant to: $goal",
                    agent = AgentId.RESEARCH,
                    priority = TaskPriority.HIGH,
                ),
                PlanStep(
                    id = "s2_career",
                    title = "Check eligibility & submission checklist",
                    detail = "Review student/team eligibility, deadline windows, and pitch deliverables from saved opportunities.",
                    agent = AgentId.CAREER,
                    priority = TaskPriority.HIGH,
                    dependsOnStepIds = listOf("s1_research"),
                    requiresApproval = true,
                ),
                PlanStep(
                    id = "s3_study",
                    title = "Identify required skills & weak topics",
                    detail = "Map hackathon tech stack against current Study progress and unresolved mistakes.",
                    agent = AgentId.STUDY,
                    priority = TaskPriority.MEDIUM,
                    dependsOnStepIds = listOf("s1_research"),
                ),
                PlanStep(
                    id = "s4_tasks",
                    title = "Create preparation schedule",
                    detail = "Draft daily focused milestones without duplicating existing permanent or monthly tasks.",
                    agent = AgentId.DAILY_TASK,
                    priority = TaskPriority.HIGH,
                    dependsOnStepIds = listOf("s2_career", "s3_study"),
                    requiresApproval = true,
                ),
                PlanStep(
                    id = "s5_manager",
                    title = "Combine unified hackathon plan",
                    detail = "Synthesize specialist results into one prioritized action plan with clear approval checkpoints.",
                    agent = AgentId.MANAGER,
                    priority = TaskPriority.HIGH,
                    dependsOnStepIds = listOf("s4_tasks"),
                ),
            )

            "Weekly Learning Report" -> listOf(
                PlanStep(
                    id = "s1_study",
                    title = "Analyze study XP, accuracy & weak topics",
                    detail = "Summarize real completed lessons, scores, and unresolved quiz mistakes.",
                    agent = AgentId.STUDY,
                    priority = TaskPriority.HIGH,
                ),
                PlanStep(
                    id = "s2_tasks",
                    title = "Review habit streaks & pending goals",
                    detail = "Check permanent streak consistency and monthly cycle completion.",
                    agent = AgentId.DAILY_TASK,
                    priority = TaskPriority.MEDIUM,
                ),
                PlanStep(
                    id = "s3_github",
                    title = "Summarize monitored repo activity",
                    detail = "Include real public repository counts, open issues, and PRs.",
                    agent = AgentId.GITHUB,
                    priority = TaskPriority.LOW,
                ),
                PlanStep(
                    id = "s4_manager",
                    title = "Compile weekly report & next-week focus",
                    detail = "Merge real stats into an honest weekly learning summary and 3 next actions.",
                    agent = AgentId.MANAGER,
                    priority = TaskPriority.HIGH,
                    dependsOnStepIds = listOf("s1_study", "s2_tasks", "s3_github"),
                ),
            )

            "Opportunity Discovery" -> listOf(
                PlanStep(
                    id = "s1_research",
                    title = "Research open programs & free AI perks",
                    detail = "Identify verifiable public AI competitions, student benefits, and official portals.",
                    agent = AgentId.RESEARCH,
                    priority = TaskPriority.HIGH,
                ),
                PlanStep(
                    id = "s2_career",
                    title = "Evaluate eligibility & next steps",
                    detail = "Compare options against workspace profile and prepare a manual application checklist.",
                    agent = AgentId.CAREER,
                    priority = TaskPriority.HIGH,
                    dependsOnStepIds = listOf("s1_research"),
                    requiresApproval = true,
                ),
            )

            else -> listOf(
                PlanStep(
                    id = "s1_primary",
                    title = "Analyze goal & workspace context",
                    detail = "Use authorized personal memory and real workspace data to scope: $goal",
                    agent = intent.primaryAgent,
                    priority = TaskPriority.HIGH,
                ),
                PlanStep(
                    id = "s2_action",
                    title = "Propose prioritized action steps",
                    detail = "Generate concrete, verifiable subtasks and flag any step needing approval.",
                    agent = AgentId.DAILY_TASK,
                    priority = TaskPriority.MEDIUM,
                    dependsOnStepIds = listOf("s1_primary"),
                ),
            )
        }

        return ExecutionPlan(
            id = planId,
            goal = goal.trim(),
            intentLabel = intent.label,
            steps = steps,
            status = "DRAFT",
            approvedByUser = false,
            requiresUserReviewBeforeRun = true,
        )
    }

    /**
     * Adjusts downstream steps honestly when a prerequisite step fails:
     * dependent PENDING steps are marked SKIPPED with an explanation instead of pretending they ran.
     */
    fun adjustPlanAfterFailure(plan: ExecutionPlan, failedStepId: String, reason: String): ExecutionPlan {
        val blockedIds = mutableSetOf(failedStepId)
        var changed = true
        while (changed) {
            changed = false
            plan.steps.forEach { step ->
                if (step.id !in blockedIds && step.dependsOnStepIds.any { it in blockedIds }) {
                    blockedIds.add(step.id)
                    changed = true
                }
            }
        }
        val updatedSteps = plan.steps.map { step ->
            when {
                step.id == failedStepId -> step.copy(
                    status = PlanStepStatus.FAILED,
                    resultSummary = reason,
                )
                step.id in blockedIds && step.status == PlanStepStatus.PENDING -> step.copy(
                    status = PlanStepStatus.SKIPPED,
                    resultSummary = "Skipped because prerequisite failed. Retry prerequisite or edit plan.",
                )
                else -> step
            }
        }
        return plan.copy(
            steps = updatedSteps,
            status = "PARTIAL_FAILURE",
        )
    }
}
