package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.local.TutorStreamState
import com.example.study.CourseTrack
import com.example.study.LessonProgress
import com.example.study.LessonStep
import com.example.study.PersonalizedStudyPlan
import com.example.study.StudyCatalog
import com.example.study.StudyCourse
import com.example.study.StudyLesson
import com.example.study.StudyProfileSummary
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientProgressBar
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonButton
import com.example.ui.study.LessonPlayerScreen
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Interactive Learning Platform inspired by active visual problem-solving workflows.
 * Covers Mathematics, Python, DSA, AI & ML, Critical Thinking, and Systems Thinking.
 */
@Composable
fun StudyPlatformScreen(
    progressMap: Map<String, LessonProgress>,
    stats: StudyProfileSummary,
    tutorState: TutorStreamState,
    onAskTutor: (course: StudyCourse, lesson: StudyLesson, step: LessonStep, question: String, lastCorrect: Boolean?) -> Unit,
    onClearTutor: () -> Unit,
    onStepProgressed: (lesson: StudyLesson, completedSteps: Int) -> Unit,
    onCompleteLesson: (lesson: StudyLesson, scorePercent: Int, xpEarned: Int, onAwarded: (Int) -> Unit) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onOpenStudyChat: (String) -> Unit,
    studyPlan: PersonalizedStudyPlan? = null,
    onRecordMistake: (StudyCourse, StudyLesson, LessonStep) -> Unit = { _, _, _ -> },
    practiceUserId: String? = null,
    studioContent: (@Composable () -> Unit)? = null,
) {
    val progress = rememberPracticeProgress(practiceUserId)
    var activeLesson by remember { mutableStateOf<Pair<StudyCourse, StudyLesson>?>(null) }
    var selectedTrack by rememberSaveable { mutableStateOf<CourseTrack?>(null) }

    val opened = activeLesson
    if (opened != null) {
        val (course, lesson) = opened
        val nextRec = (studyPlan?.nextRecommendation ?: StudyCatalog.recommendedNextLesson(progressMap))
            ?.takeIf { it.lesson.id != lesson.id }
        LessonPlayerScreen(
            course = course,
            lesson = lesson,
            tutorState = tutorState,
            onAskTutor = onAskTutor,
            onClearTutor = onClearTutor,
            onStepProgressed = onStepProgressed,
            onCompleteLesson = onCompleteLesson,
            onOpenNextLesson = nextRec?.let { rec ->
                { activeLesson = rec.course to rec.lesson }
            },
            onExit = { activeLesson = null },
            onRecordMistake = onRecordMistake,
        )
        return
    }

    val allLessons = StudyCatalog.allLessons()
    val completedTotal = allLessons.count { progressMap[it.id]?.isCompleted == true }
    val recommendation = studyPlan?.nextRecommendation ?: StudyCatalog.recommendedNextLesson(progressMap)
    val dailyFraction = if (stats.dailyGoalLessons <= 0) 0f else {
        (stats.lessonsCompletedToday.toFloat() / stats.dailyGoalLessons).coerceIn(0f, 1f)
    }
    val visibleCourses = if (selectedTrack == null) {
        StudyCatalog.courses
    } else {
        StudyCatalog.courses.filter { it.track == selectedTrack }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("study_platform_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Daily Goal, XP & Streak Hero Card
        item {
            GlassCard(glowColor = NeonCyan, contentPadding = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NeonBadge(text = "INTERACTIVE STUDY LAB", color = NeonCyan)
                    NeonBadge(
                        text = "$completedTotal / ${allLessons.size} MASTERED",
                        color = if (completedTotal == allLessons.size) NeonEmerald else NeonPurple,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Learn by Solving",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "Visual labs, step-by-step exercises, hints, and an AI Socratic tutor across 6 core tracks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StudyStatPill(Icons.Rounded.Star, "${stats.totalXp} XP", "Total XP", NeonAmber)
                    StudyStatPill(Icons.Rounded.LocalFireDepartment, "${stats.currentStreak}d", "Streak", NeonPurple)
                    StudyStatPill(Icons.Rounded.Shield, "${stats.streakCharges}", "Charges", NeonEmerald)
                }
                Spacer(Modifier.height(14.dp))
                if (studyPlan != null && studyPlan.weakTopics.isNotEmpty()) {
                    GlassCard(glowColor = NeonPurple, contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${studyPlan.weakTopics.size} weak topic(s) detected",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                            )
                            NeonBadge(text = "ADAPTIVE REVIEW", color = NeonAmber)
                        }
                        Text(
                            text = studyPlan.weakTopics.take(2).joinToString(" · ") { it.stepTitle },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        studyPlan.revisionPrompt?.let { prompt ->
                            TextButton(onClick = { onOpenStudyChat(prompt) }) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Generate Revision Exercise", color = NeonPurple, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Daily goal: ${stats.lessonsCompletedToday}/${stats.dailyGoalLessons} lessons",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = if (stats.lessonsCompletedToday >= stats.dailyGoalLessons) "Goal met!" else "${(dailyFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (stats.lessonsCompletedToday >= stats.dailyGoalLessons) NeonEmerald else NeonCyan,
                    )
                }
                Spacer(Modifier.height(6.dp))
                GradientProgressBar(
                    progress = dailyFraction,
                    colors = listOf(NeonCyan, NeonBlue, NeonPurple),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Target:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    listOf(1, 2, 3, 5).forEach { goal ->
                        FilterChip(
                            selected = stats.dailyGoalLessons == goal,
                            onClick = { onUpdateDailyGoal(goal) },
                            label = { Text("$goal/d") },
                        )
                    }
                }
            }
        }



        if (studioContent != null) {
            item { studioContent() }
        }

        // Next Recommended Lesson
        if (recommendation != null) {
            val recColor = Color(recommendation.course.track.accentHex)
            item {
                GlassCard(glowColor = recColor, contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NeonBadge(text = "RECOMMENDED NEXT", color = recColor)
                        Text(
                            text = "${recommendation.lesson.estimatedMinutes} min",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(recommendation.lesson.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        text = "${recommendation.course.title} · ${recommendation.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        NeonButton(
                            text = "Start Lesson",
                            icon = Icons.Rounded.PlayArrow,
                            onClick = { activeLesson = recommendation.course to recommendation.lesson },
                            modifier = Modifier.weight(1f).testTag("start_recommended_lesson_button"),
                        )
                        TextButton(
                            onClick = {
                                onOpenStudyChat("Tutor me step-by-step on \"${recommendation.lesson.title}\" (${recommendation.course.title}) using a visual analogy and one quick question.")
                            },
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AI Tutor", color = NeonPurple, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Track Filter Pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedTrack == null,
                        onClick = { selectedTrack = null },
                        label = { Text("All (${StudyCatalog.courses.size})") },
                    )
                }
                items(CourseTrack.entries) { track ->
                    FilterChip(
                        selected = selectedTrack == track,
                        onClick = { selectedTrack = if (selectedTrack == track) null else track },
                        label = { Text(track.shortLabel) },
                        modifier = Modifier.testTag("track_filter_${track.name.lowercase()}"),
                    )
                }
            }
        }

        item(key = "practice_deck") { PracticeDeck(selectedTrack, progress) }
        if (selectedTrack == null || selectedTrack == CourseTrack.DSA) {
            item(key = "search_lab") { SearchPracticeCard(progress) }
        }

        // Interactive Course Cards
        items(visibleCourses, key = { it.id }) { course ->
            CourseCard(
                course = course,
                progressMap = progressMap,
                defaultExpanded = selectedTrack != null || course.id == "course_math",
                onSelectLesson = { lesson -> activeLesson = course to lesson },
            )
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun StudyStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(value, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun CourseCard(
    course: StudyCourse,
    progressMap: Map<String, LessonProgress>,
    defaultExpanded: Boolean,
    onSelectLesson: (StudyLesson) -> Unit,
) {
    val accent = Color(course.track.accentHex)
    var expanded by remember(course.id, defaultExpanded) { mutableStateOf(defaultExpanded) }
    val doneCount = course.lessons.count { progressMap[it.id]?.isCompleted == true }
    val fraction = StudyCatalog.courseCompletionFraction(course, progressMap)

    GlassCard(glowColor = if (doneCount == course.lessons.size && course.lessons.isNotEmpty()) NeonEmerald else accent) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    NeonBadge(text = course.track.shortLabel.uppercase(), color = accent)
                    Text(
                        text = "$doneCount/${course.lessons.size} lessons · ~${course.estimatedMinutesTotal}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(course.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(course.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse course" else "Expand course",
                tint = TextSecondary,
            )
        }

        Spacer(Modifier.height(10.dp))
        GradientProgressBar(
            progress = fraction,
            height = 6.dp,
            colors = listOf(accent, NeonCyan),
        )

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                course.lessons.forEach { lesson ->
                    val p = progressMap[lesson.id]
                    val done = p?.isCompleted == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectLesson(lesson) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("lesson_row_${lesson.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (done) "Completed" else "Start lesson",
                            tint = if (done) NeonEmerald else accent,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${lesson.lessonIndex}. ${lesson.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Text(
                                text = if (done) {
                                    "Completed · Best ${p?.bestScorePercent ?: 100}% · ${p?.xpEarned ?: 0} XP"
                                } else {
                                    "${lesson.difficulty} · ${lesson.steps.size} steps · ${lesson.estimatedMinutes}m"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (done) NeonEmerald else TextMuted,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open lesson",
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

private val searchValues = listOf(4, 9, 12, 17, 23, 31, 42)

@Composable
private fun SearchPracticeCard(progress: PracticeProgress) {
    var round by rememberSaveable { mutableStateOf((0..2).firstOrNull { !progress.has("search_$it") } ?: 0) }
    var low by rememberSaveable { mutableStateOf(0) }
    var high by rememberSaveable { mutableStateOf(searchValues.lastIndex) }
    var probes by rememberSaveable { mutableStateOf(0) }
    var found by rememberSaveable { mutableStateOf(false) }
    var feedback by rememberSaveable { mutableStateOf("") }
    var hint by rememberSaveable { mutableStateOf(false) }
    val linear = round == 0
    val target = if (round == 2) 20 else 31
    val next = if (linear) low else (low + high) / 2
    val done = found || low > high
    androidx.compose.runtime.LaunchedEffect(round, done) {
        if (done) progress.save("search_$round")
    }
    val method = if (linear) "Linear search" else "Binary search"
    fun reset(stage: Int) {
        round = stage
        low = 0
        high = searchValues.lastIndex
        probes = 0
        found = false
        feedback = ""
        hint = false
    }
    GlassCard(glowColor = NeonEmerald, contentPadding = 16.dp) {
        Column(Modifier.fillMaxWidth().testTag("search_lab"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Search rounds completed · ${(0..2).count { progress.has("search_$it") }}/3", color = TextSecondary)
            Text("SEARCH LAB   ·   ${round + 1}/3   ·   Checks $probes", color = NeonEmerald,
                style = MaterialTheme.typography.labelMedium)
            Text("$method  ·  Find $target", color = TextPrimary,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(if (linear) "Tap the first remaining number, one at a time."
                else "The numbers are sorted. Tap the middle of the remaining range. For a tie, choose the left middle.",
                color = TextSecondary)
            for (row in searchValues.indices.chunked(4)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (index in row) {
                        val value = searchValues[index]
                        val active = index in low..high && !done
                        val marked = (found && value == target) || (hint && active && index == next)
                        Button(
                            enabled = active,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("probe_$value"),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (marked) NeonEmerald else NeonCyan.copy(alpha = 0.16f),
                                contentColor = if (marked) Color.Black else TextPrimary,
                                disabledContainerColor = if (marked) NeonEmerald else TextMuted.copy(alpha = 0.1f),
                                disabledContentColor = if (marked) Color.Black else TextMuted
                            ),
                            onClick = {
                                if (index != next) {
                                    feedback = if (linear) "Don't skip a number. Start at the left edge."
                                        else "Try again. Count the remaining numbers from both ends to find the middle."
                                } else {
                                    probes++
                                    hint = false
                                    feedback = when {
                                        value == target -> {
                                            found = true
                                            "Found $target at index $index (position ${index + 1})."
                                        }
                                        linear -> {
                                            low = index + 1
                                            "$value doesn’t match. Move one place right."
                                        }
                                        value < target -> {
                                            low = index + 1
                                            "$value < $target. Rule out $value and everything to its left."
                                        }
                                        else -> {
                                            high = index - 1
                                            "$value > $target. Rule out $value and everything to its right."
                                        }
                                    }
                                }
                            }
                        ) { Text(value.toString()) }
                    }
                    if (row.size < 4) Spacer(Modifier.weight(1f))
                }
            }
            if (feedback.isNotEmpty()) Text(feedback, color = TextPrimary)
            if (done) {
                Text(when (round) {
                    0 -> "Six checks. Can you find the same number faster by using the sorted order?"
                    1 -> "Two checks instead of six. Each comparison cuts the search range roughly in half."
                    else -> "No candidates remain. 20 falls between 17 and 23, so it’s missing."
                }, color = NeonEmerald)
                Button(onClick = { reset((round + 1) % 3) }, modifier = Modifier.fillMaxWidth()) {
                    Text(listOf("Try binary search", "Try a missing number", "Practice again")[round])
                }
            } else {
                if (hint) Text(if (linear) "Check index $low next."
                    else "Middle index = ($low + $high) / 2 = $next, rounded down. Indices start at 0.",
                    color = NeonAmber)
                Row {
                    TextButton(onClick = { hint = !hint }) { Text(if (hint) "Hide hint" else "Hint") }
                    TextButton(onClick = { reset(round) }) { Text("Restart") }
                }
            }
        }
    }
}

private data class Experiment(
    val track: CourseTrack, val title: String, val goal: String,
    val control: String, val metric: String, val target: Int,
    val outputs: List<Int>, val clue: String, val explanation: String,
    val start: Int
)

private val experiments = listOf(
    Experiment(CourseTrack.MATHEMATICS, "Line builder",
        "Set x so that y = 2x + 1 reaches 7.",
        "x", "y", 7, listOf(1, 3, 5, 7, 9),
        "Subtract 1 from both sides, then divide by 2.",
        "2 × 3 + 1 = 7. Each step right raises y by 2.", 0),
    Experiment(CourseTrack.MATHEMATICS, "Vector alignment",
        "Choose x so (x, 2) is perpendicular to (1, −2).",
        "x", "Dot product", 0, listOf(-4, -3, -2, -1, 0),
        "Perpendicular vectors have a dot product of zero.",
        "4 × 1 + 2 × (−2) = 0.", 0),
    Experiment(CourseTrack.PYTHON, "Trace a loop",
        "Make sum(range(n)) return 6.",
        "n", "Sum", 6, listOf(0, 0, 1, 3, 6),
        "range(n) stops just before n.",
        "range(4) gives 0, 1, 2, 3. Their sum is 6.", 0),
    Experiment(CourseTrack.PYTHON, "Slice a list",
        "Keep three items with [8, 5, 2, 9][:k].",
        "k", "Items kept", 3, listOf(0, 1, 2, 3, 4),
        "The stop index is excluded.",
        "[:3] keeps indices 0, 1 and 2, giving [8, 5, 2].", 0),
    Experiment(CourseTrack.DSA, "Grow a tree",
        "Build a perfect binary tree with 7 nodes. Count the root as level 1.",
        "Levels", "Nodes", 7, listOf(0, 1, 3, 7, 15),
        "Each full level has twice as many nodes as the previous level.",
        "1 + 2 + 4 = 7 nodes across three levels.", 0),
    Experiment(CourseTrack.DSA, "Stack operations",
        "Start with an empty stack. Push n items, then pop once. Leave one item.",
        "Pushes", "Items left", 1, listOf(0, 1, 2, 3),
        "A pop removes the most recent item.",
        "Two pushes and one pop leave the first item.", 1),
    Experiment(CourseTrack.AI_ML, "Train a neuron",
        "Tune weight w so the score 3w − 2 equals 4.",
        "w", "Score", 4, listOf(-2, 1, 4, 7, 10),
        "Undo the bias by adding 2.",
        "3 × 2 − 2 = 4. A unit change in weight changes the score by 3.", 0),
    Experiment(CourseTrack.AI_ML, "Reduce loss",
        "The true label is 3. Choose a prediction p that minimizes squared error.",
        "p", "Loss", 0, listOf(9, 4, 1, 0, 1),
        "Loss is (p − 3)².",
        "Predicting 3 makes the error zero. Moving either way increases loss.", 0),
    Experiment(CourseTrack.CRITICAL_THINKING, "Test a claim",
        "Disprove “every prime number is odd”. Choose a number that is both prime and even.",
        "Number", "Conditions met", 2, listOf(1, 0, 2, 1, 1),
        "One counterexample is enough. 1 is not prime.",
        "2 has exactly two positive divisors and is divisible by 2.", 0),
    Experiment(CourseTrack.CRITICAL_THINKING, "Count the overlap",
        "Of 10 people, 6 study Python and 5 study maths. Everyone studies at least one. Find the overlap.",
        "Both", "Distinct people", 10, listOf(11, 10, 9, 8, 7),
        "Add the two groups, then subtract the overlap.",
        "6 + 5 − 1 = 10. The shared person was counted twice.", 0),
    Experiment(CourseTrack.SYSTEMS_THINKING, "Drain a queue",
        "A queue starts with 4 jobs. Two arrive this minute. Choose how many to process to leave 3.",
        "Processed", "Waiting", 3, listOf(6, 5, 4, 3, 2),
        "Start with 4 + 2 jobs.",
        "Processing 3 jobs leaves 6 − 3 = 3 waiting.", 0),
    Experiment(CourseTrack.SYSTEMS_THINKING, "Find the bottleneck",
        "A line has two stations. The first handles 4 units/min. Set the second to the minimum rate that delivers 4 units/min.",
        "Rate", "Units/min", 4, listOf(0, 1, 2, 3, 4),
        "The slower station limits the line.",
        "At 4 units/min the stations match. A faster second station alone cannot raise output.", 0),
)

@Composable
private fun PracticeDeck(track: CourseTrack?, progress: PracticeProgress) {
    val deck = remember(track) { experiments.indices.filter { track == null || experiments[it].track == track } }
    if (deck.isEmpty()) return
    var replay by rememberSaveable { mutableStateOf(-1) }
    var reviewing by rememberSaveable { mutableStateOf(-1) }
    var position by rememberSaveable(track) { mutableStateOf(deck.indexOfFirst { !progress.has("solved_$it") }.coerceAtLeast(0)) }
    val index = deck[position.coerceIn(deck.indices)]
    val lab = experiments[index]
    val done = progress.has("solved_$index") && replay != index
    val accent = Color(lab.track.accentHex)
    var choice by rememberSaveable(index) { mutableStateOf(-1) }
    var hint by rememberSaveable(index) { mutableStateOf(false) }
    val selected = if (done) lab.outputs.indexOf(lab.target) else choice
    val result = lab.outputs.getOrNull(selected)
    val review = deck.filter { progress.has("review_$it") }
    val count = deck.count { progress.has("solved_$it") }
    fun move(to: Int) {
        position = to
        choice = -1
        hint = false
    }
    GlassCard(glowColor = accent, contentPadding = 16.dp) {
        Column(Modifier.fillMaxWidth().testTag("practice_deck"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${lab.track.shortLabel}  ·  $count/${deck.size} solved", color = accent)
            Text(progress.status, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            if (count == deck.size && review.isEmpty()) {
                Text("All challenges solved · Repeat any experiment to practise.", color = NeonEmerald)
            }
            Text(lab.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text(lab.goal, color = TextSecondary)
            Text("${lab.control}  →  ${lab.metric}    ·    Goal ${lab.target}", color = TextPrimary)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                lab.outputs.indices.forEach { i ->
                    Button(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("experiment_${index}_$i"),
                        contentPadding = PaddingValues(0.dp),
                        enabled = !done,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected == i) accent else accent.copy(alpha = 0.15f),
                            contentColor = if (selected == i) Color.Black else TextPrimary,
                            disabledContainerColor = if (selected == i) NeonEmerald else TextMuted.copy(alpha = 0.1f),
                            disabledContentColor = if (selected == i) Color.Black else TextMuted
                        ),
                        onClick = {
                            choice = i
                            if (lab.outputs[i] == lab.target) {
                                progress.save("solved_$index")
                                replay = -1
                                if (reviewing == index) {
                                    progress.save("review_$index", false)
                                    reviewing = -1
                                }
                            } else progress.save("review_$index")
                        }
                    ) { Text((lab.start + i).toString()) }
                }
            }
            if (result != null) {
                Text("${lab.control} = ${selected + lab.start}  →  ${lab.metric} = $result",
                    color = if (done) NeonEmerald else NeonAmber)
                Text(if (done) lab.explanation else "Try again. Your result is ${kotlin.math.abs(result - lab.target)} ${if (result < lab.target) "below" else "above"} the goal.",
                    color = TextPrimary)
            }
            if (!done && hint) Text(lab.clue, color = NeonAmber)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { move((position + deck.size - 1) % deck.size) }) { Text("Back") }
                if (!done) TextButton(onClick = { hint = !hint }) { Text(if (hint) "Hide hint" else "Hint") }
                else TextButton(onClick = { replay = index; move(position) }) { Text("Retry") }
                TextButton(onClick = { move((position + 1) % deck.size) }) { Text(if (done) "Next" else "Skip") }
            }
            if (review.isNotEmpty()) {
                TextButton(onClick = {
                    val retry = review.firstOrNull { it != index } ?: review.first()
                    replay = retry
                    reviewing = retry
                    move(deck.indexOf(retry))
                }) { Text("Review mistakes (${review.size})") }
            }
        }
    }
}
