package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DevToArticle
import com.example.local.DevToFetchState
import com.example.local.LocalSavedArticleEntity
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

private val DEVTO_TAGS = listOf("kotlin", "android", "ai", "python", "opensource", "career")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevToArticlesPanel(
    fetchState: DevToFetchState,
    savedArticles: List<LocalSavedArticleEntity>,
    isDrafting: Boolean,
    onFetchArticles: (String) -> Unit,
    onSaveArticle: (DevToArticle) -> Unit,
    onDraftArticle: (String) -> Unit,
    onDeleteSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    var tagInput by remember { mutableStateOf("kotlin") }
    var draftTopic by remember { mutableStateOf("") }

    val openUrl: (String) -> Unit = { url ->
        if (url.startsWith("https://") || url.startsWith("http://")) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Honest API notice + Draft Generator
        GlassCard(glowColor = NeonAmber, contentPadding = 12.dp) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Uses Dev.to's free public REST API to discover live articles. Publishing to your Dev.to account requires a server-side Forem API key and always needs manual approval.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
        }

        GlassCard(glowColor = NeonPurple, contentPadding = 14.dp) {
            Text("Discover Live Dev.to Articles", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(DEVTO_TAGS) { tag ->
                    FilterChip(
                        selected = tagInput.equals(tag, ignoreCase = true),
                        onClick = {
                            tagInput = tag
                            onFetchArticles(tag)
                        },
                        label = { Text("#$tag") },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it.take(30) },
                    label = { Text("Tag") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                NeonButton(
                    text = if (fetchState is DevToFetchState.Loading) "Loading…" else "Fetch",
                    icon = Icons.Rounded.Search,
                    enabled = fetchState !is DevToFetchState.Loading,
                    onClick = { onFetchArticles(tagInput) },
                )
            }
        }

        when (fetchState) {
            is DevToFetchState.Loading -> {
                GlassCard(contentPadding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = NeonCyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Fetching live articles from dev.to/api/articles…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
            is DevToFetchState.Error -> {
                GlassCard(glowColor = NeonRose, contentPadding = 12.dp) {
                    Text(fetchState.message, style = MaterialTheme.typography.bodySmall, color = NeonRose)
                }
            }
            is DevToFetchState.Success -> {
                if (fetchState.articles.isEmpty()) {
                    GlassCard(contentPadding = 12.dp) {
                        Text("No articles found for tag \"${fetchState.tag}\".", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                } else {
                    fetchState.articles.take(8).forEach { article ->
                        GlassCard(contentPadding = 12.dp) {
                            Text(article.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("${article.author} · ${article.readingTimeMin} min read · ${article.publishedAt}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            if (article.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(article.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            if (article.tags.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    article.tags.forEach { NeonBadge(text = "#$it", color = NeonCyan) }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { openUrl(article.url) }) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Read", color = NeonCyan)
                                }
                                TextButton(onClick = { onSaveArticle(article) }) {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save", color = NeonEmerald, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            DevToFetchState.Idle -> Unit
        }

        // AI Technical Article Draft Tool
        GlassCard(glowColor = NeonEmerald, contentPadding = 14.dp) {
            Text("Draft Technical Article (Local Only)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = draftTopic,
                onValueChange = { draftTopic = it.take(120) },
                label = { Text("Article topic (e.g. Building Room migrations safely)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            NeonButton(
                text = if (isDrafting) "Drafting…" else "Draft Outline with AI",
                icon = Icons.Rounded.AutoAwesome,
                enabled = draftTopic.isNotBlank() && !isDrafting,
                onClick = {
                    onDraftArticle(draftTopic)
                    draftTopic = ""
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Saved Reading List & Drafts
        if (savedArticles.isNotEmpty()) {
            Text("Saved Resources & Drafts (${savedArticles.size})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            savedArticles.forEach { saved ->
                GlassCard(glowColor = if (saved.isDraft) NeonAmber else NeonCyan, contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(saved.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("${saved.author} · ${saved.publishedAt}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        if (saved.isDraft) {
                            NeonBadge(text = "APPROVAL NEEDED", color = NeonAmber)
                        }
                        IconButton(onClick = { onDeleteSaved(saved.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove saved article", tint = NeonRose, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (saved.isDraft && saved.draftBody.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(saved.draftBody.take(400), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    } else if (saved.url.isNotBlank()) {
                        TextButton(onClick = { openUrl(saved.url) }) {
                            Text("Open on Dev.to ↗", color = NeonCyan)
                        }
                    }
                }
            }
        }
    }
}
