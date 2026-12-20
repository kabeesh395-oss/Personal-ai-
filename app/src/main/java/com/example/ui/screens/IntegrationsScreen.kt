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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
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
import com.example.data.IntegrationStatus
import com.example.data.PlatformId
import com.example.data.PlatformIntegration
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.agentColor
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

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
) {
    val byPlatform = integrations.associateBy { it.platformEnum }
    var editingPlatform by remember { mutableStateOf<PlatformId?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("integrations_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassCard(glowColor = NeonAmber, contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = NeonAmber,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Honest Integration Policy",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Never fake OAuth connections. Save only public handles/URLs here — never paste passwords, API keys, or personal access tokens into the app. All external actions require your manual approval.",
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
            val statusColor = when (status) {
                IntegrationStatus.PROFILE_LINKED_ONLY -> NeonCyan
                IntegrationStatus.OAUTH_REQUIRED -> NeonAmber
                IntegrationStatus.NOT_CONNECTED -> TextMuted
            }
            val approvalRequired = saved?.requireApproval ?: true

            GlassCard(glowColor = if (saved != null && saved.handle.isNotBlank()) NeonCyan else null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = platform.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = platform.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    NeonBadge(text = status.label, color = statusColor)
                }

                Spacer(Modifier.height(10.dp))

                if (!saved?.handle.isNullOrBlank() || !saved?.profileUrl.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = saved?.handle?.ifBlank { saved.profileUrl.orEmpty() }.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Text(
                    text = platform.apiRequirementNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = platform.freeTierNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonEmerald,
                )

                if (!saved?.notes.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Notes: ${saved?.notes.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NeonBadge(
                        text = if (approvalRequired) "APPROVAL: ON" else "MANUAL ONLY",
                        color = if (approvalRequired) NeonAmber else NeonPurple,
                    )
                    Row {
                        TextButton(
                            onClick = { onDraftWithAgent(platform.suggestedAgent, platform.draftPrompt) },
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = agentColor(platform.suggestedAgent),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Draft", color = agentColor(platform.suggestedAgent))
                        }
                        TextButton(
                            onClick = { editingPlatform = platform },
                            modifier = Modifier.testTag("configure_${platform.name.lowercase()}"),
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Configure", color = NeonCyan)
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
                Text(
                    "Public profile metadata only. Do not enter passwords, API keys, or secrets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonAmber,
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.take(120) },
                    label = { Text("Public handle (${platform.handlePlaceholder})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.take(300) },
                    label = { Text("Public profile URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(1000) },
                    label = { Text("Goals / checklist notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Ask approval before actions",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                    )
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
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}
