package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.ai.ExecutionPlan
import com.example.ai.NaturalLanguageRouter
import com.example.ai.PlanStepStatus
import com.example.ai.StudyIntelligenceService
import com.example.automation.AutomationDedupeGuard
import com.example.automation.WorkspaceScheduler
import com.example.data.AgentId
import com.example.data.CloudPersonalMemory
import com.example.data.ConflictOutcome
import com.example.data.MemoryCategory
import com.example.data.MemoryConfidence
import com.example.data.MemorySecretGuard
import com.example.data.MemorySyncConflictResolver
import com.example.data.SecretScanResult
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalAgentActivityEntity
import com.example.local.LocalExecutionPlanEntity
import com.example.local.LocalMemorySyncMetaEntity
import com.example.local.LocalNotificationHistoryEntity
import com.example.local.LocalNotificationPrefsEntity
import com.example.local.LocalPersonalMemoryEntity
import com.example.local.MIGRATION_1_2
import com.example.local.MIGRATION_2_3
import com.example.local.MIGRATION_3_4
import com.example.local.MIGRATION_4_5
import com.example.local.Phase6MemoryRepository
import com.example.notifications.KabeeshNotificationManager
import com.example.notifications.NotificationCategory
import com.example.local.LocalStudyMistakeEntity
import com.example.study.PersonalizedStudyPlan
import com.example.study.StudyPersonalizationEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase7And8Test {

    private lateinit var context: Context
    private lateinit var db: KabeeshLocalDatabase
    private val dbName = "kabeesh_phase78_test.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
        db = Room.databaseBuilder(context, KabeeshLocalDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(dbName)
    }

    // ── 1. Enhanced Secret Guard & Content Hash ──────────────────────────────

    @Test
    fun secretGuard_blocksHighConfidenceKeys_warnsSuspicious_allowsSafeNotes() {
        assertTrue(
            MemorySecretGuard.scanWithWarnings("AWS", "AKIAIOSFODNN7EXAMPLE") is SecretScanResult.Blocked
        )
        assertTrue(
            MemorySecretGuard.scanWithWarnings("Auth", "Bearer abcdefghijklmnopqrstuvwxyz1234") is SecretScanResult.Blocked
        )
        assertTrue(
            MemorySecretGuard.scanWithWarnings("Gemini", "AIzaSyFakeKeyForUnitTest1234567890") is SecretScanResult.Blocked
        )
        assertTrue(
            MemorySecretGuard.scanWithWarnings("OpenAI", "sk-1234567890abcdefghijklmnop") is SecretScanResult.Blocked
        )
        assertTrue(
            MemorySecretGuard.scanWithWarnings("GH", "ghp_1234567890abcdefghijklmnopQRST") is SecretScanResult.Blocked
        )

        val otpWarning = MemorySecretGuard.scanWithWarnings("Bank", "Keep my OTP note private")
        assertTrue(otpWarning is SecretScanResult.Warning)
        assertTrue((otpWarning as SecretScanResult.Warning).reason.contains("100%"))

        val webhookWarning = MemorySecretGuard.scanWithWarnings("Bot", "https://hooks.slack.com/services/T00/B00/XXX")
        assertTrue(webhookWarning is SecretScanResult.Warning)

        val hexWarning = MemorySecretGuard.scanWithWarnings("Digest", "0123456789abcdef0123456789abcdef0123456789abcdef")
        assertTrue(hexWarning is SecretScanResult.Warning)

        assertEquals(
            SecretScanResult.Safe,
            MemorySecretGuard.scanWithWarnings("Study Goal", "Finish graph BFS and DP problems this week", "dsa,study"),
        )
    }

    @Test
    fun secretGuard_contentHash_isDeterministicAndNormalized() {
        val h1 = MemorySecretGuard.contentHash("LEARNING_GOALS", "DSA Plan", "Practice trees", "dsa")
        val h2 = MemorySecretGuard.contentHash(" LEARNING_GOALS ", "  dsa plan ", "Practice trees ", "DSA")
        val h3 = MemorySecretGuard.contentHash("LEARNING_GOALS", "DSA Plan", "Practice graphs", "dsa")

        assertEquals(64, h1.length)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
    }

    // ── 2. Cloud Memory Sync Conflict & Deduplication Resolver ───────────────

    @Test
    fun conflictResolver_handlesOptInPushPullDedupDivergentEditsAndTombstone() {
        val baseTime = 1_000_000L
        val localMem = LocalPersonalMemoryEntity(
            id = "m1",
            category = MemoryCategory.LEARNING_GOALS.name,
            title = "ML Track",
            content = "Finish linear regression",
            confidence = MemoryConfidence.CONFIRMED.name,
            source = "USER",
            tagsCsv = "ml",
            pinned = false,
            createdAtMs = baseTime,
            updatedAtMs = baseTime + 2_000L,
        )
        val sameHash = MemorySecretGuard.contentHash(localMem.category, localMem.title, localMem.content, localMem.tagsCsv)

        // Local-only unapproved stays local
        assertEquals(
            ConflictOutcome.NO_CHANGE,
            MemorySyncConflictResolver.resolve(
                local = localMem,
                localMeta = LocalMemorySyncMetaEntity(memoryId = "m1", userApprovedSync = false, syncState = "LOCAL_ONLY"),
                cloud = null,
            ),
        )

        // Approved local with no cloud copy pushes
        assertEquals(
            ConflictOutcome.PUSH_LOCAL,
            MemorySyncConflictResolver.resolve(
                local = localMem,
                localMeta = LocalMemorySyncMetaEntity(memoryId = "m1", userApprovedSync = true, syncState = "PENDING_UPLOAD"),
                cloud = null,
            ),
        )

        // Remote-only pulls
        val remoteOnly = CloudPersonalMemory(
            id = "m1",
            userId = "u1",
            category = localMem.category,
            title = localMem.title,
            content = localMem.content,
            contentHash = sameHash,
            clientUpdatedAtMs = baseTime + 3_000L,
        )
        assertEquals(
            ConflictOutcome.PULL_CLOUD,
            MemorySyncConflictResolver.resolve(local = null, localMeta = null, cloud = remoteOnly),
        )

        // Identical content dedups
        assertEquals(
            ConflictOutcome.DUPLICATE_SKIP,
            MemorySyncConflictResolver.resolve(
                local = localMem,
                localMeta = LocalMemorySyncMetaEntity(memoryId = "m1", userApprovedSync = true, syncState = "SYNCED", lastSyncedAtMs = baseTime),
                cloud = remoteOnly,
            ),
        )

        // Divergent edits since last sync keep both copies
        val divergentCloud = remoteOnly.copy(
            content = "Finish logistic regression on tablet",
            contentHash = MemorySecretGuard.contentHash(localMem.category, localMem.title, "Finish logistic regression on tablet", "ml"),
            clientUpdatedAtMs = baseTime + 5_000L,
        )
        assertEquals(
            ConflictOutcome.CONFLICT_KEEP_BOTH,
            MemorySyncConflictResolver.resolve(
                local = localMem,
                localMeta = LocalMemorySyncMetaEntity(
                    memoryId = "m1",
                    userApprovedSync = true,
                    syncState = "PENDING_UPLOAD",
                    lastSyncedAtMs = baseTime,
                ),
                cloud = divergentCloud,
            ),
        )

        // Local tombstone pushes deletion
        assertEquals(
            ConflictOutcome.PUSH_LOCAL,
            MemorySyncConflictResolver.resolve(
                local = localMem,
                localMeta = LocalMemorySyncMetaEntity(
                    memoryId = "m1",
                    userApprovedSync = true,
                    syncState = "PENDING_DELETE",
                    deletedLocally = true,
                    lastSyncedAtMs = baseTime,
                ),
                cloud = remoteOnly,
            ),
        )
    }

    @Test
    fun memoryRepo_marksPendingUploadOnEditAndTombstoneOnDeleteWhenSynced() = runBlocking {
        val repo = Phase6MemoryRepository(db)
        val saveRes = repo.saveMemory(
            id = null,
            category = MemoryCategory.ACTIVE_PROJECTS,
            title = "Kabeesh AI",
            content = "Offline-first workspace",
            confidence = MemoryConfidence.CONFIRMED,
            tagsCsv = "android",
            pinned = true,
        )
        assertTrue(saveRes.isSuccess)
        val savedId = saveRes.getOrThrow()

        // Mark previously synced & approved
        db.memorySyncMetaDao().upsert(
            LocalMemorySyncMetaEntity(
                memoryId = savedId,
                userApprovedSync = true,
                syncState = "SYNCED",
                lastSyncedAtMs = 5_000L,
            )
        )

        // Edit should transition to PENDING_UPLOAD with fresh hash
        val editRes = repo.saveMemory(
            id = savedId,
            category = MemoryCategory.ACTIVE_PROJECTS,
            title = "Kabeesh AI",
            content = "Offline-first workspace with Phase 7 sync",
            confidence = MemoryConfidence.CONFIRMED,
            tagsCsv = "android,sync",
            pinned = true,
        )
        assertTrue(editRes.isSuccess)
        val afterEdit = db.memorySyncMetaDao().getForMemory(savedId)
        assertNotNull(afterEdit)
        assertEquals("PENDING_UPLOAD", afterEdit!!.syncState)
        assertFalse(afterEdit.deletedLocally)

        // Delete should leave a PENDING_DELETE tombstone because it was previously synced
        repo.deleteMemory(savedId)
        val afterDelete = db.memorySyncMetaDao().getForMemory(savedId)
        assertNotNull(afterDelete)
        assertEquals("PENDING_DELETE", afterDelete!!.syncState)
        assertTrue(afterDelete.deletedLocally)
    }

    // ── 3. Automation Dedupe Guard & WorkManager Scheduling ──────────────────

    @Test
    fun automationDedupeGuard_andInitialDelayCalculation() {
        val key = AutomationDedupeGuard.buildDailyKey("daily_maintenance", "2026-12-20")
        val logs = listOf(
            LocalAgentActivityEntity(
                id = "a1",
                agentId = AgentId.MANAGER.name,
                triggerType = "SCHEDULED",
                dedupeKey = key,
                title = "Morning Brief",
                status = "COMPLETED",
                summary = "Done",
                createdAtMs = 1L,
            )
        )
        assertTrue(AutomationDedupeGuard.alreadyCompletedToday(logs, key))
        assertFalse(AutomationDedupeGuard.alreadyCompletedToday(logs, "daily_maintenance_2026-12-21"))

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Target 08:30 from 08:00 -> 30 minutes
        assertEquals(30L, WorkspaceScheduler.computeInitialDelayMinutes(8, 30, cal.timeInMillis))
        // Target 07:30 from 08:00 -> next day (23h 30m = 1410 minutes)
        assertEquals(1410L, WorkspaceScheduler.computeInitialDelayMinutes(7, 30, cal.timeInMillis))
    }

    @Test
    fun workManager_enqueuesUniquePeriodicAndManualJobs() {
        val config = Configuration.Builder().build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)

        WorkspaceScheduler.schedulePeriodicJobs(context, dailyBriefHour = 9, dailyBriefMinute = 15)
        WorkspaceScheduler.schedulePeriodicJobs(context, dailyBriefHour = 9, dailyBriefMinute = 15, replaceExisting = false)

        val wm = WorkManager.getInstance(context)
        val dailyInfos = wm.getWorkInfosForUniqueWork(WorkspaceScheduler.WORK_DAILY_MAINTENANCE).get()
        val syncInfos = wm.getWorkInfosForUniqueWork(WorkspaceScheduler.WORK_RESEARCH_SYNC).get()
        assertEquals(1, dailyInfos.size)
        assertEquals(1, syncInfos.size)

        WorkspaceScheduler.cancelPeriodicJobs(context)
    }

    // ── 4. Honest Notification Logging ───────────────────────────────────────

    @Test
    fun notificationManager_logsHonestlyWhenMutedOrPermissionUnavailable() = runBlocking {
        val mutedPrefs = LocalNotificationPrefsEntity(
            notificationsEnabled = true,
            studyRemindersEnabled = false,
        )
        val deliveredMuted = KabeeshNotificationManager.sendNotification(
            context = context,
            db = db,
            category = NotificationCategory.STUDY,
            title = "Study time",
            body = "Quick review",
            prefsOverride = mutedPrefs,
        )
        assertFalse(deliveredMuted)

        val history = db.notificationHistoryDao().getRecent()
        assertEquals(1, history.size)
        assertFalse(history.first().deliveredToSystem)
        assertTrue(history.first().deliveryNote.contains("Muted"))
    }

    // ── 5. Natural Language Router, Multi-Agent Plan & Safety ────────────────

    @Test
    fun naturalLanguageRouter_routesEnglishAndTamil_blocksDangerousCommands_andAdjustsFailures() {
        val hackPlan = NaturalLanguageRouter.buildExecutionPlan("Prepare for an AI hackathon next weekend")
        assertEquals("AI Hackathon Preparation", hackPlan.intentLabel)
        assertTrue(hackPlan.steps.size >= 4)
        assertTrue(hackPlan.requiresUserReviewBeforeRun)
        assertTrue(hackPlan.steps.any { it.requiresApproval && it.agent == AgentId.CAREER })

        val roundTrip = ExecutionPlan.fromJson(hackPlan.toJson())
        assertNotNull(roundTrip)
        assertEquals(hackPlan.id, roundTrip!!.id)
        assertEquals(hackPlan.steps.size, roundTrip.steps.size)

        val tamilStudyIntent = NaturalLanguageRouter.classifyIntent("Enakku DSA padippu plan venum")
        assertEquals(AgentId.STUDY, tamilStudyIntent.primaryAgent)

        val tamilScriptTask = NaturalLanguageRouter.classifyIntent("இன்றைய வேலை list")
        assertEquals(AgentId.DAILY_TASK, tamilScriptTask.primaryAgent)

        val weeklyIntent = NaturalLanguageRouter.classifyIntent("Generate my weekly learning report")
        assertEquals("Weekly Learning Report", weeklyIntent.label)
        assertTrue(weeklyIntent.isMultiStepPlan)

        val danger = NaturalLanguageRouter.detectDangerousCommand("please run rm -rf / on my project")
        assertNotNull(danger)
        assertTrue(danger!!.contains("never runs destructive commands", ignoreCase = true))
        assertNull(NaturalLanguageRouter.detectDangerousCommand("Create a study checklist for Python"))

        // Failing step 1 must honestly skip all dependent downstream steps
        val firstStepId = hackPlan.steps.first().id
        val adjusted = NaturalLanguageRouter.adjustPlanAfterFailure(hackPlan, firstStepId, "Network timeout")
        assertEquals("PARTIAL_FAILURE", adjusted.status)
        assertEquals(PlanStepStatus.FAILED, adjusted.steps.first().status)
        val downstream = adjusted.steps.filter { firstStepId in it.dependsOnStepIds }
        assertTrue(downstream.isNotEmpty())
        assertTrue(downstream.all { it.status == PlanStepStatus.SKIPPED })
    }

    // ── 6. Spaced Revision Schedule (Derived From Real Data Only) ────────────

    @Test
    fun studyIntelligence_buildsRevisionScheduleFromRealMistakesOnly() {
        val emptyPlan = PersonalizedStudyPlan(
            nextRecommendation = null,
            weakTopics = emptyList(),
            trackLevels = emptyList(),
            revisionPrompt = null,
        )
        assertTrue(StudyIntelligenceService.buildRevisionSchedule(emptyPlan).isEmpty())

        val realPlan = StudyPersonalizationEngine.buildPlan(emptyMap(), emptyList()).copy(
            weakTopics = listOf(
                LocalStudyMistakeEntity(
                    id = "mk1",
                    lessonId = "dsa_l1",
                    courseId = "dsa",
                    trackName = "DSA",
                    stepId = "s1",
                    stepTitle = "Binary Search Bounds",
                    wrongExplanation = "Off by one on right pointer",
                    mistakeCount = 3,
                )
            )
        )
        val schedule = StudyIntelligenceService.buildRevisionSchedule(realPlan)
        assertTrue(schedule.isNotEmpty())
        assertEquals("Binary Search Bounds", schedule.first().topic)
        assertTrue(schedule.first().reason.contains("3x"))
    }

    // ── 7. Room Migration 4 -> 5 Integrity ───────────────────────────────────

    @Test
    fun migration4To5_preservesExistingDataAndCreatesNewTables() = runBlocking {
        val migDbName = "kabeesh_mig45_test.db"
        context.deleteDatabase(migDbName)
        try {
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(migDbName)
                    .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_tasks (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, description TEXT, category TEXT NOT NULL, recurrence TEXT NOT NULL, customDays TEXT, priority TEXT NOT NULL, completed INTEGER NOT NULL, paused INTEGER NOT NULL, archived INTEGER NOT NULL, monthKey TEXT NOT NULL, deadline TEXT, streakCount INTEGER NOT NULL, bestStreak INTEGER NOT NULL, lastCompletedDate TEXT, assignedAgent TEXT NOT NULL, createdAtMs INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("INSERT INTO local_tasks VALUES ('t4', 'Keep v4 task', NULL, 'PERMANENT', 'DAILY', NULL, 'HIGH', 0, 0, 0, '', NULL, 4, 6, '2026-12-19', 'DAILY_TASK', 1000, 1000)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_milestones (id TEXT NOT NULL PRIMARY KEY, projectId TEXT NOT NULL, phaseNumber INTEGER NOT NULL, title TEXT NOT NULL, summary TEXT NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL, deliverablesEncoded TEXT NOT NULL, completedDeliverablesEncoded TEXT NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_meta (id TEXT NOT NULL PRIMARY KEY, displayName TEXT NOT NULL, activeMonthKey TEXT NOT NULL, starterSeeded INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("INSERT INTO local_meta VALUES ('workspace_meta', 'Kabeesh', '2026-12', 1, 1000)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_lesson_progress (lessonId TEXT NOT NULL PRIMARY KEY, courseId TEXT NOT NULL, completedStepsCount INTEGER NOT NULL, totalSteps INTEGER NOT NULL, isCompleted INTEGER NOT NULL, bestScorePercent INTEGER NOT NULL, attempts INTEGER NOT NULL, xpEarned INTEGER NOT NULL, lastStudiedDate TEXT, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_study_stats (id TEXT NOT NULL PRIMARY KEY, totalXp INTEGER NOT NULL, dailyGoalLessons INTEGER NOT NULL, lessonsCompletedToday INTEGER NOT NULL, currentStreak INTEGER NOT NULL, bestStreak INTEGER NOT NULL, streakCharges INTEGER NOT NULL, lastStudyDate TEXT, githubUsername TEXT NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_chat_messages (id TEXT NOT NULL PRIMARY KEY, agentId TEXT NOT NULL, role TEXT NOT NULL, content TEXT NOT NULL, requiresApproval INTEGER NOT NULL, approvalNote TEXT, createdAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_research_briefs (id TEXT NOT NULL PRIMARY KEY, topic TEXT NOT NULL, tag TEXT NOT NULL, title TEXT NOT NULL, summary TEXT NOT NULL, keyConceptsEncoded TEXT NOT NULL, freeToolsEncoded TEXT NOT NULL, projectIdeasEncoded TEXT NOT NULL, nextStep TEXT NOT NULL, createdAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_integrations (platform TEXT NOT NULL PRIMARY KEY, handle TEXT NOT NULL, profileUrl TEXT, connectionStatus TEXT NOT NULL, requireApproval INTEGER NOT NULL, notes TEXT NOT NULL, updatedAtMs INTEGER NOT NULL)")
                            db.execSQL("CREATE TABLE IF NOT EXISTS local_github_checklist (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, completed INTEGER NOT NULL, createdAtMs INTEGER NOT NULL)")
                            MIGRATION_2_3.migrate(db)
                            MIGRATION_3_4.migrate(db)
                            db.execSQL(
                                "INSERT INTO local_personal_memories (id, category, title, content, confidence, source, tagsCsv, pinned, createdAtMs, updatedAtMs) VALUES ('legacy_m1', 'PREFERENCES', 'Language', 'Prefer concise Tamil + English tips', 'CONFIRMED', 'USER', 'lang', 1, 100, 100)"
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            helper.writableDatabase.close()

            val migrated = Room.databaseBuilder(context, KabeeshLocalDatabase::class.java, migDbName)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .allowMainThreadQueries()
                .build()

            val preserved = migrated.personalMemoryDao().getAll()
            assertEquals(1, preserved.size)
            assertEquals("legacy_m1", preserved.first().id)

            // Verify all 4 new v5 tables accept reads/writes cleanly
            migrated.memorySyncMetaDao().upsert(LocalMemorySyncMetaEntity(memoryId = "legacy_m1", userApprovedSync = false))
            migrated.notificationPrefsDao().upsert(LocalNotificationPrefsEntity())
            migrated.notificationHistoryDao().insert(
                LocalNotificationHistoryEntity(
                    id = "nh1",
                    category = "STUDY",
                    title = "Reminder",
                    body = "Practice DSA",
                    createdAtMs = 200L,
                    deliveredToSystem = false,
                    deliveryNote = "Test",
                )
            )
            migrated.executionPlanDao().upsert(
                LocalExecutionPlanEntity(
                    id = "p1",
                    goal = "Prep hackathon",
                    status = "DRAFT",
                    planJson = "{}",
                    createdAtMs = 200L,
                    updatedAtMs = 200L,
                )
            )

            assertEquals(1, migrated.memorySyncMetaDao().getAll().size)
            assertNotNull(migrated.notificationPrefsDao().getPrefs())
            assertEquals(1, migrated.notificationHistoryDao().getRecent().size)
            assertNotNull(migrated.executionPlanDao().getById("p1"))
            migrated.close()
        } finally {
            context.deleteDatabase(migDbName)
        }
    }
}
