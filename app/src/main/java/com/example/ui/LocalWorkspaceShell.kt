package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.NavSection
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalWorkspaceRepository
import com.example.local.LocalWorkspaceViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.components.WorkspaceBackdrop
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

private val LOCAL_SECTIONS = listOf(
    NavSection.DASHBOARD,
    NavSection.TASKS,
    NavSection.STUDY,
    NavSection.ANALYTICS,
    NavSection.SETTINGS,
)

private fun localNavIcon(section: NavSection): ImageVector = when (section) {
    NavSection.DASHBOARD -> Icons.Rounded.Dashboard
    NavSection.TASKS -> Icons.Rounded.Checklist
    NavSection.STUDY -> Icons.Rounded.School
    NavSection.ANALYTICS -> Icons.Rounded.Analytics
    NavSection.SETTINGS -> Icons.Rounded.Settings
    else -> Icons.Rounded.Dashboard
}

private fun localNavLabel(section: NavSection): String = when (section) {
    NavSection.ANALYTICS -> "Progress"
    else -> section.label
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalWorkspaceShell(
    onOpenCloudSignIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val viewModel: LocalWorkspaceViewModel = viewModel(
        key = "local_phase1",
        factory = viewModelFactory {
            initializer {
                LocalWorkspaceViewModel(
                    repository = LocalWorkspaceRepository(
                        KabeeshLocalDatabase.getInstance(context.applicationContext)
                    )
                )
            }
        },
    )

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val milestones by viewModel.milestones.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isSeeding by viewModel.isSeeding.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage.orEmpty())
            viewModel.clearSnackbar()
        }
    }

    var currentSection by remember { mutableStateOf(NavSection.DASHBOARD) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    BackHandler(enabled = currentSection != NavSection.DASHBOARD) {
        currentSection = NavSection.DASHBOARD
    }

    val navigateTo: (NavSection) -> Unit = { target ->
        if (target in LOCAL_SECTIONS) {
            currentSection = target
        }
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        }
    }

    val activeMonthKey = profile.activeMonthKey

    val contentBody: @Composable () -> Unit = {
        when (currentSection) {
            NavSection.DASHBOARD -> DashboardScreen(
                profile = profile,
                tasks = tasks,
                milestones = milestones,
                activeMonthKey = activeMonthKey,
                isSeeding = isSeeding,
                onToggleTask = viewModel::toggleTaskCompleted,
                onNavigate = navigateTo,
                onAskAgent = { _, _ -> },
                onSeedStarters = viewModel::seedStarterTemplates,
                localOnlyMode = true,
            )
            NavSection.TASKS -> TasksScreen(
                tasks = tasks,
                activeMonthKey = activeMonthKey,
                onCreateTask = viewModel::createTask,
                onUpdateTask = viewModel::updateTask,
                onToggleComplete = viewModel::toggleTaskCompleted,
                onTogglePaused = viewModel::toggleTaskPaused,
                onDeleteTask = viewModel::deleteTask,
                onArchiveAndRollOver = viewModel::archiveMonthAndRollOver,
                localOnlyMode = true,
            )
            NavSection.STUDY -> StudyScreen(
                milestones = milestones,
                isSeeding = isSeeding,
                onUpdateMilestone = viewModel::updateMilestone,
                onAskStudyAgent = {},
                onSeedStarters = viewModel::seedStarterTemplates,
                showAiActions = false,
            )
            NavSection.ANALYTICS -> AnalyticsScreen(
                tasks = tasks,
                milestones = milestones,
                integrations = emptyList(),
                messages = emptyList(),
                activeMonthKey = activeMonthKey,
                localOnlyMode = true,
            )
            else -> LocalSettingsScreen(
                displayName = profile.displayName,
                activeMonthKey = activeMonthKey,
                taskCount = tasks.size,
                milestoneCount = milestones.size,
                isSeeding = isSeeding,
                onSaveName = viewModel::updateDisplayName,
                onSeedStarters = viewModel::seedStarterTemplates,
                onOpenCloudSignIn = onOpenCloudSignIn,
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useSidebar = maxWidth >= 720.dp

        if (useSidebar) {
            WorkspaceBackdrop {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .width(248.dp)
                            .fillMaxHeight()
                            .background(MidnightSurface.copy(alpha = 0.94f))
                            .border(1.dp, GlassBorder.copy(alpha = 0.5f))
                            .padding(vertical = 20.dp, horizontal = 12.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        LocalSidebarHeader(activeMonthKey)
                        Spacer(Modifier.height(18.dp))
                        LOCAL_SECTIONS.forEach { section ->
                            NavigationDrawerItem(
                                icon = { Icon(localNavIcon(section), contentDescription = null) },
                                label = { Text(localNavLabel(section)) },
                                selected = currentSection == section,
                                onClick = { navigateTo(section) },
                                shape = RoundedCornerShape(14.dp),
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.14f),
                                    selectedIconColor = NeonCyan,
                                    selectedTextColor = NeonCyan,
                                    unselectedContainerColor = Color.Transparent,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier
                                    .padding(vertical = 2.dp)
                                    .testTag("local_sidebar_${section.name.lowercase()}"),
                            )
                        }
                    }

                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                title = {
                                    Text(
                                        text = localNavLabel(currentSection),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = TextPrimary,
                                    )
                                },
                                actions = {
                                    NeonBadge(text = "LOCAL-ONLY", color = NeonAmber)
                                    Spacer(Modifier.width(12.dp))
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MidnightSurface.copy(alpha = 0.65f),
                                ),
                            )
                        },
                    ) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            contentBody()
                        }
                    }
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MidnightSurface,
                        drawerContentColor = TextPrimary,
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 18.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            LocalSidebarHeader(activeMonthKey)
                            Spacer(Modifier.height(16.dp))
                            LOCAL_SECTIONS.forEach { section ->
                                NavigationDrawerItem(
                                    icon = { Icon(localNavIcon(section), contentDescription = null) },
                                    label = { Text(localNavLabel(section)) },
                                    selected = currentSection == section,
                                    onClick = { navigateTo(section) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = NavigationDrawerItemDefaults.colors(
                                        selectedContainerColor = NeonCyan.copy(alpha = 0.14f),
                                        selectedIconColor = NeonCyan,
                                        selectedTextColor = NeonCyan,
                                        unselectedContainerColor = Color.Transparent,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary,
                                    ),
                                    modifier = Modifier
                                        .padding(vertical = 2.dp)
                                        .testTag("local_drawer_${section.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
            ) {
                WorkspaceBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                navigationIcon = {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("local_open_drawer_button"),
                                    ) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Open menu", tint = NeonCyan)
                                    }
                                },
                                title = {
                                    Text(
                                        text = if (currentSection == NavSection.DASHBOARD) "Kabeesh AI" else localNavLabel(currentSection),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary,
                                    )
                                },
                                actions = {
                                    NeonBadge(text = "LOCAL", color = NeonAmber)
                                    Spacer(Modifier.width(10.dp))
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MidnightSurface.copy(alpha = 0.78f),
                                ),
                            )
                        },
                        bottomBar = {
                            NavigationBar(
                                containerColor = GlassSurface.copy(alpha = 0.94f),
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                            ) {
                                LOCAL_SECTIONS.forEach { section ->
                                    NavigationBarItem(
                                        selected = currentSection == section,
                                        onClick = { navigateTo(section) },
                                        icon = { Icon(localNavIcon(section), contentDescription = localNavLabel(section)) },
                                        label = { Text(if (section == NavSection.ANALYTICS) "Stats" else section.shortLabel, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = NeonCyan,
                                            selectedTextColor = NeonCyan,
                                            indicatorColor = NeonCyan.copy(alpha = 0.14f),
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary,
                                        ),
                                        modifier = Modifier.testTag("local_bottom_${section.name.lowercase()}"),
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            contentBody()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalSidebarHeader(activeMonthKey: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_kabeesh_logo_1797754835319),
            contentDescription = "Kabeesh AI logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .border(1.5.dp, NeonCyan.copy(alpha = 0.7f), CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = "Kabeesh AI",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Local SQLite · $activeMonthKey",
                style = MaterialTheme.typography.labelSmall,
                color = NeonAmber,
            )
        }
    }
}

@Composable
private fun LocalSettingsScreen(
    displayName: String,
    activeMonthKey: String,
    taskCount: Int,
    milestoneCount: Int,
    isSeeding: Boolean,
    onSaveName: (String) -> Unit,
    onSeedStarters: () -> Unit,
    onOpenCloudSignIn: () -> Unit,
) {
    var draftName by remember(displayName) { mutableStateOf(displayName) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("local_settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassCard(glowColor = NeonAmber, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Local-Only Workspace", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    NeonBadge(text = "PHASE 1", color = NeonAmber)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Data is saved strictly on this device using Room SQLite (kabeesh_local.db). Cloud sync and AI calls are NOT active in Local-Only mode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Active cycle: $activeMonthKey  ·  Tasks saved: $taskCount  ·  Study phases: $milestoneCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                )
            }
        }

        item {
            GlassCard(glowColor = NeonCyan, contentPadding = 16.dp) {
                Text("Workspace Profile", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it.take(120) },
                    label = { Text("Display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = { onSaveName(draftName) },
                        enabled = draftName.isNotBlank() && draftName.trim() != displayName,
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Name", color = NeonCyan, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            GlassCard(glowColor = NeonPurple, contentPadding = 16.dp) {
                Text("Starter Templates", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Adds missing default permanent habits, monthly goals, and all 7 Brilliant App RE phases into SQLite without overwriting existing records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(12.dp))
                NeonButton(
                    text = if (isSeeding) "Loading…" else "Load Starter Workspace",
                    icon = Icons.Rounded.RocketLaunch,
                    enabled = !isSeeding,
                    onClick = onSeedStarters,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item {
            GlassCard(glowColor = NeonEmerald, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Optional Cloud & Multi-Agent AI", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Phase 1 runs 100% locally with zero paid APIs and zero fake AI. When you're ready for Firestore sync and real Gemini multi-agent chat, sign in with Google below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                TextButton(
                    onClick = onOpenCloudSignIn,
                    modifier = Modifier.testTag("open_cloud_sign_in_button"),
                ) {
                    Text("Switch to Google Cloud Workspace →", color = NeonEmerald, fontWeight = FontWeight.Bold)
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
