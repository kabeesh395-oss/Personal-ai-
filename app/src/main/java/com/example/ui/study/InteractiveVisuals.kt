package com.example.ui.study

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun InteractiveVisualHost(diagramType: VisualDiagramType) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianBg.copy(alpha = 0.86f))
            .border(1.dp, GlassBorder.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        when (diagramType) {
            VisualDiagramType.LINEAR_FUNCTION -> LinearFunctionLab()
            VisualDiagramType.VECTOR_DOT_PRODUCT -> VectorDotLab()
            VisualDiagramType.BAYES_PROBABILITY -> BayesLab()
            VisualDiagramType.PYTHON_LOOP_TRACE -> PythonLoopTraceLab()
            VisualDiagramType.PYTHON_COMPREHENSION -> PythonComprehensionLab()
            VisualDiagramType.RECURSION_STACK -> RecursionStackLab()
            VisualDiagramType.BIG_O_CURVES -> BigOCurvesLab()
            VisualDiagramType.BINARY_SEARCH -> BinarySearchLab()
            else -> AdvancedVisualHost(diagramType)
        }
    }
}

@Composable
private fun LinearFunctionLab() {
    var slope by remember { mutableFloatStateOf(1.5f) }
    var intercept by remember { mutableFloatStateOf(1f) }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = String.format(Locale.US, "y = %.1fx %s %.1f", slope, if (intercept >= 0) "+" else "-", kotlin.math.abs(intercept)),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                color = NeonCyan,
            )
            Text(
                text = when {
                    slope > 0.1f -> "Rising ↗"
                    slope < -0.1f -> "Falling ↘"
                    else -> "Flat →"
                },
                style = MaterialTheme.typography.labelMedium,
                color = NeonAmber,
            )
        }
        Spacer(Modifier.height(8.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val unitX = w / 12f
            val unitY = h / 10f
            // Grid
            for (i in -6..6) {
                drawLine(GlassBorder.copy(0.25f), Offset(cx + i * unitX, 0f), Offset(cx + i * unitX, h), 1f)
            }
            for (j in -5..5) {
                drawLine(GlassBorder.copy(0.25f), Offset(0f, cy + j * unitY), Offset(w, cy + j * unitY), 1f)
            }
            // Axes
            drawLine(TextSecondary.copy(0.6f), Offset(0f, cy), Offset(w, cy), 2f)
            drawLine(TextSecondary.copy(0.6f), Offset(cx, 0f), Offset(cx, h), 2f)
            // Line y = mx + b
            val x1 = -6f
            val x2 = 6f
            val p1 = Offset(cx + x1 * unitX, cy - (slope * x1 + intercept) * unitY)
            val p2 = Offset(cx + x2 * unitX, cy - (slope * x2 + intercept) * unitY)
            drawLine(NeonCyan, p1, p2, 6f, cap = StrokeCap.Round)
            // Y-intercept marker
            drawCircle(NeonAmber, radius = 9f, center = Offset(cx, cy - intercept * unitY))
        }
        Spacer(Modifier.height(6.dp))
        Text("Slope m = ${String.format(Locale.US, "%.1f", slope)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(
            value = slope,
            onValueChange = { slope = (it * 2f).roundToInt() / 2f },
            valueRange = -3f..3f,
            colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan),
        )
        Text("Intercept b = ${String.format(Locale.US, "%.1f", intercept)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(
            value = intercept,
            onValueChange = { intercept = (it * 2f).roundToInt() / 2f },
            valueRange = -3f..3f,
            colors = SliderDefaults.colors(thumbColor = NeonAmber, activeTrackColor = NeonAmber),
        )
    }
}

@Composable
private fun VectorDotLab() {
    var angleDeg by remember { mutableFloatStateOf(45f) }
    val rad = angleDeg * PI / 180.0
    val dot = cos(rad).toFloat()
    val dotColor = when {
        dot > 0.15f -> NeonEmerald
        dot < -0.15f -> NeonRose
        else -> NeonAmber
    }
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Angle θ = ${angleDeg.roundToInt()}°", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            Text(
                text = String.format(Locale.US, "a · b = %.2f", dot),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                color = dotColor,
            )
        }
        Spacer(Modifier.height(8.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
            val cx = size.width * 0.42f
            val cy = size.height * 0.65f
            val len = size.height * 0.46f
            drawCircle(GlassBorder.copy(0.3f), len, Offset(cx, cy), style = Stroke(2f))
            // Vector A (fixed horizontal right)
            val endA = Offset(cx + len, cy)
            drawLine(NeonCyan, Offset(cx, cy), endA, 7f, cap = StrokeCap.Round)
            drawCircle(NeonCyan, 8f, endA)
            // Vector B (rotated by angleDeg)
            val endB = Offset(cx + (len * cos(rad)).toFloat(), cy - (len * sin(rad)).toFloat())
            drawLine(dotColor, Offset(cx, cy), endB, 7f, cap = StrokeCap.Round)
            drawCircle(dotColor, 8f, endB)
            // Projection line
            drawLine(NeonAmber.copy(0.75f), endB, Offset(endB.x, cy), 3f)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                dot > 0.15f -> "Aligned — positive similarity"
                dot < -0.15f -> "Opposing — negative similarity"
                else -> "Perpendicular (~90°) — zero overlap!"
            },
            style = MaterialTheme.typography.bodySmall,
            color = dotColor,
        )
        Slider(
            value = angleDeg,
            onValueChange = { angleDeg = it },
            valueRange = 0f..180f,
            colors = SliderDefaults.colors(thumbColor = dotColor, activeTrackColor = dotColor),
        )
    }
}

@Composable
private fun BayesLab() {
    var prevalence by remember { mutableFloatStateOf(5f) } // %
    var accuracy by remember { mutableFloatStateOf(90f) } // %
    val total = 1000f
    val actualPos = total * (prevalence / 100f)
    val actualNeg = total - actualPos
    val truePos = actualPos * (accuracy / 100f)
    val falsePos = actualNeg * (1f - accuracy / 100f)
    val precision = if (truePos + falsePos > 0f) (truePos / (truePos + falsePos)) * 100f else 0f

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = String.format(Locale.US, "P(Real | Alert) = %.1f%%", precision),
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
            color = NeonCyan,
        )
        val totalAlerts = (truePos + falsePos).coerceAtLeast(1f)
        Row(
            modifier = Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(8.dp)).background(GlassSurfaceHigh),
        ) {
            if (truePos > 0f) {
                Box(modifier = Modifier.weight(truePos / totalAlerts).height(26.dp).background(NeonEmerald))
            }
            if (falsePos > 0f) {
                Box(modifier = Modifier.weight(falsePos / totalAlerts).height(26.dp).background(NeonRose))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("True alerts: ${truePos.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
            Text("False alarms: ${falsePos.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = NeonRose)
        }
        Text("Base prevalence: ${prevalence.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(value = prevalence, onValueChange = { prevalence = it }, valueRange = 1f..50f)
        Text("Detector accuracy: ${accuracy.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Slider(value = accuracy, onValueChange = { accuracy = it }, valueRange = 70f..99f)
    }
}

@Composable
private fun PythonLoopTraceLab() {
    var step by remember { mutableIntStateOf(0) }
    val iValues = listOf(1, 2, 3, 4, 5, 6)
    val runningTotal = iValues.take(step).filter { it % 2 == 0 }.sum()
    val currentI = if (step > 0) iValues[step - 1] else null
    val addedNow = currentI != null && currentI % 2 == 0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            iValues.forEachIndexed { idx, value ->
                val active = idx == step - 1
                val isEven = value % 2 == 0
                val visited = idx < step
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                active && isEven -> NeonEmerald.copy(0.28f)
                                active -> NeonAmber.copy(0.22f)
                                visited && isEven -> NeonCyan.copy(0.16f)
                                else -> GlassSurfaceHigh
                            }
                        )
                        .border(
                            1.dp,
                            when {
                                active -> if (isEven) NeonEmerald else NeonAmber
                                else -> GlassBorder.copy(0.4f)
                            },
                            RoundedCornerShape(10.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$value",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                        color = if (visited) TextPrimary else TextMuted,
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(
                    text = if (currentI == null) "Ready at total = 0" else "i = $currentI → ${if (addedNow) "even (+$currentI)" else "odd (skip)"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (addedNow) NeonEmerald else TextSecondary,
                )
                Text(
                    text = "total = $runningTotal",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                    color = NeonCyan,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { step = 0 }, enabled = step > 0) { Text("Reset", color = TextSecondary) }
                FilledTonalButton(
                    onClick = { if (step < iValues.size) step++ },
                    enabled = step < iValues.size,
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonCyan.copy(0.2f), contentColor = NeonCyan),
                ) {
                    Text(if (step >= iValues.size) "Done" else "Step")
                }
            }
        }
    }
}

@Composable
private fun PythonComprehensionLab() {
    var threshold by remember { mutableFloatStateOf(3f) }
    val t = threshold.roundToInt()
    val nums = listOf(1, 2, 3, 4, 5, 6)
    val kept = nums.filter { it >= t }
    val output = kept.map { it * it }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Threshold t = $t", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            nums.forEach { n ->
                val pass = n >= t
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (pass) NeonBlue.copy(0.22f) else GlassSurfaceHigh)
                        .border(1.dp, if (pass) NeonCyan else GlassBorder.copy(0.3f), RoundedCornerShape(10.dp))
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$n", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(
                            text = if (pass) "${n * n}" else "—",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                            color = if (pass) NeonCyan else TextMuted,
                        )
                    }
                }
            }
        }
        Text(
            text = "res = $output",
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            color = NeonEmerald,
        )
        Slider(
            value = threshold,
            onValueChange = { threshold = it },
            valueRange = 1f..6f,
            steps = 4,
            colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan),
        )
    }
}

@Composable
private fun RecursionStackLab() {
    val states = listOf(
        listOf("fact(3) → waiting") to "Push fact(3)",
        listOf("fact(3) → waiting", "fact(2) → waiting") to "Push fact(2)",
        listOf("fact(3) → waiting", "fact(2) → waiting", "fact(1) → returns 1") to "Base case hit!",
        listOf("fact(3) → waiting", "fact(2) → 2 × 1 = 2") to "Pop & multiply",
        listOf("fact(3) → 3 × 2 = 6") to "Final result: 6",
    )
    var idx by remember { mutableIntStateOf(0) }
    val (frames, caption) = states[idx]

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(caption, style = MaterialTheme.typography.labelLarge, color = NeonPurple)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            frames.reversed().forEachIndexed { revIdx, frame ->
                val isTop = revIdx == 0
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isTop) NeonPurple.copy(0.24f) else GlassSurfaceHigh)
                        .border(1.dp, if (isTop) NeonPurple else GlassBorder.copy(0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = frame,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = TextPrimary,
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { idx = 0 }, enabled = idx > 0) { Text("Reset", color = TextSecondary) }
            Spacer(Modifier.width(6.dp))
            FilledTonalButton(
                onClick = { if (idx < states.lastIndex) idx++ },
                enabled = idx < states.lastIndex,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonPurple.copy(0.25f), contentColor = TextPrimary),
            ) {
                Text(if (idx == states.lastIndex) "Complete" else "Next Step")
            }
        }
    }
}

@Composable
private fun BigOCurvesLab() {
    var n by remember { mutableFloatStateOf(10f) }
    val ni = n.roundToInt()
    val oLog = (ln(ni.toDouble()) / ln(2.0)).coerceAtLeast(0.0)
    val oN = ni.toDouble()
    val oSq = (ni * ni).toDouble()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Input size n = $ni", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
            val w = size.width
            val h = size.height
            val maxY = 400f
            fun plot(color: Color, fn: (Float) -> Float) {
                val path = Path()
                for (i in 1..ni) {
                    val x = (i - 1) / 19f * w
                    val y = h - (fn(i.toFloat()) / maxY).coerceIn(0f, 1f) * (h - 10f)
                    if (i == 1) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color = color, style = Stroke(width = 5f, cap = StrokeCap.Round))
            }
            plot(NeonEmerald) { (ln(it.toDouble()) / ln(2.0)).toFloat() }
            plot(NeonCyan) { it }
            plot(NeonRose) { it * it }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("O(log n): ${String.format(Locale.US, "%.1f", oLog)}", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
            Text("O(n): ${oN.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
            Text("O(n²): ${oSq.roundToInt()}", style = MaterialTheme.typography.labelSmall, color = NeonRose)
        }
        Slider(value = n, onValueChange = { n = it }, valueRange = 2f..20f)
    }
}

@Composable
private fun BinarySearchLab() {
    val arr = remember { listOf(4, 9, 14, 19, 24, 31, 38, 45, 52) }
    val target = 31
    var low by remember { mutableIntStateOf(0) }
    var high by remember { mutableIntStateOf(arr.lastIndex) }
    var found by remember { mutableStateOf(false) }
    var steps by remember { mutableIntStateOf(0) }
    val mid = (low + high) / 2

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Target: $target   ·   Checks: $steps", style = MaterialTheme.typography.labelLarge, color = NeonEmerald)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            arr.forEachIndexed { idx, value ->
                val inRange = idx in low..high
                val isMid = idx == mid && !found
                val isHit = found && value == target
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                isHit -> NeonEmerald.copy(0.32f)
                                isMid -> NeonCyan.copy(0.26f)
                                inRange -> GlassSurfaceHigh
                                else -> ObsidianBg
                            }
                        )
                        .border(
                            1.dp,
                            when {
                                isHit -> NeonEmerald
                                isMid -> NeonCyan
                                inRange -> GlassBorder.copy(0.6f)
                                else -> GlassBorder.copy(0.18f)
                            },
                            RoundedCornerShape(8.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$value",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (isMid || isHit) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (inRange || isHit) TextPrimary else TextMuted.copy(0.45f),
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when {
                    found -> "Found 31 at index $mid!"
                    else -> "L=$low, M=$mid (val=${arr[mid]}), R=$high"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (found) NeonEmerald else TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { low = 0; high = arr.lastIndex; found = false; steps = 0 }) {
                    Text("Reset", color = TextSecondary)
                }
                FilledTonalButton(
                    onClick = {
                        if (!found && low <= high) {
                            steps++
                            val m = (low + high) / 2
                            when {
                                arr[m] == target -> found = true
                                arr[m] < target -> low = m + 1
                                else -> high = m - 1
                            }
                        }
                    },
                    enabled = !found,
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = NeonEmerald.copy(0.22f), contentColor = NeonEmerald),
                ) {
                    Text(if (found) "Found!" else "Step Halve")
                }
            }
        }
    }
}
