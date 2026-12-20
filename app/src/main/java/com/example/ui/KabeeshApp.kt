package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AgentId
import com.example.data.NavSection
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.WorkspaceRepository
import com.example.data.signOutUser
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.WorkspaceBackdrop
import com.example.ui.screens.AgentsScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.IntegrationsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DataUiState
import com.example.viewmodel.WorkspaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private fun navIcon(section: NavSection): ImageVector = when (section) {
    NavSection.DASHBOARD -> Icons.Rounded.Dashboard
    NavSection.STUDY -> Icons.Rounded.School
    NavSection.AGENTS -> Icons.Rounded.Hub
    NavSection.TASKS -> Icons.Rounded.Checklist
    NavSection.INTEGRATIONS -> Icons.Rounded.Link
    NavSection.CHAT -> Icons.Rounded.ChatBubbleOutline
    NavSection.ANALYTICS -> Icons.Rounded.Analytics
    NavSection.SETTINGS -> Icons.Rounded.Settings
}

private val COMPACT_BAR_SECTIONS = listOf(
    NavSection.DASHBOARD,
    NavSection.TASKS,
    NavSection.CHAT,
    NavSection.STUDY,
    NavSection.AGENTS,
)

@Composable
fun KabeeshApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showCloudAuth by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                showCloudAuth = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    when {
        currentUser != null -> {
            val uid = currentUser!!.uid
            val email = currentUser?.email
            key(uid) {
                WorkspaceShell(
                    userId = uid,
                    userEmail = email,
                )
            }
        }
        showCloudAuth -> {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    showCloudAuth = false
                },
                onBackToLocal = { showCloudAuth = false },
            )
        }
        else -> {
            LocalWorkspaceShell(
                onOpenCloudSignIn = { showCloudAuth = true },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkspaceShell(
    userId: String,
    userEmail: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: WorkspaceViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                WorkspaceViewModel(
                    repository = WorkspaceRepository(context.applicationContext),
                )
            }
        },
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val milestonesState by viewModel.milestonesState.collectAsStateWithLifecycle()
    val integrationsState by viewModel.integrationsState.collectAsStateWithLifecycle()
    val chatMessagesState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val selectedAgent by viewModel.selectedAgent.collectAsStateWithLifecycle()
    val chatStreamState by viewModel.chatStreamState.collectAsStateWithLifecycle()
    val pendingPrompt by viewModel.pendingChatPrompt.collectAsStateWithLifecycle()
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
        currentSection = target
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        }
    }

    val askAgent: (AgentId, String) -> Unit = { agent, prompt ->
        viewModel.queueAgentPrompt(agent, prompt)
        currentSection = NavSection.CHAT
    }

    val profile = (profileState as? DataUiState.Success)?.data
    val tasks = (tasksState as? DataUiState.Success)?.data.orEmpty()
    val milestones = (milestonesState as? DataUiState.Success)?.data.orEmpty()
    val integrations = (integrationsState as? DataUiState.Success)?.data.orEmpty()
    val messages = (chatMessagesState as? DataUiState.Success)?.data.orEmpty()
    val activeMonthKey = viewModel.activeMonthKey()

    val anyError = (tasksState as? DataUiState.Error)?.message
        ?: (milestonesState as? DataUiState.Error)?.message
        ?: (integrationsState as? DataUiState.Error)?.message
        ?: (chatMessagesState as? DataUiState.Error)?.message
        ?: (profileState as? DataUiState.Error)?.message

    val isInitialLoading = tasksState is DataUiState.Loading &&
        milestonesState is DataUiState.Loading &&
        profileState is DataUiState.Loading

    val mainContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isInitialLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = NeonCyan)
                            Spacer(Modifier.height(12.dp))
                            Text("Syncing Kabeesh AI workspace…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (anyError != null) {
                            GlassCard(
                                glowColor = NeonRose,
                                contentPadding = 10.dp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "Sync warning: $anyError",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonRose,
                                )
                            }
                        }
                        when (currentSection) {
                            NavSection.DASHBOARD -> DashboardScreen(
                                profile = profile,
                                tasks = tasks,
                                milestones = milestones,
                                activeMonthKey = activeMonthKey,
                                isSeeding = isSeeding,
                                onToggleTask = viewModel::toggleTaskCompleted,
                                onNavigate = navigateTo,
                                onAskAgent = askAgent,
                                onSeedStarters = viewModel::seedStarterTemplates,
                            )
                            NavSection.STUDY -> StudyScreen(
                                milestones = milestones,
                                isSeeding = isSeeding,
                                onUpdateMilestone = viewModel::updateMilestone,
                                onAskStudyAgent = { prompt -> askAgent(AgentId.STUDY, prompt) },
                                onSeedStarters = viewModel::seedStarterTemplates,
                            )
                            NavSection.AGENTS -> AgentsScreen(
                                messages = messages,
                                onLaunchAgentChat = askAgent,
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
                            )
                            NavSection.INTEGRATIONS -> IntegrationsScreen(
                                integrations = integrations,
                                onSaveConfig = viewModel::saveIntegrationConfig,
                                onDraftWithAgent = askAgent,
                            )
                            NavSection.CHAT -> ChatScreen(
                                selectedAgent = selectedAgent,
                                messages = messages,
                                streamState = chatStreamState,
                                pendingPrompt = pendingPrompt,
                                onConsumePendingPrompt = { viewModel.consumePendingPrompt() },
                                onSelectAgent = viewModel::selectAgent,
                                onSendMessage = viewModel::sendMessage,
                                onClearHistory = viewModel::clearChatHistory,
                                onClearError = viewModel::clearChatError,
                                onAddTaskFromReply = { title, category, agent ->
                                    viewModel.createTask(
                                        title = title,
                                        description = "Saved from ${agent.displayName} chat suggestion.",
                                        category = category,
                                        recurrence = TaskRecurrence.DAILY,
                                        customDays = null,
                                        priority = TaskPriority.MEDIUM,
                                        deadline = null,
                                        assignedAgent = agent,
                                    )
                                },
                            )
                            NavSection.ANALYTICS -> AnalyticsScreen(
                                tasks = tasks,
                                milestones = milestones,
                                integrations = integrations,
                                messages = messages,
                                activeMonthKey = activeMonthKey,
                            )
                            NavSection.SETTINGS -> SettingsScreen(
                                profile = profile,
                                userEmail = userEmail,
                                activeMonthKey = activeMonthKey,
                                isSeeding = isSeeding,
                                onSavePreferences = viewModel::updateProfilePreferences,
                                onSeedStarters = viewModel::seedStarterTemplates,
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val usePermanentSidebar = maxWidth >= 720.dp

        if (usePermanentSidebar) {
            WorkspaceBackdrop {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Futuristic Permanent Sidebar for Tablets & Desktop
                    Column(
                        modifier = Modifier
                            .width(248.dp)
                            .fillMaxHeight()
                            .background(MidnightSurface.copy(alpha = 0.94f))
                            .border(width = 1.dp, color = GlassBorder.copy(alpha = 0.5f))
                            .padding(vertical = 20.dp, horizontal = 12.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        SidebarBrandHeader(activeMonthKey)
                        Spacer(Modifier.height(18.dp))
                        NavSection.entries.forEach { section ->
                            NavigationDrawerItem(
                                icon = { Icon(navIcon(section), contentDescription = null) },
                                label = { Text(section.label) },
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
                                    .testTag("sidebar_${section.name.lowercase()}"),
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
                                        text = currentSection.label,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = TextPrimary,
                                    )
                                },
                                actions = {
                                    NeonBadge(text = "ONLINE", color = NeonEmerald)
                                    Spacer(Modifier.width(12.dp))
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MidnightSurface.copy(alpha = 0.65f),
                                ),
                            )
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            mainContent()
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
                            SidebarBrandHeader(activeMonthKey)
                            Spacer(Modifier.height(16.dp))
                            NavSection.entries.forEach { section ->
                                NavigationDrawerItem(
                                    icon = { Icon(navIcon(section), contentDescription = null) },
                                    label = { Text(section.label) },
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
                                        .testTag("drawer_${section.name.lowercase()}"),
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
                                        modifier = Modifier.testTag("open_drawer_button"),
                                    ) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Open navigation menu", tint = NeonCyan)
                                    }
                                },
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = if (currentSection == NavSection.DASHBOARD) "Kabeesh AI" else currentSection.label,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = TextPrimary,
                                        )
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { navigateTo(NavSection.SETTINGS) },
                                        modifier = Modifier.testTag("top_settings_button"),
                                    ) {
                                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextSecondary)
                                    }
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
                                COMPACT_BAR_SECTIONS.forEach { section ->
                                    NavigationBarItem(
                                        selected = currentSection == section,
                                        onClick = { navigateTo(section) },
                                        icon = { Icon(navIcon(section), contentDescription = section.label) },
                                        label = { Text(section.shortLabel, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = NeonCyan,
                                            selectedTextColor = NeonCyan,
                                            indicatorColor = NeonCyan.copy(alpha = 0.14f),
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary,
                                        ),
                                        modifier = Modifier.testTag("bottom_nav_${section.name.lowercase()}"),
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            mainContent()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarBrandHeader(activeMonthKey: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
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
                text = "Cycle $activeMonthKey",
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan,
            )
        }
    }
}
