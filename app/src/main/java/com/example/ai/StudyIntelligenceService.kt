package com.example.ai

import android.util.Log
import com.example.local.LocalStudyMistakeEntity
import com.example.study.PersonalizedStudyPlan
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val STUDY_AI_TAG = "StudyIntelligence"

data class PracticeQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val hint: String,
    val explanation: String,
    val difficulty: String,
)

data class PersonalizedQuizSet(
    val topic: String,
    val level: String,
    val mistakeInsight: String,
    val questions: List<PracticeQuizQuestion>,
)

data class RevisionScheduleEntry(
    val dayLabel: String,
    val topic: String,
    val trackName: String,
    val reason: String,
    val estimatedMinutes: Int,
)

/**
 * Combines deterministic spaced-repetition scheduling (works offline, never fabricates data)
 * with real Firebase AI Logic structured-JSON quiz & progressive-hint generation.
 */
object StudyIntelligenceService {

    /**
     * Pure 7-day revision schedule derived strictly from real unresolved mistakes and weak lessons.
     */
    fun buildRevisionSchedule(plan: PersonalizedStudyPlan): List<RevisionScheduleEntry> {
        val schedule = mutableListOf<RevisionScheduleEntry>()
        val weak = plan.weakTopics
        val intervals = listOf("Today (Day 1)", "In 2 days (Day 3)", "In 4 days (Day 5)", "In 6 days (Day 7)")

        weak.take(4).forEachIndexed { idx, mk ->
            schedule.add(
                RevisionScheduleEntry(
                    dayLabel = intervals[idx.coerceAtMost(intervals.lastIndex)],
                    topic = mk.stepTitle,
                    trackName = mk.trackName,
                    reason = "Missed ${mk.mistakeCount}x — quick recall check + hint review",
                    estimatedMinutes = 10 + (mk.mistakeCount * 2).coerceAtMost(10),
                )
            )
        }

        if (schedule.isEmpty() && plan.nextRecommendation != null) {
            val rec = plan.nextRecommendation
            schedule.add(
                RevisionScheduleEntry(
                    dayLabel = "Today (Day 1)",
                    topic = rec.lesson.title,
                    trackName = rec.course.track.displayName,
                    reason = rec.reason,
                    estimatedMinutes = rec.lesson.estimatedMinutes,
                )
            )
        }
        return schedule
    }

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "topic" to Schema.string(description = "Focused study topic title"),
            "level" to Schema.string(description = "FOUNDATION, INTERMEDIATE, or CHALLENGE"),
            "mistakeInsight" to Schema.string(description = "Brief 1-sentence coaching note addressing weak points"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Clear multiple-choice question"),
                        "options" to Schema.array(items = Schema.string(), description = "Exactly 4 answer choices"),
                        "correctIndex" to Schema.integer(description = "0-based index of the correct choice (0..3)"),
                        "hint" to Schema.string(description = "Helpful Socratic hint WITHOUT revealing the answer directly"),
                        "explanation" to Schema.string(description = "Concise step-by-step explanation"),
                        "difficulty" to Schema.string(description = "FOUNDATION, INTERMEDIATE, or CHALLENGE"),
                    )
                ),
                description = "3 personalized multiple-choice questions",
            ),
        )
    )

    private fun quizModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
        )

    private val primaryQuizModel by lazy { quizModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackQuizModel by lazy { quizModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    suspend fun generatePersonalizedQuiz(
        topic: String,
        level: String,
        weakTopics: List<LocalStudyMistakeEntity>,
        languageLabel: String = "English",
    ): Result<PersonalizedQuizSet> {
        val weakNote = if (weakTopics.isEmpty()) {
            "No logged mistakes yet — create a balanced calibration quiz."
        } else {
            weakTopics.take(4).joinToString("; ") {
                "${it.trackName}: ${it.stepTitle} (missed ${it.mistakeCount}x — ${it.wrongExplanation.take(80)})"
            }
        }
        val prompt = """
            Generate a 3-question interactive quiz in $languageLabel for topic "$topic" at "$level" difficulty.
            Target these real learner weaknesses if relevant: $weakNote.
            Each question MUST have 4 distinct options, a valid 0..3 correctIndex, a hint that guides WITHOUT spoiling the answer, and a clear explanation.
        """.trimIndent()

        return try {
            val rawJson = try {
                withTimeout(25_000L) {
                    val sb = StringBuilder()
                    primaryQuizModel.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(STUDY_AI_TAG, "Primary quiz model timed out; falling back", e)
                withTimeout(35_000L) {
                    val sb = StringBuilder()
                    fallbackQuizModel.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val transient = e is RequestTimeoutException || e is QuotaExceededException ||
                    (e is ServerException && !e.message.orEmpty().contains("app check", ignoreCase = true) &&
                        !Regex("\\b(?:400|401|403)\\b").containsMatchIn(e.message.orEmpty()))
                if (!transient) throw e
                withTimeout(35_000L) {
                    val sb = StringBuilder()
                    fallbackQuizModel.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            }

            if (rawJson.isBlank()) return Result.failure(IllegalStateException("AI returned an empty quiz."))
            val json = JSONObject(rawJson)
            val arr = json.getJSONArray("questions")
            val questions = (0 until arr.length()).map { i ->
                val q = arr.getJSONObject(i)
                val optsArr = q.getJSONArray("options")
                val opts = (0 until optsArr.length()).map { optsArr.getString(it) }
                PracticeQuizQuestion(
                    question = q.getString("question"),
                    options = opts,
                    correctIndex = q.optInt("correctIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                    hint = q.optString("hint", "Break the problem down into smaller steps."),
                    explanation = q.optString("explanation", ""),
                    difficulty = q.optString("difficulty", level),
                )
            }
            Result.success(
                PersonalizedQuizSet(
                    topic = json.optString("topic", topic),
                    level = json.optString("level", level),
                    mistakeInsight = json.optString("mistakeInsight", ""),
                    questions = questions,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(STUDY_AI_TAG, "Quiz generation failed", e)
            Result.failure(e)
        }
    }
}
