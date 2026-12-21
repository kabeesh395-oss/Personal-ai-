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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MonetizationOn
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
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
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

        // AI Engine Info
        item {
            GlassCard(glowColor = NeonEmerald, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("AI Engine Status", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                InfoRow("Provider", "Firebase AI Logic (no client API key)", NeonEmerald)
                InfoRow("Primary Model", "gemini-4-hydrogen (LOW thinking)", NeonCyan)
                InfoRow("Fallback Model", "gemini-3.5-flash-lite (MINIMAL)", NeonPurple)
                InfoRow("Attestation", "Firebase App Check enabled", NeonEmerald)
            }
        }

        // Free-First Cost Transparency
        item {
            GlassCard(glowColor = NeonAmber, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Free-First Cost Transparency", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                CostRow("Firebase Auth (Google)", "Free tier", NeonEmerald)
                CostRow("Cloud Firestore", "Free Spark quota; daily read/write caps apply", NeonEmerald)
                CostRow("Firebase AI Logic (text)", "No client key; subject to Gemini quota/tier limits", NeonAmber)
                CostRow("GitHub / Dev.to APIs", "Free for public/personal API use via OAuth", NeonEmerald)
                CostRow("LinkedIn Write OAuth", "Requires approved developer app", NeonAmber)
                CostRow("Unstop / Devpost APIs", "No public write API (manual submission)", NeonCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Never assume unlimited free API access. Always review provider quota dashboards before scaling.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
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

@Composable
private fun InfoRow(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        NeonBadge(text = value, color = color)
    }
}

@Composable
private fun CostRow(item: String, note: String, color: androidx.compose.ui.graphics.Color) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(item, style = MaterialTheme.typography.bodySmall, color = TextPrimary, fontWeight = FontWeight.Medium)
            NeonBadge(text = if (color == NeonEmerald) "FREE-TIER" else "LIMIT / MANUAL", color = color)
        }
        Text(note, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}
