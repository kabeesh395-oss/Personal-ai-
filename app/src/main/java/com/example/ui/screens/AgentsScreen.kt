package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgentId
import com.example.data.ChatMessage
import com.example.ui.components.AgentAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.agentColor
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentsScreen(
    messages: List<ChatMessage>,
    onLaunchAgentChat: (AgentId, String) -> Unit,
) {
    val countByAgent = messages.groupBy { it.agentEnum }.mapValues { it.value.size }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("agents_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GlassCard(glowColor = NeonCyan, contentPadding = 16.dp) {
                Text(
                    text = "Modular Multi-Agent Architecture",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Each agent runs with its own system instructions, grounded live workspace context, and Firebase AI Logic streaming (gemini-4-hydrogen with gemini-3.5-flash-lite failover).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        items(AgentId.entries) { agent ->
            val accent = agentColor(agent)
            val msgCount = countByAgent[agent] ?: 0
            GlassCard(glowColor = accent, contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AgentAvatar(agent = agent, size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = agent.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = agent.roleTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                        )
                    }
                    NeonBadge(
                        text = if (msgCount == 0) "IDLE" else "$msgCount MSGS",
                        color = if (msgCount == 0) NeonEmerald else accent,
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = agent.shortDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    agent.capabilities.forEach { cap ->
                        NeonBadge(text = cap, color = accent)
                    }
                }

                if (agent.requiresApprovalForExternal) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = NeonAmber,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Approval required before external posts, pushes, or applications.",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonAmber,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Quick Launch",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    agent.starterPrompts.forEach { prompt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GlassSurfaceHigh.copy(alpha = 0.8f))
                                .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                                .clickable { onLaunchAgentChat(agent, prompt) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Open in chat",
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
