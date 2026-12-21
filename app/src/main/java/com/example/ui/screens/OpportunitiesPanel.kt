package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.EligibilityMatcher
import com.example.data.OPPORTUNITY_CATEGORIES
import com.example.data.OfficialDiscoveryEntry
import com.example.data.OfficialStudentPrograms
import com.example.data.PlatformId
import com.example.data.TRACKER_STATUSES
import com.example.local.LocalEligibilityProfileEntity
import com.example.local.LocalSavedOpportunityEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpportunitiesDiscoveryPanel(
    savedOpportunities: List<LocalSavedOpportunityEntity>,
    eligibilityProfile: LocalEligibilityProfileEntity,
    onSaveOpportunity: (PlatformId, String, String, String, String, String, String, String, String) -> Unit,
    onSaveOfficialProgram: (OfficialDiscoveryEntry) -> Unit,
    onUpdateStatus: (String, String) -> Unit,
    onUpdateDetails: (String, String, String) -> Unit,
    onToggleChecklist: (String, String) -> Unit,
    onDraftPitch: (LocalSavedOpportunityEntity) -> Unit,
    onDeleteOpportunity: (String) -> Unit,
    onSaveEligibilityProfile: (LocalEligibilityProfileEntity) -> Unit,
) {
    val context = LocalContext.current
    var subTab by remember { mutableStateOf("TRACKER") } // TRACKER | DISCOVER
    var selectedCategory by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var editingOpp by remember { mutableStateOf<LocalSavedOpportunityEntity?>(null) }

    val openUrl: (String) -> Unit = { url ->
        if (url.startsWith("https://") || url.startsWith("http://")) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }

    val upcomingAlerts = remember(savedOpportunities, eligibilityProfile) {
        if (!eligibilityProfile.notificationsEnabled) emptyList()
        else savedOpportunities.mapNotNull { opp ->
            val days = EligibilityMatcher.daysUntilDeadline(opp.deadline) ?: return@mapNotNull null
            if (days in 0..eligibilityProfile.reminderDaysBefore && opp.trackerStatus !in listOf("APPLIED", "REJECTED", "ARCHIVED")) {
                opp to days
            } else null
        }.sortedBy { it.second }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Upcoming Deadline Notifications Strip
        if (upcomingAlerts.isNotEmpty()) {
            GlassCard(glowColor = NeonAmber, contentPadding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${upcomingAlerts.size} upcoming deadline(s) within ${eligibilityProfile.reminderDaysBefore} days",
                        style = MaterialTheme.typography.titleSmall,
                        color = NeonAmber,
                    )
                }
                Spacer(Modifier.height(4.dp))
                upcomingAlerts.take(3).forEach { (opp, days) ->
                    Text(
                        text = "• ${opp.title} — ${if (days == 0) "Due today" else "Due in $days day(s)"} (${opp.deadline})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                    )
                }
            }
        }

        // Control Header
        GlassCard(glowColor = NeonCyan, contentPadding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = subTab == "TRACKER",
                        onClick = { subTab = "TRACKER" },
                        label = { Text("Saved (${savedOpportunities.size})") },
                    )
                    FilterChip(
                        selected = subTab == "DISCOVER",
                        onClick = { subTab = "DISCOVER" },
                        label = { Text("Official Hubs") },
                    )
                }
                IconButton(onClick = { showProfileDialog = true }) {
                    Icon(Icons.Rounded.Person, contentDescription = "Edit eligibility profile", tint = NeonCyan)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Profile: ${eligibilityProfile.educationLevel} · ${eligibilityProfile.country} · Student Email: ${if (eligibilityProfile.hasStudentEmail) "Yes" else "No"} · GitHub: ${if (eligibilityProfile.hasGitHubProfile) "Yes" else "No"}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonButton(
                    text = "Add Opportunity",
                    icon = Icons.Rounded.Add,
                    onClick = { showAddDialog = true },
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { openUrl("https://unstop.com/hackathons") }) {
                    Text("Unstop ↗", color = NeonAmber)
                }
                TextButton(onClick = { openUrl("https://devpost.com/hackathons") }) {
                    Text("Devpost ↗", color = NeonCyan)
                }
            }
        }

        // Category filter
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("All") + OPPORTUNITY_CATEGORIES) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                )
            }
        }

        if (subTab == "DISCOVER") {
            val catalog = OfficialStudentPrograms.catalog.filter {
                selectedCategory == "All" || it.category == selectedCategory
            }
            GlassCard(glowColor = NeonAmber, contentPadding = 10.dp) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Official public program URLs only — no invented deadlines or fake promo codes. Always verify live eligibility & free-tier terms on the official page.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
            }
            catalog.forEach { entry ->
                GlassCard(glowColor = NeonPurple, contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("${entry.organizer} · ${entry.category}", style = MaterialTheme.typography.labelSmall, color = NeonPurple)
                        }
                        NeonBadge(text = "OFFICIAL URL", color = NeonEmerald)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Eligibility: ${entry.eligibilitySummary}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Cost/Terms: ${entry.costTerms}", style = MaterialTheme.typography.labelSmall, color = NeonAmber)
                    Text("Docs: ${entry.requiredDocs}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { openUrl(entry.url) }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Official Site", color = NeonCyan)
                        }
                        TextButton(onClick = { onSaveOfficialProgram(entry) }) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Track It", color = NeonEmerald, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            val filteredSaved = savedOpportunities.filter {
                selectedCategory == "All" || it.category == selectedCategory
            }
            if (filteredSaved.isEmpty()) {
                GlassCard(contentPadding = 16.dp) {
                    Text(
                        text = "No opportunities tracked yet in this category. Tap \"Official Hubs\" to add verified programs or \"Add Opportunity\" to track an Unstop/Devpost deadline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            } else {
                filteredSaved.forEach { opp ->
                    val eval = EligibilityMatcher.evaluate(opp, eligibilityProfile)
                    val evalColor = when (eval.status) {
                        "ELIGIBLE" -> NeonEmerald
                        "EXPIRED" -> NeonRose
                        "CHECK_REQUIRED" -> NeonAmber
                        else -> NeonCyan
                    }
                    GlassCard(glowColor = evalColor, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(opp.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("${opp.platform} · ${opp.category}", style = MaterialTheme.typography.labelSmall, color = NeonPurple)
                            }
                            NeonBadge(text = eval.status.replace('_', ' '), color = evalColor)
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            NeonBadge(
                                text = when (opp.verificationStatus) {
                                    "VERIFIED_OFFICIAL" -> "OFFICIAL SOURCE"
                                    "AI_DISCOVERED_UNVERIFIED" -> "UNVERIFIED AI"
                                    else -> "USER ADDED"
                                },
                                color = if (opp.verificationStatus == "VERIFIED_OFFICIAL") NeonEmerald else NeonAmber,
                            )
                            if (opp.deadline.isNotBlank()) {
                                val dlLabel = eval.daysUntilDeadline?.let { d ->
                                    if (d < 0) "Expired ${opp.deadline}" else "Due ${opp.deadline} (${d}d)"
                                } ?: "Due ${opp.deadline}"
                                NeonBadge(text = dlLabel, color = if ((eval.daysUntilDeadline ?: 10) <= 7) NeonRose else NeonCyan)
                            } else {
                                NeonBadge(text = "Check deadline", color = TextMuted)
                            }
                        }
                        if (opp.previousDeadline.isNotBlank() && opp.previousDeadline != opp.deadline) {
                            Spacer(Modifier.height(4.dp))
                            Text("Deadline changed from ${opp.previousDeadline} → ${opp.deadline}", style = MaterialTheme.typography.labelSmall, color = NeonAmber)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Terms: ${opp.costTerms}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        eval.matchReasons.forEach { r ->
                            Text("✓ $r", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                        }
                        eval.missingRequirements.forEach { m ->
                            Text("• $m", style = MaterialTheme.typography.labelSmall, color = NeonAmber)
                        }

                        // Status Selector
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(TRACKER_STATUSES) { st ->
                                FilterChip(
                                    selected = opp.trackerStatus == st,
                                    onClick = { onUpdateStatus(opp.id, st) },
                                    label = { Text(st.lowercase().replaceFirstChar { it.uppercase() }) },
                                )
                            }
                        }

                        // Checklist
                        if (opp.checklist.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            opp.checklist.forEach { item ->
                                val done = item in opp.completedChecklist
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleChecklist(opp.id, item) }
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (done) NeonEmerald else NeonCyan,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = item,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (done) TextMuted else TextPrimary,
                                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                                    )
                                }
                            }
                        }

                        if (opp.draftPitch.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "AI Pitch Draft (manual review required):\n${opp.draftPitch.take(360)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row {
                                if (opp.url.isNotBlank()) {
                                    TextButton(onClick = { openUrl(opp.url) }) {
                                        Text("Open ↗", color = NeonCyan)
                                    }
                                }
                                TextButton(onClick = { onDraftPitch(opp) }) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("AI Pitch", color = NeonPurple)
                                }
                                TextButton(onClick = { editingOpp = opp }) {
                                    Text("Edit", color = TextSecondary)
                                }
                            }
                            IconButton(onClick = { onDeleteOpportunity(opp.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete opportunity", tint = NeonRose, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddOpportunityDialog(
            onDismiss = { showAddDialog = false },
            onSave = { p, title, org, cat, deadline, elig, url, notes ->
                onSaveOpportunity(p, title, org, cat, deadline, elig, url, notes, cat)
                showAddDialog = false
            },
        )
    }

    if (editingOpp != null) {
        val current = editingOpp!!
        var dl by remember(current.id) { mutableStateOf(current.deadline) }
        var notes by remember(current.id) { mutableStateOf(current.notes) }
        AlertDialog(
            onDismissRequest = { editingOpp = null },
            containerColor = GlassSurface,
            title = { Text("Update ${current.title}", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dl, onValueChange = { dl = it.take(20) }, label = { Text("Deadline (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it.take(1000) }, label = { Text("Personal notes") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = { onUpdateDetails(current.id, dl, notes); editingOpp = null }) {
                    Text("Save", color = NeonCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { editingOpp = null }) { Text("Cancel", color = TextSecondary) } },
        )
    }

    if (showProfileDialog) {
        EligibilityProfileDialog(
            initial = eligibilityProfile,
            onDismiss = { showProfileDialog = false },
            onSave = {
                onSaveEligibilityProfile(it)
                showProfileDialog = false
            },
        )
    }
}

@Composable
private fun AddOpportunityDialog(
    onDismiss: () -> Unit,
    onSave: (PlatformId, String, String, String, String, String, String, String) -> Unit,
) {
    var platform by remember { mutableStateOf(PlatformId.UNSTOP) }
    var category by remember { mutableStateOf("Hackathons") }
    var title by remember { mutableStateOf("") }
    var organizer by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("") }
    var eligibility by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = { Text("Track Opportunity", color = TextPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PlatformId.UNSTOP, PlatformId.DEVPOST, PlatformId.GITHUB).forEach { p ->
                        FilterChip(
                            selected = platform == p,
                            onClick = { platform = p },
                            label = { Text(if (p == PlatformId.GITHUB) "Official" else p.displayName) },
                        )
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it.take(160) }, label = { Text("Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = organizer, onValueChange = { organizer = it.take(120) }, label = { Text("Organizer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OPPORTUNITY_CATEGORIES) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                OutlinedTextField(value = deadline, onValueChange = { deadline = it.take(20) }, label = { Text("Deadline (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = eligibility, onValueChange = { eligibility = it.take(240) }, label = { Text("Eligibility notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it.take(300) }, label = { Text("Official URL (https://…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it.take(1000) }, label = { Text("Personal notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = { onSave(platform, title, organizer, category, deadline, eligibility, url, notes) },
            ) {
                Text("Save", color = NeonCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } },
    )
}

@Composable
private fun EligibilityProfileDialog(
    initial: LocalEligibilityProfileEntity,
    onDismiss: () -> Unit,
    onSave: (LocalEligibilityProfileEntity) -> Unit,
) {
    var education by remember { mutableStateOf(initial.educationLevel) }
    var degree by remember { mutableStateOf(initial.degree) }
    var country by remember { mutableStateOf(initial.country) }
    var skills by remember { mutableStateOf(initial.skillsCsv) }
    var hasEduEmail by remember { mutableStateOf(initial.hasStudentEmail) }
    var hasGitHub by remember { mutableStateOf(initial.hasGitHubProfile) }
    var notify by remember { mutableStateOf(initial.notificationsEnabled) }
    var reminderDays by remember { mutableStateOf(initial.reminderDaysBefore) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        title = { Text("Eligibility & Alerts Profile", color = TextPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = education, onValueChange = { education = it.take(60) }, label = { Text("Education level") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = degree, onValueChange = { degree = it.take(80) }, label = { Text("Degree & specialization") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = country, onValueChange = { country = it.take(60) }, label = { Text("Country") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = skills, onValueChange = { skills = it.take(240) }, label = { Text("Skills (comma separated)") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Student email available", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Switch(checked = hasEduEmail, onCheckedChange = { hasEduEmail = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Public GitHub profile available", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Switch(checked = hasGitHub, onCheckedChange = { hasGitHub = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Deadline reminder alerts", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Switch(checked = notify, onCheckedChange = { notify = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3, 7, 14).forEach { d ->
                        FilterChip(selected = reminderDays == d, onClick = { reminderDays = d }, label = { Text("${d}d before") })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        initial.copy(
                            educationLevel = education.trim(),
                            degree = degree.trim(),
                            country = country.trim(),
                            skillsCsv = skills.trim(),
                            hasStudentEmail = hasEduEmail,
                            hasGitHubProfile = hasGitHub,
                            notificationsEnabled = notify,
                            reminderDaysBefore = reminderDays,
                        )
                    )
                },
            ) {
                Text("Save", color = NeonCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } },
    )
}
