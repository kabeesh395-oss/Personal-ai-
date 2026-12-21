package com.example.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.ai.ExecutionPlan
import com.example.ai.MultimodalCapabilityCatalog
import com.example.ai.PlanStepStatus
import com.example.local.MultimodalUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.voice.VoiceLanguage
import com.example.voice.VoiceUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceAndMultimodalToolbar(
    voiceState: VoiceUiState,
    multimodalState: MultimodalUiState,
    hasMicPermission: Boolean,
    onSelectLanguage: (VoiceLanguage) -> Unit,
    onToggleConversationMode: (Boolean) -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onStopSpeaking: () -> Unit,
    onAnalyzeImage: (Uri, String) -> Unit,
    onAnalyzeDocument: (Uri, String) -> Unit,
    onClearMultimodal: () -> Unit,
    onBuildPlanFromPrompt: () -> Unit,
    promptPreview: String,
) {
    var showVoicePanel by remember { mutableStateOf(false) }
    var showMultimodalPanel by remember { mutableStateOf(false) }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onStartListening()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onAnalyzeImage(uri, promptPreview)
            showMultimodalPanel = true
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onAnalyzeDocument(uri, promptPreview)
            showMultimodalPanel = true
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Compact quick-action row
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = showVoicePanel || voiceState.isListening,
                onClick = { showVoicePanel = !showVoicePanel },
                label = { Text(if (voiceState.isListening) "Listening..." else "Voice (${voiceState.selectedLanguage.displayName})") },
                leadingIcon = {
                    Icon(
                        if (voiceState.isListening) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = "Voice Assistant",
                        modifier = Modifier.size(16.dp),
                    )
                },
                modifier = Modifier.testTag("toggle_voice_panel_chip"),
            )
            FilterChip(
                selected = showMultimodalPanel,
                onClick = { showMultimodalPanel = !showMultimodalPanel },
                label = { Text("Image / PDF / Code") },
                leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("toggle_multimodal_chip"),
            )
            FilterChip(
                selected = false,
                onClick = onBuildPlanFromPrompt,
                label = { Text("Plan & Collaborate") },
                leadingIcon = { Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("build_plan_chip"),
            )
        }

        // Voice Assistant Panel
        AnimatedVisibility(visible = showVoicePanel || voiceState.isListening || voiceState.isSpeaking) {
            GlassCard(glowColor = if (voiceState.isListening) NeonEmerald else NeonCyan, contentPadding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Voice Assistant (EN / தமிழ்)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VoiceLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = voiceState.selectedLanguage == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.nativeLabel) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Voice conversation mode (auto-speak replies)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Switch(
                        checked = voiceState.conversationModeEnabled,
                        onCheckedChange = onToggleConversationMode,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = voiceState.partialTranscript.ifBlank { voiceState.statusMessage },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (voiceState.isListening) NeonEmerald else TextSecondary,
                )
                voiceState.errorMessage?.let { err ->
                    Text(err, style = MaterialTheme.typography.labelSmall, color = NeonRose)
                }
                if (voiceState.selectedLanguage == VoiceLanguage.TAMIL && !voiceState.tamilVoiceAvailable) {
                    Text(
                        "Note: Install Tamil TTS voice data in Android settings if spoken Tamil replies are silent.",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonAmber,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeonButton(
                        text = if (voiceState.isListening) "Stop Listening" else "Start Listening",
                        onClick = {
                            if (voiceState.isListening) {
                                onStopListening()
                            } else if (hasMicPermission) {
                                onStartListening()
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("voice_listen_button"),
                    )
                    if (voiceState.isSpeaking) {
                        OutlinedButton(onClick = onStopSpeaking) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Stop speaking", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mute")
                        }
                    }
                }
            }
        }

        // Multimodal Analyzer Panel
        AnimatedVisibility(visible = showMultimodalPanel || multimodalState !is MultimodalUiState.Idle) {
            GlassCard(glowColor = NeonPurple, contentPadding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Multimodal Analysis (Zero-Permission)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    IconButton(onClick = {
                        onClearMultimodal()
                        showMultimodalPanel = false
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close multimodal panel", tint = TextMuted, modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    "Models: gemini-4-hydrogen (LOW) primary → gemini-3.5-flash-lite (MINIMAL) fallback",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).testTag("pick_image_multimodal_button"),
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Image / Shot")
                    }
                    OutlinedButton(
                        onClick = {
                            docPicker.launch(arrayOf("application/pdf", "text/*", "application/json"))
                        },
                        modifier = Modifier.weight(1f).testTag("pick_doc_multimodal_button"),
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF / Code")
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (multimodalState) {
                    MultimodalUiState.Idle -> {
                        MultimodalCapabilityCatalog.capabilities.take(3).forEach { cap ->
                            Text("• ${cap.capability}: ${cap.note}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                    MultimodalUiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NeonPurple)
                            Text("Analyzing attachment with Gemini...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    is MultimodalUiState.Success -> {
                        val res = multimodalState.result
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(res.fileName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                            NeonBadge(text = res.modelUsed, color = NeonEmerald)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(res.responseText, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    is MultimodalUiState.Error -> {
                        Text("Analysis failed: ${multimodalState.message}", style = MaterialTheme.typography.bodySmall, color = NeonRose)
                    }
                }
            }
        }
    }
}

@Composable
fun ExecutionPlanCard(
    plan: ExecutionPlan,
    isRunning: Boolean,
    onApproveAndRun: () -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassCard(glowColor = if (plan.status == "PARTIAL_FAILURE") NeonRose else NeonCyan, contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(plan.intentLabel, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(plan.goal, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 2)
            }
            NeonBadge(
                text = plan.status,
                color = when (plan.status) {
                    "COMPLETED" -> NeonEmerald
                    "PARTIAL_FAILURE", "CANCELLED" -> NeonRose
                    "RUNNING" -> NeonAmber
                    else -> NeonCyan
                },
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close plan", tint = TextMuted, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { plan.progressFraction },
            modifier = Modifier.fillMaxWidth(),
            color = NeonEmerald,
        )
        Spacer(Modifier.height(8.dp))

        plan.steps.forEachIndexed { idx, step ->
            val badgeColor = when (step.status) {
                PlanStepStatus.COMPLETED -> NeonEmerald
                PlanStepStatus.RUNNING -> NeonAmber
                PlanStepStatus.FAILED, PlanStepStatus.CANCELLED -> NeonRose
                PlanStepStatus.SKIPPED -> TextMuted
                PlanStepStatus.PENDING -> NeonCyan
            }
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${idx + 1}. ${step.title}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    NeonBadge(text = "${step.agent.displayName} · ${step.status.label}", color = badgeColor)
                }
                if (step.requiresApproval) {
                    Text("Requires review before any external action.", style = MaterialTheme.typography.labelSmall, color = NeonAmber)
                }
                if (step.dependsOnStepIds.isNotEmpty()) {
                    Text("Depends on: ${step.dependsOnStepIds.joinToString()}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
                if (step.resultSummary.isNotBlank()) {
                    Text(step.resultSummary.take(260), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isRunning) {
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth().testTag("stop_plan_button"),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, tint = NeonRose, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Stop Workflow", color = NeonRose)
                }
            } else if (plan.status == "DRAFT" || plan.status == "PARTIAL_FAILURE" || plan.status == "CANCELLED") {
                NeonButton(
                    text = if (plan.status == "DRAFT") "Approve & Run Plan" else "Re-run Plan",
                    onClick = onApproveAndRun,
                    modifier = Modifier.fillMaxWidth().testTag("approve_run_plan_button"),
                )
            }
        }
    }
}
