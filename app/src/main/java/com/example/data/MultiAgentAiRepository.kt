package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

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
    val studyProgressSummary: String = "No interactive lessons completed yet.",
    val githubUsername: String = "",
    val savedResearchCount: Int = 0,
    val personalizedMemoryContext: String = "",
)

data class GeneratedResearchBrief(
    val title: String,
    val summary: String,
    val keyConcepts: List<String>,
    val freeTools: List<String>,
    val projectIdeas: List<String>,
    val nextStep: String,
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
                You are the Manager Agent, central orchestrator of Personal AI.
                Coordinate between Daily Task, Study, GitHub, Career, and Research agents.
                Explicitly label which specialist agent handles each part when breaking down a plan (e.g., [Daily Task Agent], [Study Agent], [GitHub Agent], [Career Agent], [Research Agent]).
                Avoid duplicating existing tasks. Provide realistic, focused daily summaries.
            """.trimIndent()
            AgentId.DAILY_TASK -> """
                You are the Daily Task Agent inside Personal AI.
                Assign concrete, achievable daily actions, highlight pending high-priority items, and protect permanent task streaks without overwhelming the user.
            """.trimIndent()
            AgentId.STUDY -> """
                You are the Study Agent and Socratic AI Tutor inside Personal AI.
                Teach Mathematics, Python, DSA, AI & Machine Learning, Critical Thinking, and Systems Thinking using intuitive visual analogies, step-by-step reasoning, and active questions.
                Guide learners toward the answer with clear hints instead of jumping straight to spoilers unless they explicitly ask for the full solution.
            """.trimIndent()
            AgentId.GITHUB -> """
                You are the GitHub Agent inside Personal AI.
                Help draft stronger READMEs, organize repository architecture, suggest portfolio projects, and prepare commit/issue checklists.
                NEVER claim you pushed code, modified a repo, or read private repos — always present drafts for manual approval first.
            """.trimIndent()
            AgentId.CAREER -> """
                You are the Career Agent inside Personal AI.
                Help maintain LinkedIn, prepare resumes, outline Unstop/Devpost hackathon approaches, and draft applications or profile updates.
                NEVER claim you posted to LinkedIn, applied on Unstop, or scraped live private feeds — always frame outputs as drafts requiring user approval and manual submission.
            """.trimIndent()
            AgentId.RESEARCH -> """
                You are the Research Agent inside Personal AI.
                Synthesize AI/development topics, prefer free-tier and open-source technologies, and clearly flag anything that requires payment, API credits, or subscriptions.
            """.trimIndent()
        }

        return """
            $roleDirectives

            HONESTY & SAFETY RULES:
            - Operate strictly on the real workspace context below. Never fabricate task completions, streaks, GitHub commits, LinkedIn metrics, or live API results.
            - Use the Authorized Personal Memory section below to avoid re-asking for information the user already confirmed.
            - Treat [CONFIRMED] facts as established and [ASSUMPTION] entries as tentative — verify assumptions before acting on them.
            - Never store, repeat, or request passwords, API keys, or authentication tokens.
            - Prefer concise, scannable, plain text (bullet points with "-" and clear short headings).
            - Whenever proposing an external action (GitHub push, LinkedIn post, Dev.to article publish, hackathon application), explicitly note: "Requires your manual approval before executing."

            LIVE USER WORKSPACE STATE (Cycle ${ctx.activeMonthKey}):
            Permanent Tasks:
            $permSummary

            Monthly Tasks:
            $monthSummary

            Interactive Study Progress:
            ${ctx.studyProgressSummary}

            GitHub Username: ${ctx.githubUsername.ifBlank { "Not configured" }}
            Saved Research Briefs: ${ctx.savedResearchCount}

            Career Integrations Status:
            $integrationSummary
            ${if (ctx.personalizedMemoryContext.isNotBlank()) "\n${ctx.personalizedMemoryContext}" else ""}
        """.trimIndent()
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String,
        maxTokens: Int = 2048,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstructionText) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            maxOutputTokens = maxTokens
        },
    )

    private val researchSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short, clear title for the research brief"),
            "summary" to Schema.string(description = "Concise 2-3 sentence synthesis focused on practical understanding"),
            "keyConcepts" to Schema.array(
                items = Schema.string(),
                description = "4 to 6 essential concepts or takeaways",
            ),
            "freeTools" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 free or open-source tools/libraries/resources; note any free-tier limits honestly",
            ),
            "projectIdeas" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concrete hands-on portfolio project ideas",
            ),
            "nextStep" to Schema.string(description = "Single achievable next action the learner can do in 30 minutes"),
        ),
    )

    private fun researchConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = researchSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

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
                    if (agent == AgentId.GITHUB) "GitHub" else "LinkedIn/Unstop/Devpost/Dev.to"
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
    ): String = streamAgentReplyWithProfile(
        agent = agent,
        userMessage = userMessage,
        history = history,
        workspaceContext = workspaceContext,
        modelProfile = AiModelProfile.AUTO_FREE,
        onChunk = onChunk,
    )

    suspend fun streamAgentReplyWithProfile(
        agent: AgentId,
        userMessage: String,
        history: List<ChatMessage>,
        workspaceContext: AgentWorkspaceContext,
        modelProfile: AiModelProfile,
        onChunk: (String) -> Unit,
    ): String {
        if (!modelProfile.allowsCloudAi) {
            throw IllegalStateException("Cloud AI is disabled in Settings (Local-Only Privacy Mode).")
        }
        val sysPrompt = buildSystemPrompt(agent, workspaceContext)
        val chatHistory: List<Content> = history
            .takeLast(12)
            .map { msg ->
                val role = if (msg.roleEnum == MessageRole.USER) "user" else "model"
                content(role) { text(msg.content) }
            }

        return if (modelProfile == AiModelProfile.FLASH_LITE) {
            val lite = createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysPrompt)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = lite.startChat(history = chatHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                val result = accumulated.toString().trim()
                if (result.isEmpty()) throw IllegalStateException("Model returned an empty response.")
                result
            }
        } else {
            val primary by lazy {
                createModel("gemini-4-hydrogen", ThinkingLevel.LOW, sysPrompt)
            }
            val fallback by lazy {
                createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysPrompt)
            }
            runWithFallback(primary, fallback) { model ->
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

    /**
     * Socratic inline AI Tutor for interactive Study lessons.
     * Streams short, intuitive guidance grounded in the exact problem the learner is solving.
     */
    suspend fun streamTutorReply(
        courseTitle: String,
        lessonTitle: String,
        stepTitle: String,
        stepPrompt: String,
        userQuestion: String,
        lastFeedbackCorrect: Boolean?,
        onChunk: (String) -> Unit,
    ): String {
        val sysPrompt = """
            You are a friendly, brilliant Socratic personal AI tutor inside Personal AI Study.
            Guide learners with short visual intuition, clear reasoning steps, and encouraging hints.
            Do NOT bluntly spoil the final answer on quiz questions unless the learner explicitly says "show the answer".
            Keep answers crisp (3-6 short sentences or concise bullet points) in plain text without heavy Markdown.
            Current Course: $courseTitle
            Current Lesson: $lessonTitle
            Current Step: $stepTitle
            Problem Prompt: $stepPrompt
            Last attempt status: ${
            when (lastFeedbackCorrect) {
                true -> "Correct"
                false -> "Incorrect (needs gentle conceptual hint)"
                null -> "Not submitted yet"
            }
        }
        """.trimIndent()

        val primary by lazy {
            createModel("gemini-4-hydrogen", ThinkingLevel.LOW, sysPrompt, maxTokens = 1024)
        }
        val fallback by lazy {
            createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sysPrompt, maxTokens = 1024)
        }

        return runWithFallback(primary, fallback) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(userQuestion).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            val result = accumulated.toString().trim()
            if (result.isEmpty()) {
                throw IllegalStateException("AI Tutor returned an empty response.")
            }
            result
        }
    }

    /**
     * Generates a structured JSON research brief prioritizing free and open-source technologies.
     */
    suspend fun generateResearchBrief(
        topic: String,
        focusTag: String,
    ): GeneratedResearchBrief {
        val sysPrompt = """
            You are an expert Research Agent for a software engineering and AI learner.
            Prioritize free and open-source tools, libraries, and official docs.
            Never fabricate statistics or live benchmarks; clearly note free-tier limits or paid requirements if relevant.
        """.trimIndent()

        val primary by lazy {
            Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                systemInstruction = content { text(sysPrompt) },
                generationConfig = researchConfig(ThinkingLevel.LOW),
            )
        }
        val fallback by lazy {
            Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                systemInstruction = content { text(sysPrompt) },
                generationConfig = researchConfig(ThinkingLevel.MINIMAL),
            )
        }

        val prompt = "Create a concise, practical research brief on \"$topic\" (category: $focusTag) for a developer building real projects with free-first tools."
        val jsonText = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
        }
        if (jsonText.isEmpty()) {
            throw IllegalStateException("Research Agent returned an empty response.")
        }

        val obj = JSONObject(jsonText)
        fun readArray(key: String): List<String> {
            val arr = obj.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                arr.optString(i).takeIf { it.isNotBlank() }
            }
        }
        return GeneratedResearchBrief(
            title = obj.optString("title", topic),
            summary = obj.optString("summary", ""),
            keyConcepts = readArray("keyConcepts"),
            freeTools = readArray("freeTools"),
            projectIdeas = readArray("projectIdeas"),
            nextStep = obj.optString("nextStep", ""),
        )
    }
}
