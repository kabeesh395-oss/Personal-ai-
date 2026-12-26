package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

/**
 * Bounded, loop-safe Multi-Agent Orchestrator for Phase 4.
 * Plans up to 4 specialist subtasks (max depth = 1, zero infinite recursion),
 * runs independent subtasks in parallel and dependent subtasks sequentially with
 * result sharing, retries transient failures once, and logs real status transitions.
 */
data class DelegationSubtask(
    val agent: AgentId,
    val instruction: String,
    val dependsOnPrevious: Boolean = false,
)

data class DelegationPlan(
    val mode: String, // DIRECT | DELEGATE | CLARIFY
    val clarificationQuestion: String = "",
    val executionMode: String = "PARALLEL", // PARALLEL | SEQUENTIAL
    val subtasks: List<DelegationSubtask> = emptyList(),
)

data class SubtaskExecutionResult(
    val agent: AgentId,
    val instruction: String,
    val succeeded: Boolean,
    val output: String,
    val error: String? = null,
    val requiresApproval: Boolean = false,
)

data class OrchestrationReport(
    val plan: DelegationPlan,
    val subtaskResults: List<SubtaskExecutionResult>,
    val finalReply: String,
    val requiresApproval: Boolean,
    val approvalNote: String?,
)

class MultiAgentOrchestrator(
    private val aiRepository: MultiAgentAiRepository = MultiAgentAiRepository(),
) {
    companion object {
        const val MAX_SUBTASKS = 4
        const val MAX_PLAN_TIMEOUT_MS = 20_000L
        const val MAX_RETRY_ATTEMPTS = 1
    }

    private val planSchema = Schema.obj(
        properties = mapOf(
            "mode" to Schema.string(description = "One of DIRECT, DELEGATE, CLARIFY"),
            "clarificationQuestion" to Schema.string(description = "Short question when mode is CLARIFY, else empty string"),
            "executionMode" to Schema.string(description = "PARALLEL or SEQUENTIAL"),
            "subtasks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "agent" to Schema.string(description = "One of DAILY_TASK, STUDY, GITHUB, CAREER, RESEARCH"),
                        "instruction" to Schema.string(description = "Specific task for that specialist agent"),
                        "dependsOnPrevious" to Schema.boolean(description = "True if this task needs previous subtask output"),
                    ),
                ),
                description = "Up to 4 specialist subtasks when mode is DELEGATE",
            ),
        ),
    )

    suspend fun planDelegation(
        userRequest: String,
        modelProfile: AiModelProfile,
        enabledAgents: Set<AgentId>,
    ): DelegationPlan {
        if (!modelProfile.allowsCloudAi) {
            throw IllegalStateException("Cloud AI is disabled in Settings (Local-Only mode).")
        }
        val specialistNames = enabledAgents
            .filter { it != AgentId.MANAGER }
            .joinToString(", ") { it.name }
            .ifBlank { "NONE" }

        val modelName = if (modelProfile == AiModelProfile.FLASH_LITE) "gemini-3.5-flash-lite" else "gemini-4-hydrogen"
        val level = if (modelProfile == AiModelProfile.FLASH_LITE) ThinkingLevel.MINIMAL else ThinkingLevel.LOW

        val model = Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    """
                    You are the routing planner for Personal AI's Manager Agent.
                    Decide whether the user's request should be answered:
                    - DIRECT (simple question, greeting, single focus)
                    - DELEGATE (multi-domain request benefiting from 2-4 specialist agents)
                    - CLARIFY (genuinely ambiguous request missing critical info)
                    Available enabled specialist agents: $specialistNames.
                    Never invent agents outside that list. Never schedule more than $MAX_SUBTASKS subtasks.
                    """.trimIndent()
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = planSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
        )

        val raw = withTimeout(MAX_PLAN_TIMEOUT_MS) {
            val sb = StringBuilder()
            model.generateContentStream(userRequest).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString().trim()
        }

        return parsePlanSafely(raw, enabledAgents)
    }

    /** Exposed for deterministic unit testing without network. */
    fun parsePlanSafely(jsonText: String, enabledAgents: Set<AgentId>): DelegationPlan {
        return try {
            val obj = JSONObject(jsonText)
            val mode = obj.optString("mode", "DIRECT").uppercase()
                .takeIf { it in setOf("DIRECT", "DELEGATE", "CLARIFY") } ?: "DIRECT"
            val clarification = obj.optString("clarificationQuestion", "").trim()
            val execMode = obj.optString("executionMode", "PARALLEL").uppercase()
                .takeIf { it in setOf("PARALLEL", "SEQUENTIAL") } ?: "PARALLEL"

            val arr = obj.optJSONArray("subtasks")
            val subtasks = mutableListOf<DelegationSubtask>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    if (subtasks.size >= MAX_SUBTASKS) break
                    val item = arr.optJSONObject(i) ?: continue
                    val rawAgent = item.optString("agent", "").uppercase()
                    val agent = AgentId.entries.firstOrNull { it.name == rawAgent && it != AgentId.MANAGER } ?: continue
                    if (agent !in enabledAgents) continue
                    val instruction = item.optString("instruction", "").trim()
                    if (instruction.isEmpty()) continue
                    subtasks.add(
                        DelegationSubtask(
                            agent = agent,
                            instruction = instruction.take(500),
                            dependsOnPrevious = item.optBoolean("dependsOnPrevious", false),
                        )
                    )
                }
            }

            if (mode == "DELEGATE" && subtasks.isEmpty()) {
                DelegationPlan(mode = "DIRECT")
            } else {
                DelegationPlan(
                    mode = mode,
                    clarificationQuestion = clarification,
                    executionMode = execMode,
                    subtasks = subtasks.take(MAX_SUBTASKS),
                )
            }
        } catch (_: Exception) {
            DelegationPlan(mode = "DIRECT")
        }
    }

    suspend fun executeOrchestration(
        userRequest: String,
        history: List<ChatMessage>,
        workspaceContext: AgentWorkspaceContext,
        modelProfile: AiModelProfile,
        enabledAgents: Set<AgentId>,
        onProgressStatus: (String) -> Unit,
        onSubtaskStart: suspend (AgentId, String) -> String?,
        onSubtaskFinish: suspend (String?, AgentId, Boolean, String, String?, Boolean) -> Unit,
    ): OrchestrationReport {
        if (!modelProfile.allowsCloudAi) {
            throw IllegalStateException("Cloud AI is disabled in Settings (Local-Only mode).")
        }
        onProgressStatus("Manager Agent planning delegation…")
        val plan = runCatching {
            planDelegation(userRequest, modelProfile, enabledAgents)
        }.getOrElse { DelegationPlan(mode = "DIRECT") }

        if (plan.mode == "CLARIFY" && plan.clarificationQuestion.isNotBlank()) {
            return OrchestrationReport(
                plan = plan,
                subtaskResults = emptyList(),
                finalReply = "Before I coordinate the agents, please clarify:\n\n${plan.clarificationQuestion}",
                requiresApproval = false,
                approvalNote = null,
            )
        }

        if (plan.mode != "DELEGATE" || plan.subtasks.isEmpty()) {
            onProgressStatus("Manager Agent drafting response…")
            val reply = aiRepository.streamAgentReplyWithProfile(
                agent = AgentId.MANAGER,
                userMessage = userRequest,
                history = history,
                workspaceContext = workspaceContext,
                modelProfile = modelProfile,
                onChunk = { onProgressStatus(it) },
            )
            val approval = aiRepository.detectRequiresApproval(AgentId.MANAGER, userRequest, reply)
            return OrchestrationReport(
                plan = plan,
                subtaskResults = emptyList(),
                finalReply = reply,
                requiresApproval = approval != null,
                approvalNote = approval,
            )
        }

        // Partition strictly into independent parallel batch and dependent sequential batch (zero loops!)
        val hasDependency = plan.executionMode == "SEQUENTIAL" || plan.subtasks.any { it.dependsOnPrevious }
        val results = mutableListOf<SubtaskExecutionResult>()

        if (!hasDependency) {
            onProgressStatus("Running ${plan.subtasks.size} specialist agent(s) in parallel…")
            val parallelResults = coroutineScope {
                plan.subtasks.map { task ->
                    async {
                        runSingleSubtaskWithRetry(
                            task = task,
                            sharedContext = "",
                            workspaceContext = workspaceContext,
                            modelProfile = modelProfile,
                            onSubtaskStart = onSubtaskStart,
                            onSubtaskFinish = onSubtaskFinish,
                        )
                    }
                }.awaitAll()
            }
            results.addAll(parallelResults)
        } else {
            val accumulatedContext = StringBuilder()
            plan.subtasks.forEachIndexed { idx, task ->
                onProgressStatus("Step ${idx + 1}/${plan.subtasks.size}: ${task.agent.displayName} running…")
                val res = runSingleSubtaskWithRetry(
                    task = task,
                    sharedContext = accumulatedContext.toString(),
                    workspaceContext = workspaceContext,
                    modelProfile = modelProfile,
                    onSubtaskStart = onSubtaskStart,
                    onSubtaskFinish = onSubtaskFinish,
                )
                results.add(res)
                if (res.succeeded) {
                    accumulatedContext.append("[${task.agent.displayName} output]:\n${res.output.take(1200)}\n\n")
                }
            }
        }

        onProgressStatus("Manager Agent combining specialist results…")
        val combinedDigest = results.joinToString("\n\n") { res ->
            if (res.succeeded) {
                "### ${res.agent.displayName} (Completed)\n${res.output}"
            } else {
                "### ${res.agent.displayName} (Failed)\nError: ${res.error ?: "Unknown failure"}"
            }
        }
        val synthesisPrompt = """
            The user asked: "$userRequest"
            Below are the REAL outputs returned by the specialist agents (some may have failed — report failures honestly, never fabricate missing results):

            $combinedDigest

            Combine these into one crisp, actionable, clearly structured response for the user.
            Explicitly flag any external actions requiring manual user approval.
        """.trimIndent()

        val finalReply = aiRepository.streamAgentReplyWithProfile(
            agent = AgentId.MANAGER,
            userMessage = synthesisPrompt,
            history = history,
            workspaceContext = workspaceContext,
            modelProfile = modelProfile,
            onChunk = { onProgressStatus(it) },
        )

        val anyApproval = results.any { it.requiresApproval } ||
            aiRepository.detectRequiresApproval(AgentId.MANAGER, userRequest, finalReply) != null
        val approvalNote = if (anyApproval) {
            "One or more delegated steps draft external actions (GitHub / LinkedIn / Unstop / Devpost / Dev.to). Manual approval required before executing."
        } else {
            null
        }

        return OrchestrationReport(
            plan = plan,
            subtaskResults = results,
            finalReply = finalReply,
            requiresApproval = anyApproval,
            approvalNote = approvalNote,
        )
    }

    private suspend fun runSingleSubtaskWithRetry(
        task: DelegationSubtask,
        sharedContext: String,
        workspaceContext: AgentWorkspaceContext,
        modelProfile: AiModelProfile,
        onSubtaskStart: suspend (AgentId, String) -> String?,
        onSubtaskFinish: suspend (String?, AgentId, Boolean, String, String?, Boolean) -> Unit,
    ): SubtaskExecutionResult {
        val logId = onSubtaskStart(task.agent, task.instruction)
        val prompt = if (sharedContext.isNotBlank()) {
            "Task: ${task.instruction}\n\nPrior agent outputs you can build on:\n$sharedContext"
        } else {
            task.instruction
        }

        var lastError: String? = null
        for (attempt in 0..MAX_RETRY_ATTEMPTS) {
            try {
                val output = aiRepository.streamAgentReplyWithProfile(
                    agent = task.agent,
                    userMessage = prompt,
                    history = emptyList(),
                    workspaceContext = workspaceContext,
                    modelProfile = modelProfile,
                    onChunk = {},
                )
                val needsApproval = aiRepository.detectRequiresApproval(task.agent, task.instruction, output) != null
                onSubtaskFinish(logId, task.agent, true, output, null, needsApproval)
                return SubtaskExecutionResult(
                    agent = task.agent,
                    instruction = task.instruction,
                    succeeded = true,
                    output = output,
                    requiresApproval = needsApproval,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: "Agent call failed."
            }
        }
        onSubtaskFinish(logId, task.agent, false, "", lastError, false)
        return SubtaskExecutionResult(
            agent = task.agent,
            instruction = task.instruction,
            succeeded = false,
            output = "",
            error = lastError,
        )
    }
}
