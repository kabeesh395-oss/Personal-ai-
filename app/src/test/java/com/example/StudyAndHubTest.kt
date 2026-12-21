package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AgentId
import com.example.data.GeneratedResearchBrief
import com.example.data.GitHubPublicRepository
import com.example.data.IntegrationStatus
import com.example.data.MessageRole
import com.example.data.NavSection
import com.example.data.PlatformId
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalWorkspaceRepository
import com.example.local.MIGRATION_1_2
import com.example.local.MIGRATION_2_3
import com.example.local.MIGRATION_3_4
import com.example.local.MIGRATION_4_5
import com.example.study.LessonProgress
import com.example.study.StepKind
import com.example.study.StudyCatalog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudyAndHubTest {

    private lateinit var context: Context
    private lateinit var dbName: String
    private lateinit var db: KabeeshLocalDatabase
    private lateinit var repo: LocalWorkspaceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbName = "test_study_hub_${System.nanoTime()}.db"
        db = Room.databaseBuilder(
            context,
            KabeeshLocalDatabase::class.java,
            dbName,
        ).allowMainThreadQueries().build()
        repo = LocalWorkspaceRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun navigationContainsAllElevenRequiredSections() {
        assertEquals(11, NavSection.entries.size)
        val expected = setOf(
            NavSection.DASHBOARD,
            NavSection.STUDY,
            NavSection.AGENTS,
            NavSection.TASKS,
            NavSection.GITHUB,
            NavSection.INTEGRATIONS,
            NavSection.CHAT,
            NavSection.RESEARCH,
            NavSection.MEMORY,
            NavSection.ANALYTICS,
            NavSection.SETTINGS,
        )
        assertEquals(expected, NavSection.entries.toSet())
    }

    @Test
    fun studyCatalog_hasValidCurriculumStructure() {
        assertEquals(6, StudyCatalog.courses.size)
        val allLessons = StudyCatalog.allLessons()
        assertEquals(18, allLessons.size)
        assertEquals(allLessons.size, allLessons.map { it.id }.toSet().size)

        val seenStepIds = mutableSetOf<String>()
        for (course in StudyCatalog.courses) {
            assertEquals(3, course.lessons.size)
            for (lesson in course.lessons) {
                assertEquals(course.id, lesson.courseId)
                assertTrue("Lesson ${lesson.id} should have >= 2 steps", lesson.steps.size >= 2)
                for (step in lesson.steps) {
                    assertTrue("Duplicate step id ${step.id}", seenStepIds.add(step.id))
                    when (step.kind) {
                        StepKind.MULTIPLE_CHOICE -> {
                            assertTrue("Options missing on ${step.id}", step.options.size >= 2)
                            assertTrue(
                                "correctOptionIndex out of bounds on ${step.id}",
                                step.correctOptionIndex in step.options.indices,
                            )
                        }
                        StepKind.NUMERIC_SLIDER -> {
                            assertTrue("numericMax <= numericMin on ${step.id}", step.numericMax > step.numericMin)
                            assertTrue(
                                "numericTarget out of bounds on ${step.id}",
                                step.numericTarget in step.numericMin..step.numericMax,
                            )
                        }
                        StepKind.ORDER_STEPS -> {
                            assertTrue("orderItems missing on ${step.id}", step.orderItems.size >= 2)
                            assertEquals(
                                "correctOrder must be valid permutation on ${step.id}",
                                step.orderItems.indices.toSet(),
                                step.correctOrder.toSet(),
                            )
                            assertEquals(step.orderItems.size, step.correctOrder.size)
                        }
                        StepKind.CONCEPT_VISUAL -> {
                            assertNotNull("Visual concept step ${step.id} should have diagramType", step.diagramType)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun studyCatalog_recommendationsFollowProgressCorrectly() {
        val allLessons = StudyCatalog.allLessons()
        val firstRec = StudyCatalog.recommendedNextLesson(emptyMap())
        assertNotNull(firstRec)
        assertEquals(allLessons.first().id, firstRec!!.lesson.id)

        // In-progress lesson should be prioritized over unstarted earlier lessons
        val targetLesson = allLessons[4]
        val partialProgress = mapOf(
            targetLesson.id to LessonProgress(
                lessonId = targetLesson.id,
                courseId = targetLesson.courseId,
                completedStepsCount = 1,
                totalSteps = targetLesson.steps.size,
                isCompleted = false,
            ),
        )
        val inProgRec = StudyCatalog.recommendedNextLesson(partialProgress)
        assertEquals(targetLesson.id, inProgRec!!.lesson.id)
        assertEquals("Pick up where you left off", inProgRec.reason)

        // Completing the first lesson skips it
        val doneFirst = mapOf(
            allLessons.first().id to LessonProgress(
                lessonId = allLessons.first().id,
                courseId = allLessons.first().courseId,
                completedStepsCount = allLessons.first().steps.size,
                totalSteps = allLessons.first().steps.size,
                isCompleted = true,
                bestScorePercent = 90,
            ),
        )
        assertEquals(allLessons[1].id, StudyCatalog.recommendedNextLesson(doneFirst)!!.lesson.id)

        // When all 18 are complete, recommends lowest accuracy lesson for review
        val lowestId = allLessons[7].id
        val allDone = allLessons.associate { lesson ->
            lesson.id to LessonProgress(
                lessonId = lesson.id,
                courseId = lesson.courseId,
                completedStepsCount = lesson.steps.size,
                totalSteps = lesson.steps.size,
                isCompleted = true,
                bestScorePercent = if (lesson.id == lowestId) 60 else 95,
            )
        }
        val reviewRec = StudyCatalog.recommendedNextLesson(allDone)
        assertEquals(lowestId, reviewRec!!.lesson.id)
        assertTrue(reviewRec.reason.contains("Review", ignoreCase = true))
    }

    @Test
    fun completeLesson_awardsXpTracksStreaksAndConsumesChargesHonestly() = runBlocking {
        repo.ensureInitialized().getOrThrow()

        // Day 1: First completion awards full XP, starts streak = 1, keeps 1 starting charge
        val firstXp = repo.completeLesson("math_l1_linear", "course_math", 3, 80, 60, todayOverride = "2026-03-07").getOrThrow()
        assertEquals(60, firstXp)
        var stats = db.studyDao().getStats()!!
        assertEquals(60, stats.totalXp)
        assertEquals(1, stats.currentStreak)
        assertEquals(1, stats.bestStreak)
        assertEquals(1, stats.streakCharges)
        assertEquals(1, stats.lessonsCompletedToday)

        // Same-day repeat awards reduced review XP and increments today's count, not streak
        val reviewXp = repo.completeLesson("math_l1_linear", "course_math", 3, 100, 60, todayOverride = "2026-03-07").getOrThrow()
        assertEquals(15, reviewXp)
        val prog = db.studyDao().getLessonProgress("math_l1_linear")!!
        assertEquals(100, prog.bestScorePercent)
        assertEquals(2, prog.attempts)
        stats = db.studyDao().getStats()!!
        assertEquals(75, stats.totalXp)
        assertEquals(1, stats.currentStreak)
        assertEquals(2, stats.lessonsCompletedToday)

        // Consecutive day across DST boundary (2026-03-08) -> streak 2
        repo.completeLesson("math_l2_vectors", "course_math", 3, 90, 50, todayOverride = "2026-03-08").getOrThrow()
        // Consecutive day after DST boundary (2026-03-09) -> streak 3
        repo.completeLesson("math_l3_bayes", "course_math", 3, 90, 50, todayOverride = "2026-03-09").getOrThrow()
        stats = db.studyDao().getStats()!!
        assertEquals(3, stats.currentStreak)
        assertEquals(1, stats.streakCharges)

        // 2-day gap (skip 2026-03-10, study 2026-03-11) -> consumes 1 streak charge, keeps streak climbing
        repo.completeLesson("py_l1_loops", "course_python", 3, 85, 50, todayOverride = "2026-03-11").getOrThrow()
        stats = db.studyDao().getStats()!!
        assertEquals(4, stats.currentStreak)
        assertEquals(0, stats.streakCharges)

        // 3-day gap (skip 2026-03-12 & 2026-03-13, study 2026-03-14) -> resets streak to 1, preserves bestStreak = 4
        repo.completeLesson("py_l2_comp", "course_python", 3, 85, 50, todayOverride = "2026-03-14").getOrThrow()
        stats = db.studyDao().getStats()!!
        assertEquals(1, stats.currentStreak)
        assertEquals(4, stats.bestStreak)
        assertEquals(0, stats.streakCharges)
    }

    @Test
    fun dailyGoal_chat_research_integrations_and_githubChecklistPersist() = runBlocking {
        repo.ensureInitialized().getOrThrow()

        // Daily study goal clamps safely
        repo.updateDailyStudyGoal(5).getOrThrow()
        assertEquals(5, repo.observeStudyStats().first().dailyGoalLessons)
        repo.updateDailyStudyGoal(99).getOrThrow()
        assertEquals(10, repo.observeStudyStats().first().dailyGoalLessons)

        // Chat history save and clear
        repo.saveChatMessage(AgentId.STUDY, MessageRole.USER, "Explain attention", false, null).getOrThrow()
        repo.saveChatMessage(AgentId.STUDY, MessageRole.AGENT, "Think of Q, K, V as lookup.", false, null).getOrThrow()
        assertEquals(2, repo.observeChatMessages().first().size)
        repo.clearChatHistory().getOrThrow()
        assertTrue(repo.observeChatMessages().first().isEmpty())

        // Research briefs CRUD
        val brief = GeneratedResearchBrief(
            title = "Local RAG Basics",
            summary = "Retrieve relevant notes before prompting.",
            keyConcepts = listOf("Chunking", "Embeddings"),
            freeTools = listOf("SQLite", "Ollama"),
            projectIdeas = listOf("Build a local notes search app"),
            nextStep = "Index 10 markdown notes.",
        )
        repo.saveResearchBrief("Local RAG", "AI Trends", brief).getOrThrow()
        val briefs = repo.observeResearchBriefs().first()
        assertEquals(1, briefs.size)
        assertEquals("Local RAG Basics", briefs.first().title)
        repo.deleteResearchBrief(briefs.first().id).getOrThrow()
        assertTrue(repo.observeResearchBriefs().first().isEmpty())

        // Career integration save syncs GitHub username to stats
        repo.saveIntegrationConfig(
            platform = PlatformId.GITHUB,
            handle = "@octocat",
            profileUrl = "https://github.com/octocat",
            requireApproval = true,
            notes = "Portfolio repos",
        ).getOrThrow()
        val ghIntegration = repo.observeIntegrations().first().first { it.platformEnum == PlatformId.GITHUB }
        assertEquals(IntegrationStatus.PROFILE_LINKED_ONLY, ghIntegration.statusEnum)
        assertEquals("octocat", repo.observeGithubUsername().first())

        // GitHub checklist defaults seeded + add/toggle/delete
        val initialChecklist = repo.observeGitHubChecklist().first()
        assertEquals(5, initialChecklist.size)
        repo.addGitHubChecklistItem("Verify CI release workflow").getOrThrow()
        val added = repo.observeGitHubChecklist().first().first { it.title == "Verify CI release workflow" }
        assertFalse(added.completed)
        repo.toggleGitHubChecklistItem(added.id, true).getOrThrow()
        assertTrue(repo.observeGitHubChecklist().first().first { it.id == added.id }.completed)
        repo.deleteGitHubChecklistItem(added.id).getOrThrow()
        assertEquals(5, repo.observeGitHubChecklist().first().size)
    }

    @Test
    fun githubPublicRepository_rejectsInvalidUsernamesWithoutNetwork() = runBlocking {
        val gh = GitHubPublicRepository()
        assertTrue(gh.fetchPublicSnapshot("   ").isFailure)
        assertTrue(gh.fetchPublicSnapshot("bad user/name!").isFailure)
    }

    @Test
    fun migration1To2_preservesExistingTasksAndCreatesNewTables() = runBlocking {
        val migDbName = "test_mig_${System.nanoTime()}.db"
        try {
            // Create a genuine schema v1 database directly via SQLiteOpenHelper
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(migDbName)
                    .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS local_tasks (
                                    id TEXT NOT NULL PRIMARY KEY,
                                    title TEXT NOT NULL,
                                    description TEXT,
                                    category TEXT NOT NULL,
                                    recurrence TEXT NOT NULL,
                                    customDays TEXT,
                                    priority TEXT NOT NULL,
                                    completed INTEGER NOT NULL,
                                    paused INTEGER NOT NULL,
                                    archived INTEGER NOT NULL,
                                    monthKey TEXT NOT NULL,
                                    deadline TEXT,
                                    streakCount INTEGER NOT NULL,
                                    bestStreak INTEGER NOT NULL,
                                    lastCompletedDate TEXT,
                                    assignedAgent TEXT NOT NULL,
                                    createdAtMs INTEGER NOT NULL,
                                    updatedAtMs INTEGER NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                INSERT INTO local_tasks VALUES (
                                    't1', 'Existing v1 task', NULL, 'PERMANENT', 'DAILY', NULL, 'HIGH',
                                    0, 0, 0, '', NULL, 3, 5, '2026-12-01', 'DAILY_TASK', 1000, 1000
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS local_milestones (
                                    id TEXT NOT NULL PRIMARY KEY,
                                    projectId TEXT NOT NULL,
                                    phaseNumber INTEGER NOT NULL,
                                    title TEXT NOT NULL,
                                    summary TEXT NOT NULL,
                                    status TEXT NOT NULL,
                                    notes TEXT NOT NULL,
                                    deliverablesEncoded TEXT NOT NULL,
                                    completedDeliverablesEncoded TEXT NOT NULL,
                                    updatedAtMs INTEGER NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS local_meta (
                                    id TEXT NOT NULL PRIMARY KEY,
                                    displayName TEXT NOT NULL,
                                    activeMonthKey TEXT NOT NULL,
                                    starterSeeded INTEGER NOT NULL,
                                    updatedAtMs INTEGER NOT NULL
                                )
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                    })
                    .build()
            )
            helper.writableDatabase.close()

            val migratedDb = Room.databaseBuilder(
                context,
                KabeeshLocalDatabase::class.java,
                migDbName,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .allowMainThreadQueries()
                .build()

            val migratedRepo = LocalWorkspaceRepository(migratedDb)
            val tasks = migratedRepo.observeTasks().first()
            assertEquals(1, tasks.size)
            assertEquals("Existing v1 task", tasks.first().title)
            assertEquals(3L, tasks.first().streakCount)

            // Verify new v2 tables accept writes cleanly
            migratedRepo.ensureInitialized().getOrThrow()
            migratedRepo.completeLesson("math_l1_linear", "course_math", 3, 100, 50, todayOverride = "2026-12-02").getOrThrow()
            assertEquals(50, migratedDb.studyDao().getStats()!!.totalXp)
            migratedDb.close()
        } finally {
            context.deleteDatabase(migDbName)
        }
    }
}
