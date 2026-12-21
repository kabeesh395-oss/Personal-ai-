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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import com.example.data.AgentId
import com.example.data.AiModelProfile
import com.example.data.DailyAssistantEngine
import com.example.data.NavSection
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.local.AutomationAndAiViewModel
import com.example.local.HubAutomationViewModel
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalWorkspaceRepository
import com.example.local.LocalWorkspaceViewModel
import com.example.local.MemoryViewModel
import com.example.local.Phase2And3Repository
import com.example.local.Phase6MemoryRepository
import com.example.study.StudyPersonalizationEngine
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.components.WorkspaceBackdrop
import com.example.ui.screens.AgentsScreen
import com.example.ui.screens.AiStudyStudioCard
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AutomationNotificationsSection
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExecutionPlanCard
import com.example.ui.screens.GitHubScreen
import com.example.ui.screens.IntegrationsScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.ResearchScreen
import com.example.ui.screens.StudyPlatformScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.VoiceAndMultimodalToolbar
import com.example.voice.VoiceAssistantManager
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

private val FULL_BAR_SECTIONS = listOf(
    NavSection.DASHBOARD,
    NavSection.STUDY,
    NavSection.TASKS,
    NavSection.CHAT,
    NavSection.AGENTS,
)

private fun localNavIcon(section: NavSection): ImageVector = when (section) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalWorkspaceShell(
    onOpenCloudSignIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val db = remember(context) { KabeeshLocalDatabase.getInstance(context.applicationContext) }
    val workspaceRepo = remember(db) { LocalWorkspaceRepository(db) }
    val hubRepo = remember(db) { Phase2And3Repository(db) }
    val memoryRepo = remember(db) { Phase6MemoryRepository(db) }

    val viewModel: LocalWorkspaceViewModel = viewModel(
        key = "local_full_workspace",
        factory = viewModelFactory {
            initializer {
                LocalWorkspaceViewModel(
                    repository = workspaceRepo,
                    hubRepo = hubRepo,
                    memoryRepo = memoryRepo,
                )
            }
        },
    )

    val hubVm: HubAutomationViewModel = viewModel(
        key = "local_hub_automation",
        factory = viewModelFactory {
            initializer {
                HubAutomationViewModel(
                    workspaceRepo = workspaceRepo,
                    hubRepo = hubRepo,
                )
            }
        },
    )

    val memoryVm: MemoryViewModel = viewModel(
        key = "local_memory_vm",
        factory = viewModelFactory {
            initializer {
                MemoryViewModel(memoryRepo = memoryRepo)
            }
        },
    )

    val phase78Vm: AutomationAndAiViewModel = viewModel(
        key = "local_phase78_vm",
        factory = viewModelFactory {
            initializer {
                AutomationAndAiViewModel(
                    appContext = context.applicationContext,
                    db = db,
                )
            }
        },
    )

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val milestones by viewModel.milestones.collectAsStateWithLifecycle()
    val studyProgress by viewModel.studyProgress.collectAsStateWithLifecycle()
    val studyStats by viewModel.studyStats.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatThreads by viewModel.chatThreads.collectAsStateWithLifecycle()
    val activeThreadId by viewModel.activeThreadId.collectAsStateWithLifecycle()
    val selectedAgent by viewModel.selectedAgent.collectAsStateWithLifecycle()
    val chatStreamState by viewModel.chatStreamState.collectAsStateWithLifecycle()
    val pendingPrompt by viewModel.pendingChatPrompt.collectAsStateWithLifecycle()
    val tutorState by viewModel.tutorState.collectAsStateWithLifecycle()
    val researchState by viewModel.researchState.collectAsStateWithLifecycle()
    val researchBriefs by viewModel.researchBriefs.collectAsStateWithLifecycle()
    val integrations by viewModel.integrations.collectAsStateWithLifecycle()
    val githubUsername by viewModel.githubUsername.collectAsStateWithLifecycle()
    val githubFetchState by viewModel.githubFetchState.collectAsStateWithLifecycle()
    val githubChecklist by viewModel.githubChecklist.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isSeeding by viewModel.isSeeding.collectAsStateWithLifecycle()

    val taskHistory by hubVm.taskHistory.collectAsStateWithLifecycle()
    val agentConfigs by hubVm.agentConfigs.collectAsStateWithLifecycle()
    val agentActivity by hubVm.agentActivity.collectAsStateWithLifecycle()
    val monitoredRepos by hubVm.monitoredRepos.collectAsStateWithLifecycle()
    val opportunities by hubVm.opportunities.collectAsStateWithLifecycle()
    val savedArticles by hubVm.savedArticles.collectAsStateWithLifecycle()
    val eligibilityProfile by hubVm.eligibilityProfile.collectAsStateWithLifecycle()
    val repoDetailsState by hubVm.repoDetailsState.collectAsStateWithLifecycle()
    val devToFetchState by hubVm.devToFetchState.collectAsStateWithLifecycle()
    val isRunningAutomation by hubVm.isRunningAutomation.collectAsStateWithLifecycle()
    val isDraftingArticle by hubVm.isDraftingArticle.collectAsStateWithLifecycle()
    val hubSnackbarMessage by hubVm.snackbarMessage.collectAsStateWithLifecycle()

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

    val studyPlan = remember(studyProgress, studyMistakes) {
        StudyPersonalizationEngine.buildPlan(studyProgress, studyMistakes)
    }
    val dailyBrief = remember(tasks, opportunities, studyPlan, monitoredRepos, agentActivity, memories) {
        DailyAssistantEngine.buildDailyBrief(
            tasks = tasks,
            opportunities = opportunities,
            studyPlan = studyPlan,
            monitoredRepos = monitoredRepos,
            activityLog = agentActivity,
            memories = memories,
        )
    }

    val currentModelProfile = AiModelProfile.fromRaw(profile.preferredAiModel)
    val enabledAgentsSet = remember(agentConfigs) {
        val disabled = agentConfigs.filter { !it.enabled }.map { it.agentId }.toSet()
        AgentId.entries.filter { it.name !in disabled }.toSet()
    }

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
    val latestVoiceSubmit = rememberUpdatedState<(String) -> Unit> { transcript ->
        viewModel.sendMessage(
            rawText = transcript,
            agent = selectedAgent,
            enabledAgents = enabledAgentsSet,
        )
    }
    val voiceManager = remember(context) {
        VoiceAssistantManager(
            context = context.applicationContext,
            onFinalTranscript = { transcript -> latestVoiceSubmit.value(transcript) },
        )
    }
    DisposableEffect(voiceManager) {
        onDispose { voiceManager.destroy() }
    }
    val voiceState by voiceManager.state.collectAsStateWithLifecycle()

    var lastSpokenAssistantId by remember { mutableStateOf<String?>(null) }
    var voiceInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(chatMessages, voiceState.conversationModeEnabled) {
        val newestAssistant = chatMessages.lastOrNull { it.role.equals("ASSISTANT", ignoreCase = true) || it.role.equals("MODEL", ignoreCase = true) }
        if (!voiceInitialized) {
            lastSpokenAssistantId = newestAssistant?.id
            voiceInitialized = true
        } else if (newestAssistant != null && newestAssistant.id != lastSpokenAssistantId) {
            lastSpokenAssistantId = newestAssistant.id
            if (voiceState.conversationModeEnabled) {
                voiceManager.speak(newestAssistant.content)
            }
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
                onAskAgent = askAgent,
                onSeedStarters = viewModel::seedStarterTemplates,
                localOnlyMode = true,
                studyStats = studyStats,
                studyProgress = studyProgress,
                githubUsername = githubUsername,
                savedResearchCount = researchBriefs.size,
                savedOpportunities = opportunities,
                dailyBrief = dailyBrief,
            )
            NavSection.STUDY -> StudyPlatformScreen(
                progressMap = studyProgress,
                stats = studyStats,
                tutorState = tutorState,
                onAskTutor = viewModel::askLessonTutor,
                onClearTutor = viewModel::clearTutorState,
                onStepProgressed = viewModel::recordStepProgress,
                onCompleteLesson = viewModel::completeLesson,
                onUpdateDailyGoal = viewModel::updateDailyStudyGoal,
                onOpenStudyChat = { prompt -> askAgent(AgentId.STUDY, prompt) },
                studyPlan = studyPlan,
                onRecordMistake = memoryVm::recordStudyMistake,
                studioContent = {
                    AiStudyStudioCard(
                        studyPlan = studyPlan,
                        quizState = quizState,
                        onGenerateQuiz = phase78Vm::generatePersonalizedQuiz,
                        onClearQuiz = phase78Vm::clearQuiz,
                    )
                },
            )
            NavSection.AGENTS -> AgentsScreen(
                messages = chatMessages,
                onLaunchAgentChat = askAgent,
                agentConfigs = agentConfigs,
                activityLog = agentActivity,
                isRunningAutomation = isRunningAutomation,
                onToggleEnabled = hubVm::setAgentEnabled,
                onToggleApproval = hubVm::setAgentApprovalRequired,
                onChangeSchedule = hubVm::setAgentSchedule,
                onRunAgentNow = { agent ->
                    hubVm.runAgentManually(
                        agent = agent,
                        workspaceContext = viewModel.buildWorkspaceContext(),
                        modelProfile = currentModelProfile,
                    )
                },
                onRunScheduledCheck = {
                    hubVm.runScheduledCheck(
                        workspaceContext = viewModel.buildWorkspaceContext(),
                        modelProfile = currentModelProfile,
                    )
                },
                onApproveActivity = hubVm::approveOrRejectActivity,
                onClearActivityLog = hubVm::clearActivityLog,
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
                taskHistory = taskHistory,
            )
            NavSection.GITHUB -> GitHubScreen(
                savedUsername = githubUsername,
                fetchState = githubFetchState,
                checklist = githubChecklist,
                onFetchProfile = viewModel::fetchGitHubPublicProfile,
                onToggleChecklist = viewModel::toggleGitHubChecklist,
                onAddChecklistItem = viewModel::addGitHubChecklistItem,
                onDeleteChecklistItem = viewModel::deleteGitHubChecklistItem,
                onAskGitHubAgent = askAgent,
                repoDetailsState = repoDetailsState,
                monitoredRepos = monitoredRepos,
                onInspectRepo = hubVm::inspectGitHubRepo,
                onToggleMonitorRepo = hubVm::toggleMonitorRepo,
                onRemoveMonitoredRepo = hubVm::removeMonitoredRepo,
            )
            NavSection.INTEGRATIONS -> IntegrationsScreen(
                integrations = integrations,
                onSaveConfig = viewModel::saveIntegrationConfig,
                onDraftWithAgent = askAgent,
                onDisconnect = hubVm::disconnectIntegration,
                savedOpportunities = opportunities,
                eligibilityProfile = eligibilityProfile,
                onSaveOpportunity = hubVm::saveOpportunity,
                onSaveOfficialProgram = hubVm::saveOfficialProgram,
                onUpdateOpportunityStatus = hubVm::updateOpportunityStatus,
                onUpdateOpportunityDetails = hubVm::updateOpportunityDetails,
                onToggleOpportunityChecklist = hubVm::toggleOpportunityChecklist,
                onDraftOpportunityPitch = { opp ->
                    hubVm.draftOpportunityPitchWithAi(opp, currentModelProfile)
                },
                onDeleteOpportunity = hubVm::deleteOpportunity,
                onSaveEligibilityProfile = hubVm::saveEligibilityProfile,
                devToFetchState = devToFetchState,
                savedArticles = savedArticles,
                isDraftingArticle = isDraftingArticle,
                onFetchDevToArticles = hubVm::fetchDevToArticles,
                onSaveDevToArticle = hubVm::saveDevToArticle,
                onDraftDevToArticle = { topic ->
                    hubVm.draftDevToArticleWithAi(topic, currentModelProfile)
                },
                onDeleteSavedArticle = hubVm::deleteSavedArticle,
            )
            NavSection.CHAT -> ChatScreen(
                selectedAgent = selectedAgent,
                messages = chatMessages,
                streamState = chatStreamState,
                pendingPrompt = pendingPrompt,
                onConsumePendingPrompt = { viewModel.consumePendingPrompt() },
                onSelectAgent = viewModel::selectAgent,
                onSendMessage = { text, agent ->
                    viewModel.sendMessage(
                        rawText = text,
                        agent = agent,
                        enabledAgents = enabledAgentsSet,
                    )
                },
                onClearHistory = { viewModel.clearChatHistory(activeThreadId) },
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
                        agent = agent,
                    )
                },
                threads = chatThreads,
                activeThreadId = activeThreadId,
                onSelectThread = viewModel::selectChatThread,
                onCreateThread = viewModel::createChatThread,
                onRenameThread = viewModel::renameChatThread,
                onDeleteThread = viewModel::deleteChatThread,
                onSendMessageWithAttachment = { text, agent, label, preview ->
                    viewModel.sendMessage(
                        rawText = text,
                        agent = agent,
                        attachmentLabel = label,
                        attachmentPreview = preview,
                        enabledAgents = enabledAgentsSet,
                    )
                },
                memoryEnabled = profile.memoryEnabled,
                modelBadgeLabel = currentModelProfile.displayName,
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
                                    phase78Vm.approveAndRunActivePlan(viewModel.buildWorkspaceContext())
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
                studyPlan = studyPlan,
                memoryEnabled = profile.memoryEnabled,
                localOnlyLabel = "Device-local SQLite",
                onToggleMemoryEnabled = viewModel::updateMemoryEnabled,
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
                lastSyncSummary = if (syncMetaMap.isEmpty()) "Local-Only mode (sign in with Google to sync)" else "${syncMetaMap.values.count { it.syncState == "SYNCED" }} synced · ${syncMetaMap.values.count { it.syncState == "PENDING_UPLOAD" }} pending",
                onToggleSyncApproval = phase78Vm::toggleMemorySyncApproval,
                onSyncNow = phase78Vm::syncMemoriesNow,
            )
            NavSection.RESEARCH -> ResearchScreen(
                researchState = researchState,
                savedBriefs = researchBriefs,
                onGenerate = viewModel::generateResearch,
                onSaveBrief = viewModel::saveCurrentResearch,
                onDeleteBrief = viewModel::deleteResearchBrief,
                onClearError = viewModel::clearResearchError,
                onAddTaskFromIdea = { title, category ->
                    viewModel.createTask(
                        title = title,
                        description = "Project idea saved from AI Research.",
                        category = category,
                        recurrence = TaskRecurrence.NONE,
                        customDays = null,
                        priority = TaskPriority.MEDIUM,
                        deadline = null,
                        agent = AgentId.RESEARCH,
                    )
                },
                onDeepDiveChat = askAgent,
            )
            NavSection.ANALYTICS -> AnalyticsScreen(
                tasks = tasks,
                milestones = milestones,
                integrations = integrations,
                messages = chatMessages,
                activeMonthKey = activeMonthKey,
                localOnlyMode = true,
                studyStats = studyStats,
                studyProgress = studyProgress,
                githubUsername = githubUsername,
                savedResearchCount = researchBriefs.size,
            )
            NavSection.SETTINGS -> LocalSettingsScreen(
                displayName = profile.displayName,
                activeMonthKey = activeMonthKey,
                dailyGoal = studyStats.dailyGoalLessons,
                taskCount = tasks.size,
                studyXp = studyStats.totalXp,
                researchCount = researchBriefs.size,
                isSeeding = isSeeding,
                memoryEnabled = profile.memoryEnabled,
                preferredAiModel = currentModelProfile,
                onSaveName = viewModel::updateDisplayName,
                onUpdateDailyGoal = viewModel::updateDailyStudyGoal,
                onUpdateMemoryEnabled = viewModel::updateMemoryEnabled,
                onUpdateAiModel = viewModel::updatePreferredAiModel,
                onSeedStarters = viewModel::seedStarterTemplates,
                onOpenCloudSignIn = onOpenCloudSignIn,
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
                        Spacer(Modifier.height(16.dp))
                        NavSection.entries.forEach { section ->
                            NavigationDrawerItem(
                                icon = { Icon(localNavIcon(section), contentDescription = null) },
                                label = { Text(section.label, maxLines = 1) },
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
                                        text = currentSection.label,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = TextPrimary,
                                    )
                                },
                                actions = {
                                    NeonBadge(text = "LOCAL + AI", color = NeonCyan)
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
                            Spacer(Modifier.height(14.dp))
                            NavSection.entries.forEach { section ->
                                NavigationDrawerItem(
                                    icon = { Icon(localNavIcon(section), contentDescription = null) },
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
                                        text = if (currentSection == NavSection.DASHBOARD) "Kabeesh AI" else currentSection.label,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary,
                                    )
                                },
                                actions = {
                                    NeonBadge(text = "LIVE AI", color = NeonEmerald)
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
                                FULL_BAR_SECTIONS.forEach { section ->
                                    NavigationBarItem(
                                        selected = currentSection == section,
                                        onClick = { navigateTo(section) },
                                        icon = { Icon(localNavIcon(section), contentDescription = section.label) },
                                        label = { Text(section.shortLabel, maxLines = 1) },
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
                text = "SQLite · Cycle $activeMonthKey",
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan,
            )
        }
    }
}

@Composable
private fun LocalSettingsScreen(
    displayName: String,
    activeMonthKey: String,
    dailyGoal: Int,
    taskCount: Int,
    studyXp: Int,
    researchCount: Int,
    isSeeding: Boolean,
    memoryEnabled: Boolean,
    preferredAiModel: AiModelProfile,
    onSaveName: (String) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onUpdateMemoryEnabled: (Boolean) -> Unit,
    onUpdateAiModel: (AiModelProfile) -> Unit,
    onSeedStarters: () -> Unit,
    onOpenCloudSignIn: () -> Unit,
    automationContent: (@Composable () -> Unit)? = null,
) {
    var draftName by remember(displayName) { mutableStateOf(displayName) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("local_settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassCard(glowColor = NeonCyan, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Local-First Workspace", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    NeonBadge(text = "LIVE AI", color = NeonEmerald)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Tasks, Study progress, Chat history, Research briefs, and Career handles persist locally in Room SQLite (kabeesh_local.db). Gemini AI Tutor/Chat/Research run live via Firebase AI Logic & App Check.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Cycle: $activeMonthKey  ·  Tasks: $taskCount  ·  Study: $studyXp XP  ·  Research: $researchCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                )
            }
        }

        item {
            GlassCard(glowColor = NeonPurple, contentPadding = 16.dp) {
                Text("Profile & Daily Study Goal", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it.take(120) },
                    label = { Text("Display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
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
                Spacer(Modifier.height(4.dp))
                Text("Daily interactive lessons target:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3, 5).forEach { goal ->
                        FilterChip(
                            selected = dailyGoal == goal,
                            onClick = { onUpdateDailyGoal(goal) },
                            label = { Text("$goal/day") },
                        )
                    }
                }
            }
        }

        item {
            GlassCard(glowColor = NeonAmber, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("AI Model & Memory Controls", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Choose how Kabeesh AI answers requests. Free-first policy: never silently switches to paid APIs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiModelProfile.entries.forEach { option ->
                        FilterChip(
                            selected = preferredAiModel == option,
                            onClick = { onUpdateAiModel(option) },
                            label = {
                                Text(
                                    text = option.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_model_chip_${option.name.lowercase()}"),
                        )
                    }
                    Text(
                        text = "${preferredAiModel.providerLabel} — ${preferredAiModel.detail}",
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
                        Text("Persistent Workspace Memory", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text(
                            text = if (memoryEnabled) {
                                "Includes tasks, study progress & thread history in AI context."
                            } else {
                                "Paused: AI only sees your current message (zero history sent)."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = memoryEnabled,
                        onCheckedChange = onUpdateMemoryEnabled,
                        modifier = Modifier.testTag("settings_memory_switch"),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Zero paid APIs added. GitHub & Dev.to use free public REST APIs.",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonEmerald,
                    )
                }
            }
        }

        item {
            GlassCard(glowColor = NeonCyan, contentPadding = 16.dp) {
                Text("Starter Task Templates", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Adds missing default permanent habits and monthly goals into SQLite without overwriting existing records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(12.dp))
                NeonButton(
                    text = if (isSeeding) "Loading…" else "Load Starter Tasks",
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
                    Text("Optional Google Cloud Sync", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Everything already works offline-first with live AI right here. Sign in with Google only if you want multi-device Firestore sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onOpenCloudSignIn,
                    modifier = Modifier.testTag("open_cloud_sign_in_button"),
                ) {
                    Text("Switch to Google Cloud Workspace →", color = NeonEmerald, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (automationContent != null) {
            item { automationContent() }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
