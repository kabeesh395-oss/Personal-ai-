package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OfficialIntegrationsCatalog
import com.example.local.LocalNotificationHistoryEntity
import com.example.local.LocalNotificationPrefsEntity
import com.example.notifications.KabeeshNotificationManager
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatTimeHm(hour: Int, minute: Int): String =
    "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

private fun formatTimestampShort(ms: Long): String {
    if (ms <= 0L) return "Never"
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ms))
}

@Composable
fun AutomationNotificationsSection(
    prefs: LocalNotificationPrefsEntity,
    history: List<LocalNotificationHistoryEntity>,
    isSyncing: Boolean,
    onUpdatePrefs: ((LocalNotificationPrefsEntity) -> LocalNotificationPrefsEntity) -> Unit,
    onSendTestNotification: () -> Unit,
    onClearHistory: () -> Unit,
    onRunMaintenanceNow: () -> Unit,
    onRunResearchSyncNow: () -> Unit,
    onSyncMemoriesNow: () -> Unit,
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(KabeeshNotificationManager.hasNotificationPermission(context))
    }
    var showHistory by remember { mutableStateOf(false) }
    var showIntegrationsRef by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Background Automation & Cloud Sync Card
        GlassCard(glowColor = NeonCyan, contentPadding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Background Automation (WorkManager)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Runs periodic task checks, monthly cycle refresh, deadline checks, Daily Brief generation, public Research refresh, and approved memory sync. Note: Android battery optimizations mean exact-to-the-minute execution is not guaranteed.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Scheduled background checks", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text(
                        "Daily Brief target: ${formatTimeHm(prefs.dailyBriefHour, prefs.dailyBriefMinute)} · Battery-not-low",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
                Switch(
                    checked = prefs.backgroundAutomationEnabled,
                    onCheckedChange = { enabled ->
                        onUpdatePrefs { it.copy(backgroundAutomationEnabled = enabled) }
                    },
                    modifier = Modifier.testTag("automation_toggle"),
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = {
                        val nextHour = (prefs.dailyBriefHour + 1) % 24
                        onUpdatePrefs { it.copy(dailyBriefHour = nextHour) }
                    },
                ) {
                    Text("Brief Hour: ${formatTimeHm(prefs.dailyBriefHour, prefs.dailyBriefMinute)}", color = NeonCyan)
                }
                TextButton(
                    onClick = {
                        val nextHour = (prefs.studyReminderHour + 1) % 24
                        onUpdatePrefs { it.copy(studyReminderHour = nextHour) }
                    },
                ) {
                    Text("Study Hour: ${formatTimeHm(prefs.studyReminderHour, prefs.studyReminderMinute)}", color = NeonPurple)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Last run: ${formatTimestampShort(prefs.lastAutomationRunAtMs)} — ${prefs.lastAutomationSummary}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            Text(
                text = "Last memory sync: ${formatTimestampShort(prefs.lastSyncAtMs)} — ${prefs.lastSyncSummary}",
                style = MaterialTheme.typography.labelSmall,
                color = NeonEmerald,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRunMaintenanceNow,
                    modifier = Modifier.weight(1f).testTag("run_maintenance_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run Brief")
                }
                OutlinedButton(
                    onClick = onRunResearchSyncNow,
                    modifier = Modifier.weight(1f).testTag("run_research_sync_button"),
                ) {
                    Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Feed + Sync")
                }
            }
            Spacer(Modifier.height(8.dp))
            NeonButton(
                text = if (isSyncing) "Syncing Memories..." else "Sync Approved Memories Now",
                onClick = onSyncMemoriesNow,
                enabled = !isSyncing,
                modifier = Modifier.fillMaxWidth().testTag("settings_sync_memories_button"),
            )
        }

        // 2. Real Android Notifications Card
        GlassCard(glowColor = NeonPurple, contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Android Notifications", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                NeonBadge(
                    text = if (hasNotifPermission) "ALLOWED" else "PERMISSION NEEDED",
                    color = if (hasNotifPermission) NeonEmerald else NeonAmber,
                )
            }
            Spacer(Modifier.height(8.dp))
            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OutlinedButton(
                    onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.fillMaxWidth().testTag("request_notif_permission_button"),
                ) {
                    Text("Grant Android 13+ Notification Permission")
                }
                Spacer(Modifier.height(8.dp))
            }

            PrefToggleRow("All Kabeesh notifications", prefs.notificationsEnabled) { checked ->
                onUpdatePrefs { it.copy(notificationsEnabled = checked) }
            }
            PrefToggleRow("Upcoming deadlines", prefs.deadlinesEnabled && prefs.notificationsEnabled) { checked ->
                onUpdatePrefs { it.copy(deadlinesEnabled = checked) }
            }
            PrefToggleRow("Pending daily tasks", prefs.pendingTasksEnabled && prefs.notificationsEnabled) { checked ->
                onUpdatePrefs { it.copy(pendingTasksEnabled = checked) }
            }
            PrefToggleRow("Study reminders", prefs.studyRemindersEnabled && prefs.notificationsEnabled) { checked ->
                onUpdatePrefs { it.copy(studyRemindersEnabled = checked) }
            }
            PrefToggleRow("New matching opportunities", prefs.opportunitiesEnabled && prefs.notificationsEnabled) { checked ->
                onUpdatePrefs { it.copy(opportunitiesEnabled = checked) }
            }
            PrefToggleRow("Failed agent runs", prefs.agentFailuresEnabled && prefs.notificationsEnabled) { checked ->
                onUpdatePrefs { it.copy(agentFailuresEnabled = checked) }
            }
            PrefToggleRow("Project / GitHub updates", prefs.projectUpdatesEnabled && prefs.notificationsEnabled) { checked ->
                onUpdatePrefs { it.copy(projectUpdatesEnabled = checked) }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onSendTestNotification,
                    modifier = Modifier.weight(1f).testTag("send_test_notification_button"),
                ) {
                    Text("Test Notification")
                }
                OutlinedButton(
                    onClick = { showHistory = !showHistory },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("History (${history.size})")
                }
            }

            AnimatedVisibility(visible = showHistory) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Delivery Audit Log", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                        if (history.isNotEmpty()) {
                            IconButton(onClick = onClearHistory) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear history", tint = NeonRose, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (history.isEmpty()) {
                        Text("No notifications logged yet.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    } else {
                        history.take(10).forEach { item ->
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(item.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = TextPrimary, modifier = Modifier.weight(1f))
                                    NeonBadge(
                                        text = if (item.deliveredToSystem) "DELIVERED" else "LOGGED",
                                        color = if (item.deliveredToSystem) NeonEmerald else NeonAmber,
                                    )
                                }
                                Text("${item.category} · ${formatTimestampShort(item.createdAtMs)} · ${item.deliveryNote}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        }

        // 3. Official Platform API & OAuth Reference
        GlassCard(glowColor = NeonAmber, contentPadding = 16.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showIntegrationsRef = !showIntegrationsRef },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Api, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Official Integration API Options", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Icon(
                    imageVector = if (showIntegrationsRef) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle API reference",
                    tint = TextSecondary,
                )
            }
            AnimatedVisibility(visible = showIntegrationsRef) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OfficialIntegrationsCatalog.specs.forEach { spec ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(spec.platform.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                                NeonBadge(text = spec.currentStatus, color = NeonCyan)
                            }
                            Text("Auth: ${spec.officialAuthMethod}", style = MaterialTheme.typography.labelSmall, color = NeonAmber)
                            Text(spec.allowedCapabilities, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text(spec.restrictionNote, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrefToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
