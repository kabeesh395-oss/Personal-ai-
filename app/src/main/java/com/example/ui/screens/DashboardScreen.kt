package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AgentId
import com.example.data.DailyAssistantBrief
import com.example.data.EligibilityMatcher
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
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientProgressBar
import com.example.ui.components.NeonBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.agentColor
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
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
    val recommendedLesson = StudyCatalog.recommendedNextLesson(studyProgress)
    val active = permanentActive + monthlyActive
    val done = permDone + monthDone
    val name = profile?.displayName?.trim()?.substringBefore(" ").orEmpty()
    val remaining = active.filterNot { it.completed }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("dashboard_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                if (localOnlyMode) "On this device" else "Google workspace",
                style = MaterialTheme.typography.labelLarge, color = TextSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (name.isBlank()) "What’s next?" else "Hi, $name",
                style = MaterialTheme.typography.displayMedium, color = TextPrimary,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF383151), Color(0xFF26263B))))
                    .clickable { onNavigate(NavSection.CHAT) }.testTag("home_chat")
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                com.example.ui.components.PersonalMark(Modifier.size(62.dp))
                Column(Modifier.weight(1f)) {
                    Text("Ask Personal AI", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Start a conversation", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = NeonCyan)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Today", style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                TextButton(onClick = { onNavigate(NavSection.TASKS) }) {
                    Text(if (active.isEmpty()) "Add a task" else "All tasks")
                }
            }
            if (active.isNotEmpty()) {
                Text("$done of ${active.size} habits and goals complete", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(10.dp))
                GradientProgressBar(done.toFloat() / active.size, height = 6.dp, colors = listOf(NeonCyan, NeonEmerald))
            } else {
                Text("Add your first task or start with a few examples.", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onSeedStarters, enabled = !isSeeding, modifier = Modifier.testTag("seed_workspace_card")) {
                    Text(if (isSeeding) "Adding…" else "Add example habits and goals")
                }
            }
        }
        items(remaining.take(3), key = { it.id }) { task ->
            DashboardTaskRow(task, NeonCyan) { onToggleTask(task) }
        }
        if (recommendedLesson != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onNavigate(NavSection.STUDY) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.School, null, tint = NeonEmerald)
                        Spacer(Modifier.width(10.dp))
                        Text("Next lesson", color = NeonEmerald, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text("${recommendedLesson.lesson.estimatedMinutes} min", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(recommendedLesson.lesson.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("${recommendedLesson.course.title}  ·  ${studyStats.totalXp} XP", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        }
        item {
            SectionHeader(title = "Explore", trailing = {
                TextButton(onClick = { onNavigate(NavSection.ANALYTICS) }) { Text("Progress") }
            })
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
                title = "Assistants",
                subtitle = "Choose a topic to start a conversation",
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
                            Text("Open chat", color = NeonCyan, style = MaterialTheme.typography.labelMedium)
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

        item { Spacer(Modifier.height(16.dp)) }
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
