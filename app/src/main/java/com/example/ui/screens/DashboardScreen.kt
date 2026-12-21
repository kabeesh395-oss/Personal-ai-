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
import androidx.compose.material.icons.rounded.NotificationsActive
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
import com.example.data.DailyAssistantBrief
import com.example.data.EligibilityMatcher
import com.example.data.MilestoneStatus
import com.example.data.NavSection
import com.example.data.StudyMilestone
import com.example.data.TaskCategory
import com.example.data.UserProfile
import com.example.data.WorkspaceTask
import com.example.local.LocalSavedOpportunityEntity
import com.example.study.LessonProgress
import com.example.study.StudyCatalog
import com.example.study.StudyProfileSummary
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
    studyStats: StudyProfileSummary = StudyProfileSummary(),
    studyProgress: Map<String, LessonProgress> = emptyMap(),
    githubUsername: String = "",
    savedResearchCount: Int = 0,
    savedOpportunities: List<LocalSavedOpportunityEntity> = emptyList(),
    dailyBrief: DailyAssistantBrief? = null,
) {
    val permanentActive = tasks.filter { it.categoryEnum == TaskCategory.PERMANENT && !it.paused }
    val permDone = permanentActive.count { it.completed }
    val monthlyActive = tasks.filter { it.categoryEnum == TaskCategory.MONTHLY && !it.archived }
    val monthDone = monthlyActive.count { it.completed }
    val bestStreak = maxOf(
        tasks.filter { it.categoryEnum == TaskCategory.PERMANENT }.maxOfOrNull { it.bestStreak } ?: 0L,
        studyStats.bestStreak.toLong(),
    )
    val allLessons = StudyCatalog.allLessons()
    val completedLessons = allLessons.count { studyProgress[it.id]?.isCompleted == true }
    val recommendedLesson = StudyCatalog.recommendedNextLesson(studyProgress)

    val permProgress = if (permanentActive.isEmpty()) 0f else permDone.toFloat() / permanentActive.size
    val monthProgress = if (monthlyActive.isEmpty()) 0f else monthDone.toFloat() / monthlyActive.size
    val studyProgressFraction = if (allLessons.isEmpty()) 0f else completedLessons.toFloat() / allLessons.size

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
                            text = if (localOnlyMode) "LOCAL + LIVE AI" else "CLOUD + LIVE AI",
                            color = if (localOnlyMode) NeonCyan else NeonEmerald,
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
                            "Tasks, interactive study, research, and chat save locally in SQLite. AI Tutor & GitHub API run live."
                        } else {
                            "Your multi-agent workspace is synced with Google Cloud. Focus on high-signal progress today."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NeonButton(
                            text = "Start Studying",
                            icon = Icons.Rounded.School,
                            onClick = { onNavigate(NavSection.STUDY) },
                            modifier = Modifier.testTag("dashboard_open_study_button"),
                        )
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianBg.copy(alpha = 0.72f))
                                .border(1.dp, NeonPurple.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .clickable {
                                    onAskAgent(AgentId.MANAGER, "Give me today's prioritized plan based on my tasks and study progress.")
                                }
                                .padding(horizontal = 16.dp)
                                .testTag("dashboard_ask_manager_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Ask Manager",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        // First-time empty workspace onboarding helper
        if (tasks.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Load starter tasks",
                    message = "Add 5 permanent daily/weekly habits and 5 monthly goals starting at 0% with zero fake progress.",
                    actionLabel = if (isSeeding) "Setting up…" else "Load Starter Tasks",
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
                    label = "Study Lab",
                    value = "$completedLessons / ${allLessons.size}",
                    accent = NeonBlue,
                    icon = Icons.Rounded.School,
                    progress = studyProgressFraction,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NavSection.STUDY) },
                )
            }
        }

        // Recommended Next Lesson & Workspace Shortcuts
        if (recommendedLesson != null) {
            item {
                GlassCard(
                    glowColor = Color(recommendedLesson.course.track.accentHex),
                    contentPadding = 16.dp,
                    onClick = { onNavigate(NavSection.STUDY) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NeonBadge(text = "UP NEXT IN STUDY", color = Color(recommendedLesson.course.track.accentHex))
                        NeonBadge(text = "${studyStats.totalXp} XP · Goal ${studyStats.lessonsCompletedToday}/${studyStats.dailyGoalLessons}", color = NeonAmber)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(recommendedLesson.lesson.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        text = "${recommendedLesson.course.title} · ${recommendedLesson.lesson.estimatedMinutes} min · ${recommendedLesson.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        // Quick Workspace Links (GitHub, Research, Career)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(
                    modifier = Modifier.weight(1f),
                    glowColor = NeonEmerald,
                    contentPadding = 12.dp,
                    onClick = { onNavigate(NavSection.GITHUB) },
                ) {
                    Text("GitHub", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = if (githubUsername.isBlank()) "Not linked" else "@$githubUsername",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                GlassCard(
                    modifier = Modifier.weight(1f),
                    glowColor = NeonPurple,
                    contentPadding = 12.dp,
                    onClick = { onNavigate(NavSection.RESEARCH) },
                ) {
                    Text("Research", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = "$savedResearchCount saved briefs",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonPurple,
                        maxLines = 1,
                    )
                }
                GlassCard(
                    modifier = Modifier.weight(1f),
                    glowColor = NeonAmber,
                    contentPadding = 12.dp,
                    onClick = { onNavigate(NavSection.INTEGRATIONS) },
                ) {
                    Text("Career", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = if (savedOpportunities.isEmpty()) "5 platforms" else "${savedOpportunities.size} saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonAmber,
                        maxLines = 1,
                    )
                }
            }
        }

        // Phase 6: Intelligent Daily Assistant Overview (deduplicated, real data only)
        if (dailyBrief != null) {
            item {
                DailyAssistantCard(brief = dailyBrief, onNavigate = onNavigate)
            }
        }

        // Phase 5: Honest Upcoming Deadlines Card (real saved opportunities only)
        val upcomingOpportunities = savedOpportunities
            .filter { it.trackerStatus != "ARCHIVED" && it.trackerStatus != "REJECTED" }
            .mapNotNull { opp ->
                val days = EligibilityMatcher.daysUntilDeadline(opp.deadline)
                if (days != null && days in 0..30) opp to days else null
            }
            .sortedBy { it.second }
        if (upcomingOpportunities.isNotEmpty()) {
            item {
                GlassCard(
                    glowColor = NeonAmber,
                    contentPadding = 14.dp,
                    onClick = { onNavigate(NavSection.INTEGRATIONS) },
                    modifier = Modifier.testTag("dashboard_upcoming_deadlines_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = NeonAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Upcoming Deadlines",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                        }
                        NeonBadge(
                            text = "${upcomingOpportunities.size} within 30d",
                            color = NeonAmber,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    upcomingOpportunities.take(3).forEach { (opp, daysLeft) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = opp.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${opp.category} · ${opp.deadline}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            NeonBadge(
                                text = when (daysLeft) {
                                    0 -> "TODAY"
                                    1 -> "1 DAY"
                                    else -> "${daysLeft}D"
                                },
                                color = if (daysLeft <= 3) NeonAmber else NeonCyan,
                            )
                        }
                    }
                }
            }
        }

        // Agent Fleet Status Strip
        item {
            SectionHeader(
                title = "AI Agent Fleet",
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
