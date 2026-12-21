package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.GeneratedResearchBrief
import com.example.data.TaskCategory
import com.example.local.LocalResearchBriefEntity
import com.example.local.ResearchGenState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val RESEARCH_TAGS = listOf("AI / ML", "Python", "DSA", "Android", "Systems", "Career")
private val QUICK_TOPICS = listOf(
    "Retrieval-Augmented Generation with free local embeddings" to "AI / ML",
    "Best free-tier databases for student full-stack projects" to "Systems",
    "Building clean-architecture Jetpack Compose apps" to "Android",
    "How to prepare for software engineering hackathons" to "Career",
)

@Composable
fun ResearchScreen(
    researchState: ResearchGenState,
    savedBriefs: List<LocalResearchBriefEntity>,
    onGenerate: (topic: String, tag: String) -> Unit,
    onSaveBrief: (topic: String, tag: String, brief: GeneratedResearchBrief) -> Unit,
    onDeleteBrief: (String) -> Unit,
    onClearError: () -> Unit,
    onAddTaskFromIdea: (title: String, category: TaskCategory) -> Unit,
    onDeepDiveChat: (AgentId, String) -> Unit,
) {
    var topicInput by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf("AI / ML") }
    var libraryFilter by remember { mutableStateOf<String?>(null) }

    val filteredLibrary = if (libraryFilter == null) {
        savedBriefs
    } else {
        savedBriefs.filter { it.tag == libraryFilter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("research_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Generator Card
        item {
            GlassCard(glowColor = NeonRose, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Science, contentDescription = null, tint = NeonRose, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("AI Research Workbench", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    NeonBadge(text = "FREE-FIRST", color = NeonEmerald)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Generate structured briefs prioritizing open-source tools, real concepts, and concrete 30-minute next steps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = topicInput,
                    onValueChange = { topicInput = it.take(200) },
                    label = { Text("Research topic or question") },
                    placeholder = { Text("e.g. Compare SQLite vs Postgres for MVPs") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("research_topic_input"),
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RESEARCH_TAGS) { tag ->
                        FilterChip(selected = selectedTag == tag, onClick = { selectedTag = tag }, label = { Text(tag) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                NeonButton(
                    text = if (researchState is ResearchGenState.Loading) "Synthesizing…" else "Generate Research Brief",
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = topicInput.isNotBlank() && researchState !is ResearchGenState.Loading,
                    onClick = { onGenerate(topicInput, selectedTag) },
                    modifier = Modifier.fillMaxWidth().testTag("research_generate_button"),
                )
                Spacer(Modifier.height(10.dp))
                Text("Quick topics:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    QUICK_TOPICS.forEach { (prompt, tag) ->
                        Text(
                            text = "• $prompt",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    topicInput = prompt
                                    selectedTag = tag
                                    onGenerate(prompt, tag)
                                }
                                .padding(vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Live Result
        when (researchState) {
            is ResearchGenState.Loading -> {
                item {
                    GlassCard(glowColor = NeonRose, contentPadding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NeonRose, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Research Agent is synthesizing structured findings…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
            is ResearchGenState.Error -> {
                item {
                    GlassCard(glowColor = NeonRose, contentPadding = 14.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(researchState.message, style = MaterialTheme.typography.bodySmall, color = NeonRose, modifier = Modifier.weight(1f))
                            TextButton(onClick = onClearError) { Text("Dismiss", color = TextPrimary) }
                        }
                    }
                }
            }
            is ResearchGenState.Success -> {
                val b = researchState.brief
                item {
                    ResearchBriefCard(
                        title = b.title,
                        tag = researchState.tag,
                        summary = b.summary,
                        keyConcepts = b.keyConcepts,
                        freeTools = b.freeTools,
                        projectIdeas = b.projectIdeas,
                        nextStep = b.nextStep,
                        onSave = { onSaveBrief(researchState.topic, researchState.tag, b) },
                        onDelete = null,
                        onAddTask = onAddTaskFromIdea,
                        onDeepDive = {
                            onDeepDiveChat(AgentId.RESEARCH, "Deep-dive further on \"${b.title}\" with concrete examples and tradeoffs.")
                        },
                    )
                }
            }
            ResearchGenState.Idle -> Unit
        }

        // Saved Library Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Saved Research Library (${savedBriefs.size})", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
        }

        if (savedBriefs.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = libraryFilter == null, onClick = { libraryFilter = null }, label = { Text("All") })
                    }
                    items(RESEARCH_TAGS) { tag ->
                        FilterChip(
                            selected = libraryFilter == tag,
                            onClick = { libraryFilter = if (libraryFilter == tag) null else tag },
                            label = { Text(tag) },
                        )
                    }
                }
            }
        }

        if (filteredLibrary.isEmpty()) {
            item {
                GlassCard(contentPadding = 16.dp) {
                    Text(
                        text = "No saved briefs yet. Generate one above and tap Save to build your personal knowledge base.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        } else {
            items(filteredLibrary, key = { it.id }) { entity ->
                ResearchBriefCard(
                    title = entity.title,
                    tag = entity.tag,
                    summary = entity.summary,
                    keyConcepts = entity.keyConcepts,
                    freeTools = entity.freeTools,
                    projectIdeas = entity.projectIdeas,
                    nextStep = entity.nextStep,
                    onSave = null,
                    onDelete = { onDeleteBrief(entity.id) },
                    onAddTask = onAddTaskFromIdea,
                    onDeepDive = {
                        onDeepDiveChat(AgentId.RESEARCH, "Expand on my saved research brief \"${entity.title}\" (${entity.topic}).")
                    },
                )
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun ResearchBriefCard(
    title: String,
    tag: String,
    summary: String,
    keyConcepts: List<String>,
    freeTools: List<String>,
    projectIdeas: List<String>,
    nextStep: String,
    onSave: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onAddTask: (title: String, category: TaskCategory) -> Unit,
    onDeepDive: () -> Unit,
) {
    GlassCard(glowColor = NeonCyan, contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeonBadge(text = tag, color = NeonRose)
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete brief", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        if (summary.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        if (keyConcepts.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Key Concepts", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
            keyConcepts.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = TextPrimary) }
        }
        if (freeTools.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Free / Open-Source Tools", style = MaterialTheme.typography.labelMedium, color = NeonEmerald)
            freeTools.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = TextPrimary) }
        }
        if (projectIdeas.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Project Ideas", style = MaterialTheme.typography.labelMedium, color = NeonPurple)
            projectIdeas.forEach { idea ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("• $idea", style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onAddTask(idea.take(120), TaskCategory.MONTHLY) }) {
                        Icon(Icons.Rounded.AddTask, contentDescription = "Save as monthly task", tint = NeonPurple, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        if (nextStep.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text("Next 30-min Step: $nextStep", style = MaterialTheme.typography.labelMedium, color = NeonAmber)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDeepDive) {
                Text("Deep Dive in Chat", color = NeonCyan)
            }
            if (onSave != null) {
                TextButton(onClick = onSave, modifier = Modifier.testTag("save_research_brief_button")) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save Brief", color = NeonEmerald, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
