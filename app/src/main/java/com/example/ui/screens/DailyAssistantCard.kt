package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DailyAssistantBrief
import com.example.data.DailyBriefItem
import com.example.data.NavSection
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DailyAssistantCard(
    brief: DailyAssistantBrief,
    onNavigate: (NavSection) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    GlassCard(
        glowColor = NeonPurple,
        contentPadding = 14.dp,
        modifier = Modifier.testTag("daily_assistant_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Daily Assistant Brief", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = if (brief.totalActionableCount == 0) {
                            "All clear — no urgent items right now"
                        } else {
                            "${brief.todayTasks.size} tasks · ${brief.pendingDeadlines.size} deadlines · ${brief.studyRecommendations.size} study"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            NeonBadge(
                text = if (brief.importantReminders.isNotEmpty()) "${brief.importantReminders.size} ALERT" else "DEDUPED",
                color = if (brief.importantReminders.isNotEmpty()) NeonAmber else NeonEmerald,
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse daily brief" else "Expand daily brief",
                tint = TextSecondary,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BriefSection("Today's Tasks", brief.todayTasks, NeonCyan, onNavigate)
                BriefSection("Pending Deadlines (14d)", brief.pendingDeadlines, NeonAmber, onNavigate)
                BriefSection("Study Recommendations", brief.studyRecommendations, NeonPurple, onNavigate)
                BriefSection("Saved Opportunities", brief.savedOpportunities, NeonEmerald, onNavigate)
                BriefSection("Project Updates", brief.projectUpdates, NeonCyan, onNavigate)
                BriefSection("Important Reminders", brief.importantReminders, NeonRose, onNavigate)
            }
        }
    }
}

@Composable
private fun BriefSection(
    label: String,
    items: List<DailyBriefItem>,
    accent: Color,
    onNavigate: (NavSection) -> Unit,
) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(item.section) }
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                NeonBadge(text = item.badge, color = accent)
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}
