package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgentId
import com.example.data.ChatMessage
import com.example.data.IntegrationStatus
import com.example.data.MilestoneStatus
import com.example.data.PlatformId
import com.example.data.PlatformIntegration
import com.example.data.StudyMilestone
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.WorkspaceTask
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientProgressBar
import com.example.ui.components.NeonBadge
import com.example.ui.components.agentColor
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AnalyticsScreen(
    tasks: List<WorkspaceTask>,
    milestones: List<StudyMilestone>,
    integrations: List<PlatformIntegration>,
    messages: List<ChatMessage>,
    activeMonthKey: String,
    localOnlyMode: Boolean = false,
) {
    val permanentTasks = tasks.filter { it.categoryEnum == TaskCategory.PERMANENT && !it.paused }
    val permDone = permanentTasks.count { it.completed }
    val permRate = if (permanentTasks.isEmpty()) 0f else permDone.toFloat() / permanentTasks.size

    val monthlyActive = tasks.filter { it.categoryEnum == TaskCategory.MONTHLY && !it.archived }
    val monthDone = monthlyActive.count { it.completed }
    val monthRate = if (monthlyActive.isEmpty()) 0f else monthDone.toFloat() / monthlyActive.size
    val archivedMonthlyCount = tasks.count { it.categoryEnum == TaskCategory.MONTHLY && it.archived }

    val completedPhases = milestones.count { it.statusEnum == MilestoneStatus.COMPLETED }
    val studyRate = if (milestones.isEmpty()) 0f else completedPhases.toFloat() / milestones.size

    val linkedHandles = integrations.count { it.statusEnum == IntegrationStatus.PROFILE_LINKED_ONLY }
    val agentMsgCounts = AgentId.entries.associateWith { agent ->
        messages.count { it.agentEnum == agent }
    }
    val maxAgentCount = (agentMsgCounts.values.maxOrNull() ?: 0).coerceAtLeast(1)

    val highCount = monthlyActive.count { it.priorityEnum == TaskPriority.HIGH }
    val medCount = monthlyActive.count { it.priorityEnum == TaskPriority.MEDIUM }
    val lowCount = monthlyActive.count { it.priorityEnum == TaskPriority.LOW }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("analytics_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassCard(glowColor = NeonCyan, contentPadding = 16.dp) {
                Text(
                    text = if (localOnlyMode) {
                        "Live Progress Overview"
                    } else {
                        "Live Workspace Telemetry"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (localOnlyMode) {
                        "All figures below are computed directly from your local SQLite database. No synthetic metrics."
                    } else {
                        "All figures below are computed directly from your Firestore records. No synthetic metrics."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        // Progress Rings Row
        item {
            GlassCard(glowColor = NeonPurple, contentPadding = 18.dp) {
                Text(
                    text = "Completion Overview",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ProgressRing(
                        label = "Permanent",
                        valueText = if (permanentTasks.isEmpty()) "No data" else "${(permRate * 100).toInt()}%",
                        subText = "$permDone/${permanentTasks.size}",
                        progress = permRate,
                        color = NeonCyan,
                    )
                    ProgressRing(
                        label = "Monthly",
                        valueText = if (monthlyActive.isEmpty()) "No data" else "${(monthRate * 100).toInt()}%",
                        subText = "$monthDone/${monthlyActive.size}",
                        progress = monthRate,
                        color = NeonPurple,
                    )
                    ProgressRing(
                        label = "Brilliant RE",
                        valueText = if (milestones.isEmpty()) "No data" else "${(studyRate * 100).toInt()}%",
                        subText = "$completedPhases/${milestones.size}",
                        progress = studyRate,
                        color = NeonBlue,
                    )
                }
            }
        }

        // Cycle & Integrations Snapshot
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassCard(modifier = Modifier.weight(1f), glowColor = NeonAmber, contentPadding = 14.dp) {
                    Text("Archived Monthly", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    Text("$archivedMonthlyCount", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text("Cycle: $activeMonthKey", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                GlassCard(modifier = Modifier.weight(1f), glowColor = NeonEmerald, contentPadding = 14.dp) {
                    if (localOnlyMode) {
                        Text("Storage Mode", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Text("SQLite", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text("Cloud sync: Off", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    } else {
                        Text("Public Handles", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Text("$linkedHandles / ${PlatformId.entries.size}", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text("OAuth: 0 active", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }

        // Monthly Priority Distribution
        item {
            GlassCard(contentPadding = 16.dp) {
                Text(
                    text = "Active Monthly Priority Mix",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(10.dp))
                if (monthlyActive.isEmpty()) {
                    Text(
                        text = "No active monthly tasks recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                } else {
                    val total = monthlyActive.size.toFloat()
                    PriorityBar("High", highCount, highCount / total, NeonRose)
                    Spacer(Modifier.height(8.dp))
                    PriorityBar("Medium", medCount, medCount / total, NeonAmber)
                    Spacer(Modifier.height(8.dp))
                    PriorityBar("Low", lowCount, lowCount / total, NeonEmerald)
                }
            }
        }

        // Agent Activity Bar Chart (Cloud Mode only)
        if (!localOnlyMode) {
            item {
                GlassCard(glowColor = NeonBlue, contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Agent Chat Activity",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        NeonBadge(text = "${messages.size} TOTAL", color = NeonCyan)
                    }
                    Spacer(Modifier.height(12.dp))
                    if (messages.isEmpty()) {
                        Text(
                            text = "No agent conversations yet. Open Chat to interact with your agents.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AgentId.entries.forEach { agent ->
                                val count = agentMsgCounts[agent] ?: 0
                                val accent = agentColor(agent)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = agent.displayName.replace(" Agent", ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                        modifier = Modifier.width(74.dp),
                                    )
                                    GradientProgressBar(
                                        progress = count.toFloat() / maxAgentCount,
                                        height = 10.dp,
                                        colors = listOf(accent, accent.copy(alpha = 0.5f)),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent,
                                        modifier = Modifier.width(28.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Permanent Streaks
        item {
            val ranked = tasks
                .filter { it.categoryEnum == TaskCategory.PERMANENT }
                .sortedByDescending { it.streakCount }
            GlassCard(contentPadding = 16.dp) {
                Text(
                    text = "Permanent Habit Streaks",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(10.dp))
                if (ranked.isEmpty()) {
                    Text(
                        text = "No permanent habits tracked yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                } else {
                    ranked.forEach { task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            NeonBadge(
                                text = "${task.streakCount}d (best ${task.bestStreak}d)",
                                color = if (task.streakCount > 0) NeonAmber else TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun ProgressRing(
    label: String,
    valueText: String,
    subText: String,
    progress: Float,
    color: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(86.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 9.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                drawArc(
                    color = GlassSurfaceHigh,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                if (progress > 0f) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(color, color.copy(alpha = 0.5f), color)),
                        startAngle = -90f,
                        sweepAngle = 360f * progress.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun PriorityBar(
    label: String,
    count: Int,
    fraction: Float,
    color: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.width(60.dp),
        )
        GradientProgressBar(
            progress = fraction,
            height = 8.dp,
            colors = listOf(color, color.copy(alpha = 0.45f)),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            modifier = Modifier.width(24.dp),
        )
    }
}
