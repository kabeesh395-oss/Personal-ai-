package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AgentId
import com.example.data.AgentWorkspaceContext
import com.example.data.ChatMessage
import com.example.data.DailyAssistantEngine
import com.example.data.DefaultAgentMemoryPermissions
import com.example.data.MemoryCategory
import com.example.data.MemoryConfidence
import com.example.data.MemoryContextRetriever
import com.example.data.MemoryExporter
import com.example.data.MemorySecretGuard
import com.example.data.MessageRole
import com.example.data.NavSection
import com.example.data.SecretScanResult
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.WorkspaceTask
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalAgentActivityEntity
import com.example.local.LocalMonitoredRepoEntity
import com.example.local.LocalPersonalMemoryEntity
import com.example.local.LocalSavedOpportunityEntity
import com.example.local.LocalStudyMistakeEntity
import com.example.local.MIGRATION_1_2
import com.example.local.MIGRATION_2_3
import com.example.local.MIGRATION_3_4
import com.example.local.MIGRATION_4_5
import com.example.local.Phase6MemoryRepository
import com.example.study.LessonProgress
import com.example.study.StudyPersonalizationEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
class Phase6MemoryTest {

    private lateinit var context: Context
    private lateinit var dbName: String
    private lateinit var db: KabeeshLocalDatabase
    private lateinit var repo: Phase6MemoryRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbName = "test_phase6_${System.nanoTime()}.db"
        db = openDb(dbName)
        repo = Phase6MemoryRepository(db)
    }

    @After
    fun tearDown() {
        if (db.isOpen) db.close()
        context.deleteDatabase(dbName)
    }

    private fun openDb(name: String): KabeeshLocalDatabase =
        Room.databaseBuilder(context, KabeeshLocalDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()

    @Test
    fun memoryCrud_persistsAcrossDbCloseAndReopen() = runBlocking {
        val id1 = repo.saveMemory(
            category = MemoryCategory.LEARNING_GOALS,
            title = "Master Kotlin Coroutines",
            content = "Finish structured concurrency lessons before internship season.",
            confidence = MemoryConfidence.CONFIRMED,
            tagsCsv = "kotlin,async",
            pinned = false,
        ).getOrThrow()

        val id2 = repo.saveMemory(
            category = MemoryCategory.TECHNICAL_SKILLS,
            title = "Jetpack Compose UI",
            content = "Comfortable with Material 3 layouts and ViewModel StateFlow.",
            confidence = MemoryConfidence.ASSUMPTION,
            tagsCsv = "android,compose",
            pinned = false,
        ).getOrThrow()

        // Search finds matching record
        val searchHits = repo.searchMemories("coroutines")
        assertEquals(1, searchHits.size)
        assertEquals(id1, searchHits.first().id)

        // Edit and pin
        repo.saveMemory(
            id = id1,
            category = MemoryCategory.LEARNING_GOALS,
            title = "Master Kotlin Flow & Coroutines",
            content = "Complete StateFlow and cancellation handling exercises.",
            confidence = MemoryConfidence.CONFIRMED,
            tagsCsv = "kotlin,flow",
            pinned = true,
        ).getOrThrow()

        // Simulate app restart by closing and reopening the SQLite file
        db.close()
        db = openDb(dbName)
        repo = Phase6MemoryRepository(db)

        val persisted = repo.getAllMemories()
        assertEquals(2, persisted.size)
        // Pinned record appears first
        assertEquals(id1, persisted.first().id)
        assertTrue(persisted.first().pinned)
        assertEquals("Master Kotlin Flow & Coroutines", persisted.first().title)
        assertEquals(MemoryConfidence.ASSUMPTION.name, persisted.first { it.id == id2 }.confidence)

        // Toggle pin off, delete individual, then clear all
        repo.toggleMemoryPinned(id1).getOrThrow()
        assertFalse(repo.getAllMemories().first { it.id == id1 }.pinned)

        repo.deleteMemory(id1).getOrThrow()
        assertEquals(1, repo.getAllMemories().size)

        repo.clearAllMemories().getOrThrow()
        assertTrue(repo.getAllMemories().isEmpty())
    }

    @Test
    fun secretGuard_blocksCredentialsOnCreateAndEdit_allowsNormalNotes() = runBlocking {
        val secretSamples = listOf(
            "API key" to "AIzaSyD1234567890abcdefghijklmnopqr",
            "OpenAI key" to "sk-1234567890abcdefGHIJKLMN",
            "GitHub token" to "ghp_1234567890abcdefghijklmnop",
            "GitHub PAT" to "github_pat_1234567890abcdefghijklmno",
            "GitLab token" to "glpat-1234567890abcdef",
            "Bot token" to "xoxb-123456789012-123456789012-abcdef",
            "JWT" to "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c",
            "Private key" to "-----BEGIN RSA PRIVATE KEY-----\nMIIEowIBAAKCAQEA",
            "Password assignment" to "password=superSecretValue123",
            "Token assignment" to "access_token: abc123xyz",
        )

        for ((label, secret) in secretSamples) {
            val scan = MemorySecretGuard.scan(label, secret)
            assertTrue("Expected $label to be blocked", scan is SecretScanResult.Blocked)
            val saveResult = repo.saveMemory(
                category = MemoryCategory.PREFERENCES,
                title = label,
                content = secret,
            )
            assertTrue("Expected saveMemory to reject $label", saveResult.isFailure)
            assertTrue(saveResult.exceptionOrNull() is SecurityException)
        }

        // Safe memory succeeds
        val safeId = repo.saveMemory(
            category = MemoryCategory.ACTIVE_PROJECTS,
            title = "Kabeesh AI Workspace",
            content = "Uses Kotlin, Jetpack Compose, and Room v4 local storage for privacy.",
            tagsCsv = "android,room",
        ).getOrThrow()

        // Editing a safe memory to inject a secret is also blocked and leaves original intact
        val editResult = repo.saveMemory(
            id = safeId,
            category = MemoryCategory.ACTIVE_PROJECTS,
            title = "Kabeesh AI Workspace",
            content = "api_key=AIzaSyD9876543210abcdefghijklmnopqr",
        )
        assertTrue(editResult.isFailure)
        val preserved = repo.getAllMemories().single()
        assertFalse(preserved.content.contains("AIza"))
        assertTrue(preserved.content.contains("Room v4"))
    }

    @Test
    fun agentPermissions_enforceLeastPrivilegeConfirmedLabelsAndMasterToggle() = runBlocking {
        repo.ensureDefaultPermissions()

        val memories = listOf(
            LocalPersonalMemoryEntity(
                id = "m1",
                category = MemoryCategory.LEARNING_GOALS.name,
                title = "Target Bayes Theorem",
                content = "Understand conditional probability intuitively.",
                confidence = MemoryConfidence.CONFIRMED.name,
            ),
            LocalPersonalMemoryEntity(
                id = "m2",
                category = MemoryCategory.STUDY_PROGRESS.name,
                title = "Linear Algebra Done",
                content = "Completed dot products lesson with 90%.",
                confidence = MemoryConfidence.CONFIRMED.name,
            ),
            LocalPersonalMemoryEntity(
                id = "m3",
                category = MemoryCategory.ACTIVE_PROJECTS.name,
                title = "Portfolio App",
                content = "Building Kabeesh AI Android workspace.",
                confidence = MemoryConfidence.ASSUMPTION.name,
            ),
        )
        val chats = listOf(
            ChatMessage(
                id = "c1",
                agentId = AgentId.STUDY.name,
                role = MessageRole.USER.name,
                content = "Explain bayes probability matrices and dot products carefully.",
            )
        )
        val mistakes = listOf(
            LocalStudyMistakeEntity(
                id = "math_l3_bayes__s1",
                lessonId = "math_l3_bayes",
                courseId = "course_math",
                trackName = "Mathematics",
                stepId = "s1",
                stepTitle = "Posterior Probability Ratio",
                wrongExplanation = "Remember to normalize by total evidence P(E).",
                mistakeCount = 2,
                resolved = false,
            )
        )
        val repos = listOf(
            LocalMonitoredRepoEntity(
                repoFullName = "kabeesh/kabeesh-ai",
                owner = "kabeesh",
                name = "kabeesh-ai",
                language = "Kotlin",
                description = "Personal AI workspace",
                htmlUrl = "https://github.com/kabeesh/kabeesh-ai",
                openIssuesCount = 2,
                openPrsCount = 1,
            )
        )

        // GITHUB defaults: can read ACTIVE_PROJECTS + repos, CANNOT read STUDY_PROGRESS, chat, or weak topics
        val ghPerm = repo.getPermissionForAgent(AgentId.GITHUB)
        val ghBundle = MemoryContextRetriever.retrieve(
            agent = AgentId.GITHUB,
            query = "bayes probability matrices portfolio",
            memoryEnabled = true,
            permission = ghPerm,
            allMemories = memories,
            allChatMessages = chats,
            allTasks = emptyList(),
            unresolvedMistakes = mistakes,
            monitoredRepos = repos,
        )
        assertTrue(ghBundle.memories.any { it.id == "m3" })
        assertTrue(ghBundle.memories.none { it.id == "m1" || it.id == "m2" })
        assertTrue(ghBundle.pastSnippets.isEmpty())
        assertTrue(ghBundle.weakTopics.isEmpty())
        assertEquals(1, ghBundle.selectedProjects.size)
        assertTrue(ghBundle.formattedPromptBlock.contains("[ASSUMPTION]"))

        // STUDY defaults: can read LEARNING_GOALS, STUDY_PROGRESS, chat, weakTopics; CANNOT read projects
        val studyPerm = repo.getPermissionForAgent(AgentId.STUDY)
        val studyBundle = MemoryContextRetriever.retrieve(
            agent = AgentId.STUDY,
            query = "bayes probability matrices portfolio",
            memoryEnabled = true,
            permission = studyPerm,
            allMemories = memories,
            allChatMessages = chats,
            allTasks = emptyList(),
            unresolvedMistakes = mistakes,
            monitoredRepos = repos,
        )
        assertTrue(studyBundle.memories.any { it.id == "m1" })
        assertTrue(studyBundle.memories.any { it.id == "m2" })
        assertTrue(studyBundle.memories.none { it.id == "m3" })
        assertEquals(1, studyBundle.pastSnippets.size)
        assertEquals(1, studyBundle.weakTopics.size)
        assertTrue(studyBundle.selectedProjects.isEmpty())
        assertTrue(studyBundle.formattedPromptBlock.contains("[CONFIRMED]"))

        // Master disable toggle blocks all memory leakage
        val disabledBundle = MemoryContextRetriever.retrieve(
            agent = AgentId.MANAGER,
            query = "bayes portfolio",
            memoryEnabled = false,
            permission = DefaultAgentMemoryPermissions.defaultFor(AgentId.MANAGER),
            allMemories = memories,
            allChatMessages = chats,
            allTasks = emptyList(),
            unresolvedMistakes = mistakes,
            monitoredRepos = repos,
        )
        assertTrue(disabledBundle.memories.isEmpty())
        assertTrue(disabledBundle.pastSnippets.isEmpty())
        assertTrue(disabledBundle.weakTopics.isEmpty())
        assertTrue(disabledBundle.selectedProjects.isEmpty())
        assertTrue(disabledBundle.formattedPromptBlock.contains("disabled", ignoreCase = true))

        // Revoking GITHUB permission persists and blocks reads
        repo.updateAgentPermission(
            agent = AgentId.GITHUB,
            canReadMemory = false,
            allowedCategories = emptySet(),
            canReadChatHistory = false,
            canReadStudyWeakness = false,
            canReadProjects = false,
        ).getOrThrow()
        val revokedBundle = MemoryContextRetriever.retrieve(
            agent = AgentId.GITHUB,
            query = "portfolio",
            memoryEnabled = true,
            permission = repo.getPermissionForAgent(AgentId.GITHUB),
            allMemories = memories,
            allChatMessages = chats,
            allTasks = emptyList(),
            unresolvedMistakes = mistakes,
            monitoredRepos = repos,
        )
        assertTrue(revokedBundle.memories.isEmpty())
        assertTrue(revokedBundle.selectedProjects.isEmpty())
    }

    @Test
    fun studyPersonalization_tracksMistakesAdaptsDifficultyAndAutoResolvesOnMastery() = runBlocking {
        // Record the same mistake twice -> mistakeCount increments to 2
        repo.recordStudyMistake(
            lessonId = "math_l3_probability",
            courseId = "course_math",
            trackName = "Mathematics",
            stepId = "bayes_step_1",
            stepTitle = "False Positive Rate",
            wrongExplanation = "Compare true positives against all positive predictions.",
        ).getOrThrow()
        repo.recordStudyMistake(
            lessonId = "math_l3_probability",
            courseId = "course_math",
            trackName = "Mathematics",
            stepId = "bayes_step_1",
            stepTitle = "False Positive Rate",
            wrongExplanation = "Compare true positives against all positive predictions.",
        ).getOrThrow()

        val unresolved = repo.getUnresolvedMistakes()
        assertEquals(1, unresolved.size)
        assertEquals(2, unresolved.first().mistakeCount)

        val progress = mapOf(
            "math_l1_linear" to LessonProgress("math_l1_linear", "course_math", 3, 3, true, 90),
            "math_l2_vectors" to LessonProgress("math_l2_vectors", "course_math", 3, 3, true, 92),
        )
        val weakPlan = StudyPersonalizationEngine.buildPlan(progress, unresolved)
        val weakRec = weakPlan.nextRecommendation!!
        assertEquals("math_l3_probability", weakRec.lesson.id)
        assertTrue(weakRec.reason.contains("False Positive Rate"))
        assertTrue(weakPlan.revisionPrompt!!.contains("False Positive Rate"))
        val mathLevel = weakPlan.trackLevels.first { it.track.shortLabel.startsWith("Math", ignoreCase = true) }
        assertEquals("FOUNDATION", mathLevel.level)

        // Score below 80% keeps mistake unresolved
        repo.resolveLessonMistakesIfMastered("math_l3_probability", 70)
        assertEquals(1, repo.getUnresolvedMistakes().size)

        // Mastery score >= 80% resolves mistakes and lifts track to CHALLENGE
        repo.resolveLessonMistakesIfMastered("math_l3_probability", 85)
        assertTrue(repo.getUnresolvedMistakes().isEmpty())

        val masteredPlan = StudyPersonalizationEngine.buildPlan(
            progressMap = progress + ("math_l3_probability" to LessonProgress("math_l3_probability", "course_math", 3, 3, true, 85)),
            mistakes = repo.observeStudyMistakes().first(),
        )
        val upgradedMath = masteredPlan.trackLevels.first { it.track.shortLabel.startsWith("Math", ignoreCase = true) }
        assertEquals("CHALLENGE", upgradedMath.level)
    }

    @Test
    fun dailyAssistant_deduplicatesItemsAndStaysHonestWhenEmpty() {
        val emptyPlan = StudyPersonalizationEngine.buildPlan(emptyMap(), emptyList())
        val emptyBrief = DailyAssistantEngine.buildDailyBrief(
            tasks = emptyList(),
            opportunities = emptyList(),
            studyPlan = emptyPlan,
            monitoredRepos = emptyList(),
            activityLog = emptyList(),
            memories = emptyList(),
            todayDate = "2026-12-20",
        )
        assertTrue(emptyBrief.todayTasks.isEmpty())
        assertTrue(emptyBrief.pendingDeadlines.isEmpty())
        assertTrue(emptyBrief.savedOpportunities.isEmpty())
        assertTrue(emptyBrief.projectUpdates.isEmpty())
        assertTrue(emptyBrief.importantReminders.isEmpty())

        val duplicateTasks = listOf(
            WorkspaceTask(
                id = "t1",
                title = "Solve 2 DSA problems",
                category = TaskCategory.PERMANENT.name,
                recurrence = TaskRecurrence.DAILY.name,
                priority = TaskPriority.HIGH.name,
            ),
            WorkspaceTask(
                id = "t2",
                title = "solve 2 dsa problems",
                category = TaskCategory.PERMANENT.name,
                recurrence = TaskRecurrence.DAILY.name,
                priority = TaskPriority.MEDIUM.name,
            ),
        )
        val oppDueSoon = LocalSavedOpportunityEntity(
            id = "o1",
            platform = "UNSTOP",
            title = "AI Builders Hack",
            organizer = "Unstop",
            kind = "Hackathon",
            deadline = "2026-12-25",
            eligibility = "Students",
            url = "https://unstop.com/example",
            notes = "",
            category = "Hackathons",
            trackerStatus = "SAVED",
        )
        val pendingActivity = LocalAgentActivityEntity(
            id = "a1",
            agentId = AgentId.GITHUB.name,
            triggerType = "MANUAL",
            dedupeKey = "gh_pr_draft",
            title = "Draft PR description",
            status = "COMPLETED",
            summary = "Ready for review",
            requiresApproval = true,
            approvalStatus = "PENDING_APPROVAL",
            createdAtMs = 1000L,
        )
        val pinnedMemory = LocalPersonalMemoryEntity(
            id = "pm1",
            category = MemoryCategory.DECISIONS.name,
            title = "Keep memories local-only",
            content = "Do not auto-upload personal memories to Firestore.",
            pinned = true,
        )

        val brief = DailyAssistantEngine.buildDailyBrief(
            tasks = duplicateTasks,
            opportunities = listOf(oppDueSoon),
            studyPlan = emptyPlan,
            monitoredRepos = emptyList(),
            activityLog = listOf(pendingActivity),
            memories = listOf(pinnedMemory),
            todayDate = "2026-12-20",
        )
        // Duplicate task title appears only once
        assertEquals(1, brief.todayTasks.size)
        // Opportunity already shown under pendingDeadlines is NOT repeated in savedOpportunities
        assertEquals(1, brief.pendingDeadlines.size)
        assertTrue(brief.savedOpportunities.isEmpty())
        // Both pending approval and pinned memory appear in importantReminders
        assertEquals(2, brief.importantReminders.size)
        assertTrue(brief.importantReminders.any { it.badge == "APPROVAL" })
        assertTrue(brief.importantReminders.any { it.badge == "PINNED" })
    }

    @Test
    fun memoryExporter_outputsValidSecretFreeJson() = runBlocking {
        repo.saveMemory(
            category = MemoryCategory.CAREER_GOALS,
            title = "AI Engineer Internship",
            content = "Apply to open-source and Android AI internships in 2027.",
        ).getOrThrow()
        repo.recordStudyMistake(
            lessonId = "py_l1_loops",
            courseId = "course_python",
            trackName = "Python",
            stepId = "s1",
            stepTitle = "Loop Range Stop",
            wrongExplanation = "range(n) stops at n - 1.",
        ).getOrThrow()

        val jsonText = repo.exportAllAsJson().getOrThrow()
        val parsed = JSONObject(jsonText)
        assertEquals(4, parsed.getInt("schemaVersion"))
        assertEquals(1, parsed.getJSONArray("memories").length())
        assertEquals(AgentId.entries.size, parsed.getJSONArray("agentMemoryPermissions").length())
        assertEquals(1, parsed.getJSONArray("studyWeakTopics").length())
        assertTrue(parsed.getString("note").contains("Zero passwords", ignoreCase = true))

        val direct = MemoryExporter.toJson(emptyList(), emptyList(), emptyList(), "2026-12-20")
        assertEquals(0, JSONObject(direct).getJSONArray("memories").length())
    }

    @Test
    fun cloudAndLocalContextContract_staysConsistent() {
        val bundle = MemoryContextRetriever.retrieve(
            agent = AgentId.CAREER,
            query = "internship android",
            memoryEnabled = true,
            permission = DefaultAgentMemoryPermissions.defaultFor(AgentId.CAREER),
            allMemories = listOf(
                LocalPersonalMemoryEntity(
                    id = "cm1",
                    category = MemoryCategory.CAREER_GOALS.name,
                    title = "Android AI Internship",
                    content = "Target Kotlin and on-device ML roles.",
                    confidence = MemoryConfidence.CONFIRMED.name,
                )
            ),
            allChatMessages = emptyList(),
            allTasks = emptyList(),
            unresolvedMistakes = emptyList(),
            monitoredRepos = emptyList(),
        )
        val cloudCtx = AgentWorkspaceContext(
            permanentTasks = emptyList(),
            monthlyTasks = emptyList(),
            milestones = emptyList(),
            integrations = emptyList(),
            activeMonthKey = "2026-12",
            personalizedMemoryContext = bundle.formattedPromptBlock,
        )
        assertEquals(bundle.formattedPromptBlock, cloudCtx.personalizedMemoryContext)
        assertTrue(cloudCtx.personalizedMemoryContext.contains("[CONFIRMED]"))
        assertTrue(cloudCtx.personalizedMemoryContext.contains("Android AI Internship"))
    }

    @Test
    fun migration3To4_preservesExistingV3RowsAndCreatesPhase6Tables() = runBlocking {
        val migDbName = "test_mig34_${System.nanoTime()}.db"
        try {
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(migDbName)
                    .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_tasks (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, description TEXT, category TEXT NOT NULL, recurrence TEXT NOT NULL, customDays TEXT, priority TEXT NOT NULL, completed INTEGER NOT NULL, paused INTEGER NOT NULL, archived INTEGER NOT NULL, monthKey TEXT NOT NULL, deadline TEXT, streakCount INTEGER NOT NULL, bestStreak INTEGER NOT NULL, lastCompletedDate TEXT, assignedAgent TEXT NOT NULL, createdAtMs INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("INSERT INTO local_tasks VALUES ('t3', 'Keep v3 task', NULL, 'PERMANENT', 'DAILY', NULL, 'HIGH', 0, 0, 0, '', NULL, 4, 6, '2026-12-19', 'DAILY_TASK', 1000, 1000)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_milestones (id TEXT NOT NULL PRIMARY KEY, projectId TEXT NOT NULL, phaseNumber INTEGER NOT NULL, title TEXT NOT NULL, summary TEXT NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL, deliverablesEncoded TEXT NOT NULL, completedDeliverablesEncoded TEXT NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_meta (id TEXT NOT NULL PRIMARY KEY, displayName TEXT NOT NULL, activeMonthKey TEXT NOT NULL, starterSeeded INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("INSERT INTO local_meta VALUES ('workspace_meta', 'Kabeesh', '2026-12', 1, 1000)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_lesson_progress (lessonId TEXT NOT NULL PRIMARY KEY, courseId TEXT NOT NULL, completedStepsCount INTEGER NOT NULL, totalSteps INTEGER NOT NULL, isCompleted INTEGER NOT NULL, bestScorePercent INTEGER NOT NULL, attempts INTEGER NOT NULL, xpEarned INTEGER NOT NULL, lastStudiedDate TEXT, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_study_stats (id TEXT NOT NULL PRIMARY KEY, totalXp INTEGER NOT NULL, dailyGoalLessons INTEGER NOT NULL, lessonsCompletedToday INTEGER NOT NULL, currentStreak INTEGER NOT NULL, bestStreak INTEGER NOT NULL, streakCharges INTEGER NOT NULL, lastStudyDate TEXT, githubUsername TEXT NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_chat_messages (id TEXT NOT NULL PRIMARY KEY, agentId TEXT NOT NULL, role TEXT NOT NULL, content TEXT NOT NULL, requiresApproval INTEGER NOT NULL, approvalNote TEXT, createdAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_research_briefs (id TEXT NOT NULL PRIMARY KEY, topic TEXT NOT NULL, tag TEXT NOT NULL, title TEXT NOT NULL, summary TEXT NOT NULL, keyConceptsEncoded TEXT NOT NULL, freeToolsEncoded TEXT NOT NULL, projectIdeasEncoded TEXT NOT NULL, nextStep TEXT NOT NULL, createdAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_integrations (platform TEXT NOT NULL PRIMARY KEY, handle TEXT NOT NULL, profileUrl TEXT, connectionStatus TEXT NOT NULL, requireApproval INTEGER NOT NULL, notes TEXT NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_github_checklist (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, completed INTEGER NOT NULL, createdAtMs INTEGER NOT NULL)")
                            // Apply the real v2 -> v3 migration so this fixture is a genuine schema v3 database
                            MIGRATION_2_3.migrate(db)
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                    })
                    .build()
            )
            helper.writableDatabase.close()

            val migratedDb = Room.databaseBuilder(context, KabeeshLocalDatabase::class.java, migDbName)
                .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
                .allowMainThreadQueries()
                .build()

            val tasks = migratedDb.taskDao().observeAllTasks().first()
            assertEquals(1, tasks.size)
            assertEquals("Keep v3 task", tasks.first().title)

            val migratedRepo = Phase6MemoryRepository(migratedDb)
            migratedRepo.ensureDefaultPermissions()
            val savedId = migratedRepo.saveMemory(
                category = MemoryCategory.PREFERENCES,
                title = "Post-migration note",
                content = "Phase 6 table created cleanly.",
            ).getOrThrow()
            assertEquals(savedId, migratedRepo.getAllMemories().single().id)
            assertEquals(AgentId.entries.size, migratedDb.agentMemoryPermissionDao().getAll().size)
            migratedDb.close()
        } finally {
            context.deleteDatabase(migDbName)
        }
    }
}
