package com.example.study

enum class CourseTrack(
    val displayName: String,
    val shortLabel: String,
    val accentHex: Long,
) {
    MATHEMATICS("Mathematics", "Math", 0xFF00E5FF),
    PYTHON("Python", "Python", 0xFF3B82F6),
    DSA("DSA", "DSA", 0xFF10B981),
    AI_ML("AI & Machine Learning", "AI / ML", 0xFFA855F7),
    CRITICAL_THINKING("Critical Thinking", "Logic", 0xFFF59E0B),
    SYSTEMS_THINKING("Systems Thinking", "Systems", 0xFFEC4899),
}

enum class VisualDiagramType {
    LINEAR_FUNCTION,
    VECTOR_DOT_PRODUCT,
    BAYES_PROBABILITY,
    PYTHON_LOOP_TRACE,
    PYTHON_COMPREHENSION,
    RECURSION_STACK,
    BIG_O_CURVES,
    BINARY_SEARCH,
    GRAPH_TRAVERSAL,
    GRADIENT_DESCENT,
    PERCEPTRON_GATE,
    ATTENTION_WEIGHTS,
    LOGIC_VENN,
    BASE_RATE_GRID,
    FEEDBACK_LOOP,
    BOTTLENECK_QUEUE,
}

enum class StepKind {
    CONCEPT_VISUAL,
    MULTIPLE_CHOICE,
    NUMERIC_SLIDER,
    ORDER_STEPS,
}

data class LessonStep(
    val id: String,
    val kind: StepKind,
    val title: String,
    val prompt: String,
    val codeSnippet: String? = null,
    val diagramType: VisualDiagramType? = null,
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int = 0,
    val numericMin: Float = 0f,
    val numericMax: Float = 10f,
    val numericStep: Float = 1f,
    val numericTarget: Float = 0f,
    val numericTolerance: Float = 0.5f,
    val numericUnit: String = "",
    val orderItems: List<String> = emptyList(),
    val correctOrder: List<Int> = emptyList(),
    val hints: List<String> = emptyList(),
    val correctExplanation: String = "",
    val wrongExplanation: String = "",
    val xpReward: Int = 15,
)

data class StudyLesson(
    val id: String,
    val courseId: String,
    val lessonIndex: Int,
    val title: String,
    val subtitle: String,
    val estimatedMinutes: Int,
    val difficulty: String,
    val steps: List<LessonStep>,
)

data class StudyCourse(
    val id: String,
    val track: CourseTrack,
    val title: String,
    val subtitle: String,
    val estimatedMinutesTotal: Int,
    val lessons: List<StudyLesson>,
)

data class LessonProgress(
    val lessonId: String,
    val courseId: String,
    val completedStepsCount: Int = 0,
    val totalSteps: Int = 0,
    val isCompleted: Boolean = false,
    val bestScorePercent: Int = 0,
    val attempts: Int = 0,
    val xpEarned: Int = 0,
    val lastStudiedDate: String? = null,
)

data class StudyProfileSummary(
    val totalXp: Int = 0,
    val dailyGoalLessons: Int = 2,
    val lessonsCompletedToday: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val streakCharges: Int = 1,
    val lastStudyDate: String? = null,
)

data class StudyRecommendation(
    val course: StudyCourse,
    val lesson: StudyLesson,
    val reason: String,
)
