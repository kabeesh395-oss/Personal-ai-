package com.example.study

val advancedCourses: List<StudyCourse> = listOf(
    // ── 4. AI & MACHINE LEARNING ────────────────────────────────────────────
    StudyCourse(
        id = "course_ai_ml",
        track = CourseTrack.AI_ML,
        title = "AI & Machine Learning",
        subtitle = "Gradient descent, neural units, and transformer attention demystified.",
        estimatedMinutesTotal = 27,
        lessons = listOf(
            StudyLesson(
                id = "ai_l1_gd",
                courseId = "course_ai_ml",
                lessonIndex = 1,
                title = "Gradient Descent Intuition",
                subtitle = "Walk downhill using slope and learning rate.",
                estimatedMinutes = 9,
                difficulty = "Foundation",
                steps = listOf(
                    LessonStep(
                        id = "ai_l1_s1",
                        kind = StepKind.CONCEPT_VISUAL,
                        title = "Slide Learning Rate & Step",
                        prompt = "Adjust the learning rate (η) and tap Take Step. Try small η (slow crawl) vs huge η (overshooting across the valley!).",
                        diagramType = VisualDiagramType.GRADIENT_DESCENT,
                        correctExplanation = "Too small = painfully slow training; too large = bounces past the minimum and diverges.",
                        xpReward = 10,
                    ),
                    LessonStep(
                        id = "ai_l1_s2",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Update Direction",
                        prompt = "If the slope dL/dw at the current weight w is POSITIVE, how should gradient descent update w to reduce loss?",
                        options = listOf(
                            "Increase w (step right)",
                            "Decrease w (step left)",
                            "Set w = 0 immediately",
                            "Double the learning rate",
                        ),
                        correctOptionIndex = 1,
                        hints = listOf(
                            "Positive slope means the curve rises to the right and falls to the left.",
                            "Update rule: w ← w - η · (dL/dw).",
                        ),
                        correctExplanation = "Correct! Subtracting a positive gradient moves w left, downhill toward lower loss.",
                        wrongExplanation = "Remember we want LOWER loss. A positive slope climbs uphill to the right, so go left (subtract).",
                        xpReward = 20,
                    ),
                    LessonStep(
                        id = "ai_l1_s3",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Spotting Too High Learning Rate",
                        prompt = "During training, your loss swings wildly from 0.8 → 3.4 → 19.2 → NaN. What is the first fix to try?",
                        options = listOf(
                            "Lower the learning rate",
                            "Add more layers immediately",
                            "Increase the learning rate by 10x",
                            "Remove the validation split",
                        ),
                        correctOptionIndex = 0,
                        hints = listOf(
                            "Diverging, oscillating loss usually means steps jump over the valley walls.",
                        ),
                        correctExplanation = "Yes! Lowering the learning rate shrinks each step so optimization settles smoothly.",
                        wrongExplanation = "Exploding loss is the classic symptom of overshooting — reduce the learning rate first.",
                        xpReward = 20,
                    ),
                ),
            ),
            StudyLesson(
                id = "ai_l2_perceptron",
                courseId = "course_ai_ml",
                lessonIndex = 2,
                title = "Perceptrons & Weights",
                subtitle = "How a single neuron combines evidence to decide.",
                estimatedMinutes = 9,
                difficulty = "Core",
                steps = listOf(
                    LessonStep(
                        id = "ai_l2_s1",
                        kind = StepKind.CONCEPT_VISUAL,
                        title = "Tune Weights & Bias",
                        prompt = "Adjust w₁, w₂, and bias b. Watch z = w₁x₁ + w₂x₂ + b cross the activation threshold!",
                        diagramType = VisualDiagramType.PERCEPTRON_GATE,
                        correctExplanation = "Weights express how much each input matters; bias shifts how easy it is for the neuron to fire.",
                        xpReward = 10,
                    ),
                    LessonStep(
                        id = "ai_l2_s2",
                        kind = StepKind.NUMERIC_SLIDER,
                        title = "Calculate Neuron Score z",
                        prompt = "With x₁=1, x₂=2, w₁=3, w₂=2, and bias b=-2, slide to the weighted sum z.",
                        numericMin = -4f,
                        numericMax = 12f,
                        numericStep = 1f,
                        numericTarget = 5f,
                        numericTolerance = 0f,
                        hints = listOf(
                            "Compute w₁x₁ + w₂x₂ + b.",
                            "(3 × 1) + (2 × 2) + (-2) = 3 + 4 - 2.",
                        ),
                        correctExplanation = "Exact! z = 3 + 4 - 2 = 5, which fires strongly above a threshold of 0.",
                        wrongExplanation = "Multiply each input by its matching weight first, then add the bias (-2).",
                        xpReward = 20,
                    ),
                    LessonStep(
                        id = "ai_l2_s3",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Why Activation Functions Matter",
                        prompt = "Without non-linear activations (like ReLU or GELU), what happens when you stack 10 linear layers?",
                        options = listOf(
                            "It becomes 10x more expressive than any CNN",
                            "It collapses mathematically into one single linear layer",
                            "It stops using memory",
                            "It automatically solves XOR",
                        ),
                        correctOptionIndex = 1,
                        hints = listOf(
                            "A linear function of a linear function is still just a straight line/plane.",
                        ),
                        correctExplanation = "Spot on! Non-linearity lets deep networks bend decision boundaries and learn complex patterns.",
                        wrongExplanation = "Composing linear matrices just multiplies them into one matrix — no curved boundaries can be learned.",
                        xpReward = 20,
                    ),
                ),
            ),
            StudyLesson(
                id = "ai_l3_attention",
                courseId = "course_ai_ml",
                lessonIndex = 3,
                title = "Self-Attention & Tokens",
                subtitle = "How modern LLMs connect meaning across a sentence.",
                estimatedMinutes = 9,
                difficulty = "Applied",
                steps = listOf(
                    LessonStep(
                        id = "ai_l3_s1",
                        kind = StepKind.CONCEPT_VISUAL,
                        title = "Inspect Token Attention Weights",
                        prompt = "Tap different words in the sentence below to see which context words get high attention weight (summing to 100%).",
                        diagramType = VisualDiagramType.ATTENTION_WEIGHTS,
                        correctExplanation = "Self-attention dynamically weights which other tokens matter most for understanding the current token.",
                        xpReward = 10,
                    ),
                    LessonStep(
                        id = "ai_l3_s2",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Why Softmax Is Used",
                        prompt = "In attention, why do we apply softmax to Query·Key similarity scores?",
                        options = listOf(
                            "To convert scores into positive weights that sum to 1",
                            "To delete all negative words",
                            "To compress tokens into 1 bit",
                            "To train without gradients",
                        ),
                        correctOptionIndex = 0,
                        hints = listOf(
                            "Think about creating a clean weighted average over the Value vectors.",
                        ),
                        correctExplanation = "Correct! Softmax turns raw dot-product scores into an interpretable probability distribution summing to 1.",
                        wrongExplanation = "Softmax normalizes arbitrary scores into non-negative weights summing to 100%.",
                        xpReward = 20,
                    ),
                    LessonStep(
                        id = "ai_l3_s3",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Evaluation Mindset",
                        prompt = "A model scores 99% accuracy on training data and 61% on unseen validation data. What is happening?",
                        options = listOf("Underfitting", "Overfitting", "Perfect generalization", "Zero variance"),
                        correctOptionIndex = 1,
                        hints = listOf(
                            "It memorized noise in the training set rather than learning general rules.",
                        ),
                        correctExplanation = "Yes! Huge train-vs-validation gap is overfitting. Fixes include regularization, more data, or simpler models.",
                        wrongExplanation = "Underfitting hurts both train and validation scores. High train + low val = overfitting.",
                        xpReward = 20,
                    ),
                ),
            ),
        ),
    ),

    // ── 5. CRITICAL THINKING ────────────────────────────────────────────────
    StudyCourse(
        id = "course_critical",
        track = CourseTrack.CRITICAL_THINKING,
        title = "Critical Thinking",
        subtitle = "Sharpen deductive logic, spot hidden flaws, and defeat base-rate traps.",
        estimatedMinutesTotal = 22,
        lessons = listOf(
            StudyLesson(
                id = "crit_l1_logic",
                courseId = "course_critical",
                lessonIndex = 1,
                title = "Implications & Venn Sets",
                subtitle = "Don't flip 'If A then B' into 'If B then A'.",
                estimatedMinutes = 7,
                difficulty = "Foundation",
                steps = listOf(
                    LessonStep(
                        id = "crit_l1_s1",
                        kind = StepKind.CONCEPT_VISUAL,
                        title = "Test an Implication Visually",
                        prompt = "Examine set A inside set B ('All A are B'). Toggle the sample item between regions to check what must be true.",
                        diagramType = VisualDiagramType.LOGIC_VENN,
                        correctExplanation = "If A is inside B, being outside B guarantees you are outside A (contrapositive).",
                        xpReward = 10,
                    ),
                    LessonStep(
                        id = "crit_l1_s2",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Valid Contrapositive",
                        prompt = "Rule: 'If the build passes tests, CI ships the APK.' You see CI did NOT ship the APK. What MUST be true?",
                        options = listOf(
                            "The build failed tests",
                            "The build passed tests anyway",
                            "Nothing can be concluded",
                            "Tests were skipped",
                        ),
                        correctOptionIndex = 0,
                        hints = listOf(
                            "Use the contrapositive of (P → Q): (not Q → not P).",
                        ),
                        correctExplanation = "Sharp! By contrapositive, if Q did not happen, P could not have happened.",
                        wrongExplanation = "Look at the rule strictly: passing tests always leads to shipping, so not shipping implies tests did not pass.",
                        xpReward = 20,
                    ),
                    LessonStep(
                        id = "crit_l1_s3",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Spot the Converse Error",
                        prompt = "Rule: 'All senior engineers review code.' Alex reviews code. Therefore Alex is a senior engineer. Valid?",
                        options = listOf(
                            "Yes, always valid",
                            "No — juniors and interns can also review code",
                            "Yes, if Alex works full-time",
                            "Only on Mondays",
                        ),
                        correctOptionIndex = 1,
                        hints = listOf(
                            "Being inside the outer circle (reviews code) doesn't guarantee being inside the inner circle (senior).",
                        ),
                        correctExplanation = "Exact! Affirming the consequent is one of the most common reasoning traps.",
                        wrongExplanation = "Watch the Venn circles: Seniors ⊆ Reviewers, so a reviewer can still sit outside the Seniors circle.",
                        xpReward = 20,
                    ),
                ),
            ),
            StudyLesson(
                id = "crit_l2_baserate",
                courseId = "course_critical",
                lessonIndex = 2,
                title = "Base-Rate Neglect",
                subtitle = "See 100 people at once so intuition stops tricking you.",
                estimatedMinutes = 8,
                difficulty = "Core",
                steps = listOf(
                    LessonStep(
                        id = "crit_l2_s1",
                        kind = StepKind.CONCEPT_VISUAL,
                        title = "Count the 10×10 Grid",
                        prompt = "Toggle rare vs common base rate on the 100-item grid. Watch how false alarms outnumber true hits when base rate is low!",
                        diagramType = VisualDiagramType.BASE_RATE_GRID,
                        correctExplanation = "Always ask: 'Out of 100 real cases, how many are actually positive BEFORE running the test?'",
                        xpReward = 10,
                    ),
                    LessonStep(
                        id = "crit_l2_s2",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Survivorship Bias",
                        prompt = "An article interviews 10 billionaire dropouts and concludes dropping out boosts wealth. What key data is missing?",
                        options = listOf(
                            "Their favorite books",
                            "All the dropouts who did NOT become billionaires",
                            "The name of their high school",
                            "What year the interview aired",
                        ),
                        correctOptionIndex = 1,
                        hints = listOf(
                            "Are you looking at only the winners while ignoring the silent denominator?",
                        ),
                        correctExplanation = "Right! That's survivorship bias — you need the full denominator to estimate true odds.",
                        wrongExplanation = "Without counting non-billionaire dropouts, you cannot compare the success rate.",
                        xpReward = 20,
                    ),
                ),
            ),
            StudyLesson(
                id = "crit_l3_evidence",
                courseId = "course_critical",
                lessonIndex = 3,
                title = "Causal Reasoning",
                subtitle = "Separate correlation, confounding, and real causation.",
                estimatedMinutes = 7,
                difficulty = "Applied",
                steps = listOf(
                    LessonStep(
                        id = "crit_l3_s1",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Hidden Confounder",
                        prompt = "Cities with more firefighters also suffer more fire damage. What explains this correlation?",
                        options = listOf(
                            "Firefighters cause bigger fires",
                            "Larger cities have both more fires and more firefighters (confounder)",
                            "Fire trucks attract lightning",
                            "Data must always be corrupted",
                        ),
                        correctOptionIndex = 1,
                        hints = listOf(
                            "Think of a third variable driving both counts upward together.",
                        ),
                        correctExplanation = "Exactly! City size (or fire severity) confounds both variables.",
                        wrongExplanation = "Look for a shared third cause driving both variables simultaneously.",
                        xpReward = 20,
                    ),
                    LessonStep(
                        id = "crit_l3_s2",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Falsifiability Test",
                        prompt = "Which engineering claim is strongest because it is clearly falsifiable?",
                        options = listOf(
                            "\"This rewrite feels cleaner overall.\"",
                            "\"Caching cuts p95 API latency from 420ms to under 180ms on 1k RPS.\"",
                            "\"Users will love the future vision.\"",
                            "\"Our architecture is theoretically infinite.\"",
                        ),
                        correctOptionIndex = 1,
                        hints = listOf(
                            "Which statement could a real benchmark cleanly prove RIGHT or WRONG?",
                        ),
                        correctExplanation = "Yes! Specific, measurable claims let you run real experiments and avoid self-deception.",
                        wrongExplanation = "Good hypotheses name measurable metrics, baselines, and thresholds so tests can disprove them.",
                        xpReward = 20,
                    ),
                ),
            ),
        ),
    ),

    // ── 6. SYSTEMS THINKING ─────────────────────────────────────────────────
    StudyCourse(
        id = "course_systems",
        track = CourseTrack.SYSTEMS_THINKING,
        title = "Systems Thinking",
        subtitle = "Understand feedback loops, delays, bottlenecks, and trade-offs.",
        estimatedMinutesTotal = 23,
        lessons = listOf(
            StudyLesson(
                id = "sys_l1_feedback",
                courseId = "course_systems",
                lessonIndex = 1,
                title = "Feedback Loops & Delays",
                subtitle = "Why delayed reactions cause wild swings.",
                estimatedMinutes = 8,
                difficulty = "Foundation",
                steps = listOf(
                    LessonStep(
                        id = "sys_l1_s1",
                        kind = StepKind.CONCEPT_VISUAL,
                        title = "Explore Loop Behavior",
                        prompt = "Switch between Reinforcing (growth/spiral) and Balancing (stabilizing) loops, then add Delay to see oscillation.",
                        diagramType = VisualDiagramType.FEEDBACK_LOOP,
                        correctExplanation = "Reinforcing loops amplify change; balancing loops seek a goal; delays make balancing loops overshoot.",
                        xpReward = 10,
                    ),
                    LessonStep(
                        id = "sys_l1_s2",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Identify the Loop Type",
                        prompt = "More users invite friends → even more users join → even more invites are sent. What loop is this?",
                        options = listOf("Balancing loop", "Reinforcing loop", "Deadlock", "Static buffer"),
                        correctOptionIndex = 1,
                        hints = listOf(
                            "Does the output push growth further in the same direction?",
                        ),
                        correctExplanation = "Yes! Positive feedback (a reinforcing loop) drives compounding viral growth.",
                        wrongExplanation = "Balancing loops dampen change back toward a target; this loop amplifies itself.",
                        xpReward = 20,
                    ),
                    LessonStep(
                        id = "sys_l1_s3",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Second-Order Effect",
                        prompt = "Your server auto-scaler takes 4 minutes to boot new instances during a spike. What happens if it scales too aggressively?",
                        options = listOf(
                            "Zero latency forever",
                            "Overshooting capacity and cost swings (oscillation)",
                            "Databases stop writing",
                            "CPU drops to negative",
                        ),
                        correctOptionIndex = 1,
                        hints = listOf(
                            "Combining aggressive corrections with long feedback delay causes overshoot.",
                        ),
                        correctExplanation = "Spot on! Cooldown windows and predictive smoothing help prevent oscillation.",
                        wrongExplanation = "Just like a shower with slow hot water, reacting hard to delayed feedback makes systems swing wildly.",
                        xpReward = 20,
                    ),
                ),
            ),
            StudyLesson(
                id = "sys_l2_bottlenecks",
                courseId = "course_systems",
                lessonIndex = 2,
                title = "Bottlenecks & Queues",
                subtitle = "Speeding up non-bottlenecks won't raise total throughput.",
                estimatedMinutes = 8,
                difficulty = "Core",
                steps = listOf(
                    LessonStep(
                        id = "sys_l2_s1",
                        kind = StepKind.CONCEPT_VISUAL,
                        title = "Find the Pipeline Constraint",
                        prompt = "Drag the throughput sliders for API, Database, and Cache. Notice total system throughput equals the SLOWEST stage!",
                        diagramType = VisualDiagramType.BOTTLENECK_QUEUE,
                        correctExplanation = "Improving any step faster than the bottleneck only builds queues upstream without raising total output.",
                        xpReward = 10,
                    ),
                    LessonStep(
                        id = "sys_l2_s2",
                        kind = StepKind.NUMERIC_SLIDER,
                        title = "Calculate Max Throughput",
                        prompt = "Pipeline stages handle: Auth = 800 req/s, API = 500 req/s, Database = 220 req/s. What is max end-to-end throughput?",
                        numericMin = 100f,
                        numericMax = 900f,
                        numericStep = 20f,
                        numericTarget = 220f,
                        numericTolerance = 20f,
                        numericUnit = " req/s",
                        hints = listOf(
                            "Throughput is constrained by the single slowest stage in series.",
                        ),
                        correctExplanation = "Exact! The Database caps the whole pipeline at 220 req/s — optimize there first!",
                        wrongExplanation = "A chain is only as fast as its weakest link: min(800, 500, 220) = 220 req/s.",
                        xpReward = 20,
                    ),
                ),
            ),
            StudyLesson(
                id = "sys_l3_tradeoffs",
                courseId = "course_systems",
                lessonIndex = 3,
                title = "Architecture Trade-offs",
                subtitle = "Every engineering win borrows from another dimension.",
                estimatedMinutes = 7,
                difficulty = "Applied",
                steps = listOf(
                    LessonStep(
                        id = "sys_l3_s1",
                        kind = StepKind.ORDER_STEPS,
                        title = "Debug a Slow System",
                        prompt = "Order the disciplined systems-engineering steps to fix a slow app.",
                        orderItems = listOf(
                            "Re-measure to verify the fix moved the metric",
                            "Measure latency at each stage to isolate the bottleneck",
                            "Make the smallest targeted change at the constraint",
                            "Define the target SLA / user-visible symptom",
                        ),
                        correctOrder = listOf(3, 1, 2, 0),
                        hints = listOf(
                            "Always start by defining what 'slow' actually means, then measure before changing code.",
                        ),
                        correctExplanation = "Textbook systems thinking: define → measure → target bottleneck → re-measure.",
                        wrongExplanation = "Avoid blind optimization. Define the problem and measure first, then apply one change and verify.",
                        xpReward = 25,
                    ),
                    LessonStep(
                        id = "sys_l3_s2",
                        kind = StepKind.MULTIPLE_CHOICE,
                        title = "Caching Trade-off",
                        prompt = "Adding a read cache speeds up reads dramatically. Which new failure mode must you design for?",
                        options = listOf(
                            "Stale data & cache invalidation",
                            "Smaller CPU registers",
                            "No need for backups",
                            "Loss of HTTPS",
                        ),
                        correctOptionIndex = 0,
                        hints = listOf(
                            "When the source database updates, what does the cached copy hold?",
                        ),
                        correctExplanation = "Yes! Caching trades freshness/simplicity for speed and lower database load.",
                        wrongExplanation = "Every cache introduces consistency risk: deciding TTL and invalidation cleanly is essential.",
                        xpReward = 20,
                    ),
                ),
            ),
        ),
    ),
)

object StudyCatalog {
    val courses: List<StudyCourse> = coreCourses + advancedCourses

    fun allLessons(): List<StudyLesson> = courses.flatMap { it.lessons }

    fun courseById(courseId: String): StudyCourse? = courses.firstOrNull { it.id == courseId }

    fun lessonById(lessonId: String): StudyLesson? = allLessons().firstOrNull { it.id == lessonId }

    fun courseCompletionFraction(course: StudyCourse, progressMap: Map<String, LessonProgress>): Float {
        if (course.lessons.isEmpty()) return 0f
        val done = course.lessons.count { progressMap[it.id]?.isCompleted == true }
        return done.toFloat() / course.lessons.size
    }

    fun recommendedNextLesson(progressMap: Map<String, LessonProgress>): StudyRecommendation? {
        // 1. Prefer any lesson currently started but not finished
        for (course in courses) {
            val inProgress = course.lessons.firstOrNull { lesson ->
                val p = progressMap[lesson.id]
                p != null && !p.isCompleted && p.completedStepsCount > 0
            }
            if (inProgress != null) {
                return StudyRecommendation(
                    course = course,
                    lesson = inProgress,
                    reason = "Pick up where you left off",
                )
            }
        }
        // 2. Next uncompleted lesson in the least-recently-completed track or first incomplete course
        for (course in courses) {
            val next = course.lessons.firstOrNull { progressMap[it.id]?.isCompleted != true }
            if (next != null) {
                return StudyRecommendation(
                    course = course,
                    lesson = next,
                    reason = "Next recommended step in ${course.track.shortLabel}",
                )
            }
        }
        // 3. All mastered: suggest reviewing the lesson with lowest accuracy
        val lowest = allLessons().minByOrNull { progressMap[it.id]?.bestScorePercent ?: 100 } ?: return null
        val c = courseById(lowest.courseId) ?: return null
        return StudyRecommendation(
            course = c,
            lesson = lowest,
            reason = "Review to push accuracy to 100%",
        )
    }
}
