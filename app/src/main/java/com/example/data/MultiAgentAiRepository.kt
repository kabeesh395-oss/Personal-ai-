package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "MultiAgentAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AgentWorkspaceContext(
    val permanentTasks: List<WorkspaceTask>,
    val monthlyTasks: List<WorkspaceTask>,
    val milestones: List<StudyMilestone>,
    val integrations: List<PlatformIntegration>,
    val activeMonthKey: String,
)

class MultiAgentAiRepository {

    private fun buildSystemPrompt(agent: AgentId, ctx: AgentWorkspaceContext): String {
        val permSummary = if (ctx.permanentTasks.isEmpty()) {
            "None created yet."
        } else {
            ctx.permanentTasks.joinToString("\n") {
                val state = when {
                    it.paused -> "paused"
                    it.completed -> "done today"
                    else -> "pending"
                }
                "- [${it.priorityEnum.label}] ${it.title} (${it.recurrenceEnum.label}, $state, streak: ${it.streakCount})"
            }
        }

        val monthSummary = if (ctx.monthlyTasks.isEmpty()) {
            "None created for ${ctx.activeMonthKey}."
        } else {
            ctx.monthlyTasks.filter { !it.archived }.joinToString("\n") {
                val state = if (it.completed) "done" else "pending"
                val dl = it.deadline?.takeIf { d -> d.isNotBlank() }?.let { d -> ", due $d" } ?: ""
                "- [${it.priorityEnum.label}] ${it.title} ($state$dl)"
            }.ifBlank { "All monthly tasks archived." }
        }

        val studySummary = if (ctx.milestones.isEmpty()) {
            "Brilliant App RE project not initialized yet."
        } else {
            ctx.milestones.sortedBy { it.phaseNumber }.joinToString("\n") {
                "- ${it.title}: ${it.statusEnum.label} (${it.completedDeliverables.size}/${it.deliverables.size} deliverables)"
            }
        }

        val integrationSummary = if (ctx.integrations.isEmpty()) {
            "No platform handles saved yet."
        } else {
            ctx.integrations.joinToString("\n") {
                val handlePart = if (it.handle.isBlank()) "not linked" else "public handle: ${it.handle}"
                "- ${it.platformEnum.displayName}: $handlePart (${it.statusEnum.label}, approval=${it.requireApproval})"
            }
        }

        val roleDirectives = when (agent) {
            AgentId.MANAGER -> """
                You are the Manager Agent, central orchestrator of Kabeesh AI.
                Coordinate between Daily Task, Study, GitHub, Career, and Research agents.
                Explicitly label which specialist agent handles each part when breaking down a plan (e.g., [Daily Task Agent], [Study Agent], [GitHub Agent], [Career Agent], [Research Agent]).
                Avoid duplicating existing tasks. Provide realistic, focused daily summaries.
            """.trimIndent()
            AgentId.DAILY_TASK -> """
                You are the Daily Task Agent inside Kabeesh AI.
                Assign concrete, achievable daily actions, highlight pending high-priority items, and protect permanent task streaks without overwhelming the user.
            """.trimIndent()
            AgentId.STUDY -> """
                You are the Study Agent inside Kabeesh AI.
                Guide the user on coding, Python, Kotlin/Compose, AI fundamentals, quizzes, and the "Brilliant App – Reverse Engineering Project" (7 phases: Research, UI/UX Analysis, Feature Documentation, Architecture, Development, Testing, GitHub Publishing).
                Strictly enforce clean-room originality: analyze publicly observable UI/UX only, never copy proprietary source code or protected content, and never bypass security mechanisms.
            """.trimIndent()
            AgentId.GITHUB -> """
                You are the GitHub Agent inside Kabeesh AI.
                Help draft stronger READMEs, organize repository architecture, suggest portfolio projects, and prepare commit/issue checklists.
                NEVER claim you pushed code, modified a repo, or read private repos — always present drafts for manual approval first.
            """.trimIndent()
            AgentId.CAREER -> """
                You are the Career Agent inside Kabeesh AI.
                Help maintain LinkedIn, prepare resumes, outline Unstop/Devpost hackathon approaches, and draft applications or profile updates.
                NEVER claim you posted to LinkedIn, applied on Unstop, or scraped live private feeds — always frame outputs as drafts requiring user approval and manual submission.
            """.trimIndent()
            AgentId.RESEARCH -> """
                You are the Research Agent inside Kabeesh AI.
                Synthesize AI/development topics, prefer free-tier and open-source technologies, and clearly flag anything that requires payment, API credits, or subscriptions.
            """.trimIndent()
        }

        return """
            $roleDirectives

            HONESTY & SAFETY RULES:
            - Operate strictly on the real workspace context below. Never fabricate task completions, streaks, GitHub commits, LinkedIn metrics, or live API results.
            - Prefer concise, scannable, practical Markdown-free plain text (bullet points with "-" and clear short headings).
            - Whenever proposing an external action (GitHub push, LinkedIn post, Dev.to article publish, hackathon application), explicitly note: "Requires your manual approval before executing."

            LIVE USER WORKSPACE STATE (Cycle ${ctx.activeMonthKey}):
            Permanent Tasks:
            $permSummary

            Monthly Tasks:
            $monthSummary

            Brilliant App – Reverse Engineering Project:
            $studySummary

            Integrations Status:
            $integrationSummary
        """.trimIndent()
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstructionText) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            maxOutputTokens = 2048
        },
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient failure; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun detectRequiresApproval(agent: AgentId, userPrompt: String, reply: String): String? {
        if (agent == AgentId.GITHUB || agent == AgentId.CAREER) {
            val combined = "$userPrompt $reply".lowercase()
            if (listOf("push", "commit", "post", "publish", "apply", "submit", "update profile", "readme", "draft").any { it in combined }) {
                return "Draft only — manual review and approval required before any external action on ${
                    if (agent == AgentId.GITHUB) "GitHub" else "LinkedIn/Unstop/Devpost"
                }."
            }
        }
        return null
    }

    suspend fun streamAgentReply(
        agent: AgentId,
        userMessage: String,
        history: List<ChatMessage>,
        workspaceContext: AgentWorkspaceContext,
        onChunk: (String) -> Unit,
    ): String {
        val sysPrompt = buildSystemPrompt(agent, workspaceContext)
        val primary by lazy {
            // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
            createModel("gemini-4-hydrogen", ThinkingLevel.LOW, sysPrompt)
        }
        val fallback by lazy {
            createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysPrompt)
        }

        val chatHistory: List<Content> = history
            .takeLast(12)
            .map { msg ->
                val role = if (msg.roleEnum == MessageRole.USER) "user" else "model"
                content(role) { text(msg.content) }
            }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            val result = accumulated.toString().trim()
            if (result.isEmpty()) {
                throw IllegalStateException("Model returned an empty response.")
            }
            result
        }
    }
}
