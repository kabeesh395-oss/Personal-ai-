package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.AgentId
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.WorkspaceTask
import com.example.data.nextMonthKey
import com.example.data.previousMonthKey
import com.example.local.LocalTaskHistoryEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.agentColor
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.OnNeonDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TasksScreen(
    tasks: List<WorkspaceTask>,
    activeMonthKey: String,
    onCreateTask: (
        title: String,
        description: String?,
        category: TaskCategory,
        recurrence: TaskRecurrence,
        customDays: String?,
        priority: TaskPriority,
        deadline: String?,
        agent: AgentId,
    ) -> Unit,
    onUpdateTask: (
        taskId: String,
        title: String,
        description: String?,
        recurrence: TaskRecurrence,
        customDays: String?,
        priority: TaskPriority,
        deadline: String?,
        agent: AgentId,
    ) -> Unit,
    onToggleComplete: (WorkspaceTask) -> Unit,
    onTogglePaused: (WorkspaceTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onArchiveAndRollOver: (targetMonthKey: String, createStarterTasks: Boolean) -> Unit,
    localOnlyMode: Boolean = false,
    taskHistory: List<LocalTaskHistoryEntity> = emptyList(),
) {
    var selectedTab by remember { mutableStateOf(TaskCategory.PERMANENT) }
    var monthlyFilter by remember { mutableStateOf("ACTIVE") } // ACTIVE | PREV | ARCHIVED
    var showHistory by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<WorkspaceTask?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRollOverDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<WorkspaceTask?>(null) }

    val prevMonthKey = remember(activeMonthKey) { previousMonthKey(activeMonthKey) }
    val showArchivedMonthly = monthlyFilter != "ACTIVE"

    val permanentTasks = tasks
        .filter { it.categoryEnum == TaskCategory.PERMANENT }
        .sortedWith(compareBy({ it.paused }, { it.completed }, { it.priorityEnum.sortOrder }))

    val monthlyTasks = tasks
        .filter { task ->
            task.categoryEnum == TaskCategory.MONTHLY && when (monthlyFilter) {
                "ACTIVE" -> !task.archived
                "PREV" -> task.archived && task.monthKey == prevMonthKey
                else -> task.archived
            }
        }
        .sortedWith(compareBy({ it.completed }, { it.priorityEnum.sortOrder }))

    val archivedCount = tasks.count { it.categoryEnum == TaskCategory.MONTHLY && it.archived }
    val prevMonthCount = tasks.count { it.categoryEnum == TaskCategory.MONTHLY && it.archived && it.monthKey == prevMonthKey }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (!showArchivedMonthly || selectedTab == TaskCategory.PERMANENT) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = if (selectedTab == TaskCategory.PERMANENT) NeonCyan else NeonPurple,
                    contentColor = if (selectedTab == TaskCategory.PERMANENT) OnNeonDark else TextPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("add_task_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add task")
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TabRow(
                selectedTabIndex = if (selectedTab == TaskCategory.PERMANENT) 0 else 1,
                containerColor = GlassSurface.copy(alpha = 0.7f),
                contentColor = NeonCyan,
            ) {
                Tab(
                    selected = selectedTab == TaskCategory.PERMANENT,
                    onClick = { selectedTab = TaskCategory.PERMANENT },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Permanent (${permanentTasks.size})")
                        }
                    },
                    modifier = Modifier.testTag("tab_permanent_tasks"),
                )
                Tab(
                    selected = selectedTab == TaskCategory.MONTHLY,
                    onClick = { selectedTab = TaskCategory.MONTHLY },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Monthly (${tasks.count { it.categoryEnum == TaskCategory.MONTHLY && !it.archived }})")
                        }
                    },
                    modifier = Modifier.testTag("tab_monthly_tasks"),
                )
            }

            if (selectedTab == TaskCategory.MONTHLY) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = monthlyFilter == "ACTIVE",
                                onClick = { monthlyFilter = "ACTIVE" },
                                label = { Text("Active ($activeMonthKey)") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = monthlyFilter == "PREV",
                                onClick = { monthlyFilter = "PREV" },
                                label = { Text("Prev $prevMonthKey ($prevMonthCount)") },
                            )
                        }
                        item {
                            FilterChip(
                                selected = monthlyFilter == "ARCHIVED",
                                onClick = { monthlyFilter = "ARCHIVED" },
                                label = { Text("All Archived ($archivedCount)") },
                            )
                        }
                    }
                    IconButton(
                        onClick = { showRollOverDialog = true },
                        modifier = Modifier.testTag("rollover_month_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Archive,
                            contentDescription = "Archive month and start new cycle",
                            tint = NeonPurple,
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    GlassCard(
                        glowColor = if (selectedTab == TaskCategory.PERMANENT) NeonCyan else NeonPurple,
                        contentPadding = 12.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (selectedTab == TaskCategory.PERMANENT) {
                                    "Permanent tasks stay active across every month until paused or deleted."
                                } else {
                                    "Monthly rollover archives completed and incomplete tasks while keeping Permanent tasks untouched."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            if (selectedTab == TaskCategory.PERMANENT && taskHistory.isNotEmpty()) {
                                TextButton(onClick = { showHistory = !showHistory }) {
                                    Text(
                                        if (showHistory) "Hide Log" else "History (${taskHistory.size})",
                                        color = NeonCyan,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedTab == TaskCategory.PERMANENT && showHistory && taskHistory.isNotEmpty()) {
                    item {
                        GlassCard(glowColor = NeonEmerald, contentPadding = 12.dp) {
                            Text(
                                text = "Recent Completion & Action History",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            taskHistory.take(15).forEach { entry ->
                                val color = when (entry.action) {
                                    "COMPLETED" -> NeonEmerald
                                    "PAUSED" -> NeonAmber
                                    "ARCHIVED" -> NeonPurple
                                    else -> TextSecondary
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${entry.dateKey} · ${entry.taskTitle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = entry.action,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                val listToDisplay = if (selectedTab == TaskCategory.PERMANENT) permanentTasks else monthlyTasks

                if (listToDisplay.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = if (selectedTab == TaskCategory.PERMANENT) {
                                "No permanent tasks yet"
                            } else if (showArchivedMonthly) {
                                "No archived monthly tasks"
                            } else {
                                "No active monthly tasks for $activeMonthKey"
                            },
                            message = if (selectedTab == TaskCategory.PERMANENT) {
                                "Create daily, weekly, or custom recurring habits to build durable streaks."
                            } else {
                                "Tap + to add monthly goals with deadlines and priorities."
                            },
                            actionLabel = if (!showArchivedMonthly || selectedTab == TaskCategory.PERMANENT) "Add Task" else null,
                            onAction = { showCreateDialog = true },
                        )
                    }
                } else {
                    items(listToDisplay, key = { it.id }) { task ->
                        TaskManagementCard(
                            task = task,
                            onToggleComplete = { onToggleComplete(task) },
                            onTogglePaused = { onTogglePaused(task) },
                            onEdit = { editingTask = task },
                            onDelete = { pendingDelete = task },
                            localOnlyMode = localOnlyMode,
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingTask != null) {
        val current = editingTask
        TaskEditorDialog(
            initialCategory = current?.categoryEnum ?: selectedTab,
            existingTask = current,
            onDismiss = {
                showCreateDialog = false
                editingTask = null
            },
            onSave = { title, desc, cat, rec, customDays, priority, deadline, agent ->
                if (current == null) {
                    onCreateTask(title, desc, cat, rec, customDays, priority, deadline, agent)
                } else {
                    onUpdateTask(current.id, title, desc, rec, customDays, priority, deadline, agent)
                }
                showCreateDialog = false
                editingTask = null
            },
            localOnlyMode = localOnlyMode,
        )
    }

    if (showRollOverDialog) {
        MonthlyRolloverDialog(
            currentMonthKey = activeMonthKey,
            onDismiss = { showRollOverDialog = false },
            onConfirm = { nextKey, seedTemplates ->
                onArchiveAndRollOver(nextKey, seedTemplates)
                showRollOverDialog = false
            },
        )
    }

    if (pendingDelete != null) {
        val task = pendingDelete!!
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = GlassSurface,
            title = { Text("Delete task?", color = TextPrimary) },
            text = {
                Text(
                    if (localOnlyMode) {
                        "\"${task.title}\" will be permanently removed from your local database."
                    } else {
                        "\"${task.title}\" will be permanently removed from Firestore."
                    },
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTask(task.id)
                        pendingDelete = null
                    },
                ) {
                    Text("Delete", color = NeonRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun TaskManagementCard(
    task: WorkspaceTask,
    onToggleComplete: () -> Unit,
    onTogglePaused: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    localOnlyMode: Boolean = false,
) {
    val priorityColor = when (task.priorityEnum) {
        TaskPriority.HIGH -> NeonRose
        TaskPriority.MEDIUM -> NeonAmber
        TaskPriority.LOW -> NeonEmerald
    }
    val isPermanent = task.categoryEnum == TaskCategory.PERMANENT

    GlassCard(
        glowColor = when {
            task.paused -> null
            task.completed -> NeonEmerald
            isPermanent -> NeonCyan
            else -> NeonPurple
        },
        contentPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            IconButton(
                onClick = onToggleComplete,
                enabled = !task.archived && !task.paused,
            ) {
                Icon(
                    imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (task.completed) "Mark incomplete" else "Mark complete",
                    tint = when {
                        task.paused -> TextMuted
                        task.completed -> NeonEmerald
                        else -> if (isPermanent) NeonCyan else NeonPurple
                    },
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(modifier = Modifier.weight(1f).padding(top = 6.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.completed || task.paused) TextMuted else TextPrimary,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                )
                if (!task.description.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = task.description.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NeonBadge(text = task.priorityEnum.label, color = priorityColor)
                    if (isPermanent) {
                        val recLabel = if (task.recurrenceEnum == TaskRecurrence.CUSTOM && !task.customDays.isNullOrBlank()) {
                            task.customDays.orEmpty()
                        } else {
                            task.recurrenceEnum.label
                        }
                        NeonBadge(text = recLabel, color = NeonCyan)
                        if (task.paused) {
                            NeonBadge(text = "PAUSED", color = TextMuted)
                        }
                    } else {
                        NeonBadge(text = task.monthKey.ifBlank { "Cycle" }, color = NeonPurple)
                        if (!task.deadline.isNullOrBlank()) {
                            NeonBadge(text = "Due ${task.deadline}", color = NeonAmber)
                        }
                        if (task.archived) {
                            NeonBadge(text = "ARCHIVED", color = TextMuted)
                        }
                    }
                }
                if (isPermanent) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = NeonAmber,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Streak: ${task.streakCount}  ·  Best: ${task.bestStreak}  ·  ",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = task.agentEnum.displayName.replace(" Agent", ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = agentColor(task.agentEnum),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isPermanent) {
                IconButton(onClick = onTogglePaused) {
                    Icon(
                        imageVector = if (task.paused) Icons.Rounded.PlayCircleOutline else Icons.Rounded.PauseCircleOutline,
                        contentDescription = if (task.paused) "Resume task" else "Pause task",
                        tint = if (task.paused) NeonEmerald else NeonAmber,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (!task.archived) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit task", tint = NeonCyan, modifier = Modifier.size(20.dp))
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task", tint = NeonRose, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun TaskEditorDialog(
    initialCategory: TaskCategory,
    existingTask: WorkspaceTask?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String?,
        category: TaskCategory,
        recurrence: TaskRecurrence,
        customDays: String?,
        priority: TaskPriority,
        deadline: String?,
        agent: AgentId,
    ) -> Unit,
    localOnlyMode: Boolean = false,
) {
    var title by remember { mutableStateOf(existingTask?.title.orEmpty()) }
    var description by remember { mutableStateOf(existingTask?.description.orEmpty()) }
    var category by remember { mutableStateOf(existingTask?.categoryEnum ?: initialCategory) }
    var recurrence by remember { mutableStateOf(existingTask?.recurrenceEnum ?: TaskRecurrence.DAILY) }
    var customDays by remember { mutableStateOf(existingTask?.customDays.orEmpty()) }
    var priority by remember { mutableStateOf(existingTask?.priorityEnum ?: TaskPriority.MEDIUM) }
    var deadline by remember { mutableStateOf(existingTask?.deadline.orEmpty()) }
    var agent by remember { mutableStateOf(existingTask?.agentEnum ?: AgentId.DAILY_TASK) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = {
            Text(
                if (existingTask == null) "New ${category.label} Task" else "Edit Task",
                color = TextPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existingTask == null) {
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
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(160) },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1000) },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Priority", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) },
                        )
                    }
                }
                if (category == TaskCategory.PERMANENT) {
                    Text("Recurrence", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(TaskRecurrence.DAILY, TaskRecurrence.WEEKLY, TaskRecurrence.CUSTOM)) { rec ->
                            FilterChip(
                                selected = recurrence == rec,
                                onClick = { recurrence = rec },
                                label = { Text(rec.label) },
                            )
                        }
                    }
                    if (recurrence == TaskRecurrence.CUSTOM) {
                        OutlinedTextField(
                            value = customDays,
                            onValueChange = { customDays = it.take(80) },
                            label = { Text("Custom schedule (e.g. Mon, Wed, Fri)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = deadline,
                        onValueChange = { deadline = it.take(20) },
                        label = { Text("Deadline (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text("Assigned Agent", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AgentId.entries) { a ->
                        FilterChip(
                            selected = agent == a,
                            onClick = { agent = a },
                            label = { Text(a.displayName.replace(" Agent", "")) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            title.trim(),
                            description.trim().takeIf { it.isNotEmpty() },
                            category,
                            recurrence,
                            customDays.trim().takeIf { it.isNotEmpty() },
                            priority,
                            deadline.trim().takeIf { it.isNotEmpty() },
                            agent,
                        )
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_task_button"),
            ) {
                Text("Save", color = NeonCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}

@Composable
private fun MonthlyRolloverDialog(
    currentMonthKey: String,
    onDismiss: () -> Unit,
    onConfirm: (nextMonthKey: String, seedTemplates: Boolean) -> Unit,
) {
    var nextKey by remember { mutableStateOf(nextMonthKey(currentMonthKey)) }
    var seedTemplates by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = { Text("Start New Monthly Cycle", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "All active Monthly tasks from $currentMonthKey will be archived safely. Your Permanent tasks and streaks will NEVER be modified or deleted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                OutlinedTextField(
                    value = nextKey,
                    onValueChange = { nextKey = it.take(7) },
                    label = { Text("New Cycle Key (YYYY-MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = seedTemplates, onCheckedChange = { seedTemplates = it })
                    Text(
                        "Create starter monthly goals for $nextKey",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(nextKey.trim(), seedTemplates) },
                enabled = Regex("^[0-9]{4}-[0-9]{2}$").matches(nextKey.trim()),
            ) {
                Text("Archive & Roll Over", color = NeonPurple, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}
