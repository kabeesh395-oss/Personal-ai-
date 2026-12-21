package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.StudyIntelligenceService
import com.example.local.QuizUiState
import com.example.study.PersonalizedStudyPlan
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
fun AiStudyStudioCard(
    studyPlan: PersonalizedStudyPlan,
    quizState: QuizUiState,
    onGenerateQuiz: (topic: String, level: String, language: String) -> Unit,
    onClearQuiz: () -> Unit,
) {
    var selectedLang by remember { mutableStateOf("English") }
    var showSchedule by remember { mutableStateOf(false) }
    val revisionSchedule = remember(studyPlan) {
        StudyIntelligenceService.buildRevisionSchedule(studyPlan)
    }
    val nextRec = studyPlan.nextRecommendation
    val targetTopic = studyPlan.weakTopics.firstOrNull()?.stepTitle
        ?: nextRec?.lesson?.title
        ?: "AI & DSA Foundations"
    val targetLevel = studyPlan.trackLevels.firstOrNull {
        it.track == nextRec?.course?.track
    }?.level ?: "FOUNDATION"

    GlassCard(glowColor = NeonPurple, contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("AI Practice & Hint Studio", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            NeonBadge(text = targetLevel, color = NeonCyan)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Target: $targetTopic · Progressive hints shown before revealing answers.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = selectedLang == "English",
                onClick = { selectedLang = "English" },
                label = { Text("English") },
            )
            FilterChip(
                selected = selectedLang == "Tamil",
                onClick = { selectedLang = "Tamil" },
                label = { Text("தமிழ்") },
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showSchedule = !showSchedule }) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Schedule", color = NeonAmber)
            }
        }

        AnimatedVisibility(visible = showSchedule) {
            Column(modifier = Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("7-Day Revision Schedule (from real mistakes)", style = MaterialTheme.typography.labelMedium, color = NeonAmber)
                if (revisionSchedule.isEmpty()) {
                    Text("Complete a lesson to calibrate your revision plan.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    revisionSchedule.forEach { entry ->
                        Text(
                            "• ${entry.dayLabel}: ${entry.topic} (${entry.trackName}, ~${entry.estimatedMinutes}m) — ${entry.reason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        when (quizState) {
            QuizUiState.Idle -> {
                NeonButton(
                    text = "Generate Adaptive 3-Question Quiz",
                    onClick = { onGenerateQuiz(targetTopic, targetLevel, selectedLang) },
                    modifier = Modifier.fillMaxWidth().testTag("generate_ai_quiz_button"),
                )
            }
            QuizUiState.Loading -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NeonPurple)
                    Text("Creating personalized quiz via Firebase AI Logic...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
            is QuizUiState.Error -> {
                Text("Quiz unavailable: ${quizState.message}", style = MaterialTheme.typography.bodySmall, color = NeonRose)
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { onGenerateQuiz(targetTopic, targetLevel, selectedLang) }) {
                    Text("Retry")
                }
            }
            is QuizUiState.Ready -> {
                var currentIdx by remember(quizState.quiz) { mutableIntStateOf(0) }
                var showHint by remember(currentIdx, quizState.quiz) { mutableStateOf(false) }
                var selectedOpt by remember(currentIdx, quizState.quiz) { mutableStateOf<Int?>(null) }
                val q = quizState.quiz.questions.getOrNull(currentIdx)

                if (quizState.quiz.mistakeInsight.isNotBlank()) {
                    Text(quizState.quiz.mistakeInsight, style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                    Spacer(Modifier.height(6.dp))
                }
                if (q != null) {
                    Text(
                        "Q${currentIdx + 1}/${quizState.quiz.questions.size} (${q.difficulty}): ${q.question}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    q.options.forEachIndexed { idx, opt ->
                        val picked = selectedOpt == idx
                        val isCorrect = idx == q.correctIndex
                        OutlinedButton(
                            onClick = { selectedOpt = idx },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        ) {
                            val prefix = when {
                                selectedOpt != null && isCorrect -> "✓ "
                                picked && !isCorrect -> "✗ "
                                else -> ""
                            }
                            Text("$prefix$opt", color = if (selectedOpt != null && isCorrect) NeonEmerald else if (picked && !isCorrect) NeonRose else TextPrimary)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(onClick = { showHint = !showHint }) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (showHint) "Hide Hint" else "Show Hint", color = NeonAmber)
                        }
                        if (currentIdx < quizState.quiz.questions.lastIndex) {
                            TextButton(onClick = { currentIdx++ }) { Text("Next Question", color = NeonCyan) }
                        } else {
                            TextButton(onClick = onClearQuiz) { Text("Done", color = NeonEmerald) }
                        }
                    }
                    if (showHint) {
                        Text("Hint: ${q.hint}", style = MaterialTheme.typography.bodySmall, color = NeonAmber)
                    }
                    if (selectedOpt != null && q.explanation.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Explanation: ${q.explanation}", style = MaterialTheme.typography.bodySmall, color = NeonEmerald)
                    }
                }
            }
        }
    }
}
