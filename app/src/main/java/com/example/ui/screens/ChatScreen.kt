package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.MessageRole
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.ui.components.AgentAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.agentColor
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonRose
import com.example.ui.theme.OnNeonDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ChatStreamState

private val QUICK_PROMPTS = listOf(
    AgentId.DAILY_TASK to "Give me today's tasks.",
    AgentId.STUDY to "Help me learn Python.",
    AgentId.CAREER to "Find hackathons on Unstop.",
    AgentId.GITHUB to "Review my GitHub repository.",
    AgentId.STUDY to "Continue my Brilliant App project.",
)

@Composable
fun ChatScreen(
    selectedAgent: AgentId,
    messages: List<ChatMessage>,
    streamState: ChatStreamState,
    pendingPrompt: String?,
    onConsumePendingPrompt: () -> Unit,
    onSelectAgent: (AgentId) -> Unit,
    onSendMessage: (String, AgentId) -> Unit,
    onClearHistory: () -> Unit,
    onClearError: () -> Unit,
    onAddTaskFromReply: (title: String, category: TaskCategory, agent: AgentId) -> Unit,
) {
    var inputText by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var taskDraftText by remember { mutableStateOf<Pair<String, AgentId>?>(null) }
    val listState = rememberLazyListState()

    val isBusy = streamState is ChatStreamState.Loading || streamState is ChatStreamState.Streaming

    LaunchedEffect(pendingPrompt) {
        if (!pendingPrompt.isNullOrBlank() && !isBusy) {
            onSendMessage(pendingPrompt, selectedAgent)
            onConsumePendingPrompt()
        }
    }

    LaunchedEffect(messages.size, streamState) {
        val total = messages.size + if (streamState is ChatStreamState.Streaming || streamState is ChatStreamState.Loading) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("chat_screen"),
    ) {
        // Agent Selector Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GlassSurface.copy(alpha = 0.72f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(AgentId.entries) { agent ->
                    val selected = agent == selectedAgent
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectAgent(agent) },
                        leadingIcon = { AgentAvatar(agent = agent, size = 20.dp) },
                        label = {
                            Text(
                                text = agent.displayName.replace(" Agent", ""),
                                maxLines = 1,
                            )
                        },
                        modifier = Modifier.testTag("chat_agent_${agent.name.lowercase()}"),
                    )
                }
            }
            if (messages.isNotEmpty()) {
                IconButton(onClick = { showClearDialog = true }) {
                    Icon(
                        Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear chat history",
                        tint = TextSecondary,
                    )
                }
            }
        }

        // Messages Area
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (messages.isEmpty() && streamState is ChatStreamState.Idle) {
                item {
                    GlassCard(glowColor = agentColor(selectedAgent), contentPadding = 18.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AgentAvatar(agent = selectedAgent, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = selectedAgent.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "Grounded in your real tasks, milestones & integrations",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Try a quick prompt:",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            QUICK_PROMPTS.forEach { (agent, prompt) ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(GlassSurfaceHigh)
                                        .border(1.dp, agentColor(agent).copy(0.35f), RoundedCornerShape(12.dp))
                                        .clickable(enabled = !isBusy) {
                                            onSelectAgent(agent)
                                            onSendMessage(prompt, agent)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = prompt,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        NeonBadge(
                                            text = agent.displayName.replace(" Agent", ""),
                                            color = agentColor(agent),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    ChatBubble(
                        message = msg,
                        onCreateTask = {
                            val snippet = msg.content.lines().firstOrNull { it.isNotBlank() }?.take(80).orEmpty()
                            taskDraftText = snippet to msg.agentEnum
                        },
                    )
                }
            }

            if (streamState is ChatStreamState.Loading) {
                item(key = "streaming_loading") {
                    GlassCard(glowColor = agentColor(streamState.agent), contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = agentColor(streamState.agent),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${streamState.agent.displayName} is thinking…",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            } else if (streamState is ChatStreamState.Streaming) {
                item(key = "streaming_reply") {
                    ChatBubble(
                        message = ChatMessage(
                            id = "streaming",
                            agentId = streamState.agent.name,
                            role = MessageRole.AGENT.name,
                            content = streamState.text,
                        ),
                        onCreateTask = {},
                        streaming = true,
                    )
                }
            }

            if (streamState is ChatStreamState.Error) {
                item(key = "stream_error") {
                    GlassCard(glowColor = NeonRose, contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = streamState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonRose,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onClearError) {
                                Text("Dismiss", color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GlassSurface.copy(alpha = 0.88f))
                .border(1.dp, GlassBorder.copy(alpha = 0.5f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask ${selectedAgent.displayName}…", maxLines = 1) },
                maxLines = 4,
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field"),
                shape = RoundedCornerShape(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (inputText.isNotBlank() && !isBusy) NeonCyan else GlassSurfaceHigh)
                    .clickable(enabled = inputText.isNotBlank() && !isBusy) {
                        val toSend = inputText
                        inputText = ""
                        onSendMessage(toSend, selectedAgent)
                    }
                    .testTag("chat_send_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send message",
                    tint = if (inputText.isNotBlank() && !isBusy) OnNeonDark else TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = GlassSurface,
            title = { Text("Clear chat history?", color = TextPrimary) },
            text = { Text("This deletes saved messages from your workspace history.", color = TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        showClearDialog = false
                    },
                ) {
                    Text("Clear", color = NeonRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }

    if (taskDraftText != null) {
        val (initialTitle, draftAgent) = taskDraftText!!
        var draftTitle by remember(initialTitle) { mutableStateOf(initialTitle) }
        var category by remember { mutableStateOf(TaskCategory.MONTHLY) }
        AlertDialog(
            onDismissRequest = { taskDraftText = null },
            containerColor = GlassSurface,
            title = { Text("Save as Workspace Task", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it.take(160) },
                        label = { Text("Task title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaskCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.label) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (draftTitle.isNotBlank()) {
                            onAddTaskFromReply(draftTitle.trim(), category, draftAgent)
                            taskDraftText = null
                        }
                    },
                ) {
                    Text("Add Task", color = NeonCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { taskDraftText = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onCreateTask: () -> Unit,
    streaming: Boolean = false,
) {
    val isUser = message.roleEnum == MessageRole.USER
    val accent = agentColor(message.agentEnum)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 6.dp,
                        bottomEnd = if (isUser) 6.dp else 18.dp,
                    )
                )
                .background(if (isUser) NeonCyan.copy(alpha = 0.16f) else GlassSurface.copy(alpha = 0.9f))
                .border(
                    width = 1.dp,
                    color = if (isUser) NeonCyan.copy(alpha = 0.55f) else accent.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 6.dp,
                        bottomEnd = if (isUser) 6.dp else 18.dp,
                    ),
                )
                .padding(12.dp),
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isUser) {
                        AgentAvatar(agent = message.agentEnum, size = 22.dp)
                    }
                    Text(
                        text = if (isUser) "You → ${message.agentEnum.displayName.replace(" Agent", "")}" else message.agentEnum.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) NeonCyan else accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (streaming) {
                        NeonBadge(text = "LIVE", color = accent)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                )
                if (message.requiresApproval && !message.approvalNote.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NeonAmber.copy(alpha = 0.12f))
                            .border(1.dp, NeonAmber.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = NeonAmber,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = message.approvalNote.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonAmber,
                        )
                    }
                }
                if (!isUser && !streaming) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onCreateTask) {
                            Icon(Icons.Rounded.AddTask, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save as task", style = MaterialTheme.typography.labelSmall, color = accent)
                        }
                    }
                }
            }
        }
    }
}
