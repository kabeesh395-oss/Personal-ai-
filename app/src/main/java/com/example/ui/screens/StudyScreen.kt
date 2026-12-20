package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgentId
import com.example.data.MilestoneStatus
import com.example.data.StudyMilestone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientProgressBar
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StudyScreen(
    milestones: List<StudyMilestone>,
    isSeeding: Boolean,
    onUpdateMilestone: (
        milestone: StudyMilestone,
        status: MilestoneStatus,
        notes: String,
        completedDeliverables: List<String>,
    ) -> Unit,
    onAskStudyAgent: (String) -> Unit,
    onSeedStarters: () -> Unit,
    showAiActions: Boolean = true,
) {
    val sorted = milestones.sortedBy { it.phaseNumber }
    val completedCount = sorted.count { it.statusEnum == MilestoneStatus.COMPLETED }
    val totalDeliverables = sorted.sumOf { it.deliverables.size }
    val doneDeliverables = sorted.sumOf { it.completedDeliverables.size }
    val overallProgress = if (totalDeliverables == 0) 0f else doneDeliverables.toFloat() / totalDeliverables

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassCard(glowColor = NeonPurple, contentPadding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NeonBadge(text = "SPECIAL STUDY PROJECT", color = NeonPurple)
                    NeonBadge(
                        text = "$completedCount / ${sorted.size} PHASES",
                        color = if (sorted.isNotEmpty() && completedCount == sorted.size) NeonEmerald else NeonCyan,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Brilliant App – Reverse Engineering Project",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Study publicly observable UI/UX and interactive learning flows to design and build your own original learning application.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Deliverables Progress",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    Text(
                        text = "$doneDeliverables / $totalDeliverables",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan,
                    )
                }
                Spacer(Modifier.height(6.dp))
                GradientProgressBar(
                    progress = overallProgress,
                    colors = listOf(NeonPurple, NeonBlue, NeonCyan),
                )
                if (showAiActions) {
                    Spacer(Modifier.height(14.dp))
                    NeonButton(
                        text = "Ask Study Agent",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = {
                            onAskStudyAgent("Continue my Brilliant App – Reverse Engineering Project and recommend my next concrete clean-room step.")
                        },
                        modifier = Modifier.fillMaxWidth().testTag("ask_study_agent_button"),
                    )
                }
            }
        }

        // Clean-room compliance notice
        item {
            GlassCard(glowColor = NeonAmber, contentPadding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Policy,
                        contentDescription = null,
                        tint = NeonAmber,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Original-only policy: Do not copy proprietary source code, protected content, or bypass security mechanisms.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        if (sorted.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "7 project phases ready to initialize",
                    message = "Load Phases 1 through 7 (Research, UI/UX Analysis, Feature Documentation, Architecture, Development, Testing, GitHub Publishing).",
                    actionLabel = if (isSeeding) "Setting up…" else "Initialize 7 Phases",
                    onAction = { if (!isSeeding) onSeedStarters() },
                    icon = Icons.Rounded.School,
                )
            }
        } else {
            items(sorted, key = { it.id }) { milestone ->
                MilestoneCard(
                    milestone = milestone,
                    showAiActions = showAiActions,
                    onUpdate = onUpdateMilestone,
                    onAskAgent = {
                        onAskStudyAgent("Help me work on \"${milestone.title}\" (${milestone.summary}) for my original learning app. Give actionable tasks and a clean-room checklist.")
                    },
                )
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun MilestoneCard(
    milestone: StudyMilestone,
    showAiActions: Boolean,
    onUpdate: (StudyMilestone, MilestoneStatus, String, List<String>) -> Unit,
    onAskAgent: () -> Unit,
) {
    var expanded by remember { mutableStateOf(milestone.phaseNumber == 1L) }
    var draftNotes by remember(milestone.id, milestone.notes) { mutableStateOf(milestone.notes) }
    var draftStatus by remember(milestone.id, milestone.status) { mutableStateOf(milestone.statusEnum) }
    var draftCompleted by remember(milestone.id, milestone.completedDeliverables) {
        mutableStateOf(milestone.completedDeliverables.toSet())
    }

    val statusColor = when (milestone.statusEnum) {
        MilestoneStatus.COMPLETED -> NeonEmerald
        MilestoneStatus.IN_PROGRESS -> NeonCyan
        MilestoneStatus.NOT_STARTED -> TextSecondary
    }

    val hasUnsavedChanges = draftNotes != milestone.notes ||
        draftStatus != milestone.statusEnum ||
        draftCompleted != milestone.completedDeliverables.toSet()

    GlassCard(glowColor = if (milestone.statusEnum == MilestoneStatus.COMPLETED) NeonEmerald else if (expanded) NeonPurple else null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NeonBadge(text = "P${milestone.phaseNumber}", color = NeonPurple)
                    NeonBadge(text = milestone.statusEnum.label, color = statusColor)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = milestone.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "${milestone.completedDeliverables.size}/${milestone.deliverables.size} deliverables",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse phase" else "Expand phase",
                tint = TextSecondary,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                Text(
                    text = milestone.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Text("Phase Status", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MilestoneStatus.entries.forEach { st ->
                        FilterChip(
                            selected = draftStatus == st,
                            onClick = { draftStatus = st },
                            label = { Text(st.label, maxLines = 1) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Deliverables", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                milestone.deliverables.forEach { item ->
                    val checked = item in draftCompleted
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                draftCompleted = if (checked) draftCompleted - item else draftCompleted + item
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                draftCompleted = if (it) draftCompleted + item else draftCompleted - item
                            },
                            colors = CheckboxDefaults.colors(checkedColor = NeonCyan),
                        )
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (checked) TextSecondary else TextPrimary,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draftNotes,
                    onValueChange = { draftNotes = it.take(4000) },
                    label = { Text("Research notes & observations") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (showAiActions) Arrangement.SpaceBetween else Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showAiActions) {
                        TextButton(onClick = onAskAgent) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ask Study Agent", color = NeonPurple)
                        }
                    }
                    TextButton(
                        onClick = {
                            onUpdate(milestone, draftStatus, draftNotes.trim(), draftCompleted.toList())
                        },
                        enabled = hasUnsavedChanges,
                    ) {
                        Icon(
                            Icons.Rounded.Save,
                            contentDescription = null,
                            tint = if (hasUnsavedChanges) NeonCyan else TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Save Phase",
                            color = if (hasUnsavedChanges) NeonCyan else TextSecondary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
