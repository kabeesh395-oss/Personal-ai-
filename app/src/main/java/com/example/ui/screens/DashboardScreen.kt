package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AgentId
import com.example.data.MilestoneStatus
import com.example.data.NavSection
import com.example.data.StudyMilestone
import com.example.data.TaskCategory
import com.example.data.UserProfile
import com.example.data.WorkspaceTask
import com.example.ui.components.AgentAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientProgressBar
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.agentColor
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    tasks: List<WorkspaceTask>,
    milestones: List<StudyMilestone>,
    activeMonthKey: String,
    isSeeding: Boolean,
    onToggleTask: (WorkspaceTask) -> Unit,
    onNavigate: (NavSection) -> Unit,
    onAskAgent: (AgentId, String) -> Unit,
    onSeedStarters: () -> Unit,
    localOnlyMode: Boolean = false,
) {
    val permanentActive = tasks.filter { it.categoryEnum == TaskCategory.PERMANENT && !it.paused }
    val permDone = permanentActive.count { it.completed }
    val monthlyActive = tasks.filter { it.categoryEnum == TaskCategory.MONTHLY && !it.archived }
    val monthDone = monthlyActive.count { it.completed }
    val bestStreak = tasks.filter { it.categoryEnum == TaskCategory.PERMANENT }.maxOfOrNull { it.bestStreak } ?: 0L
    val completedPhases = milestones.count { it.statusEnum == MilestoneStatus.COMPLETED }
    val totalPhases = milestones.size

    val permProgress = if (permanentActive.isEmpty()) 0f else permDone.toFloat() / permanentActive.size
    val monthProgress = if (monthlyActive.isEmpty()) 0f else monthDone.toFloat() / monthlyActive.size
    val studyProgress = if (totalPhases == 0) 0f else completedPhases.toFloat() / totalPhases

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Futuristic Command Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(NeonCyan.copy(0.6f), NeonPurple.copy(0.45f))),
                        shape = RoundedCornerShape(24.dp),
                    ),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_command_hero_1797754836397),
                    contentDescription = "Command center hero banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize(),
                    alpha = 0.55f,
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    ObsidianBg.copy(alpha = 0.86f),
                                    ObsidianBg.copy(alpha = 0.60f),
                                    ObsidianBg.copy(alpha = 0.88f),
                                )
                            )
                        ),
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NeonBadge(text = "CYCLE $activeMonthKey", color = NeonCyan)
                        NeonBadge(
                            text = if (localOnlyMode) "LOCAL SQLITE" else "6 AGENTS READY",
                            color = if (localOnlyMode) NeonAmber else NeonEmerald,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Welcome back, ${profile?.displayName?.ifBlank { "Kabeesh" } ?: "Kabeesh"}",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (localOnlyMode) {
                            "Phase 1 local-only workspace. Tasks, streaks, and Brilliant RE milestones persist on this device."
                        } else {
                            "Your multi-agent workspace is synced. Focus on high-signal progress today."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (localOnlyMode) {
                            NeonButton(
                                text = "Open Study",
                                icon = Icons.Rounded.School,
                                onClick = { onNavigate(NavSection.STUDY) },
                                modifier = Modifier.testTag("dashboard_open_study_button"),
                            )
                        } else {
                            NeonButton(
                                text = "Ask Manager",
                                icon = Icons.Rounded.AutoAwesome,
                                onClick = {
                                    onAskAgent(AgentId.MANAGER, "Give me today's prioritized plan based on my tasks.")
                                },
                                modifier = Modifier.testTag("dashboard_ask_manager_button"),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianBg.copy(alpha = 0.72f))
                                .border(1.dp, NeonPurple.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .clickable { onNavigate(NavSection.TASKS) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Open Tasks",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        // First-time empty workspace onboarding helper
        if (tasks.isEmpty() && milestones.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Initialize your starter workspace",
                    message = "Load your 5 permanent habits, 5 monthly goals, 7 Brilliant App RE phases, and 5 platform templates. All start at 0% with zero fake progress.",
                    actionLabel = if (isSeeding) "Setting up…" else "Load Starter Workspace",
                    onAction = { if (!isSeeding) onSeedStarters() },
                    icon = Icons.Rounded.RocketLaunch,
                    modifier = Modifier.testTag("seed_workspace_card"),
                )
            }
        }

        // Live KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricTile(
                    label = "Permanent",
                    value = if (permanentActive.isEmpty()) "0 / 0" else "$permDone / ${permanentActive.size}",
                    accent = NeonCyan,
                    icon = Icons.Rounded.Repeat,
                    progress = permProgress,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NavSection.TASKS) },
                )
                MetricTile(
                    label = "Monthly",
                    value = if (monthlyActive.isEmpty()) "0 / 0" else "$monthDone / ${monthlyActive.size}",
                    accent = NeonPurple,
                    icon = Icons.Rounded.CalendarMonth,
                    progress = monthProgress,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NavSection.TASKS) },
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricTile(
                    label = "Best Streak",
                    value = "$bestStreak d",
                    accent = NeonAmber,
                    icon = Icons.Rounded.LocalFireDepartment,
                    progress = (bestStreak / 30f).coerceIn(0f, 1f),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NavSection.ANALYTICS) },
                )
                MetricTile(
                    label = "Brilliant RE",
                    value = if (totalPhases == 0) "Not set" else "$completedPhases / $totalPhases",
                    accent = NeonBlue,
                    icon = Icons.Rounded.School,
                    progress = studyProgress,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NavSection.STUDY) },
                )
            }
        }

        // Agent Fleet Status Strip (Cloud AI mode only — never fake AI in Phase 1 local mode)
        if (!localOnlyMode) item {
            SectionHeader(
                title = "Agent Fleet",
                subtitle = "Tap any agent to start a guided conversation",
                trailing = {
                    TextButton(onClick = { onNavigate(NavSection.AGENTS) }) {
                        Text("View All", color = NeonCyan)
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(AgentId.entries) { agent ->
                    val accent = agentColor(agent)
                    GlassCard(
                        modifier = Modifier.width(156.dp),
                        glowColor = accent,
                        contentPadding = 12.dp,
                        onClick = {
                            onAskAgent(agent, agent.starterPrompts.first())
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AgentAvatar(agent = agent, size = 34.dp)
                            Spacer(Modifier.width(8.dp))
                            NeonBadge(text = "READY", color = NeonEmerald)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = agent.displayName.replace(" Agent", ""),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = agent.roleTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Permanent Tasks Quick Focus
        item {
            SectionHeader(
                title = "Permanent Habits",
                subtitle = "Continue daily/weekly until manually paused",
                trailing = {
                    TextButton(onClick = { onNavigate(NavSection.TASKS) }) {
                        Text("Manage", color = NeonCyan)
                    }
                },
            )
        }

        if (permanentActive.isEmpty()) {
            item {
                GlassCard(contentPadding = 14.dp) {
                    Text(
                        text = "No active permanent tasks yet. Add one in Tasks or load the starter templates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        } else {
            items(permanentActive.take(4), key = { it.id }) { task ->
                DashboardTaskRow(task = task, accent = NeonCyan, onToggle = { onToggleTask(task) })
            }
        }

        // Monthly Cycle Focus
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Monthly Cycle ($activeMonthKey)",
                subtitle = "Archived safely each month without touching permanent tasks",
                trailing = {
                    TextButton(onClick = { onNavigate(NavSection.TASKS) }) {
                        Text("Manage", color = NeonPurple)
                    }
                },
            )
        }

        if (monthlyActive.isEmpty()) {
            item {
                GlassCard(contentPadding = 14.dp) {
                    Text(
                        text = "No active monthly goals for $activeMonthKey yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        } else {
            items(monthlyActive.take(3), key = { it.id }) { task ->
                DashboardTaskRow(task = task, accent = NeonPurple, onToggle = { onToggleTask(task) })
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    progress: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = modifier,
        glowColor = accent,
        contentPadding = 14.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
            )
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        GradientProgressBar(
            progress = progress,
            height = 6.dp,
            colors = listOf(accent, accent.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun DashboardTaskRow(
    task: WorkspaceTask,
    accent: Color,
    onToggle: () -> Unit,
) {
    GlassCard(contentPadding = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (task.completed) "Mark incomplete" else "Mark complete",
                    tint = if (task.completed) NeonEmerald else accent,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (task.completed) TextMuted else TextPrimary,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (task.categoryEnum == TaskCategory.PERMANENT) {
                            "${task.recurrenceEnum.label} · Streak ${task.streakCount}"
                        } else {
                            "${task.priorityEnum.label} priority"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
            }
            NeonBadge(
                text = task.agentEnum.displayName.replace(" Agent", ""),
                color = agentColor(task.agentEnum),
            )
            Spacer(Modifier.width(4.dp))
        }
    }
}
