package com.example.ui.study

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.local.TutorStreamState
import com.example.study.LessonStep
import com.example.study.StepKind
import com.example.study.StudyCourse
import com.example.study.StudyLesson
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientProgressBar
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRose
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun LessonPlayerScreen(
    course: StudyCourse,
    lesson: StudyLesson,
    tutorState: TutorStreamState,
    onAskTutor: (course: StudyCourse, lesson: StudyLesson, step: LessonStep, question: String, lastCorrect: Boolean?) -> Unit,
    onClearTutor: () -> Unit,
    onStepProgressed: (lesson: StudyLesson, completedSteps: Int) -> Unit,
    onCompleteLesson: (lesson: StudyLesson, scorePercent: Int, xpEarned: Int, onAwarded: (Int) -> Unit) -> Unit,
    onOpenNextLesson: (() -> Unit)?,
    onExit: () -> Unit,
    onRecordMistake: (course: StudyCourse, lesson: StudyLesson, step: LessonStep) -> Unit = { _, _, _ -> },
) {
    BackHandler { onExit() }

    val accent = Color(course.track.accentHex)
    var stepIndex by remember(lesson.id) { mutableIntStateOf(0) }
    var lessonFinished by remember(lesson.id) { mutableStateOf(false) }
    var totalCorrectChecks by remember(lesson.id) { mutableIntStateOf(0) }
    var totalCheckSteps by remember(lesson.id) { mutableIntStateOf(0) }
    var sessionXp by remember(lesson.id) { mutableIntStateOf(0) }
    var awardedXp by remember(lesson.id) { mutableIntStateOf(0) }

    val currentStep = lesson.steps.getOrNull(stepIndex)
    var selectedOption by remember(stepIndex, lesson.id) { mutableIntStateOf(-1) }
    var numericAnswer by remember(stepIndex, lesson.id) {
        mutableFloatStateOf(currentStep?.let { (it.numericMin + it.numericMax) / 2f } ?: 0f)
    }
    val chosenOrder = remember(stepIndex, lesson.id) { mutableStateListOf<Int>() }
    var hintsRevealed by remember(stepIndex, lesson.id) { mutableIntStateOf(0) }
    var checkedCorrect by remember(stepIndex, lesson.id) { mutableStateOf<Boolean?>(null) }
    var showTutorPanel by remember(lesson.id) { mutableStateOf(false) }
    var tutorQuestion by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("lesson_player_screen"),
    ) {
        // Top Lesson Progress Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GlassSurface.copy(alpha = 0.9f))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onClearTutor(); onExit() }, modifier = Modifier.testTag("lesson_close_button")) {
                Icon(Icons.Rounded.Close, contentDescription = "Close lesson", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = lesson.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                GradientProgressBar(
                    progress = if (lessonFinished) 1f else (stepIndex + 1).toFloat() / lesson.steps.size.coerceAtLeast(1),
                    height = 6.dp,
                    colors = listOf(accent, NeonCyan),
                )
            }
            Spacer(Modifier.width(8.dp))
            NeonBadge(
                text = if (lessonFinished) "DONE" else "${stepIndex + 1}/${lesson.steps.size}",
                color = if (lessonFinished) NeonEmerald else accent,
            )
            Spacer(Modifier.width(8.dp))
        }

        if (lessonFinished) {
            LessonCompleteView(
                course = course,
                lesson = lesson,
                scorePercent = if (totalCheckSteps == 0) 100 else ((totalCorrectChecks * 100f) / totalCheckSteps).roundToInt(),
                xpAwarded = if (awardedXp > 0) awardedXp else sessionXp,
                onOpenNextLesson = onOpenNextLesson,
                onExit = onExit,
            )
        } else if (currentStep != null) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    GlassCard(glowColor = accent, contentPadding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NeonBadge(
                                text = when (currentStep.kind) {
                                    StepKind.CONCEPT_VISUAL -> "INTERACTIVE VISUAL"
                                    StepKind.MULTIPLE_CHOICE -> "CHECK UNDERSTANDING"
                                    StepKind.NUMERIC_SLIDER -> "ESTIMATE & SOLVE"
                                    StepKind.ORDER_STEPS -> "SEQUENCE PUZZLE"
                                },
                                color = accent,
                            )
                            NeonBadge(text = "+${currentStep.xpReward} XP", color = NeonAmber)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(currentStep.title, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(currentStep.prompt, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }

                if (!currentStep.codeSnippet.isNullOrBlank()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianBg)
                                .border(1.dp, accent.copy(0.45f), RoundedCornerShape(14.dp))
                                .padding(14.dp),
                        ) {
                            Text(
                                text = currentStep.codeSnippet,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                color = NeonCyan,
                            )
                        }
                    }
                }

                if (currentStep.diagramType != null) {
                    item {
                        InteractiveVisualHost(diagramType = currentStep.diagramType)
                    }
                }

                // Interactive Exercise Block
                when (currentStep.kind) {
                    StepKind.MULTIPLE_CHOICE -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                currentStep.options.forEachIndexed { idx, opt ->
                                    val isSelected = selectedOption == idx
                                    val borderCol = when {
                                        checkedCorrect == true && isSelected -> NeonEmerald
                                        checkedCorrect == false && isSelected -> NeonRose
                                        isSelected -> accent
                                        else -> GlassBorder.copy(0.6f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isSelected) borderCol.copy(0.14f) else GlassSurface.copy(0.85f))
                                            .border(1.5.dp, borderCol, RoundedCornerShape(14.dp))
                                            .clickable(enabled = checkedCorrect != true) {
                                                selectedOption = idx
                                                if (checkedCorrect == false) checkedCorrect = null
                                            }
                                            .padding(horizontal = 14.dp, vertical = 14.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(borderCol.copy(0.18f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = ('A' + idx).toString(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isSelected) borderCol else TextSecondary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Text(opt, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    StepKind.NUMERIC_SLIDER -> {
                        item {
                            GlassCard(glowColor = accent, contentPadding = 16.dp) {
                                Text(
                                    text = "Your value: ${numericAnswer.roundToInt()}${currentStep.numericUnit}",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = accent,
                                )
                                Spacer(Modifier.height(8.dp))
                                Slider(
                                    value = numericAnswer,
                                    onValueChange = { raw ->
                                        val s = currentStep.numericStep.coerceAtLeast(0.5f)
                                        numericAnswer = (raw / s).roundToInt() * s
                                        if (checkedCorrect == false) checkedCorrect = null
                                    },
                                    valueRange = currentStep.numericMin..currentStep.numericMax,
                                    enabled = checkedCorrect != true,
                                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${currentStep.numericMin.roundToInt()}${currentStep.numericUnit}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text("${currentStep.numericMax.roundToInt()}${currentStep.numericUnit}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                    }

                    StepKind.ORDER_STEPS -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Tap cards in exact chronological order:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                currentStep.orderItems.forEachIndexed { idx, label ->
                                    val pos = chosenOrder.indexOf(idx)
                                    val picked = pos >= 0
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (picked) accent.copy(0.16f) else GlassSurface.copy(0.85f))
                                            .border(1.5.dp, if (picked) accent else GlassBorder.copy(0.6f), RoundedCornerShape(14.dp))
                                            .clickable(enabled = checkedCorrect != true) {
                                                if (picked) chosenOrder.remove(idx) else chosenOrder.add(idx)
                                                if (checkedCorrect == false) checkedCorrect = null
                                            }
                                            .padding(14.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(if (picked) accent else GlassSurfaceHigh),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = if (picked) "${pos + 1}" else "?",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (picked) OnNeonDark else TextSecondary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                        }
                                    }
                                }
                                if (chosenOrder.isNotEmpty() && checkedCorrect != true) {
                                    TextButton(onClick = { chosenOrder.clear(); checkedCorrect = null }) {
                                        Text("Clear order", color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }

                    StepKind.CONCEPT_VISUAL -> {
                        if (currentStep.correctExplanation.isNotBlank()) {
                            item {
                                GlassCard(glowColor = NeonEmerald, contentPadding = 12.dp) {
                                    Text(
                                        text = "Key Insight: ${currentStep.correctExplanation}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NeonEmerald,
                                    )
                                }
                            }
                        }
                    }
                }

                // Progressive Hints
                if (currentStep.hints.isNotEmpty()) {
                    item {
                        GlassCard(glowColor = NeonAmber, contentPadding = 12.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Hints ($hintsRevealed/${currentStep.hints.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonAmber,
                                    )
                                }
                                if (hintsRevealed < currentStep.hints.size) {
                                    TextButton(onClick = { hintsRevealed++ }) {
                                        Text("Reveal Next Hint", color = NeonAmber, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            repeat(hintsRevealed) { i ->
                                Spacer(Modifier.height(6.dp))
                                Text("Hint ${i + 1}: ${currentStep.hints[i]}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }
                    }
                }

                // Feedback Card
                if (checkedCorrect != null) {
                    val ok = checkedCorrect == true
                    item {
                        GlassCard(glowColor = if (ok) NeonEmerald else NeonRose, contentPadding = 14.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = if (ok) NeonEmerald else NeonRose,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (ok) "Spot on! +${currentStep.xpReward} XP" else "Not quite — give it another try",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (ok) NeonEmerald else NeonRose,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (ok) currentStep.correctExplanation else currentStep.wrongExplanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                            )
                        }
                    }
                }

                // Built-in AI Personal Tutor Panel
                item {
                    GlassCard(glowColor = NeonPurple, contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTutorPanel = !showTutorPanel },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("AI Personal Tutor (Socratic Hints)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                            Text(if (showTutorPanel) "Hide" else "Ask", color = NeonPurple, fontWeight = FontWeight.Bold)
                        }
                        AnimatedVisibility(visible = showTutorPanel) {
                            Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                when (tutorState) {
                                    is TutorStreamState.Loading -> {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NeonPurple)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Thinking through a helpful hint…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                    }
                                    is TutorStreamState.Streaming -> {
                                        Text(tutorState.text, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                    }
                                    is TutorStreamState.Success -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(NeonPurple.copy(0.12f))
                                                .padding(10.dp),
                                        ) {
                                            Text(tutorState.text, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                        }
                                    }
                                    is TutorStreamState.Error -> {
                                        Text(tutorState.message, style = MaterialTheme.typography.bodySmall, color = NeonRose)
                                    }
                                    TutorStreamState.Idle -> {
                                        Text(
                                            "Stuck? Ask for a visual analogy or why your guess failed.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = tutorQuestion,
                                        onValueChange = { tutorQuestion = it.take(300) },
                                        placeholder = { Text("Ask AI tutor…", maxLines = 1) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    IconButton(
                                        onClick = {
                                            val q = tutorQuestion.trim().ifBlank { "Give me a gentle hint without spoiling the answer." }
                                            tutorQuestion = ""
                                            onAskTutor(course, lesson, currentStep, q, checkedCorrect)
                                        },
                                        modifier = Modifier.testTag("ask_inline_tutor_button"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Ask AI tutor", tint = NeonPurple)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GlassSurface.copy(alpha = 0.94f))
                    .border(1.dp, GlassBorder.copy(0.5f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (stepIndex > 0) {
                    OutlinedButton(
                        onClick = { stepIndex--; onClearTutor() },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous step")
                    }
                }

                val isConcept = currentStep.kind == StepKind.CONCEPT_VISUAL
                val canCheck = when (currentStep.kind) {
                    StepKind.CONCEPT_VISUAL -> false
                    StepKind.MULTIPLE_CHOICE -> selectedOption >= 0
                    StepKind.NUMERIC_SLIDER -> true
                    StepKind.ORDER_STEPS -> chosenOrder.size == currentStep.orderItems.size
                }

                if (!isConcept && checkedCorrect != true) {
                    NeonButton(
                        text = "Check Answer",
                        enabled = canCheck,
                        onClick = {
                            val ok = when (currentStep.kind) {
                                StepKind.MULTIPLE_CHOICE -> selectedOption == currentStep.correctOptionIndex
                                StepKind.NUMERIC_SLIDER -> abs(numericAnswer - currentStep.numericTarget) <= currentStep.numericTolerance
                                StepKind.ORDER_STEPS -> chosenOrder.toList() == currentStep.correctOrder
                                StepKind.CONCEPT_VISUAL -> true
                            }
                            checkedCorrect = ok
                            totalCheckSteps++
                            if (ok) {
                                totalCorrectChecks++
                                sessionXp += currentStep.xpReward
                            } else {
                                onRecordMistake(course, lesson, currentStep)
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("check_answer_button"),
                    )
                } else {
                    NeonButton(
                        text = if (stepIndex == lesson.steps.lastIndex) "Finish Lesson" else "Continue",
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        onClick = {
                            if (isConcept) sessionXp += currentStep.xpReward
                            onClearTutor()
                            if (stepIndex < lesson.steps.lastIndex) {
                                val nextIdx = stepIndex + 1
                                onStepProgressed(lesson, nextIdx)
                                stepIndex = nextIdx
                            } else {
                                val score = if (totalCheckSteps == 0) 100 else ((totalCorrectChecks * 100f) / totalCheckSteps).roundToInt()
                                lessonFinished = true
                                onCompleteLesson(lesson, score, sessionXp) { granted ->
                                    awardedXp = granted
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("continue_lesson_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonCompleteView(
    course: StudyCourse,
    lesson: StudyLesson,
    scorePercent: Int,
    xpAwarded: Int,
    onOpenNextLesson: (() -> Unit)?,
    onExit: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(glowColor = NeonEmerald, contentPadding = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                NeonBadge(text = course.track.displayName, color = Color(course.track.accentHex))
                Spacer(Modifier.height(10.dp))
                Text("Lesson Complete!", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(lesson.title, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("+$xpAwarded", style = MaterialTheme.typography.headlineMedium, color = NeonAmber, fontWeight = FontWeight.Bold)
                        Text("XP Earned", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$scorePercent%", style = MaterialTheme.typography.headlineMedium, color = NeonEmerald, fontWeight = FontWeight.Bold)
                        Text("Accuracy", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                Spacer(Modifier.height(22.dp))
                if (onOpenNextLesson != null) {
                    NeonButton(
                        text = "Next Recommended Lesson",
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        onClick = onOpenNextLesson,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Back to Study Hub", color = TextPrimary)
                }
            }
        }
    }
}
