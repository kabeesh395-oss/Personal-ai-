package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonButton
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    profile: UserProfile?,
    userEmail: String?,
    activeMonthKey: String,
    isSeeding: Boolean,
    onSavePreferences: (displayName: String, approvalRequiredDefault: Boolean) -> Unit,
    onSeedStarters: () -> Unit,
    onSignOut: () -> Unit,
    automationContent: (@Composable () -> Unit)? = null,
) {
    var displayName by remember(profile?.displayName) {
        mutableStateOf(profile?.displayName.orEmpty().ifBlank { "Kabeesh" })
    }
    var approvalDefault by remember(profile?.approvalRequiredDefault) {
        mutableStateOf(profile?.approvalRequiredDefault ?: true)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Account & Preferences
        item {
            GlassCard(glowColor = NeonCyan, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Account & Workspace", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = userEmail ?: "Signed in with Google",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonCyan,
                )
                Text(
                    text = "Active monthly cycle: $activeMonthKey",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(120) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Approval gate default", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text(
                            "Always ask before external posts, pushes, or applications",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Switch(checked = approvalDefault, onCheckedChange = { approvalDefault = it })
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = { onSavePreferences(displayName.trim(), approvalDefault) },
                        enabled = displayName.isNotBlank(),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Preferences", color = NeonCyan, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Starter Workspace Setup
        item {
            GlassCard(glowColor = NeonPurple, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.RocketLaunch, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Starter Templates", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Adds missing default permanent habits, monthly goals, and 5 career profile slots without overwriting your existing data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(12.dp))
                NeonButton(
                    text = if (isSeeding) "Loading…" else "Sync Missing Templates",
                    icon = Icons.Rounded.RocketLaunch,
                    enabled = !isSeeding,
                    onClick = onSeedStarters,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Chat and privacy", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Text("Gemini uses your question and relevant workspace details to answer. Your Google account stores synced chats, tasks and milestones. Online answers need a connection and have usage limits.",
                    style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }

        if (automationContent != null) {
            item { automationContent() }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonRose),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.Bold)
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
