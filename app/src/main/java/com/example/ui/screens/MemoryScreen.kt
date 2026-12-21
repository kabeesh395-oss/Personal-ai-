package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.example.data.DefaultAgentMemoryPermissions
import com.example.data.MemoryCategory
import com.example.data.MemoryConfidence
import com.example.local.LocalAgentMemoryPermissionEntity
import com.example.local.LocalPersonalMemoryEntity
import com.example.local.LocalStudyMistakeEntity
import com.example.study.PersonalizedStudyPlan
import com.example.ui.components.AgentAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.components.agentColor
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryScreen(
    memories: List<LocalPersonalMemoryEntity>,
    permissions: List<LocalAgentMemoryPermissionEntity>,
    studyMistakes: List<LocalStudyMistakeEntity>,
    studyPlan: PersonalizedStudyPlan,
    memoryEnabled: Boolean,
    localOnlyLabel: String = "Device-local SQLite",
    onToggleMemoryEnabled: (Boolean) -> Unit,
    onSaveMemory: (
        id: String?,
        category: MemoryCategory,
        title: String,
        content: String,
        confidence: MemoryConfidence,
        tagsCsv: String,
        pinned: Boolean,
    ) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAllMemories: () -> Unit,
    onExportMemories: () -> Unit,
    onUpdatePermission: (
        agent: AgentId,
        canReadMemory: Boolean,
        allowedCategories: Set<String>,
        canReadChatHistory: Boolean,
        canReadStudyWeakness: Boolean,
        canReadProjects: Boolean,
    ) -> Unit,
    onResolveMistake: (String, Boolean) -> Unit,
    onPracticeWithStudyAgent: (String) -> Unit,
    syncMetaMap: Map<String, com.example.local.LocalMemorySyncMetaEntity> = emptyMap(),
    isSyncing: Boolean = false,
    lastSyncSummary: String = "Not synced yet",
    onToggleSyncApproval: (LocalPersonalMemoryEntity, Boolean) -> Unit = { _, _ -> },
    onSyncNow: () -> Unit = {},
) {
    var activeTab by remember { mutableStateOf("MEMORIES") } // MEMORIES | ACCESS | WEAK_TOPICS
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var editingMemory by remember { mutableStateOf<LocalPersonalMemoryEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<LocalPersonalMemoryEntity?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }

    val filteredMemories = remember(memories, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        memories.filter { mem ->
            val catOk = selectedCategory == null || mem.category == selectedCategory!!.name
            val qOk = q.isEmpty() ||
                mem.title.lowercase().contains(q) ||
                mem.content.lowercase().contains(q) ||
                mem.tagsCsv.lowercase().contains(q)
            catOk && qOk
        }
    }

    val permByAgent = permissions.associateBy { it.agentId }
    val unresolvedMistakeCount = studyMistakes.count { !it.resolved }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("memory_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header & Privacy Controls
        item {
            GlassCard(glowColor = NeonPurple, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Personal Memory", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    }
                    NeonBadge(
                        text = if (memoryEnabled) "${memories.size} SAVED" else "PAUSED",
                        color = if (memoryEnabled) NeonEmerald else NeonAmber,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "$localOnlyLabel. Passwords, API keys, and tokens are blocked automatically. Authorized agents only see categories you allow.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Use Long-Term Memory in AI", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text(
                            text = if (memoryEnabled) "Injects confirmed facts & relevant context" else "Disabled — zero memories sent to AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                    Switch(
                        checked = memoryEnabled,
                        onCheckedChange = onToggleMemoryEnabled,
                        modifier = Modifier.testTag("memory_master_switch"),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NeonButton(
                        text = "Add Memory",
                        icon = Icons.Rounded.Add,
                        onClick = { showAddDialog = true },
                        modifier = Modifier.weight(1f).testTag("add_memory_button"),
                    )
                    IconButton(
                        onClick = onExportMemories,
                        modifier = Modifier.testTag("export_memory_button"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export memories JSON", tint = NeonCyan)
                    }
                    IconButton(
                        onClick = { showClearAllDialog = true },
                        enabled = memories.isNotEmpty(),
                        modifier = Modifier.testTag("clear_all_memories_button"),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear all memories",
                            tint = if (memories.isNotEmpty()) NeonRose else TextMuted,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Cloud Sync: $lastSyncSummary",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        modifier = Modifier.testTag("memory_sync_now_button"),
                    ) {
                        Text(
                            if (isSyncing) "Syncing..." else "Sync Now",
                            color = NeonEmerald,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Sub-tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = activeTab == "MEMORIES",
                        onClick = { activeTab = "MEMORIES" },
                        label = { Text("Memories (${memories.size})") },
                        modifier = Modifier.testTag("memory_tab_memories"),
                    )
                }
                item {
                    FilterChip(
                        selected = activeTab == "ACCESS",
                        onClick = { activeTab = "ACCESS" },
                        label = { Text("Agent Access") },
                        modifier = Modifier.testTag("memory_tab_access"),
                    )
                }
                item {
                    FilterChip(
                        selected = activeTab == "WEAK_TOPICS",
                        onClick = { activeTab = "WEAK_TOPICS" },
                        label = { Text("Weak Topics ($unresolvedMistakeCount)") },
                        modifier = Modifier.testTag("memory_tab_weak_topics"),
                    )
                }
            }
        }

        when (activeTab) {
            "MEMORIES" -> {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(100) },
                        label = { Text("Search memories, notes, or tags") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = NeonCyan) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("memory_search_input"),
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("All") },
                            )
                        }
                        items(MemoryCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat.shortLabel) },
                            )
                        }
                    }
                }
                if (filteredMemories.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = if (memories.isEmpty()) "No saved memories yet" else "No matching memories",
                            message = if (memories.isEmpty()) {
                                "Save preferences, learning goals, technical skills, career targets, or key project decisions so your AI stops asking twice."
                            } else {
                                "Try clearing your search or category filter."
                            },
                            actionLabel = "Add Memory",
                            onAction = { showAddDialog = true },
                            icon = Icons.Rounded.Psychology,
                        )
                    }
                } else {
                    items(filteredMemories, key = { it.id }) { mem ->
                        val cat = MemoryCategory.fromRaw(mem.category)
                        val isConfirmed = mem.confidence == MemoryConfidence.CONFIRMED.name
                        GlassCard(
                            glowColor = if (mem.pinned) NeonAmber else if (isConfirmed) NeonCyan else NeonPurple,
                            contentPadding = 14.dp,
                            modifier = Modifier.testTag("memory_item_card_${mem.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    NeonBadge(text = cat.shortLabel.uppercase(), color = NeonCyan)
                                    NeonBadge(
                                        text = if (isConfirmed) "CONFIRMED" else "ASSUMPTION",
                                        color = if (isConfirmed) NeonEmerald else NeonAmber,
                                    )
                                    val syncMeta = syncMetaMap[mem.id]
                                    val syncLabel = when (syncMeta?.syncState) {
                                        "SYNCED" -> "SYNCED"
                                        "PENDING_UPLOAD" -> "PENDING"
                                        "CONFLICT" -> "CONFLICT"
                                        else -> "LOCAL"
                                    }
                                    val syncColor = when (syncMeta?.syncState) {
                                        "SYNCED" -> NeonEmerald
                                        "PENDING_UPLOAD" -> NeonCyan
                                        "CONFLICT" -> NeonRose
                                        else -> TextMuted
                                    }
                                    NeonBadge(text = syncLabel, color = syncColor)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onTogglePin(mem.id) }) {
                                        Icon(
                                            Icons.Rounded.PushPin,
                                            contentDescription = if (mem.pinned) "Unpin memory" else "Pin memory",
                                            tint = if (mem.pinned) NeonAmber else TextMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = { editingMemory = mem }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit memory", tint = NeonCyan, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { pendingDelete = mem }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete memory", tint = NeonRose, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            val cardSyncMeta = syncMetaMap[mem.id]
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = cardSyncMeta?.conflictNote?.ifBlank { null }
                                        ?: if (cardSyncMeta?.userApprovedSync == true) "Approved for cloud sync" else "Device-local only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (cardSyncMeta?.syncState == "CONFLICT") NeonAmber else TextMuted,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    checked = cardSyncMeta?.userApprovedSync == true,
                                    onCheckedChange = { approved -> onToggleSyncApproval(mem, approved) },
                                )
                            }
                            Text(
                                text = mem.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = mem.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            if (mem.tagsCsv.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Tags: ${mem.tagsCsv}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                            }
                        }
                    }
                }
            }

            "ACCESS" -> {
                item {
                    GlassCard(glowColor = NeonCyan, contentPadding = 12.dp) {
                        Text(
                            text = "Permission boundaries define exactly which memory categories and workspace signals each agent may read. Unauthorized categories are never sent to that agent.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
                items(AgentId.entries, key = { it.name }) { agent ->
                    val perm = permByAgent[agent.name] ?: DefaultAgentMemoryPermissions.defaultFor(agent)
                    var expanded by remember(agent) { mutableStateOf(false) }
                    val accent = agentColor(agent)
                    GlassCard(glowColor = accent, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                AgentAvatar(agent = agent, size = 34.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(agent.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(
                                        text = "${perm.allowedCategories.size}/${MemoryCategory.entries.size} categories",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (perm.canReadMemory) NeonEmerald else TextMuted,
                                    )
                                }
                            }
                            Switch(
                                checked = perm.canReadMemory,
                                onCheckedChange = { enabled ->
                                    onUpdatePermission(
                                        agent,
                                        enabled,
                                        perm.allowedCategories,
                                        perm.canReadChatHistory,
                                        perm.canReadStudyWeakness,
                                        perm.canReadProjects,
                                    )
                                },
                                modifier = Modifier.testTag("agent_mem_switch_${agent.name.lowercase()}"),
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { expanded = !expanded }) {
                                Text(if (expanded) "Hide Scope" else "Edit Scope", color = accent)
                            }
                        }
                        AnimatedVisibility(visible = expanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Allowed Memory Categories:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    MemoryCategory.entries.forEach { cat ->
                                        val isAllowed = cat.name in perm.allowedCategories
                                        FilterChip(
                                            selected = isAllowed,
                                            onClick = {
                                                val updated = perm.allowedCategories.toMutableSet()
                                                if (isAllowed) updated.remove(cat.name) else updated.add(cat.name)
                                                onUpdatePermission(
                                                    agent,
                                                    perm.canReadMemory,
                                                    updated,
                                                    perm.canReadChatHistory,
                                                    perm.canReadStudyWeakness,
                                                    perm.canReadProjects,
                                                )
                                            },
                                            label = { Text(cat.shortLabel, style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                                PermissionToggleRow(
                                    label = "Read past chat snippets",
                                    checked = perm.canReadChatHistory,
                                    onToggle = {
                                        onUpdatePermission(agent, perm.canReadMemory, perm.allowedCategories, it, perm.canReadStudyWeakness, perm.canReadProjects)
                                    },
                                )
                                PermissionToggleRow(
                                    label = "Read study weak topics & mistakes",
                                    checked = perm.canReadStudyWeakness,
                                    onToggle = {
                                        onUpdatePermission(agent, perm.canReadMemory, perm.allowedCategories, perm.canReadChatHistory, it, perm.canReadProjects)
                                    },
                                )
                                PermissionToggleRow(
                                    label = "Read monitored GitHub projects",
                                    checked = perm.canReadProjects,
                                    onToggle = {
                                        onUpdatePermission(agent, perm.canReadMemory, perm.allowedCategories, perm.canReadChatHistory, perm.canReadStudyWeakness, it)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            "WEAK_TOPICS" -> {
                item {
                    GlassCard(glowColor = NeonPurple, contentPadding = 14.dp) {
                        Text("Adaptive Study Levels", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        studyPlan.trackLevels.forEach { rec ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.track.displayName, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                    Text(rec.guidance, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                Spacer(Modifier.width(8.dp))
                                NeonBadge(
                                    text = rec.level,
                                    color = when (rec.level) {
                                        "CHALLENGE" -> NeonEmerald
                                        "INTERMEDIATE" -> NeonCyan
                                        else -> NeonAmber
                                    },
                                )
                            }
                        }
                        if (studyPlan.revisionPrompt != null) {
                            Spacer(Modifier.height(10.dp))
                            NeonButton(
                                text = "Generate Personalized Revision",
                                icon = Icons.Rounded.AutoAwesome,
                                onClick = { onPracticeWithStudyAgent(studyPlan.revisionPrompt) },
                                modifier = Modifier.fillMaxWidth().testTag("memory_revision_button"),
                            )
                        }
                    }
                }
                if (studyMistakes.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No mistakes logged yet",
                            message = "Missed quiz answers inside Study lessons are automatically saved here so the Study Agent can target your exact weak spots.",
                            actionLabel = "Ask Study Agent",
                            onAction = {
                                onPracticeWithStudyAgent("Give me a quick diagnostic warmup across Python, DSA, and AI concepts.")
                            },
                            icon = Icons.Rounded.CheckCircle,
                        )
                    }
                } else {
                    items(studyMistakes, key = { it.id }) { mk ->
                        GlassCard(
                            glowColor = if (mk.resolved) NeonEmerald else NeonRose,
                            contentPadding = 12.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        NeonBadge(text = mk.trackName.uppercase(), color = NeonCyan)
                                        NeonBadge(
                                            text = if (mk.resolved) "RESOLVED" else "MISSED ${mk.mistakeCount}x",
                                            color = if (mk.resolved) NeonEmerald else NeonRose,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(mk.stepTitle, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(mk.wrongExplanation, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                TextButton(onClick = { onResolveMistake(mk.id, !mk.resolved) }) {
                                    Text(if (mk.resolved) "Reopen" else "Resolve", color = NeonEmerald)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showAddDialog || editingMemory != null) {
        MemoryEditorDialog(
            initial = editingMemory,
            onDismiss = {
                showAddDialog = false
                editingMemory = null
            },
            onSave = { category, title, content, confidence, tagsCsv, pinned ->
                onSaveMemory(editingMemory?.id, category, title, content, confidence, tagsCsv, pinned)
                showAddDialog = false
                editingMemory = null
            },
        )
    }

    pendingDelete?.let { mem ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete memory?") },
            text = { Text("Remove \"${mem.title}\" permanently from local memory? Agents will no longer see it.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMemory(mem.id)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_memory_button"),
                ) {
                    Text("Delete", color = NeonRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Clear all saved memories?") },
            text = { Text("This permanently deletes all ${memories.size} personal memories from this device. Export JSON first if you want a backup.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllMemories()
                        showClearAllDialog = false
                    },
                    modifier = Modifier.testTag("confirm_clear_memories_button"),
                ) {
                    Text("Clear All", color = NeonRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PermissionToggleRow(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryEditorDialog(
    initial: LocalPersonalMemoryEntity?,
    onDismiss: () -> Unit,
    onSave: (MemoryCategory, String, String, MemoryConfidence, String, Boolean) -> Unit,
) {
    var category by remember(initial) { mutableStateOf(MemoryCategory.fromRaw(initial?.category)) }
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember(initial) { mutableStateOf(initial?.content.orEmpty()) }
    var confidence by remember(initial) { mutableStateOf(MemoryConfidence.fromRaw(initial?.confidence)) }
    var tags by remember(initial) { mutableStateOf(initial?.tagsCsv.orEmpty()) }
    var pinned by remember(initial) { mutableStateOf(initial?.pinned ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Personal Memory" else "Edit Memory") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Category", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Short title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("memory_title_input"),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(1200) },
                    label = { Text("Memory fact or preference (no passwords/keys)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("memory_content_input"),
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it.take(200) },
                    label = { Text("Tags (comma-separated, optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MemoryConfidence.entries.forEach { conf ->
                        FilterChip(
                            selected = confidence == conf,
                            onClick = { confidence = conf },
                            label = { Text(conf.label) },
                        )
                    }
                }
                PermissionToggleRow(label = "Pin as high-priority reminder", checked = pinned, onToggle = { pinned = it })
                val scanResult = remember(title, content, tags) {
                    com.example.data.MemorySecretGuard.scanWithWarnings(title, content, tags)
                }
                when (scanResult) {
                    is com.example.data.SecretScanResult.Blocked -> Text(
                        text = "Blocked: ${scanResult.reason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonRose,
                    )
                    is com.example.data.SecretScanResult.Warning -> Text(
                        text = "Warning: ${scanResult.reason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonAmber,
                    )
                    com.example.data.SecretScanResult.Safe -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(category, title, content, confidence, tags, pinned) },
                enabled = title.isNotBlank() && content.isNotBlank() &&
                    com.example.data.MemorySecretGuard.scan(title, content, tags) !is com.example.data.SecretScanResult.Blocked,
                modifier = Modifier.testTag("save_memory_button"),
            ) {
                Text("Save", color = NeonCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
