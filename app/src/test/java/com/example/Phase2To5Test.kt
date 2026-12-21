package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AgentId
import com.example.data.AiModelProfile
import com.example.data.DevToArticle
import com.example.data.EligibilityMatcher
import com.example.data.GitHubPublicRepo
import com.example.data.IntegrationStatus
import com.example.data.MessageRole
import com.example.data.MultiAgentOrchestrator
import com.example.data.OfficialStudentPrograms
import com.example.data.PlatformId
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.previousMonthKey
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalEligibilityProfileEntity
import com.example.local.LocalSavedOpportunityEntity
import com.example.local.LocalWorkspaceRepository
import com.example.local.MIGRATION_2_3
import com.example.local.MIGRATION_3_4
import com.example.local.MIGRATION_4_5
import com.example.local.Phase2And3Repository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2To5Test {

    private lateinit var context: Context
    private lateinit var dbName: String
    private lateinit var db: KabeeshLocalDatabase
    private lateinit var workspaceRepo: LocalWorkspaceRepository
    private lateinit var hubRepo: Phase2And3Repository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbName = "kabeesh_p2_5_${System.nanoTime()}.db"
        db = Room.databaseBuilder(context, KabeeshLocalDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        workspaceRepo = LocalWorkspaceRepository(db)
        hubRepo = Phase2And3Repository(db)
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `task history logs complete pause and archive rollover and previousMonthKey handles year boundary`() = runBlocking {
        assertEquals("2025-12", previousMonthKey("2026-01"))
        assertEquals("2026-10", previousMonthKey("2026-11"))

        workspaceRepo.ensureInitialized().getOrThrow()
        workspaceRepo.createTask(
            title = "Daily DSA practice",
            description = "2 problems",
            category = TaskCategory.PERMANENT,
            recurrence = TaskRecurrence.DAILY,
            customDays = null,
            priority = TaskPriority.HIGH,
            monthKey = "2026-12",
            deadline = null,
            assignedAgent = AgentId.STUDY,
        ).getOrThrow()
        workspaceRepo.createTask(
            title = "Submit hackathon prototype",
            description = null,
            category = TaskCategory.MONTHLY,
            recurrence = TaskRecurrence.NONE,
            customDays = null,
            priority = TaskPriority.HIGH,
            monthKey = "2026-12",
            deadline = "2026-12-28",
            assignedAgent = AgentId.CAREER,
        ).getOrThrow()

        val tasks = workspaceRepo.observeTasks().first()
        val permTask = tasks.first { it.categoryEnum == TaskCategory.PERMANENT }
        workspaceRepo.toggleTaskCompleted(permTask).getOrThrow()
        workspaceRepo.toggleTaskPaused(permTask.copy(completed = true)).getOrThrow()
        workspaceRepo.archiveMonthAndRollOver("2027-01", createStarterTasks = false).getOrThrow()

        val history = hubRepo.observeTaskHistory().first()
        val actions = history.map { it.action }
        assertTrue("Expected COMPLETED action in $actions", actions.contains("COMPLETED"))
        assertTrue("Expected PAUSED action in $actions", actions.contains("PAUSED"))
        assertTrue("Expected ARCHIVED action in $actions", actions.contains("ARCHIVED"))
    }

    @Test
    fun `agent controls schedule duplicate guard failure logging and approval transitions`() = runBlocking {
        hubRepo.ensureDefaults()
        hubRepo.setAgentEnabled(AgentId.GITHUB, false).getOrThrow()
        hubRepo.setAgentSchedule(AgentId.CAREER, "DAILY", "08:30").getOrThrow()
        hubRepo.setAgentApprovalRequired(AgentId.CAREER, true).getOrThrow()

        val configs = hubRepo.getAllAgentConfigs().associateBy { it.agentId }
        assertEquals(false, configs[AgentId.GITHUB.name]!!.enabled)
        assertEquals("DAILY", configs[AgentId.CAREER.name]!!.scheduleMode)
        assertTrue(configs[AgentId.CAREER.name]!!.requireApproval)

        // First scheduled run succeeds and requires approval
        val run1 = hubRepo.beginAgentRun(
            agent = AgentId.CAREER,
            triggerType = "SCHEDULED",
            title = "DAILY check",
            dedupeKey = "sched_CAREER_DAILY_2026-12-20",
            skipIfDuplicate = true,
        ).getOrThrow()
        assertNotNull(run1)

        // Duplicate guard blocks second identical run
        val dupRun = hubRepo.beginAgentRun(
            agent = AgentId.CAREER,
            triggerType = "SCHEDULED",
            title = "DAILY check duplicate",
            dedupeKey = "sched_CAREER_DAILY_2026-12-20",
            skipIfDuplicate = true,
        ).getOrThrow()
        assertNull(dupRun)

        hubRepo.finishAgentRunSuccess(run1!!, AgentId.CAREER, "Draft ready", requiresApproval = true).getOrThrow()
        var log = hubRepo.observeAgentActivity().first().first { it.id == run1 }
        assertEquals("COMPLETED", log.status)
        assertEquals("PENDING_APPROVAL", log.approvalStatus)

        hubRepo.updateActivityApproval(run1, approved = false).getOrThrow()
        log = hubRepo.observeAgentActivity().first().first { it.id == run1 }
        assertEquals("REJECTED", log.approvalStatus)

        // Failure path marks status FAILED without claiming success
        val run2 = hubRepo.beginAgentRun(
            agent = AgentId.RESEARCH,
            triggerType = "MANUAL",
            title = "Manual fail check",
            dedupeKey = "manual_fail_1",
            skipIfDuplicate = false,
        ).getOrThrow()!!
        hubRepo.finishAgentRunFailure(run2, AgentId.RESEARCH, "Network timeout").getOrThrow()
        val failLog = hubRepo.observeAgentActivity().first().first { it.id == run2 }
        assertEquals("FAILED", failLog.status)
        assertEquals("Network timeout", failLog.errorMessage)
    }

    @Test
    fun `orchestrator parsePlanSafely bounds subtasks skips disabled agents and handles bad json`() {
        val orchestrator = MultiAgentOrchestrator()
        val badJson = orchestrator.parsePlanSafely("not json at all", AgentId.entries.toSet())
        assertEquals("DIRECT", badJson.mode)
        assertTrue(badJson.subtasks.isEmpty())

        val rawPlan = """
            {
              "mode": "DELEGATE",
              "executionMode": "SEQUENTIAL",
              "subtasks": [
                {"agent": "MANAGER", "instruction": "Should be ignored"},
                {"agent": "UNKNOWN_BOT", "instruction": "Should be ignored"},
                {"agent": "GITHUB", "instruction": "Disabled agent"},
                {"agent": "STUDY", "instruction": "Task 1", "dependsOnPrevious": false},
                {"agent": "DAILY_TASK", "instruction": "Task 2", "dependsOnPrevious": true},
                {"agent": "CAREER", "instruction": "Task 3", "dependsOnPrevious": true},
                {"agent": "RESEARCH", "instruction": "Task 4", "dependsOnPrevious": true},
                {"agent": "STUDY", "instruction": "Task 5 exceeds cap", "dependsOnPrevious": true}
              ]
            }
        """.trimIndent()

        val enabled = setOf(AgentId.MANAGER, AgentId.STUDY, AgentId.DAILY_TASK, AgentId.CAREER, AgentId.RESEARCH)
        val parsed = orchestrator.parsePlanSafely(rawPlan, enabled)
        assertEquals("DELEGATE", parsed.mode)
        assertEquals("SEQUENTIAL", parsed.executionMode)
        assertEquals(MultiAgentOrchestrator.MAX_SUBTASKS, parsed.subtasks.size)
        assertTrue(parsed.subtasks.none { it.agent == AgentId.GITHUB || it.agent == AgentId.MANAGER })
    }

    @Test
    fun `eligibility matcher handles dedupe utc deadlines and match statuses honestly`() {
        val keyA = EligibilityMatcher.normalizeDedupeKey("GitHub Student Pack!", "https://education.github.com/pack/")
        val keyB = EligibilityMatcher.normalizeDedupeKey("github student pack", "https://EDUCATION.GITHUB.COM/pack")
        assertEquals(keyA, keyB)

        assertEquals(0, EligibilityMatcher.daysUntilDeadline("2026-12-20", "2026-12-20"))
        assertEquals(5, EligibilityMatcher.daysUntilDeadline("2026-12-25", "2026-12-20"))
        assertEquals(-2, EligibilityMatcher.daysUntilDeadline("2026-12-18", "2026-12-20"))
        assertNull(EligibilityMatcher.daysUntilDeadline("TBD", "2026-12-20"))

        val profile = LocalEligibilityProfileEntity(
            educationLevel = "Undergraduate",
            country = "India",
            skillsCsv = "kotlin, python, ai",
            hasStudentEmail = true,
            hasGitHubProfile = true,
        )

        val eligibleOpp = LocalSavedOpportunityEntity(
            id = "o1",
            platform = "GITHUB",
            title = "AI Student GitHub Pack",
            organizer = "GitHub",
            kind = "Student Premium Offers",
            deadline = "2026-12-30",
            eligibility = "Undergrad student email and GitHub repo in India",
            url = "https://education.github.com/pack",
            notes = "kotlin python",
            checklistEncoded = "",
            completedChecklistEncoded = "",
            draftPitch = "",
            savedAtMs = 1L,
            verificationStatus = "VERIFIED_OFFICIAL",
        )
        assertEquals("ELIGIBLE", EligibilityMatcher.evaluate(eligibleOpp, profile, "2026-12-20").status)

        val expired = EligibilityMatcher.evaluate(eligibleOpp.copy(deadline = "2026-12-10"), profile, "2026-12-20")
        assertEquals("EXPIRED", expired.status)

        val missingEdu = EligibilityMatcher.evaluate(eligibleOpp, profile.copy(hasStudentEmail = false), "2026-12-20")
        assertEquals("PARTIAL_MATCH", missingEdu.status)

        val unverified = EligibilityMatcher.evaluate(
            eligibleOpp.copy(verificationStatus = "AI_DISCOVERED_UNVERIFIED"),
            profile,
            "2026-12-20",
        )
        assertEquals("CHECK_REQUIRED", unverified.status)
    }

    @Test
    fun `opportunities prevent duplicates track deadline changes and support official catalog devto and disconnect`() = runBlocking {
        // Save official program (no invented deadline)
        val ghPack = OfficialStudentPrograms.catalog.first { it.id == "official_gh_student_pack" }
        assertTrue(hubRepo.saveOfficialProgram(ghPack).getOrThrow())
        assertFalse(hubRepo.saveOfficialProgram(ghPack).getOrThrow()) // duplicate skipped

        val opp = hubRepo.observeOpportunities().first().first()
        assertEquals("VERIFIED_OFFICIAL", opp.verificationStatus)
        assertEquals("", opp.deadline)

        // Update deadline twice to test previousDeadline tracking
        hubRepo.updateOpportunityDetails(opp.id, "2027-01-10", "Checked rules").getOrThrow()
        hubRepo.updateOpportunityDetails(opp.id, "2027-01-25", "Extended").getOrThrow()
        hubRepo.updateOpportunityTrackerStatus(opp.id, "APPLIED").getOrThrow()
        val updated = hubRepo.observeOpportunities().first().first { it.id == opp.id }
        assertEquals("2027-01-25", updated.deadline)
        assertEquals("2027-01-10", updated.previousDeadline)
        assertEquals("APPLIED", updated.trackerStatus)

        // Monitored GitHub repo toggle
        val sampleRepo = GitHubPublicRepo(
            id = 101L,
            name = "kabeesh-ai",
            description = "Workspace",
            language = "Kotlin",
            stars = 10,
            forks = 2,
            openIssues = 1,
            updatedAt = "2026-12-19",
            htmlUrl = "https://github.com/kabeesh/kabeesh-ai",
            isFork = false,
        )
        assertTrue(hubRepo.toggleMonitorRepo("kabeesh", sampleRepo).getOrThrow())
        assertEquals(1, hubRepo.observeMonitoredRepos().first().size)
        assertFalse(hubRepo.toggleMonitorRepo("kabeesh", sampleRepo).getOrThrow())
        assertEquals(0, hubRepo.observeMonitoredRepos().first().size)

        // Dev.to article + draft (approval-gated)
        hubRepo.saveDevToArticle(
            DevToArticle(
                externalId = "42",
                title = "Learn Kotlin Coroutines",
                description = "Practical guide",
                author = "Ada",
                tags = listOf("kotlin"),
                url = "https://dev.to/ada/coroutines",
                readingTimeMin = 5,
                publishedAt = "2026-12-15",
                positiveReactions = 12,
            )
        ).getOrThrow()
        hubRepo.saveDevToDraft("My AI Note", listOf("ai"), "Intro content").getOrThrow()
        val articles = hubRepo.observeArticles().first()
        assertEquals(2, articles.size)
        assertTrue(articles.first { it.isDraft }.requiresApproval)

        // Integration save + disconnect
        workspaceRepo.saveIntegrationConfig(PlatformId.GITHUB, "kabeesh", "https://github.com/kabeesh", true, "notes").getOrThrow()
        workspaceRepo.disconnectIntegration(PlatformId.GITHUB).getOrThrow()
        val ghIntegration = workspaceRepo.observeIntegrations().first().firstOrNull { it.platformEnum == PlatformId.GITHUB }
        assertEquals(IntegrationStatus.NOT_CONNECTED, ghIntegration?.statusEnum ?: IntegrationStatus.NOT_CONNECTED)
    }

    @Test
    fun `chat threads memory toggle and ai model profile persist locally`() = runBlocking {
        workspaceRepo.ensureInitialized().getOrThrow()
        val threadId = workspaceRepo.createChatThread("DSA Prep", AgentId.STUDY).getOrThrow()
        workspaceRepo.renameChatThread(threadId, "DSA Binary Search").getOrThrow()
        workspaceRepo.saveChatMessage(
            agentId = AgentId.STUDY,
            role = MessageRole.USER,
            content = "Explain lower_bound",
            requiresApproval = false,
            approvalNote = null,
            threadId = threadId,
            attachmentLabel = "notes.md",
        ).getOrThrow()

        val threads = workspaceRepo.observeChatThreads().first()
        assertTrue(threads.any { it.id == threadId && it.title == "DSA Binary Search" })
        val msgs = workspaceRepo.observeChatMessages().first().filter { it.threadId == threadId }
        assertEquals(1, msgs.size)
        assertEquals("notes.md", msgs.first().attachmentLabel)

        workspaceRepo.updateMemoryEnabled(false).getOrThrow()
        workspaceRepo.updatePreferredAiModel(AiModelProfile.LOCAL_ONLY_OFF.name).getOrThrow()
        val prof = workspaceRepo.observeProfile().first()
        assertFalse(prof.memoryEnabled)
        assertEquals(AiModelProfile.LOCAL_ONLY_OFF.name, prof.preferredAiModel)

        workspaceRepo.deleteChatThread(threadId).getOrThrow()
        assertTrue(workspaceRepo.observeChatMessages().first().none { it.threadId == threadId })
    }

    @Test
    fun `migration 2 to 3 preserves existing v2 rows and creates phase 2 to 5 tables`() = runBlocking {
        val migDbName = "kabeesh_mig23_${System.nanoTime()}.db"
        try {
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(migDbName)
                    .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_tasks (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, description TEXT, category TEXT NOT NULL, recurrence TEXT NOT NULL, customDays TEXT, priority TEXT NOT NULL, completed INTEGER NOT NULL, paused INTEGER NOT NULL, archived INTEGER NOT NULL, monthKey TEXT NOT NULL, deadline TEXT, streakCount INTEGER NOT NULL, bestStreak INTEGER NOT NULL, lastCompletedDate TEXT, assignedAgent TEXT NOT NULL, createdAtMs INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_milestones (id TEXT NOT NULL PRIMARY KEY, projectId TEXT NOT NULL, phaseNumber INTEGER NOT NULL, title TEXT NOT NULL, summary TEXT NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL, deliverablesEncoded TEXT NOT NULL, completedDeliverablesEncoded TEXT NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_meta (id TEXT NOT NULL PRIMARY KEY, displayName TEXT NOT NULL, activeMonthKey TEXT NOT NULL, starterSeeded INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("INSERT INTO local_meta VALUES ('workspace_meta', 'Kabeesh', '2026-12', 1, 1000)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_lesson_progress (lessonId TEXT NOT NULL PRIMARY KEY, courseId TEXT NOT NULL, completedStepsCount INTEGER NOT NULL, totalSteps INTEGER NOT NULL, isCompleted INTEGER NOT NULL, bestScorePercent INTEGER NOT NULL, attempts INTEGER NOT NULL, xpEarned INTEGER NOT NULL, lastStudiedDate TEXT, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_study_stats (id TEXT NOT NULL PRIMARY KEY, totalXp INTEGER NOT NULL, dailyGoalLessons INTEGER NOT NULL, lessonsCompletedToday INTEGER NOT NULL, currentStreak INTEGER NOT NULL, bestStreak INTEGER NOT NULL, streakCharges INTEGER NOT NULL, lastStudyDate TEXT, githubUsername TEXT NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_chat_messages (id TEXT NOT NULL PRIMARY KEY, agentId TEXT NOT NULL, role TEXT NOT NULL, content TEXT NOT NULL, requiresApproval INTEGER NOT NULL, approvalNote TEXT, createdAtMs INTEGER NOT NULL)")
                            db.execSQL("INSERT INTO local_chat_messages VALUES ('m1', 'MANAGER', 'USER', 'Hello v2', 0, NULL, 1000)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_research_briefs (id TEXT NOT NULL PRIMARY KEY, topic TEXT NOT NULL, tag TEXT NOT NULL, title TEXT NOT NULL, summary TEXT NOT NULL, keyConceptsEncoded TEXT NOT NULL, freeToolsEncoded TEXT NOT NULL, projectIdeasEncoded TEXT NOT NULL, nextStep TEXT NOT NULL, createdAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_integrations (platform TEXT NOT NULL PRIMARY KEY, handle TEXT NOT NULL, profileUrl TEXT, connectionStatus TEXT NOT NULL, requireApproval INTEGER NOT NULL, notes TEXT NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("INSERT INTO local_integrations VALUES ('GITHUB', 'kabeesh-dev', 'https://github.com/kabeesh-dev', 'PROFILE_LINKED_ONLY', 1, 'v2 note', 1000)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_github_checklist (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, completed INTEGER NOT NULL, createdAtMs INTEGER NOT NULL)")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                    })
                    .build()
            )
            helper.writableDatabase.close()

            val migratedDb = Room.databaseBuilder(context, KabeeshLocalDatabase::class.java, migDbName)
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .allowMainThreadQueries()
                .build()

            val meta = migratedDb.metaDao().getMeta()!!
            assertEquals("Kabeesh", meta.displayName)
            assertTrue(meta.memoryEnabled)
            assertEquals(AiModelProfile.AUTO_FREE.name, meta.preferredAiModel)

            val msgs = migratedDb.chatDao().observeAllMessages().first()
            assertEquals(1, msgs.size)
            assertEquals("default", msgs.first().threadId)
            assertEquals("Hello v2", msgs.first().content)

            val gh = migratedDb.integrationDao().getIntegration("GITHUB")!!
            assertEquals("kabeesh-dev", gh.handle)
            assertEquals(0L, gh.lastSyncedAtMs)

            // Verify new v3 tables accept writes cleanly
            val migratedHub = Phase2And3Repository(migratedDb)
            migratedHub.ensureDefaults()
            assertEquals(AgentId.entries.size, migratedHub.getAllAgentConfigs().size)
            migratedDb.close()
        } finally {
            context.deleteDatabase(migDbName)
        }
    }
}
