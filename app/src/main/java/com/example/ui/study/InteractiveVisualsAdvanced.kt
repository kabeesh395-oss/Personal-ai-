package com.example.ui.study

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.study.VisualDiagramType
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun AdvancedVisualHost(diagramType: VisualDiagramType) {
    when (diagramType) {
        VisualDiagramType.GRAPH_TRAVERSAL -> GraphTraversalLab()
        VisualDiagramType.GRADIENT_DESCENT -> GradientDescentLab()
        VisualDiagramType.PERCEPTRON_GATE -> PerceptronLab()
        VisualDiagramType.ATTENTION_WEIGHTS -> AttentionWeightsLab()
        VisualDiagramType.LOGIC_VENN -> LogicVennLab()
        VisualDiagramType.BASE_RATE_GRID -> BaseRateGridLab()
        VisualDiagramType.FEEDBACK_LOOP -> FeedbackLoopLab()
        VisualDiagramType.BOTTLENECK_QUEUE -> BottleneckQueueLab()
        else -> Text("Interactive module ready.", color = TextSecondary)
    }
}

@Composable
private fun GraphTraversalLab() {
    var mode by remember { mutableStateOf("BFS") }
    var stepCount by remember { mutableIntStateOf(1) }
    val bfsOrder = listOf("A", "B", "C", "D", "E", "F")
    val dfsOrder = listOf("A", "B", "D", "E", "C", "F")
    val order = if (mode == "BFS") bfsOrder else dfsOrder
    val visited = order.take(stepCount).toSet()

    val coords = mapOf(
        "A" to (0.5f to 0.16f),
        "B" to (0.28f to 0.50f),
        "C" to (0.72f to 0.50f),
        "D" to (0.14f to 0.84f),
        "E" to (0.42f to 0.84f),
        "F" to (0.72f to 0.84f),
    )
    val edges = listOf("A" to "B", "A" to "C", "B" to "D", "B" to "E", "C" to "F")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("BFS", "DFS").forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m; stepCount = 1 },
                    label = { Text(if (m == "BFS") "BFS (Queue)" else "DFS (Stack)") },
                )
            }
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(145.dp)) {
            edges.forEach { (u, v) ->
                val p1 = Offset(coords[u]!!.first * size.width, coords[u]!!.second * size.height)
                val p2 = Offset(coords[v]!!.first * size.width, coords[v]!!.second * size.height)
                drawLine(GlassBorder.copy(0.6f), p1, p2, 4f)
            }
            coords.forEach { (label, pair) ->
                val center = Offset(pair.first * size.width, pair.second * size.height)
                val isVisited = label in visited
                val isLatest = order.getOrNull(stepCount - 1) == label
                val color = when {
                    isLatest -> NeonEmerald
                    isVisited -> if (mode == "BFS") NeonCyan else NeonPurple
                    else -> GlassSurfaceHigh
                }
                drawCircle(color, radius = 24f, center = center)
                drawCircle(if (isVisited) TextPrimary else GlassBorder, radius = 24f, center = center, style = Stroke(2.5f))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Order: ${order.take(stepCount).joinToString(" → ")}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = if (mode == "BFS") NeonCyan else NeonPurple,
            )
            Row {
                TextButton(onClick = { stepCount = 1 }) { Text("Reset", color = TextSecondary) }
                FilledTonalButton(
                    onClick = { if (stepCount < order.size) stepCount++ },
                    enabled = stepCount < order.size,
                ) {
                    Text(if (stepCount >= order.size) "Done" else "Step")
                }
            }
        }
    }
}

@Composable
private fun GradientDescentLab() {
    var x by remember { mutableFloatStateOf(-1.6f) }
    var lr by remember { mutableFloatStateOf(0.25f) }
    val loss = (x - 2f) * (x - 2f)
    val grad = 2f * (x - 2f)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(String.format(Locale.US, "w = %.2f  ·  Loss = %.2f", x, loss), style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace), color = NeonPurple)
            Text(String.format(Locale.US, "slope = %.2f", grad), style = MaterialTheme.typography.labelSmall, color = NeonAmber)
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(135.dp)) {
            val w = size.width
            val h = size.height
            fun sx(v: Float) = ((v + 2.5f) / 9f) * w
            fun sy(v: Float) = h - (v / 21f).coerceIn(0f, 1f) * (h - 14f) - 6f
            val path = Path()
            for (i in 0..80) {
                val vx = -2.5f + i / 80f * 9f
                val vy = (vx - 2f) * (vx - 2f)
                if (i == 0) path.moveTo(sx(vx), sy(vy)) else path.lineTo(sx(vx), sy(vy))
            }
            drawPath(path, NeonPurple, style = Stroke(5f, cap = StrokeCap.Round))
            // Minimum star marker at x = 2
            drawCircle(NeonEmerald, 9f, Offset(sx(2f), sy(0f)))
            // Current ball
            drawCircle(NeonCyan, 13f, Offset(sx(x), sy(loss)))
        }
        Text("Learning rate η = ${String.format(Locale.US, "%.2f", lr)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(value = lr, onValueChange = { lr = (it * 20f).roundToInt() / 20f }, valueRange = 0.05f..1.05f, colors = SliderDefaults.colors(thumbColor = NeonPurple, activeTrackColor = NeonPurple))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { x = -1.6f }) { Text("Reset", color = TextSecondary) }
            Spacer(Modifier.width(6.dp))
            FilledTonalButton(
                onClick = { x = (x - lr * grad).coerceIn(-2.5f, 6.5f) },
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonPurple.copy(0.25f), contentColor = TextPrimary),
            ) {
                Text("Take Step")
            }
        }
    }
}

@Composable
private fun PerceptronLab() {
    var w1 by remember { mutableFloatStateOf(1f) }
    var w2 by remember { mutableFloatStateOf(1f) }
    var bias by remember { mutableFloatStateOf(-1.5f) }
    val z = w1 * 1f + w2 * 1f + bias
    val fires = z >= 0f

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Inputs: x₁ = 1, x₂ = 1", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (fires) NeonEmerald.copy(0.2f) else NeonRose.copy(0.2f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = String.format(Locale.US, "z = %.1f → %s", z, if (fires) "FIRE (1)" else "OFF (0)"),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = if (fires) NeonEmerald else NeonRose,
                )
            }
        }
        Text("w₁ = ${String.format(Locale.US, "%.1f", w1)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(value = w1, onValueChange = { w1 = (it * 2).roundToInt() / 2f }, valueRange = -2f..3f)
        Text("w₂ = ${String.format(Locale.US, "%.1f", w2)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(value = w2, onValueChange = { w2 = (it * 2).roundToInt() / 2f }, valueRange = -2f..3f)
        Text("bias b = ${String.format(Locale.US, "%.1f", bias)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(value = bias, onValueChange = { bias = (it * 2).roundToInt() / 2f }, valueRange = -3f..2f)
    }
}

@Composable
private fun AttentionWeightsLab() {
    val tokens = listOf("The", "model", "reads", "context", "clearly")
    val weightsMatrix = listOf(
        listOf(0.45f, 0.25f, 0.15f, 0.10f, 0.05f),
        listOf(0.10f, 0.30f, 0.32f, 0.20f, 0.08f),
        listOf(0.05f, 0.34f, 0.22f, 0.31f, 0.08f),
        listOf(0.05f, 0.22f, 0.30f, 0.28f, 0.15f),
        listOf(0.04f, 0.16f, 0.34f, 0.24f, 0.22f),
    )
    var selectedIdx by remember { mutableIntStateOf(2) }
    val weights = weightsMatrix[selectedIdx]

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Tap a query token:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tokens.forEachIndexed { idx, tok ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (idx == selectedIdx) NeonPurple.copy(0.3f) else GlassSurfaceHigh)
                        .border(1.dp, if (idx == selectedIdx) NeonPurple else GlassBorder.copy(0.4f), RoundedCornerShape(10.dp))
                        .clickable { selectedIdx = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(tok, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            tokens.forEachIndexed { idx, tok ->
                val w = weights[idx]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tok, style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(62.dp))
                    Box(modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(50)).background(GlassSurfaceHigh)) {
                        Box(modifier = Modifier.fillMaxWidth(w).height(10.dp).clip(RoundedCornerShape(50)).background(NeonCyan))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${(w * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = NeonCyan, modifier = Modifier.width(36.dp))
                }
            }
        }
    }
}

@Composable
private fun LogicVennLab() {
    var placement by remember { mutableIntStateOf(0) }
    val descriptions = listOf(
        "Inside A (inner): Definitely inside B too! (A → B holds)",
        "In B only (ring): May NOT be in A — converse error trap!",
        "Outside B: Definitely NOT in A! (Contrapositive holds)",
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Inside A", "In B only", "Outside B").forEachIndexed { idx, label ->
                FilterChip(selected = placement == idx, onClick = { placement = idx }, label = { Text(label, maxLines = 1) })
            }
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(NeonBlue.copy(0.18f), 115f, c)
            drawCircle(NeonBlue, 115f, c, style = Stroke(3f))
            drawCircle(NeonCyan.copy(0.28f), 60f, Offset(c.x - 18f, c.y))
            drawCircle(NeonCyan, 60f, Offset(c.x - 18f, c.y), style = Stroke(3f))
            val dot = when (placement) {
                0 -> Offset(c.x - 18f, c.y)
                1 -> Offset(c.x + 74f, c.y)
                else -> Offset(c.x + 150f, c.y - 36f)
            }
            drawCircle(NeonAmber, 12f, dot)
        }
        Text(descriptions[placement], style = MaterialTheme.typography.bodySmall, color = NeonAmber)
    }
}

@Composable
private fun BaseRateGridLab() {
    var rare by remember { mutableStateOf(true) }
    val truePos = if (rare) 2 else 20
    val falsePos = if (rare) 8 else 6
    val totalAlerts = truePos + falsePos
    val pct = (truePos * 100f / totalAlerts).roundToInt()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = rare, onClick = { rare = true }, label = { Text("Rare (2%)") })
            FilterChip(selected = !rare, onClick = { rare = false }, label = { Text("Common (22%)") })
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (r in 0 until 5) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (c in 0 until 20) {
                        val idx = r * 20 + c
                        val color = when {
                            idx < truePos -> NeonEmerald
                            idx < truePos + falsePos -> NeonRose
                            else -> GlassSurfaceHigh
                        }
                        Box(modifier = Modifier.weight(1f).height(11.dp).clip(RoundedCornerShape(3.dp)).background(color))
                    }
                }
            }
        }
        Text(
            text = "$truePos true hits vs $falsePos false alarms → only $pct% of alerts are real!",
            style = MaterialTheme.typography.bodySmall,
            color = if (pct < 50) NeonRose else NeonEmerald,
        )
    }
}

@Composable
private fun FeedbackLoopLab() {
    var reinforcing by remember { mutableStateOf(true) }
    var withDelay by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = reinforcing, onClick = { reinforcing = true }, label = { Text("Reinforcing") })
            FilterChip(selected = !reinforcing, onClick = { reinforcing = false }, label = { Text("Balancing") })
            FilterChip(selected = withDelay, onClick = { withDelay = !withDelay }, label = { Text("Delay") })
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
            val w = size.width
            val h = size.height
            val path = Path()
            for (i in 0..60) {
                val t = i / 60f
                val valY = when {
                    reinforcing && !withDelay -> t * t
                    reinforcing && withDelay -> (t * t + 0.14f * sin(t * 14f)).coerceIn(0f, 1f)
                    !reinforcing && !withDelay -> 0.5f + 0.4f * (1f - t) * (1f - t) * (-1f) + 0.15f
                    else -> 0.5f + 0.38f * sin(t * 15f) * (1f - 0.55f * t)
                }
                val px = t * w
                val py = h - valY.coerceIn(0.05f, 0.95f) * h
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawLine(GlassBorder.copy(0.45f), Offset(0f, h * 0.5f), Offset(w, h * 0.5f), 2f)
            drawPath(path, if (reinforcing) NeonPurple else NeonCyan, style = Stroke(5f, cap = StrokeCap.Round))
        }
        Text(
            text = when {
                reinforcing -> "Reinforcing: growth compounds on itself."
                withDelay -> "Balancing + Delay: corrections overshoot and oscillate."
                else -> "Balancing: stabilizes smoothly around target."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
    }
}

@Composable
private fun BottleneckQueueLab() {
    var api by remember { mutableFloatStateOf(500f) }
    var db by remember { mutableFloatStateOf(200f) }
    var cache by remember { mutableFloatStateOf(700f) }
    val maxFlow = minOf(api, db, cache).roundToInt()
    val bottleneck = when {
        db <= api && db <= cache -> "Database"
        api <= db && api <= cache -> "API"
        else -> "Cache"
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("System Throughput: $maxFlow req/s", style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace), color = NeonCyan)
            Text("Bottleneck: $bottleneck", style = MaterialTheme.typography.labelMedium, color = NeonRose, fontWeight = FontWeight.Bold)
        }
        StageBar("API", api, bottleneck == "API") { api = it }
        StageBar("Database", db, bottleneck == "Database") { db = it }
        StageBar("Cache", cache, bottleneck == "Cache") { cache = it }
    }
}

@Composable
private fun StageBar(label: String, value: Float, isBottleneck: Boolean, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (isBottleneck) NeonRose else TextSecondary)
            Text("${value.roundToInt()} req/s", style = MaterialTheme.typography.labelSmall, color = if (isBottleneck) NeonRose else TextPrimary)
        }
        Slider(
            value = value,
            onValueChange = { onChange((it / 50f).roundToInt() * 50f) },
            valueRange = 100f..800f,
            colors = SliderDefaults.colors(
                thumbColor = if (isBottleneck) NeonRose else NeonCyan,
                activeTrackColor = if (isBottleneck) NeonRose else NeonCyan,
            ),
        )
    }
}
