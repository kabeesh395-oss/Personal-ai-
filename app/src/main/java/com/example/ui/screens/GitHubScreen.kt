package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.AgentId
import com.example.data.GitHubPublicRepo
import com.example.local.GitHubFetchState
import com.example.local.GitHubRepoDetailsState
import com.example.local.LocalGitHubChecklistEntity
import com.example.local.LocalMonitoredRepoEntity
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

@Composable
fun GitHubScreen(
    savedUsername: String,
    fetchState: GitHubFetchState,
    checklist: List<LocalGitHubChecklistEntity>,
    onFetchProfile: (String) -> Unit,
    onToggleChecklist: (id: String, completed: Boolean) -> Unit,
    onAddChecklistItem: (String) -> Unit,
    onDeleteChecklistItem: (String) -> Unit,
    onAskGitHubAgent: (AgentId, String) -> Unit,
    repoDetailsState: GitHubRepoDetailsState = GitHubRepoDetailsState.Idle,
    monitoredRepos: List<LocalMonitoredRepoEntity> = emptyList(),
    onInspectRepo: (owner: String, repoName: String) -> Unit = { _, _ -> },
    onToggleMonitorRepo: (owner: String, repo: GitHubPublicRepo) -> Unit = { _, _ -> },
    onRemoveMonitoredRepo: (String) -> Unit = {},
) {
    var usernameInput by remember(savedUsername) { mutableStateOf(savedUsername) }
    var newCheckTitle by remember { mutableStateOf("") }
    var subTab by remember { mutableStateOf("REPOS") } // REPOS | ACTIVITY | MONITORED | CHECKLIST
    val monitoredSet = monitoredRepos.map { it.repoFullName }.toSet()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("github_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Honest OAuth / Public REST API Banner
        item {
            GlassCard(glowColor = NeonAmber, contentPadding = 12.dp) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Auth status: Public REST API (no token). Private repos, creating issues, file edits, and pushing code require an official backend GitHub OAuth / GitHub App flow. Never paste PATs here. All external actions require approval.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        // Sub-navigation chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = subTab == "REPOS", onClick = { subTab = "REPOS" }, label = { Text("Repositories") }) }
                item { FilterChip(selected = subTab == "ACTIVITY", onClick = { subTab = "ACTIVITY" }, label = { Text("Activity") }) }
                item { FilterChip(selected = subTab == "MONITORED", onClick = { subTab = "MONITORED" }, label = { Text("Monitored (${monitoredRepos.size})") }) }
                item { FilterChip(selected = subTab == "CHECKLIST", onClick = { subTab = "CHECKLIST" }, label = { Text("Checklist") }) }
            }
        }

        when (subTab) {
            "REPOS" -> {
                item {
                    GlassCard(glowColor = NeonEmerald, contentPadding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Code, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("GitHub Profile & Repositories", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it.take(39) },
                            label = { Text("Public GitHub username") },
                            placeholder = { Text("e.g. octocat") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("github_username_input"),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeonButton(
                                text = if (fetchState is GitHubFetchState.Loading) "Fetching…" else "Fetch Public Repos",
                                icon = Icons.Rounded.Refresh,
                                enabled = usernameInput.isNotBlank() && fetchState !is GitHubFetchState.Loading,
                                onClick = { onFetchProfile(usernameInput) },
                                modifier = Modifier.weight(1f).testTag("github_fetch_button"),
                            )
                            TextButton(
                                onClick = {
                                    onAskGitHubAgent(
                                        AgentId.GITHUB,
                                        "Help me draft a clean portfolio README structure and commit plan for my GitHub profile (${usernameInput.ifBlank { "not set" }}). Requires manual approval before pushing.",
                                    )
                                },
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("AI Draft", color = NeonEmerald, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                when (fetchState) {
                    is GitHubFetchState.Loading -> {
                        item {
                            GlassCard(contentPadding = 18.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NeonEmerald, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Text("Loading live data from api.github.com…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                    is GitHubFetchState.Error -> {
                        item {
                            GlassCard(glowColor = NeonRose, contentPadding = 14.dp) {
                                Text(fetchState.message, style = MaterialTheme.typography.bodySmall, color = NeonRose)
                            }
                        }
                    }
                    is GitHubFetchState.Success -> {
                        val snap = fetchState.snapshot
                        item {
                            GlassCard(glowColor = NeonCyan, contentPadding = 16.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(snap.profile.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                        Text("@${snap.profile.login}", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                                    }
                                    NeonBadge(text = "LIVE PUBLIC API", color = NeonEmerald)
                                }
                                if (snap.profile.bio.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(snap.profile.bio, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Repos: ${snap.profile.publicRepos}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                    Text("Followers: ${snap.profile.followers}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                    Text("Following: ${snap.profile.following}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                }
                            }
                        }

                        items(snap.repos, key = { it.id }) { repo ->
                            val fullName = "${snap.profile.login}/${repo.name}"
                            val isMonitored = fullName in monitoredSet
                            GlassCard(glowColor = if (isMonitored) NeonEmerald else null, contentPadding = 14.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(repo.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                                    NeonBadge(text = repo.language, color = NeonPurple)
                                }
                                if (repo.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(repo.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("${repo.stars}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.CallSplit, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("${repo.forks}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    Text("Issues: ${repo.openIssues}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    if (repo.updatedAt.isNotBlank()) {
                                        Text(repo.updatedAt, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    TextButton(
                                        onClick = {
                                            onInspectRepo(snap.profile.login, repo.name)
                                            subTab = "ACTIVITY"
                                        },
                                    ) {
                                        Text("Inspect", color = NeonCyan, fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = { onToggleMonitorRepo(snap.profile.login, repo) }) {
                                        Icon(
                                            if (isMonitored) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = null,
                                            tint = if (isMonitored) NeonAmber else NeonEmerald,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isMonitored) "Unwatch" else "Monitor", color = if (isMonitored) NeonAmber else NeonEmerald)
                                    }
                                    TextButton(
                                        onClick = {
                                            onAskGitHubAgent(
                                                AgentId.GITHUB,
                                                "Analyze public repo \"${repo.name}\" (${repo.language}, description: \"${repo.description.ifBlank { "none" }}\", open issues: ${repo.openIssues}). Suggest README & code quality improvements and state clearly that manual approval is needed before creating issues or pushing.",
                                            )
                                        },
                                    ) {
                                        Text("AI Analyze", color = NeonPurple, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    GitHubFetchState.Idle -> Unit
                }
            }

            "ACTIVITY" -> {
                when (repoDetailsState) {
                    is GitHubRepoDetailsState.Idle -> {
                        item {
                            GlassCard(contentPadding = 16.dp) {
                                Text("Select any repository in the Repositories tab and tap \"Inspect\" to load live branches, commits, open issues, and pull requests.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                    is GitHubRepoDetailsState.Loading -> {
                        item {
                            GlassCard(contentPadding = 16.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NeonCyan, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Loading activity for ${repoDetailsState.fullName}…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                    is GitHubRepoDetailsState.Error -> {
                        item {
                            GlassCard(glowColor = NeonRose, contentPadding = 14.dp) {
                                Text("${repoDetailsState.fullName}: ${repoDetailsState.message}", style = MaterialTheme.typography.bodySmall, color = NeonRose)
                            }
                        }
                    }
                    is GitHubRepoDetailsState.Success -> {
                        val d = repoDetailsState.snapshot
                        item {
                            GlassCard(glowColor = NeonCyan, contentPadding = 14.dp) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(d.fullName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    NeonBadge(text = "Branch: ${d.defaultBranch}", color = NeonCyan)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Branches (${d.branches.size}): ${d.branches.take(6).joinToString(", ").ifBlank { "None returned" }}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        item {
                            GlassCard(glowColor = NeonEmerald, contentPadding = 14.dp) {
                                Text("Recent Commits (${d.commits.size})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Spacer(Modifier.height(6.dp))
                                if (d.commits.isEmpty()) Text("No public commits returned.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                d.commits.forEach { c ->
                                    Text("• [${c.sha}] ${c.message} (${c.author} · ${c.date})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Spacer(Modifier.height(3.dp))
                                }
                            }
                        }
                        item {
                            GlassCard(glowColor = NeonAmber, contentPadding = 14.dp) {
                                Text("Open Issues (${d.issues.size})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Spacer(Modifier.height(6.dp))
                                if (d.issues.isEmpty()) Text("No open issues.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                d.issues.forEach { issue ->
                                    Text("• #${issue.number} ${issue.title} (${issue.author})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Spacer(Modifier.height(3.dp))
                                }
                            }
                        }
                        item {
                            GlassCard(glowColor = NeonPurple, contentPadding = 14.dp) {
                                Text("Open Pull Requests (${d.pullRequests.size})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Spacer(Modifier.height(6.dp))
                                if (d.pullRequests.isEmpty()) Text("No open pull requests.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                d.pullRequests.forEach { pr ->
                                    Text("• #${pr.number} ${pr.title} (${pr.author})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Spacer(Modifier.height(3.dp))
                                }
                            }
                        }
                    }
                }
            }

            "MONITORED" -> {
                if (monitoredRepos.isEmpty()) {
                    item {
                        GlassCard(contentPadding = 16.dp) {
                            Text("No repositories watched yet. Tap \"Monitor\" on any public repository so the GitHub Agent tracks its branches, commits, issues, and PRs.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                } else {
                    items(monitoredRepos, key = { it.repoFullName }) { m ->
                        GlassCard(glowColor = NeonEmerald, contentPadding = 14.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.repoFullName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(m.language, style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                                }
                                IconButton(onClick = { onRemoveMonitoredRepo(m.repoFullName) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Stop monitoring", tint = NeonRose)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Branches: ${m.branchCount} · Issues: ${m.openIssuesCount} · PRs: ${m.openPrsCount}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            if (m.lastCommitMessage.isNotBlank()) {
                                Text("Latest: ${m.lastCommitMessage} (${m.lastCommitDate})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onInspectRepo(m.owner, m.name); subTab = "ACTIVITY" }) {
                                    Text("Sync Activity", color = NeonCyan)
                                }
                                TextButton(
                                    onClick = {
                                        onAskGitHubAgent(
                                            AgentId.GITHUB,
                                            "Review watched repo ${m.repoFullName} (open issues: ${m.openIssuesCount}, PRs: ${m.openPrsCount}, latest commit: \"${m.lastCommitMessage}\"). Draft recommended improvements requiring manual approval.",
                                        )
                                    },
                                ) {
                                    Text("Agent Review", color = NeonPurple)
                                }
                            }
                        }
                    }
                }
            }

            "CHECKLIST" -> {
                item {
                    GlassCard(glowColor = NeonPurple, contentPadding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Repo Quality Checklist", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            val done = checklist.count { it.completed }
                            NeonBadge(text = "$done / ${checklist.size}", color = NeonPurple)
                        }
                        Spacer(Modifier.height(8.dp))
                        checklist.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleChecklist(item.id, !item.completed) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (item.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (item.completed) "Completed" else "Incomplete",
                                    tint = if (item.completed) NeonEmerald else NeonCyan,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.completed) TextMuted else TextPrimary,
                                    textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { onDeleteChecklistItem(item.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove checklist item", tint = TextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newCheckTitle,
                                onValueChange = { newCheckTitle = it.take(140) },
                                placeholder = { Text("Add checklist item…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(6.dp))
                            IconButton(
                                onClick = {
                                    if (newCheckTitle.isNotBlank()) {
                                        onAddChecklistItem(newCheckTitle)
                                        newCheckTitle = ""
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add checklist item", tint = NeonCyan)
                            }
                        }
                    }
                }
            }
        }

        // Honest OAuth Setup Guide
        item {
            GlassCard(contentPadding = 14.dp) {
                Text("Official GitHub OAuth / App Setup (Optional)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "To enable private repos, issue creation, or file edits: register a GitHub OAuth App or GitHub App, keep client secrets strictly on a secure backend, request minimal scopes (e.g. repo read/write only on approved actions), and never store tokens in APK source code.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
