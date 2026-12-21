package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import com.example.data.DevToArticle
import com.example.data.IntegrationStatus
import com.example.data.OfficialDiscoveryEntry
import com.example.data.PlatformId
import com.example.data.PlatformIntegration
import com.example.local.DevToFetchState
import com.example.local.LocalEligibilityProfileEntity
import com.example.local.LocalSavedArticleEntity
import com.example.local.LocalSavedOpportunityEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.agentColor
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun platformAuthStatus(platform: PlatformId): Pair<String, Boolean> = when (platform) {
    PlatformId.GITHUB -> "Public REST (No Auth) · OAuth Backend Optional" to true
    PlatformId.DEV_TO -> "Public Forem REST (No Auth) · API Key Backend Optional" to true
    PlatformId.LINKEDIN -> "OAuth 2.0 Required · Not Configured" to false
    PlatformId.UNSTOP -> "No Public Write API · Manual Application" to false
    PlatformId.DEVPOST -> "No Public Write API · Manual Submission" to false
}

private fun platformFeatures(platform: PlatformId): List<String> = when (platform) {
    PlatformId.GITHUB -> listOf("Public repos", "Commits & branches", "Issues & PRs", "Watchlist", "README drafts")
    PlatformId.LINKEDIN -> listOf("Post drafts", "Profile review", "Career notes", "Approval-gated only")
    PlatformId.UNSTOP -> listOf("Opportunity tracker", "Deadline alerts", "Checklists", "Official link browse")
    PlatformId.DEVPOST -> listOf("Hackathon tracker", "Submission deadlines", "AI pitch draft", "Official browse")
    PlatformId.DEV_TO -> listOf("Live article search", "Reading list", "AI article drafts", "Approval-gated publish")
}

private fun formatSyncTime(ms: Long): String {
    if (ms <= 0L) return "Never synced"
    return SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(ms))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntegrationsScreen(
    integrations: List<PlatformIntegration>,
    onSaveConfig: (
        platform: PlatformId,
        handle: String,
        profileUrl: String?,
        requireApproval: Boolean,
        notes: String,
    ) -> Unit,
    onDraftWithAgent: (AgentId, String) -> Unit,
    onDisconnect: (PlatformId) -> Unit = {},
    savedOpportunities: List<LocalSavedOpportunityEntity> = emptyList(),
    eligibilityProfile: LocalEligibilityProfileEntity = LocalEligibilityProfileEntity(),
    onSaveOpportunity: (PlatformId, String, String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onSaveOfficialProgram: (OfficialDiscoveryEntry) -> Unit = {},
    onUpdateOpportunityStatus: (String, String) -> Unit = { _, _ -> },
    onUpdateOpportunityDetails: (String, String, String) -> Unit = { _, _, _ -> },
    onToggleOpportunityChecklist: (String, String) -> Unit = { _, _ -> },
    onDraftOpportunityPitch: (LocalSavedOpportunityEntity) -> Unit = {},
    onDeleteOpportunity: (String) -> Unit = {},
    onSaveEligibilityProfile: (LocalEligibilityProfileEntity) -> Unit = {},
    devToFetchState: DevToFetchState = DevToFetchState.Idle,
    savedArticles: List<LocalSavedArticleEntity> = emptyList(),
    isDraftingArticle: Boolean = false,
    onFetchDevToArticles: (String) -> Unit = {},
    onSaveDevToArticle: (DevToArticle) -> Unit = {},
    onDraftDevToArticle: (String) -> Unit = {},
    onDeleteSavedArticle: (String) -> Unit = {},
) {
    val byPlatform = integrations.associateBy { it.platformEnum }
    var editingPlatform by remember { mutableStateOf<PlatformId?>(null) }
    var sectionTab by remember { mutableStateOf("DASHBOARD") } // DASHBOARD | OPPORTUNITIES | DEVTO

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("integrations_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Unified Section Switcher
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = sectionTab == "DASHBOARD",
                        onClick = { sectionTab = "DASHBOARD" },
                        label = { Text("Dashboard") },
                    )
                }
                item {
                    FilterChip(
                        selected = sectionTab == "OPPORTUNITIES",
                        onClick = { sectionTab = "OPPORTUNITIES" },
                        label = { Text("Opportunities (${savedOpportunities.size})") },
                    )
                }
                item {
                    FilterChip(
                        selected = sectionTab == "DEVTO",
                        onClick = { sectionTab = "DEVTO" },
                        label = { Text("Dev.to (${savedArticles.size})") },
                    )
                }
            }
        }

        when (sectionTab) {
            "OPPORTUNITIES" -> {
                item {
                    OpportunitiesDiscoveryPanel(
                        savedOpportunities = savedOpportunities,
                        eligibilityProfile = eligibilityProfile,
                        onSaveOpportunity = onSaveOpportunity,
                        onSaveOfficialProgram = onSaveOfficialProgram,
                        onUpdateStatus = onUpdateOpportunityStatus,
                        onUpdateDetails = onUpdateOpportunityDetails,
                        onToggleChecklist = onToggleOpportunityChecklist,
                        onDraftPitch = onDraftOpportunityPitch,
                        onDeleteOpportunity = onDeleteOpportunity,
                        onSaveEligibilityProfile = onSaveEligibilityProfile,
                    )
                }
            }

            "DEVTO" -> {
                item {
                    DevToArticlesPanel(
                        fetchState = devToFetchState,
                        savedArticles = savedArticles,
                        isDrafting = isDraftingArticle,
                        onFetchArticles = onFetchDevToArticles,
                        onSaveArticle = onSaveDevToArticle,
                        onDraftArticle = onDraftDevToArticle,
                        onDeleteSaved = onDeleteSavedArticle,
                    )
                }
            }

            else -> {
                item {
                    GlassCard(glowColor = NeonAmber, contentPadding = 14.dp) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Unified Security & Honest Auth Policy", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "No hardcoded secrets or fake OAuth tokens. Live public reads work for GitHub & Dev.to only. LinkedIn, Unstop, and Devpost private/write operations remain manual & approval-gated.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }

                items(PlatformId.entries) { platform ->
                    val saved = byPlatform[platform]
                    val status = saved?.statusEnum ?: IntegrationStatus.NOT_CONNECTED
                    val (authLabel, hasLivePublicApi) = platformAuthStatus(platform)
                    val statusColor = when (status) {
                        IntegrationStatus.PROFILE_LINKED_ONLY -> NeonCyan
                        IntegrationStatus.OAUTH_REQUIRED -> NeonAmber
                        IntegrationStatus.NOT_CONNECTED -> TextMuted
                    }
                    val approvalRequired = saved?.requireApproval ?: true
                    val isLinked = !saved?.handle.isNullOrBlank() || !saved?.profileUrl.isNullOrBlank()

                    GlassCard(glowColor = if (isLinked) NeonCyan else null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(platform.displayName, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                Text(platform.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            NeonBadge(text = status.label, color = statusColor)
                        }

                        Spacer(Modifier.height(8.dp))
                        Text("Auth: $authLabel", style = MaterialTheme.typography.labelSmall, color = if (hasLivePublicApi) NeonEmerald else NeonAmber)
                        Text("Last sync: ${formatSyncTime(saved?.lastSyncedAtMs ?: 0L)}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text("Agent permission: ${platform.suggestedAgent.displayName} · ${if (approvalRequired) "Approval required" else "Manual review"}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)

                        if (isLinked) {
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Link, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(saved?.handle?.ifBlank { saved.profileUrl.orEmpty() }.orEmpty(), style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            platformFeatures(platform).forEach { feat ->
                                NeonBadge(text = feat, color = NeonPurple)
                            }
                        }

                        if (!saved?.notes.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Notes: ${saved?.notes.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row {
                                TextButton(onClick = { onDraftWithAgent(platform.suggestedAgent, platform.draftPrompt) }) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = agentColor(platform.suggestedAgent), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Draft", color = agentColor(platform.suggestedAgent))
                                }
                                TextButton(
                                    onClick = { editingPlatform = platform },
                                    modifier = Modifier.testTag("configure_${platform.name.lowercase()}"),
                                ) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Config", color = NeonCyan)
                                }
                            }
                            if (isLinked) {
                                TextButton(onClick = { onDisconnect(platform) }) {
                                    Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = NeonRose, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Disconnect", color = NeonRose)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    if (editingPlatform != null) {
        val platform = editingPlatform!!
        val saved = byPlatform[platform]
        IntegrationConfigDialog(
            platform = platform,
            initialHandle = saved?.handle.orEmpty(),
            initialUrl = saved?.profileUrl.orEmpty(),
            initialRequireApproval = saved?.requireApproval ?: true,
            initialNotes = saved?.notes.orEmpty(),
            onDismiss = { editingPlatform = null },
            onSave = { handle, url, approval, notes ->
                onSaveConfig(platform, handle, url.takeIf { it.isNotBlank() }, approval, notes)
                editingPlatform = null
            },
        )
    }
}

@Composable
private fun IntegrationConfigDialog(
    platform: PlatformId,
    initialHandle: String,
    initialUrl: String,
    initialRequireApproval: Boolean,
    initialNotes: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean, String) -> Unit,
) {
    var handle by remember { mutableStateOf(initialHandle) }
    var url by remember { mutableStateOf(initialUrl) }
    var requireApproval by remember { mutableStateOf(initialRequireApproval) }
    var notes by remember { mutableStateOf(initialNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = { Text("Configure ${platform.displayName}", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Public profile metadata only. Never enter passwords, API keys, or OAuth secrets.", style = MaterialTheme.typography.bodySmall, color = NeonAmber)
                OutlinedTextField(value = handle, onValueChange = { handle = it.take(120) }, label = { Text("Public handle (${platform.handlePlaceholder})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it.take(300) }, label = { Text("Public profile URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it.take(1000) }, label = { Text("Goals / checklist notes") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Ask approval before actions", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Switch(checked = requireApproval, onCheckedChange = { requireApproval = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(handle.trim(), url.trim(), requireApproval, notes.trim()) }) {
                Text("Save", color = NeonCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
    )
}
