package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgentId
import com.example.local.LocalAgentActivityEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.agentColor
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LOG_FILTERS = listOf("ALL", "PENDING", "COMPLETED", "FAILED", "APPROVAL")

@Composable
fun CentralActivityLogSection(
    entries: List<LocalAgentActivityEntity>,
    onApprove: (String, Boolean) -> Unit,
    onClearLog: () -> Unit,
) {
    var selectedFilter by remember { mutableStateOf("ALL") }
    val filtered = entries.filter { e ->
        when (selectedFilter) {
            "PENDING" -> e.status == "PENDING" || e.status == "RUNNING"
            "COMPLETED" -> e.status == "COMPLETED"
            "FAILED" -> e.status == "FAILED"
            "APPROVAL" -> e.approvalStatus == "PENDING_APPROVAL"
            else -> true
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard(glowColor = NeonCyan, contentPadding = 14.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Central Activity Log", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                if (entries.isNotEmpty()) {
                    IconButton(onClick = onClearLog) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear activity log", tint = TextSecondary)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(LOG_FILTERS) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            GlassCard(contentPadding = 14.dp) {
                Text(
                    text = "No activity entries match \"$selectedFilter\". Run an agent manually or trigger a scheduled check.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        } else {
            filtered.take(30).forEach { entry ->
                ActivityLogCard(entry = entry, onApprove = onApprove)
            }
        }
    }
}

@Composable
private fun ActivityLogCard(
    entry: LocalAgentActivityEntity,
    onApprove: (String, Boolean) -> Unit,
) {
    val agent = AgentId.fromRaw(entry.agentId)
    val accent = agentColor(agent)
    val statusColor = when (entry.status) {
        "COMPLETED" -> NeonEmerald
        "FAILED" -> NeonRose
        "RUNNING" -> NeonCyan
        "PENDING" -> NeonAmber
        else -> TextMuted
    }
    val timeText = remember(entry.createdAtMs) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(entry.createdAtMs))
    }

    GlassCard(glowColor = if (entry.status == "FAILED") NeonRose else null, contentPadding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = agent.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                NeonBadge(text = entry.triggerType, color = TextSecondary)
                NeonBadge(text = entry.status, color = statusColor)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(entry.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(timeText, style = MaterialTheme.typography.labelSmall, color = TextMuted)

        if (!entry.errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = NeonRose, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(entry.errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = NeonRose)
            }
        } else if (entry.summary.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(entry.summary.take(360), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        if (entry.approvalStatus == "PENDING_APPROVAL") {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Needs approval", style = MaterialTheme.typography.labelSmall, color = NeonAmber)
                }
                Row {
                    TextButton(onClick = { onApprove(entry.id, false) }) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = NeonRose, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject", color = NeonRose)
                    }
                    TextButton(onClick = { onApprove(entry.id, true) }) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Approve", color = NeonEmerald, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (entry.approvalStatus == "APPROVED" || entry.approvalStatus == "REJECTED") {
            Spacer(Modifier.height(4.dp))
            NeonBadge(
                text = if (entry.approvalStatus == "APPROVED") "APPROVED FOR MANUAL EXEC" else "REJECTED",
                color = if (entry.approvalStatus == "APPROVED") NeonEmerald else NeonRose,
            )
        }
    }
}
