package com.example.ui

import android.content.Intent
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import com.example.data.AgentWorkspaceContext
import com.example.data.AiModelProfile
import com.example.data.DailyAssistantEngine
import com.example.data.MemoryContextRetriever
import com.example.data.MilestoneStatus
import com.example.data.NavSection
import com.example.data.StudyMilestone
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.WorkspaceRepository
import com.example.data.signOutUser
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.WorkspaceBackdrop
import com.example.local.AutomationAndAiViewModel
import com.example.local.HubAutomationViewModel
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalWorkspaceRepository
import com.example.local.LocalWorkspaceViewModel
import com.example.local.MemoryViewModel
import com.example.local.Phase2And3Repository
import com.example.local.Phase6MemoryRepository
import com.example.study.StudyPersonalizationEngine
import com.example.ui.screens.AgentsScreen
import com.example.ui.screens.AiStudyStudioCard
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AutomationNotificationsSection
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExecutionPlanCard
import com.example.ui.screens.GitHubScreen
import com.example.ui.screens.IntegrationsScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.ResearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyPlatformScreen
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.VoiceAndMultimodalToolbar
import com.example.voice.VoiceAssistantManager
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
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

private fun navIcon(section: NavSection): ImageVector = when (section) {
    NavSection.DASHBOARD -> Icons.Rounded.Dashboard
    NavSection.STUDY -> Icons.Rounded.School
    NavSection.AGENTS -> Icons.Rounded.Hub
    NavSection.TASKS -> Icons.Rounded.Checklist
    NavSection.GITHUB -> Icons.Rounded.Code
    NavSection.INTEGRATIONS -> Icons.Rounded.Link
    NavSection.CHAT -> Icons.Rounded.ChatBubbleOutline
    NavSection.MEMORY -> Icons.Rounded.Psychology
    NavSection.RESEARCH -> Icons.Rounded.Science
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
    val context = LocalContext.current
    val auth = remember(context.applicationContext) {
        // Public builds can omit google-services.json. Only cloud sign-in needs Firebase.
        FirebaseApp.getApps(context.applicationContext)
            .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
            ?.let { FirebaseAuth.getInstance(it) }
    }
    var currentUser by remember(auth) { mutableStateOf(auth?.currentUser) }
    var showCloudAuth by remember { mutableStateOf(false) }

    DisposableEffect(auth) {
        if (auth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { service ->
                currentUser = service.currentUser
                if (service.currentUser != null) {
                    showCloudAuth = false
                }
            }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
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
                    currentUser = auth?.currentUser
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

    val db = remember(context) { KabeeshLocalDatabase.getInstance(context.applicationContext) }
    val localRepo = remember(db) { LocalWorkspaceRepository(db) }
    val hubRepo = remember(db) { Phase2And3Repository(db) }
    val memoryRepo = remember(db) { Phase6MemoryRepository(db) }

    val hubVm: LocalWorkspaceViewModel = viewModel(
        key = "cloud_hub_$userId",
        factory = viewModelFactory {
            initializer {
                LocalWorkspaceViewModel(
                    repository = localRepo,
                    hubRepo = hubRepo,
                    memoryRepo = memoryRepo,
                )
            }
        },
    )

    val autoVm: HubAutomationViewModel = viewModel(
        key = "cloud_auto_$userId",
        factory = viewModelFactory {
            initializer {
                HubAutomationViewModel(
                    workspaceRepo = localRepo,
                    hubRepo = hubRepo,
                )
            }
        },
    )

    val memoryVm: MemoryViewModel = viewModel(
        key = "cloud_mem_$userId",
        factory = viewModelFactory {
            initializer {
                MemoryViewModel(memoryRepo = memoryRepo)
            }
        },
    )

    val phase78Vm: AutomationAndAiViewModel = viewModel(
        key = "cloud_phase78_$userId",
        factory = viewModelFactory {
            initializer {
                AutomationAndAiViewModel(
                    appContext = context.applicationContext,
                    db = db,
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

    val studyProgress by hubVm.studyProgress.collectAsStateWithLifecycle()
    val studyStats by hubVm.studyStats.collectAsStateWithLifecycle()
    val localProfile by hubVm.profile.collectAsStateWithLifecycle()
    val tutorState by hubVm.tutorState.collectAsStateWithLifecycle()
    val researchState by hubVm.researchState.collectAsStateWithLifecycle()
    val researchBriefs by hubVm.researchBriefs.collectAsStateWithLifecycle()
    val githubUsername by hubVm.githubUsername.collectAsStateWithLifecycle()
    val githubFetchState by hubVm.githubFetchState.collectAsStateWithLifecycle()
    val githubChecklist by hubVm.githubChecklist.collectAsStateWithLifecycle()
    val hubSnackbarMessage by hubVm.snackbarMessage.collectAsStateWithLifecycle()

    val taskHistory by autoVm.taskHistory.collectAsStateWithLifecycle()
    val agentConfigs by autoVm.agentConfigs.collectAsStateWithLifecycle()
    val agentActivity by autoVm.agentActivity.collectAsStateWithLifecycle()
    val monitoredRepos by autoVm.monitoredRepos.collectAsStateWithLifecycle()
    val opportunities by autoVm.opportunities.collectAsStateWithLifecycle()
    val savedArticles by autoVm.savedArticles.collectAsStateWithLifecycle()
    val eligibilityProfile by autoVm.eligibilityProfile.collectAsStateWithLifecycle()
    val repoDetailsState by autoVm.repoDetailsState.collectAsStateWithLifecycle()
    val devToFetchState by autoVm.devToFetchState.collectAsStateWithLifecycle()
    val isRunningAutomation by autoVm.isRunningAutomation.collectAsStateWithLifecycle()
    val isDraftingArticle by autoVm.isDraftingArticle.collectAsStateWithLifecycle()
    val autoSnackbarMessage by autoVm.snackbarMessage.collectAsStateWithLifecycle()

    val memories by memoryVm.memories.collectAsStateWithLifecycle()
    val memoryPermissions by memoryVm.permissions.collectAsStateWithLifecycle()
    val studyMistakes by memoryVm.studyMistakes.collectAsStateWithLifecycle()
    val exportPayload by memoryVm.exportJsonPayload.collectAsStateWithLifecycle()
    val memorySnackbar by memoryVm.snackbarMessage.collectAsStateWithLifecycle()

    val notificationPrefs by phase78Vm.notificationPrefs.collectAsStateWithLifecycle()
    val notificationHistory by phase78Vm.notificationHistory.collectAsStateWithLifecycle()
    val syncMetaMap by phase78Vm.syncMetaMap.collectAsStateWithLifecycle()
    val isSyncingMemories by phase78Vm.isSyncingMemories.collectAsStateWithLifecycle()
    val activePlan by phase78Vm.activePlan.collectAsStateWithLifecycle()
    val isRunningPlan by phase78Vm.isRunningPlan.collectAsStateWithLifecycle()
    val quizState by phase78Vm.quizState.collectAsStateWithLifecycle()
    val multimodalState by phase78Vm.multimodalState.collectAsStateWithLifecycle()
    val phase78Banner by phase78Vm.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage.orEmpty())
            viewModel.clearSnackbar()
        }
    }
    LaunchedEffect(hubSnackbarMessage) {
        if (!hubSnackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(hubSnackbarMessage.orEmpty())
            hubVm.clearSnackbar()
        }
    }
    LaunchedEffect(autoSnackbarMessage) {
        if (!autoSnackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(autoSnackbarMessage.orEmpty())
            autoVm.clearSnackbar()
        }
    }
    LaunchedEffect(memorySnackbar) {
        if (!memorySnackbar.isNullOrBlank()) {
            snackbarHostState.showSnackbar(memorySnackbar.orEmpty())
            memoryVm.clearSnackbar()
        }
    }
    LaunchedEffect(phase78Banner) {
        if (!phase78Banner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(phase78Banner.orEmpty())
            phase78Vm.clearBanner()
        }
    }
    LaunchedEffect(exportPayload) {
        val json = exportPayload ?: return@LaunchedEffect
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_SUBJECT, "Kabeesh AI Personal Memory Export")
                putExtra(Intent.EXTRA_TEXT, json)
            }
            context.startActivity(Intent.createChooser(send, "Export Memory JSON"))
        }.onFailure {
            snackbarHostState.showSnackbar("No app available to share exported JSON.")
        }
        memoryVm.consumeExportPayload()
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

    val latestCloudVoiceSubmit = rememberUpdatedState<(String) -> Unit> { transcript ->
        val perm = memoryPermissions.firstOrNull { it.agentId == selectedAgent.name }
        val block = if (localProfile.memoryEnabled) {
            MemoryContextRetriever.retrieve(
                agent = selectedAgent,
                query = transcript,
                memoryEnabled = true,
                permission = perm,
                allMemories = memories,
                allChatMessages = messages,
                allTasks = tasks,
                unresolvedMistakes = studyMistakes,
                monitoredRepos = monitoredRepos,
            ).formattedPromptBlock
        } else {
            ""
        }
        viewModel.sendMessage(transcript, selectedAgent, personalizedMemoryContext = block)
    }
    val voiceManager = remember(context) {
        VoiceAssistantManager(
            context = context.applicationContext,
            onFinalTranscript = { transcript -> latestCloudVoiceSubmit.value(transcript) },
        )
    }
    DisposableEffect(voiceManager) {
        onDispose { voiceManager.destroy() }
    }
    val voiceState by voiceManager.state.collectAsStateWithLifecycle()

    var lastSpokenCloudAssistantId by remember { mutableStateOf<String?>(null) }
    var cloudVoiceInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(messages, voiceState.conversationModeEnabled) {
        val newestAssistant = messages.lastOrNull { it.role.equals("ASSISTANT", ignoreCase = true) || it.role.equals("MODEL", ignoreCase = true) }
        if (!cloudVoiceInitialized) {
            lastSpokenCloudAssistantId = newestAssistant?.id
            cloudVoiceInitialized = true
        } else if (newestAssistant != null && newestAssistant.id != lastSpokenCloudAssistantId) {
            lastSpokenCloudAssistantId = newestAssistant.id
            if (voiceState.conversationModeEnabled) {
                voiceManager.speak(newestAssistant.content)
            }
        }
    }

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
                        val cloudStudyPlan = remember(studyProgress, studyMistakes) {
                            StudyPersonalizationEngine.buildPlan(studyProgress, studyMistakes)
                        }
                        val cloudDailyBrief = remember(tasks, opportunities, cloudStudyPlan, monitoredRepos, agentActivity, memories) {
                            DailyAssistantEngine.buildDailyBrief(
                                tasks = tasks,
                                opportunities = opportunities,
                                studyPlan = cloudStudyPlan,
                                monitoredRepos = monitoredRepos,
                                activityLog = agentActivity,
                                memories = memories,
                            )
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
                                studyStats = studyStats,
                                studyProgress = studyProgress,
                                githubUsername = githubUsername,
                                savedResearchCount = researchBriefs.size,
                                savedOpportunities = opportunities,
                                dailyBrief = cloudDailyBrief,
                            )
                            NavSection.STUDY -> CloudStudySection(
                                state = milestonesState,
                                isSeeding = isSeeding,
                                onSeedStarters = viewModel::seedStarterTemplates,
                                onUpdateMilestone = viewModel::updateMilestone,
                                onAskStudyAgent = { prompt -> askAgent(AgentId.STUDY, prompt) },
                            ) { milestoneEntry ->
                                StudyPlatformScreen(
                                    progressMap = studyProgress,
                                    stats = studyStats,
                                    tutorState = tutorState,
                                    onAskTutor = hubVm::askLessonTutor,
                                    onClearTutor = hubVm::clearTutorState,
                                    onStepProgressed = hubVm::recordStepProgress,
                                    onCompleteLesson = hubVm::completeLesson,
                                    onUpdateDailyGoal = hubVm::updateDailyStudyGoal,
                                    onOpenStudyChat = { prompt -> askAgent(AgentId.STUDY, prompt) },
                                    studyPlan = cloudStudyPlan,
                                    onRecordMistake = memoryVm::recordStudyMistake,
                                    studioContent = {
                                        milestoneEntry()
                                        AiStudyStudioCard(
                                            studyPlan = cloudStudyPlan,
                                            quizState = quizState,
                                            onGenerateQuiz = phase78Vm::generatePersonalizedQuiz,
                                            onClearQuiz = phase78Vm::clearQuiz,
                                        )
                                    },
                                )
                            }
                            NavSection.AGENTS -> AgentsScreen(
                                messages = messages,
                                onLaunchAgentChat = askAgent,
                                agentConfigs = agentConfigs,
                                activityLog = agentActivity,
                                isRunningAutomation = isRunningAutomation,
                                onToggleEnabled = autoVm::setAgentEnabled,
                                onToggleApproval = autoVm::setAgentApprovalRequired,
                                onChangeSchedule = autoVm::setAgentSchedule,
                                onRunAgentNow = { agent ->
                                    autoVm.runAgentManually(
                                        agent = agent,
                                        workspaceContext = AgentWorkspaceContext(
                                            permanentTasks = tasks.filter { it.categoryEnum == com.example.data.TaskCategory.PERMANENT },
                                            monthlyTasks = tasks.filter { it.categoryEnum == com.example.data.TaskCategory.MONTHLY && !it.archived },
                                            milestones = milestones,
                                            integrations = integrations,
                                            activeMonthKey = activeMonthKey,
                                            githubUsername = githubUsername,
                                            savedResearchCount = researchBriefs.size,
                                        ),
                                        modelProfile = AiModelProfile.AUTO_FREE,
                                    )
                                },
                                onRunScheduledCheck = {
                                    autoVm.runScheduledCheck(
                                        workspaceContext = AgentWorkspaceContext(
                                            permanentTasks = tasks.filter { it.categoryEnum == com.example.data.TaskCategory.PERMANENT },
                                            monthlyTasks = tasks.filter { it.categoryEnum == com.example.data.TaskCategory.MONTHLY && !it.archived },
                                            milestones = milestones,
                                            integrations = integrations,
                                            activeMonthKey = activeMonthKey,
                                            githubUsername = githubUsername,
                                            savedResearchCount = researchBriefs.size,
                                        ),
                                        modelProfile = AiModelProfile.AUTO_FREE,
                                    )
                                },
                                onApproveActivity = autoVm::approveOrRejectActivity,
                                onClearActivityLog = autoVm::clearActivityLog,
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
                                taskHistory = taskHistory,
                            )
                            NavSection.GITHUB -> GitHubScreen(
                                savedUsername = githubUsername,
                                fetchState = githubFetchState,
                                checklist = githubChecklist,
                                onFetchProfile = hubVm::fetchGitHubPublicProfile,
                                onToggleChecklist = hubVm::toggleGitHubChecklist,
                                onAddChecklistItem = hubVm::addGitHubChecklistItem,
                                onDeleteChecklistItem = hubVm::deleteGitHubChecklistItem,
                                onAskGitHubAgent = askAgent,
                                repoDetailsState = repoDetailsState,
                                monitoredRepos = monitoredRepos,
                                onInspectRepo = autoVm::inspectGitHubRepo,
                                onToggleMonitorRepo = autoVm::toggleMonitorRepo,
                                onRemoveMonitoredRepo = autoVm::removeMonitoredRepo,
                            )
                            NavSection.INTEGRATIONS -> IntegrationsScreen(
                                integrations = integrations,
                                onSaveConfig = viewModel::saveIntegrationConfig,
                                onDraftWithAgent = askAgent,
                                onDisconnect = autoVm::disconnectIntegration,
                                savedOpportunities = opportunities,
                                eligibilityProfile = eligibilityProfile,
                                onSaveOpportunity = autoVm::saveOpportunity,
                                onSaveOfficialProgram = autoVm::saveOfficialProgram,
                                onUpdateOpportunityStatus = autoVm::updateOpportunityStatus,
                                onUpdateOpportunityDetails = autoVm::updateOpportunityDetails,
                                onToggleOpportunityChecklist = autoVm::toggleOpportunityChecklist,
                                onDraftOpportunityPitch = { opp ->
                                    autoVm.draftOpportunityPitchWithAi(opp, AiModelProfile.AUTO_FREE)
                                },
                                onDeleteOpportunity = autoVm::deleteOpportunity,
                                onSaveEligibilityProfile = autoVm::saveEligibilityProfile,
                                devToFetchState = devToFetchState,
                                savedArticles = savedArticles,
                                isDraftingArticle = isDraftingArticle,
                                onFetchDevToArticles = autoVm::fetchDevToArticles,
                                onSaveDevToArticle = autoVm::saveDevToArticle,
                                onDraftDevToArticle = { topic ->
                                    autoVm.draftDevToArticleWithAi(topic, AiModelProfile.AUTO_FREE)
                                },
                                onDeleteSavedArticle = autoVm::deleteSavedArticle,
                            )
                            NavSection.CHAT -> ChatScreen(
                                selectedAgent = selectedAgent,
                                messages = messages,
                                streamState = chatStreamState,
                                pendingPrompt = pendingPrompt,
                                onConsumePendingPrompt = { viewModel.consumePendingPrompt() },
                                onSelectAgent = viewModel::selectAgent,
                                onSendMessage = { text, agent ->
                                    val perm = memoryPermissions.firstOrNull { it.agentId == agent.name }
                                    val block = if (localProfile.memoryEnabled) {
                                        MemoryContextRetriever.retrieve(
                                            agent = agent,
                                            query = text,
                                            memoryEnabled = true,
                                            permission = perm,
                                            allMemories = memories,
                                            allChatMessages = messages,
                                            allTasks = tasks,
                                            unresolvedMistakes = studyMistakes,
                                            monitoredRepos = monitoredRepos,
                                        ).formattedPromptBlock
                                    } else {
                                        ""
                                    }
                                    viewModel.sendMessage(text, agent, personalizedMemoryContext = block)
                                },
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
                                memoryEnabled = localProfile.memoryEnabled,
                                phase8PanelContent = { promptPreview, setPrompt ->
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        VoiceAndMultimodalToolbar(
                                            voiceState = voiceState,
                                            multimodalState = multimodalState,
                                            hasMicPermission = voiceManager.hasMicPermission(),
                                            onSelectLanguage = voiceManager::selectLanguage,
                                            onToggleConversationMode = voiceManager::setConversationMode,
                                            onStartListening = voiceManager::startListening,
                                            onStopListening = voiceManager::stopListening,
                                            onStopSpeaking = voiceManager::stopSpeaking,
                                            onAnalyzeImage = phase78Vm::analyzeImage,
                                            onAnalyzeDocument = phase78Vm::analyzeDocument,
                                            onClearMultimodal = phase78Vm::clearMultimodalResult,
                                            onBuildPlanFromPrompt = {
                                                if (promptPreview.isNotBlank()) {
                                                    phase78Vm.createPlanForGoal(promptPreview)
                                                    setPrompt("")
                                                }
                                            },
                                            promptPreview = promptPreview,
                                        )
                                        val plan = activePlan
                                        if (plan != null) {
                                            ExecutionPlanCard(
                                                plan = plan,
                                                isRunning = isRunningPlan,
                                                onApproveAndRun = {
                                                    phase78Vm.approveAndRunActivePlan(
                                                        AgentWorkspaceContext(
                                                            permanentTasks = tasks.filter { it.categoryEnum == com.example.data.TaskCategory.PERMANENT },
                                                            monthlyTasks = tasks.filter { it.categoryEnum == com.example.data.TaskCategory.MONTHLY && !it.archived },
                                                            milestones = milestones,
                                                            integrations = integrations,
                                                            activeMonthKey = activeMonthKey,
                                                            githubUsername = githubUsername,
                                                            savedResearchCount = researchBriefs.size,
                                                        )
                                                    )
                                                },
                                                onStop = phase78Vm::stopActivePlan,
                                                onDismiss = phase78Vm::dismissActivePlan,
                                            )
                                        }
                                    }
                                },
                            )
                            NavSection.MEMORY -> MemoryScreen(
                                memories = memories,
                                permissions = memoryPermissions,
                                studyMistakes = studyMistakes,
                                studyPlan = cloudStudyPlan,
                                memoryEnabled = localProfile.memoryEnabled,
                                localOnlyLabel = "Per-memory opt-in Firestore sync",
                                onToggleMemoryEnabled = hubVm::updateMemoryEnabled,
                                onSaveMemory = { id, cat, title, content, conf, tags, pinned ->
                                    memoryVm.saveMemory(id = id, category = cat, title = title, content = content, confidence = conf, tagsCsv = tags, pinned = pinned)
                                },
                                onTogglePin = memoryVm::togglePin,
                                onDeleteMemory = memoryVm::deleteMemory,
                                onClearAllMemories = memoryVm::clearAllMemories,
                                onExportMemories = memoryVm::exportMemories,
                                onUpdatePermission = memoryVm::updatePermission,
                                onResolveMistake = memoryVm::resolveMistake,
                                onPracticeWithStudyAgent = { prompt -> askAgent(AgentId.STUDY, prompt) },
                                syncMetaMap = syncMetaMap,
                                isSyncing = isSyncingMemories,
                                lastSyncSummary = if (syncMetaMap.isEmpty()) "No approved memories yet" else "${syncMetaMap.values.count { it.syncState == "SYNCED" }} synced · ${syncMetaMap.values.count { it.syncState == "PENDING_UPLOAD" }} pending",
                                onToggleSyncApproval = phase78Vm::toggleMemorySyncApproval,
                                onSyncNow = phase78Vm::syncMemoriesNow,
                            )
                            NavSection.RESEARCH -> ResearchScreen(
                                researchState = researchState,
                                savedBriefs = researchBriefs,
                                onGenerate = hubVm::generateResearch,
                                onSaveBrief = hubVm::saveCurrentResearch,
                                onDeleteBrief = hubVm::deleteResearchBrief,
                                onClearError = hubVm::clearResearchError,
                                onAddTaskFromIdea = { title, category ->
                                    viewModel.createTask(
                                        title = title,
                                        description = "Project idea saved from AI Research.",
                                        category = category,
                                        recurrence = TaskRecurrence.NONE,
                                        customDays = null,
                                        priority = TaskPriority.MEDIUM,
                                        deadline = null,
                                        assignedAgent = AgentId.RESEARCH,
                                    )
                                },
                                onDeepDiveChat = askAgent,
                            )
                            NavSection.ANALYTICS -> AnalyticsScreen(
                                tasks = tasks,
                                milestones = milestones,
                                integrations = integrations,
                                messages = messages,
                                activeMonthKey = activeMonthKey,
                                studyStats = studyStats,
                                studyProgress = studyProgress,
                                githubUsername = githubUsername,
                                savedResearchCount = researchBriefs.size,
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
                                automationContent = {
                                    AutomationNotificationsSection(
                                        prefs = notificationPrefs,
                                        history = notificationHistory,
                                        isSyncing = isSyncingMemories,
                                        onUpdatePrefs = phase78Vm::updateNotificationPrefs,
                                        onSendTestNotification = phase78Vm::sendTestNotification,
                                        onClearHistory = phase78Vm::clearNotificationHistory,
                                        onRunMaintenanceNow = phase78Vm::triggerManualBackgroundCheck,
                                        onRunResearchSyncNow = phase78Vm::triggerManualResearchSync,
                                        onSyncMemoriesNow = phase78Vm::syncMemoriesNow,
                                    )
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

@Composable
internal fun CloudStudySection(
    state: DataUiState<List<StudyMilestone>>,
    isSeeding: Boolean,
    onSeedStarters: () -> Unit,
    onUpdateMilestone: (StudyMilestone, MilestoneStatus, String, List<String>) -> Unit,
    onAskStudyAgent: (String) -> Unit,
    lessons: @Composable (milestoneEntry: @Composable () -> Unit) -> Unit,
) {
    var showMilestones by rememberSaveable { mutableStateOf(false) }
    val screens = rememberSaveableStateHolder()
    BackHandler(enabled = showMilestones) { showMilestones = false }

    if (!showMilestones) {
        screens.SaveableStateProvider("lessons") {
            lessons {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showMilestones = true },
                ) {
                    Icon(Icons.Rounded.Checklist, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Milestones")
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = { showMilestones = false }) { Text("Back to lessons") }
        when (state) {
            DataUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            is DataUiState.Error -> Text(
                text = "Could not load milestones. ${state.message}",
                color = NeonRose,
                modifier = Modifier.padding(16.dp),
            )
            is DataUiState.Success -> if (state.data.isEmpty()) {
                EmptyStateCard(
                    title = "Set up study milestones",
                    message = "Add the seven study phases, missing starter tasks and integration placeholders to your workspace.",
                    actionLabel = if (isSeeding) "Setting up…" else "Add workspace starters",
                    onAction = { if (!isSeeding) onSeedStarters() },
                    icon = Icons.Rounded.School,
                )
            } else {
                StudyScreen(
                    milestones = state.data,
                    isSeeding = isSeeding,
                    onUpdateMilestone = onUpdateMilestone,
                    onAskStudyAgent = onAskStudyAgent,
                    onSeedStarters = onSeedStarters,
                )
            }
        }
    }
}
