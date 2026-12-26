package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.data.chatUnavailableReason
import com.example.data.cloudConfigured
import com.example.ui.components.PersonalMark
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
import androidx.compose.foundation.text.selection.SelectionContainer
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
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonRose
import com.example.ui.theme.OnNeonDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ChatStreamState

private val QUICK_PROMPTS = listOf(
    AgentId.MANAGER to "Help me plan the next hour",
    AgentId.STUDY to "Explain binary search with an example",
    AgentId.CAREER to "Practice an interview question with me",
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
    allowsOnline: Boolean = true,
    configured: Boolean = cloudConfigured(),
    onOpenSettings: () -> Unit = {},
    phase8PanelContent: (@Composable (currentPrompt: String, onSetPrompt: (String) -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    val unavailable = chatUnavailableReason(configured, allowsOnline)
    var inputText by rememberSaveable(activeThreadId) { mutableStateOf("") }
    var lastQuestion by remember(activeThreadId) { mutableStateOf("") }
    var toolsOpen by rememberSaveable { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showNewThreadDialog by remember { mutableStateOf(false) }
    var renamingThread by remember { mutableStateOf<LocalChatThreadEntity?>(null) }
    var taskDraftText by remember { mutableStateOf<Pair<String, AgentId>?>(null) }
    var attachedLabel by remember(activeThreadId) { mutableStateOf<String?>(null) }
    var attachedContent by remember(activeThreadId) { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val isBusy = streamState is ChatStreamState.Loading || streamState is ChatStreamState.Streaming ||
        streamState is ChatStreamState.UnsavedReply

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
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader -> CharArray(4000).let { buffer -> String(buffer, 0, reader.read(buffer).coerceAtLeast(0)) } }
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

    LaunchedEffect(pendingPrompt, isBusy) {
        if (!pendingPrompt.isNullOrBlank() && !isBusy) {
            if (unavailable == null) {
                lastQuestion = pendingPrompt
                onSendMessage(pendingPrompt, selectedAgent)
            } else {
                inputText = pendingPrompt
            }
            onConsumePendingPrompt()
        }
    }

    LaunchedEffect(threadMessages.size, streamState) {
        val total = threadMessages.size + if (streamState is ChatStreamState.Idle) 0 else 1
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding().testTag("chat_screen"),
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
                if (!memoryEnabled) Text("Memory off", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }

        // Agent Selector Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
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
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(12.dp))
                        PersonalMark(Modifier.size(70.dp))
                        Spacer(Modifier.height(16.dp))
                        Text("What’s on your mind?", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                        Spacer(Modifier.height(20.dp))
                        if (unavailable == null) {
                            QUICK_PROMPTS.forEach { (agent, prompt) ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                        .background(GlassSurface).clickable {
                                            onSelectAgent(agent)
                                            inputText = prompt
                                        }.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AgentAvatar(agent, size = 24.dp)
                                    Text(prompt, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                }
                                Spacer(Modifier.height(8.dp))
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
                            Text("${streamState.agent.displayName} is thinking…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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

            if (streamState is ChatStreamState.UnsavedReply) {
                item(key = "unsaved_reply") {
                    GlassCard(glowColor = NeonRose, contentPadding = 12.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Reply not saved to cloud history. Copy it before dismissing.",
                                color = NeonRose, style = MaterialTheme.typography.bodySmall)
                            SelectionContainer {
                                ChatMarkdownView(raw = streamState.text, accent = agentColor(streamState.agent))
                            }
                            TextButton(onClick = onClearError) { Text("Dismiss") }
                        }
                    }
                }
            }

            if (streamState is ChatStreamState.Error) {
                item(key = "stream_error") {
                    GlassCard(glowColor = NeonRose, contentPadding = 12.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(streamState.message, style = MaterialTheme.typography.bodySmall, color = NeonRose, modifier = Modifier.weight(1f))
                            Column {
                                val retryQuestion = streamState.retryText ?: lastQuestion
                                if (retryQuestion.isNotEmpty() && inputText.isBlank()) {
                                    TextButton(onClick = { inputText = retryQuestion; onClearError() }) {
                                        Text("Edit question")
                                    }
                                }
                                TextButton(onClick = onClearError) { Text("Dismiss", color = TextPrimary) }
                            }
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

        if (unavailable != null) {
            Row(Modifier.fillMaxWidth().background(GlassSurface).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(unavailable, color = TextPrimary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (configured) TextButton(onClick = onOpenSettings) { Text("Settings") }
            }
        }
        if (toolsOpen && unavailable == null && phase8PanelContent != null) {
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
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(GlassSurface)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (phase8PanelContent != null && unavailable == null) {
                IconButton(onClick = { toolsOpen = !toolsOpen }) {
                    Icon(if (toolsOpen) Icons.Rounded.Close else Icons.Rounded.Add, contentDescription = if (toolsOpen) "Close tools" else "Voice, files and plans", tint = NeonCyan)
                }
            }
            if (onSendMessageWithAttachment != null && (toolsOpen || phase8PanelContent == null) && unavailable == null) {
                IconButton(onClick = { docPicker.launch(arrayOf("text/*", "application/json")) }, enabled = !isBusy) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = "Attach text", tint = NeonCyan)
                }
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask anything…", maxLines = 1) },
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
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
                    .background(if (inputText.isNotBlank() && !isBusy && unavailable == null) NeonCyan else GlassSurfaceHigh)
                    .clickable(enabled = inputText.isNotBlank() && !isBusy && unavailable == null) {
                        val toSend = inputText.trim()
                        lastQuestion = toSend
                        toolsOpen = false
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
                    tint = if (inputText.isNotBlank() && !isBusy && unavailable == null) OnNeonDark else TextSecondary,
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
                .padding(14.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isUser) AgentAvatar(agent = message.agentEnum, size = 22.dp)
                    Text(
                        text = if (isUser) "You" else message.agentEnum.displayName.removeSuffix(" Agent"),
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
