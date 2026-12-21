package com.example.study

import com.example.local.LocalStudyMistakeEntity

data class TrackDifficultyRecommendation(
    val track: CourseTrack,
    val level: String, // FOUNDATION | INTERMEDIATE | CHALLENGE
    val averageScore: Int?,
    val completedLessons: Int,
    val totalLessons: Int,
    val unresolvedMistakes: Int,
    val guidance: String,
)

data class PersonalizedStudyPlan(
    val nextRecommendation: StudyRecommendation?,
    val weakTopics: List<LocalStudyMistakeEntity>,
    val trackLevels: List<TrackDifficultyRecommendation>,
    val revisionPrompt: String?,
)

/**
 * Deterministic learning personalization engine operating strictly on real lesson scores
 * and logged mistakes — never fabricates weaknesses or progress.
 */
object StudyPersonalizationEngine {

    fun buildPlan(
        progressMap: Map<String, LessonProgress>,
        mistakes: List<LocalStudyMistakeEntity>,
    ): PersonalizedStudyPlan {
        val unresolved = mistakes
            .filter { !it.resolved }
            .sortedWith(compareByDescending<LocalStudyMistakeEntity> { it.mistakeCount }.thenByDescending { it.lastMistakeAtMs })

        val trackLevels = StudyCatalog.courses.map { course ->
            val completed = course.lessons.filter { progressMap[it.id]?.isCompleted == true }
            val scores = completed.mapNotNull { progressMap[it.id]?.bestScorePercent?.takeIf { s -> s > 0 } }
            val avg = if (scores.isEmpty()) null else scores.average().toInt()
            val trackMistakes = unresolved.count { it.courseId == course.id }
            val trackMistakeAttempts = unresolved.filter { it.courseId == course.id }.sumOf { it.mistakeCount }

            val level = when {
                trackMistakes >= 2 || trackMistakeAttempts >= 2 || (avg != null && avg < 70) -> "FOUNDATION"
                completed.size >= 2 && (avg == null || avg >= 85) && trackMistakes == 0 -> "CHALLENGE"
                completed.isNotEmpty() -> "INTERMEDIATE"
                else -> "FOUNDATION"
            }

            val guidance = when {
                trackMistakes > 0 -> "$trackMistakes concept(s) need quick revision before moving faster."
                avg != null && avg < 70 -> "Review visuals and hints — accuracy is $avg%."
                level == "CHALLENGE" -> "Strong mastery (${avg ?: 100}%). Ready for harder practice."
                completed.isNotEmpty() -> "Steady progress — keep daily momentum."
                else -> "Start with Lesson 1 to calibrate your level."
            }

            TrackDifficultyRecommendation(
                track = course.track,
                level = level,
                averageScore = avg,
                completedLessons = completed.size,
                totalLessons = course.lessons.size,
                unresolvedMistakes = trackMistakes,
                guidance = guidance,
            )
        }

        // Personalized recommendation priority:
        // 1. Lesson with the highest unresolved mistake count
        // 2. Completed lesson with score < 80% needing reinforcement
        // 3. Existing StudyCatalog fallback (in-progress -> next uncompleted -> lowest score)
        val topMistake = unresolved.firstOrNull()
        val mistakeRec = topMistake?.let { mk ->
            val lesson = StudyCatalog.lessonById(mk.lessonId)
            val course = lesson?.let { StudyCatalog.courseById(it.courseId) }
            if (lesson != null && course != null) {
                StudyRecommendation(
                    course = course,
                    lesson = lesson,
                    reason = "Weak topic (${mk.mistakeCount}x missed): ${mk.stepTitle}",
                )
            } else null
        }

        val lowScoreRec = if (mistakeRec == null) {
            StudyCatalog.allLessons()
                .mapNotNull { lesson ->
                    val p = progressMap[lesson.id]
                    if (p != null && p.isCompleted && p.bestScorePercent in 1..79) {
                        lesson to p.bestScorePercent
                    } else null
                }
                .minByOrNull { it.second }
                ?.let { (lesson, score) ->
                    StudyCatalog.courseById(lesson.courseId)?.let { course ->
                        StudyRecommendation(
                            course = course,
                            lesson = lesson,
                            reason = "Reinforce concept (previous score $score%)",
                        )
                    }
                }
        } else null

        val nextRec = mistakeRec ?: lowScoreRec ?: StudyCatalog.recommendedNextLesson(progressMap)

        val revisionPrompt = if (unresolved.isNotEmpty()) {
            val topics = unresolved.take(3).joinToString("; ") {
                "${it.trackName} — ${it.stepTitle} (missed ${it.mistakeCount}x)"
            }
            "Generate a short, personalized 3-question revision exercise targeting my recent weak topics: $topics. Start with a hint-friendly warmup question and adapt difficulty gently."
        } else if (nextRec != null) {
            "Give me a quick 2-question practice warmup for \"${nextRec.lesson.title}\" (${nextRec.course.track.displayName}) tailored to my current level."
        } else {
            null
        }

        return PersonalizedStudyPlan(
            nextRecommendation = nextRec,
            weakTopics = unresolved.take(6),
            trackLevels = trackLevels,
            revisionPrompt = revisionPrompt,
        )
    }
}
