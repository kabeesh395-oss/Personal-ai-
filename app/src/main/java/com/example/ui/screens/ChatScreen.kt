package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgentId
import com.example.data.ChatMessage
import com.example.data.MessageRole
import com.example.data.TaskCategory
import com.example.local.LocalChatThreadEntity
import com.example.ui.components.AgentAvatar
import com.example.ui.components.ChatMarkdownView
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.agentColor
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import com.example.ui.theme.OnNeonDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ChatStreamState

private val QUICK_PROMPTS = listOf(
    AgentId.MANAGER to "Coordinate my tasks, study plan, and GitHub priorities for today.",
    AgentId.DAILY_TASK to "Give me today's prioritized tasks.",
    AgentId.STUDY to "Quiz me on binary search complexity with hints.",
    AgentId.CAREER to "Help me prepare an Unstop hackathon pitch checklist.",
    AgentId.GITHUB to "Review my GitHub repo polish checklist.",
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
    threads: List<LocalChatThreadEntity> = emptyList(),
    activeThreadId: String = "default",
    onSelectThread: (String) -> Unit = {},
    onCreateThread: (String) -> Unit = {},
    onRenameThread: (String, String) -> Unit = { _, _ -> },
    onDeleteThread: (String) -> Unit = {},
    onSendMessageWithAttachment: ((text: String, agent: AgentId, attachmentLabel: String?, attachmentPreview: String?) -> Unit)? = null,
    memoryEnabled: Boolean = true,
    modelBadgeLabel: String = "Auto Free",
    phase8PanelContent: (@Composable (currentPrompt: String, onSetPrompt: (String) -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var showNewThreadDialog by remember { mutableStateOf(false) }
    var renamingThread by remember { mutableStateOf<LocalChatThreadEntity?>(null) }
    var taskDraftText by remember { mutableStateOf<Pair<String, AgentId>?>(null) }
    var attachedLabel by remember { mutableStateOf<String?>(null) }
    var attachedContent by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val isBusy = streamState is ChatStreamState.Loading || streamState is ChatStreamState.Streaming

    // Zero-permission Android Storage Access Framework document picker
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            var fileName = "attachment"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) fileName = c.getString(0) ?: "attachment"
            }
            val mime = context.contentResolver.getType(uri).orEmpty()
            val preview = if (mime.startsWith("text/") || mime == "application/json" || fileName.endsWith(".md") || fileName.endsWith(".kt") || fileName.endsWith(".py")) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText().take(4000) }
                }.getOrNull()
            } else {
                "Binary file ($fileName) attached. Raw content is not automatically parsed; describe what you want help with."
            }
            attachedLabel = fileName
            attachedContent = preview
        }
    }

    val threadMessages = remember(messages, activeThreadId, threads) {
        if (threads.isEmpty()) messages else messages.filter { it.threadId == activeThreadId }
    }

    LaunchedEffect(pendingPrompt) {
        if (!pendingPrompt.isNullOrBlank() && !isBusy) {
            onSendMessage(pendingPrompt, selectedAgent)
            onConsumePendingPrompt()
        }
    }

    LaunchedEffect(threadMessages.size, streamState) {
        val total = threadMessages.size + if (streamState is ChatStreamState.Streaming || streamState is ChatStreamState.Loading) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("chat_screen"),
    ) {
        // Multi-Thread Conversation Bar (when threads are wired)
        if (threads.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GlassSurface.copy(alpha = 0.82f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { showNewThreadDialog = true }, modifier = Modifier.testTag("new_chat_thread_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = "New chat", tint = NeonCyan)
                }
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(threads, key = { it.id }) { thread ->
                        FilterChip(
                            selected = thread.id == activeThreadId,
                            onClick = { onSelectThread(thread.id) },
                            label = { Text(thread.title, maxLines = 1) },
                            trailingIcon = if (thread.id == activeThreadId) {
                                {
                                    Row {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Rename chat",
                                            modifier = Modifier.size(16.dp).clickable { renamingThread = thread },
                                        )
                                        if (threads.size > 1) {
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete chat",
                                                modifier = Modifier.size(16.dp).clickable { onDeleteThread(thread.id) },
                                            )
                                        }
                                    }
                                }
                            } else null,
                        )
                    }
                }
                NeonBadge(text = if (memoryEnabled) "MEM ON" else "MEM OFF", color = if (memoryEnabled) NeonEmerald else TextMuted)
            }
        }

        // Agent Selector Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GlassSurface.copy(alpha = 0.72f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(AgentId.entries) { agent ->
                    FilterChip(
                        selected = agent == selectedAgent,
                        onClick = { onSelectAgent(agent) },
                        leadingIcon = { AgentAvatar(agent = agent, size = 20.dp) },
                        label = { Text(agent.displayName.replace(" Agent", ""), maxLines = 1) },
                        modifier = Modifier.testTag("chat_agent_${agent.name.lowercase()}"),
                    )
                }
            }
            if (threadMessages.isNotEmpty()) {
                IconButton(onClick = { showClearDialog = true }) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear chat history", tint = TextSecondary)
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
            if (threadMessages.isEmpty() && streamState is ChatStreamState.Idle) {
                item {
                    GlassCard(glowColor = agentColor(selectedAgent), contentPadding = 18.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AgentAvatar(agent = selectedAgent, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedAgent.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("Model: $modelBadgeLabel · Markdown & code ready", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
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
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(prompt, style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                        NeonBadge(text = agent.displayName.replace(" Agent", ""), color = agentColor(agent))
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(threadMessages, key = { it.id }) { msg ->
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
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = agentColor(streamState.agent), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("${streamState.agent.displayName} is coordinating…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(streamState.message, style = MaterialTheme.typography.bodySmall, color = NeonRose, modifier = Modifier.weight(1f))
                            TextButton(onClick = onClearError) { Text("Dismiss", color = TextPrimary) }
                        }
                    }
                }
            }
        }

        // Attachment chip preview
        if (attachedLabel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GlassSurfaceHigh)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Attached: $attachedLabel", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                }
                IconButton(onClick = { attachedLabel = null; attachedContent = null }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", tint = TextSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (phase8PanelContent != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                phase8PanelContent(inputText) { newText -> inputText = newText }
            }
        }

        // Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GlassSurface.copy(alpha = 0.88f))
                .border(1.dp, GlassBorder.copy(alpha = 0.5f))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { docPicker.launch(arrayOf("text/*", "application/json", "application/pdf")) },
                enabled = !isBusy,
            ) {
                Icon(Icons.Rounded.AttachFile, contentDescription = "Attach file", tint = NeonCyan)
            }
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
                        val attLabel = attachedLabel
                        val attPrev = attachedContent
                        inputText = ""
                        attachedLabel = null
                        attachedContent = null
                        if (onSendMessageWithAttachment != null) {
                            onSendMessageWithAttachment(toSend, selectedAgent, attLabel, attPrev)
                        } else {
                            onSendMessage(toSend, selectedAgent)
                        }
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
            title = { Text("Clear current chat?", color = TextPrimary) },
            text = { Text("This deletes messages in this conversation.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = { onClearHistory(); showClearDialog = false }) {
                    Text("Clear", color = NeonRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("Cancel", color = TextSecondary) } },
        )
    }

    if (showNewThreadDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewThreadDialog = false },
            containerColor = GlassSurface,
            title = { Text("New Conversation", color = TextPrimary) },
            text = {
                OutlinedTextField(value = title, onValueChange = { title = it.take(80) }, label = { Text("Chat name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = { onCreateThread(title.ifBlank { "New Chat" }); showNewThreadDialog = false }) {
                    Text("Create", color = NeonCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showNewThreadDialog = false }) { Text("Cancel", color = TextSecondary) } },
        )
    }

    if (renamingThread != null) {
        val target = renamingThread!!
        var title by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renamingThread = null },
            containerColor = GlassSurface,
            title = { Text("Rename Chat", color = TextPrimary) },
            text = {
                OutlinedTextField(value = title, onValueChange = { title = it.take(80) }, label = { Text("New title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(enabled = title.isNotBlank(), onClick = { onRenameThread(target.id, title); renamingThread = null }) {
                    Text("Rename", color = NeonCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { renamingThread = null }) { Text("Cancel", color = TextSecondary) } },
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
                    OutlinedTextField(value = draftTitle, onValueChange = { draftTitle = it.take(160) }, label = { Text("Task title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaskCategory.entries.forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (draftTitle.isNotBlank()) {
                        onAddTaskFromReply(draftTitle.trim(), category, draftAgent)
                        taskDraftText = null
                    }
                }) { Text("Add Task", color = NeonCyan, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { taskDraftText = null }) { Text("Cancel", color = TextSecondary) } },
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isUser) AgentAvatar(agent = message.agentEnum, size = 22.dp)
                    Text(
                        text = if (isUser) "You → ${message.agentEnum.displayName.replace(" Agent", "")}" else message.agentEnum.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) NeonCyan else accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (streaming) NeonBadge(text = "LIVE", color = accent)
                }
                if (!message.attachmentLabel.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    NeonBadge(text = "FILE: ${message.attachmentLabel}", color = NeonCyan)
                }
                Spacer(Modifier.height(6.dp))
                if (isUser) {
                    Text(message.content, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                } else {
                    ChatMarkdownView(raw = message.content, accent = accent)
                }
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
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(message.approvalNote.orEmpty(), style = MaterialTheme.typography.labelSmall, color = NeonAmber)
                    }
                }
                if (!isUser && !streaming) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
