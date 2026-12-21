package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgentId
import com.example.data.ChatMessage
import com.example.local.LocalAgentActivityEntity
import com.example.local.LocalAgentConfigEntity
import com.example.ui.components.AgentAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.components.agentColor
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentsScreen(
    messages: List<ChatMessage>,
    onLaunchAgentChat: (AgentId, String) -> Unit,
    agentConfigs: List<LocalAgentConfigEntity> = emptyList(),
    activityLog: List<LocalAgentActivityEntity> = emptyList(),
    isRunningAutomation: Boolean = false,
    onToggleEnabled: (AgentId, Boolean) -> Unit = { _, _ -> },
    onToggleApproval: (AgentId, Boolean) -> Unit = { _, _ -> },
    onChangeSchedule: (AgentId, String) -> Unit = { _, _ -> },
    onRunAgentNow: (AgentId) -> Unit = {},
    onRunScheduledCheck: () -> Unit = {},
    onApproveActivity: (String, Boolean) -> Unit = { _, _ -> },
    onClearActivityLog: () -> Unit = {},
) {
    val countByAgent = messages.groupBy { it.agentEnum }.mapValues { it.value.size }
    val configByAgent = agentConfigs.associateBy { it.agentId }
    val enabledCount = AgentId.entries.count { configByAgent[it.name]?.enabled ?: true }
    val pendingApprovals = activityLog.count { it.approvalStatus == "PENDING_APPROVAL" }
    val failedCount = activityLog.count { it.status == "FAILED" }
    var expandedHistoryAgent by remember { mutableStateOf<AgentId?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("agents_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Automation Summary Header
        item {
            GlassCard(glowColor = NeonCyan, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "AI Agents & Automation",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                    )
                    NeonBadge(text = "$enabledCount/${AgentId.entries.size} ON", color = NeonEmerald)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Enable/disable agents, assign MANUAL/DAILY/WEEKLY schedules, run live checks with duplicate-execution protection, and approve external actions before acting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeonBadge(text = "Runs: ${activityLog.size}", color = NeonCyan)
                    NeonBadge(text = "Approvals: $pendingApprovals", color = if (pendingApprovals > 0) NeonAmber else TextMuted)
                    NeonBadge(text = "Failed: $failedCount", color = if (failedCount > 0) NeonRose else TextMuted)
                }
                Spacer(Modifier.height(12.dp))
                NeonButton(
                    text = if (isRunningAutomation) "Running Agents…" else "Run Scheduled Check",
                    icon = Icons.Rounded.Schedule,
                    enabled = !isRunningAutomation,
                    onClick = onRunScheduledCheck,
                    modifier = Modifier.fillMaxWidth().testTag("run_scheduled_check_button"),
                )
            }
        }

        // Per-Agent Control Cards
        items(AgentId.entries) { agent ->
            val accent = agentColor(agent)
            val cfg = configByAgent[agent.name]
            val enabled = cfg?.enabled ?: true
            val requireApproval = cfg?.requireApproval ?: agent.requiresApprovalForExternal
            val scheduleMode = cfg?.scheduleMode ?: "MANUAL"
            val lastStatus = cfg?.lastStatus ?: "IDLE"
            val agentHistory = activityLog.filter { it.agentId == agent.name }
            val msgCount = countByAgent[agent] ?: 0
            val statusColor = when (lastStatus) {
                "COMPLETED" -> NeonEmerald
                "FAILED" -> NeonRose
                "RUNNING" -> NeonCyan
                "PENDING" -> NeonAmber
                else -> TextMuted
            }

            GlassCard(
                glowColor = if (enabled) accent else null,
                contentPadding = 16.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AgentAvatar(agent = agent, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = agent.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (enabled) TextPrimary else TextMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(agent.roleTitle, style = MaterialTheme.typography.labelSmall, color = accent)
                            NeonBadge(text = lastStatus, color = statusColor)
                        }
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { onToggleEnabled(agent, it) },
                        modifier = Modifier.testTag("toggle_agent_${agent.name.lowercase()}"),
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(agent.shortDescription, style = MaterialTheme.typography.bodySmall, color = TextSecondary)

                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    agent.capabilities.forEach { cap ->
                        NeonBadge(text = cap, color = accent)
                    }
                    if (msgCount > 0) {
                        NeonBadge(text = "$msgCount CHATS", color = NeonPurple)
                    }
                }

                // Schedule Controls
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Schedule", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("MANUAL", "DAILY", "WEEKLY").forEach { mode ->
                            FilterChip(
                                selected = scheduleMode == mode,
                                onClick = { onChangeSchedule(agent, mode) },
                                label = { Text(mode.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                }

                // Approval Gate Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (agent.requiresApprovalForExternal) {
                                "Approval required before external actions"
                            } else {
                                "Ask approval before saving drafted actions"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (requireApproval) NeonAmber else TextSecondary,
                        )
                    }
                    Switch(
                        checked = requireApproval,
                        onCheckedChange = { onToggleApproval(agent, it) },
                    )
                }

                // Error Reporting / Last Run Summary
                if (!cfg?.lastError.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = NeonRose, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Last error: ${cfg?.lastError}", style = MaterialTheme.typography.bodySmall, color = NeonRose)
                    }
                } else if (!cfg?.lastRunSummary.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Last run: ${cfg?.lastRunSummary?.take(180)}…",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }

                // Action Row
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { onRunAgentNow(agent) },
                        enabled = enabled && !isRunningAutomation,
                        modifier = Modifier.testTag("run_agent_${agent.name.lowercase()}"),
                    ) {
                        if (lastStatus == "RUNNING") {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = accent, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (enabled) accent else TextMuted, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Run Now", color = if (enabled) accent else TextMuted, fontWeight = FontWeight.Bold)
                    }

                    Row {
                        if (agentHistory.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    expandedHistoryAgent = if (expandedHistoryAgent == agent) null else agent
                                },
                            ) {
                                Text("History (${agentHistory.size})", color = TextSecondary)
                            }
                        }
                        TextButton(
                            onClick = {
                                onLaunchAgentChat(
                                    agent,
                                    agent.starterPrompts.firstOrNull() ?: "Give me a helpful plan.",
                                )
                            },
                        ) {
                            Text("Chat", color = NeonCyan, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                if (expandedHistoryAgent == agent && agentHistory.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GlassSurfaceHigh.copy(alpha = 0.7f))
                            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        agentHistory.take(5).forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(entry.title, style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                Text(
                                    entry.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (entry.status == "COMPLETED") NeonEmerald else if (entry.status == "FAILED") NeonRose else NeonAmber,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Central Activity Log
        item {
            CentralActivityLogSection(
                entries = activityLog,
                onApprove = onApproveActivity,
                onClearLog = onClearActivityLog,
            )
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
