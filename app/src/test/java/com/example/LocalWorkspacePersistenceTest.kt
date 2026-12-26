package com.example

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AgentId
import com.example.data.MilestoneStatus
import com.example.data.MessageRole
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalWorkspaceRepository
import com.example.local.LocalWorkspaceViewModel
import com.example.local.Phase6MemoryRepository
import com.example.viewmodel.ChatStreamState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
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
class LocalWorkspacePersistenceTest {

    private lateinit var context: Context
    private lateinit var dbName: String
    private lateinit var db: KabeeshLocalDatabase
    private lateinit var repo: LocalWorkspaceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbName = "test_kabeesh_${System.nanoTime()}.db"
        db = Room.databaseBuilder(
            context,
            KabeeshLocalDatabase::class.java,
            dbName,
        ).allowMainThreadQueries().build()
        repo = LocalWorkspaceRepository(db)
        // Use a deterministic cycle even when the system clock is beyond the fixture.
        runBlocking {
            db.metaDao().upsertMeta(com.example.local.defaultMeta().copy(activeMonthKey = "2026-12"))
        }
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(dbName)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun failedMemoryPreparationExitsLoadingAndAllowsEditingAgain() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        // Force the real memory DAO's first write to fail, without reaching any AI provider.
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_memory_preflight BEFORE INSERT ON local_agent_memory_permissions " +
                "BEGIN SELECT RAISE(ABORT, 'forced memory preflight failure'); END"
        )
        Dispatchers.setMain(Dispatchers.Unconfined)
        val vm = LocalWorkspaceViewModel(repo, memoryRepo = Phase6MemoryRepository(db))
        try {
            vm.sendMessage("Synthetic question")
            val failure = withTimeout(10_000) {
                vm.chatStreamState.first { it is ChatStreamState.Error }
            }
            assertEquals("Synthetic question", (failure as ChatStreamState.Error).retryText)
            assertTrue(repo.observeChatMessages().first().isEmpty())
            vm.clearChatError()
            assertEquals(ChatStreamState.Idle, vm.chatStreamState.value)
        } finally {
            vm.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun failedChatSaveRollsBackAndStopsBeforeAiCall() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        fun failThreadTouch() {
            // Fail the second write, after the message insert.
            db.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER fail_chat_touch BEFORE UPDATE ON local_chat_threads " +
                    "BEGIN SELECT RAISE(ABORT, 'forced thread update failure'); END"
            )
        }
        fun restoreThreadTouch() {
            db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_chat_touch")
        }

        failThreadTouch()
        Dispatchers.setMain(Dispatchers.Unconfined)
        val vm = LocalWorkspaceViewModel(repo)
        try {
            vm.sendMessage("Synthetic question")
            val failure = withTimeout(10_000) {
                vm.chatStreamState.first { it is ChatStreamState.Error }
            } as ChatStreamState.Error
            assertTrue(failure.message.contains("No AI request was sent"))
            assertEquals("Synthetic question", failure.retryText)
            assertTrue(repo.observeChatMessages().first().isEmpty())
            vm.clearChatError()
            assertEquals(ChatStreamState.Idle, vm.chatStreamState.value)
        } finally {
            vm.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
        restoreThreadTouch()

        // Retry the local save only; intentional message creation remains supported.
        repo.saveChatMessage(AgentId.MANAGER, MessageRole.USER, "Synthetic question", false, null).getOrThrow()
        assertEquals(1, repo.observeChatMessages().first().size)
        failThreadTouch()
        assertTrue(repo.saveChatMessage(AgentId.MANAGER, MessageRole.AGENT, "Synthetic answer", false, null).isFailure)
        assertEquals(1, repo.observeChatMessages().first().size)
        restoreThreadTouch()
        repo.saveChatMessage(AgentId.MANAGER, MessageRole.AGENT, "Synthetic answer", false, null).getOrThrow()
        val saved = repo.observeChatMessages().first()
        assertEquals(2, saved.size)
        assertEquals(1, saved.count { it.content == "Synthetic question" })
        assertEquals(1, saved.count { it.content == "Synthetic answer" })
    }

    @Test
    fun seedStarterTemplates_populatesUncompletedItemsAtZeroProgress() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        val inserted = repo.seedStarterTemplates("2026-12").getOrThrow()

        assertEquals(17, inserted)
        val tasks = repo.observeTasks().first()
        val permanent = tasks.filter { it.categoryEnum == TaskCategory.PERMANENT }
        val monthly = tasks.filter { it.categoryEnum == TaskCategory.MONTHLY }
        val milestones = repo.observeMilestones().first()

        assertEquals(5, permanent.size)
        assertEquals(5, monthly.size)
        assertEquals(7, milestones.size)
        assertTrue(tasks.none { it.completed })
        assertTrue(tasks.all { it.streakCount == 0L && it.bestStreak == 0L })
        assertTrue(milestones.all { it.statusEnum == MilestoneStatus.NOT_STARTED })
        assertTrue(milestones.all { it.completedDeliverables.isEmpty() })

        // Calling seed again should not duplicate existing starter items
        val insertedSecondRun = repo.seedStarterTemplates("2026-12").getOrThrow()
        assertEquals(0, insertedSecondRun)
    }

    @Test
    fun createTask_persistsAcrossDatabaseReopen() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        repo.createTask(
            title = "Practice SQL joins",
            description = "Work through 5 query drills",
            category = TaskCategory.PERMANENT,
            recurrence = TaskRecurrence.DAILY,
            customDays = null,
            priority = TaskPriority.HIGH,
            monthKey = "",
            deadline = null,
            assignedAgent = AgentId.DAILY_TASK,
        ).getOrThrow()

        // Close and reopen the file-backed SQLite database to verify durability
        db.close()
        db = Room.databaseBuilder(
            context,
            KabeeshLocalDatabase::class.java,
            dbName,
        ).allowMainThreadQueries().build()
        repo = LocalWorkspaceRepository(db)

        val tasks = repo.observeTasks().first()
        assertEquals(1, tasks.size)
        assertEquals("Practice SQL joins", tasks.first().title)
        assertEquals(TaskCategory.PERMANENT, tasks.first().categoryEnum)
        assertEquals(TaskPriority.HIGH, tasks.first().priorityEnum)
    }

    @Test
    fun taskToggleFailureRollsBackTaskAndHistoryAndAllowsRetry() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        repo.createTask(
            title = "Synthetic rollback task",
            description = null,
            category = TaskCategory.PERMANENT,
            recurrence = TaskRecurrence.DAILY,
            customDays = null,
            priority = TaskPriority.HIGH,
            monthKey = "",
            deadline = null,
            assignedAgent = AgentId.STUDY,
        ).getOrThrow()
        val initial = repo.observeTasks().first().first { it.title == "Synthetic rollback task" }
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_task_history BEFORE INSERT ON local_task_history " +
                "BEGIN SELECT RAISE(ABORT, 'forced task history failure'); END"
        )
        assertTrue(repo.toggleTaskCompleted(initial).isFailure)
        assertEquals(initial, repo.observeTasks().first().first { it.id == initial.id })
        assertTrue(repo.toggleTaskPaused(initial).isFailure)
        assertEquals(initial, repo.observeTasks().first().first { it.id == initial.id })
        assertTrue(db.taskHistoryDao().observeRecentHistory().first().none { it.taskId == initial.id })
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_task_history")
        repo.toggleTaskCompleted(initial).getOrThrow()
        repo.toggleTaskPaused(initial).getOrThrow()
        val saved = repo.observeTasks().first().first { it.id == initial.id }
        assertTrue(saved.completed)
        assertTrue(saved.paused)
        assertEquals(1L, saved.streakCount)
        val history = db.taskHistoryDao().observeRecentHistory().first().filter { it.taskId == initial.id }
        assertEquals(2, history.size)
        assertEquals(setOf("COMPLETED", "PAUSED"), history.map { it.action }.toSet())
    }

    @Test
    fun toggleTaskCompleted_updatesPermanentStreakHonestly() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        repo.createTask(
            title = "Daily 30 min study",
            description = null,
            category = TaskCategory.PERMANENT,
            recurrence = TaskRecurrence.DAILY,
            customDays = null,
            priority = TaskPriority.HIGH,
            monthKey = "",
            deadline = null,
            assignedAgent = AgentId.STUDY,
        ).getOrThrow()

        val initial = repo.observeTasks().first().first()
        assertEquals(0L, initial.streakCount)
        assertEquals(0L, initial.bestStreak)

        // Complete once today -> streak 1, best 1
        repo.toggleTaskCompleted(initial).getOrThrow()
        val completed = repo.observeTasks().first().first()
        assertTrue(completed.completed)
        assertEquals(1L, completed.streakCount)
        assertEquals(1L, completed.bestStreak)
        assertNotNull(completed.lastCompletedDate)

        // Un-complete same day -> streak reverts to 0, best remains 1
        repo.toggleTaskCompleted(completed).getOrThrow()
        val reverted = repo.observeTasks().first().first()
        assertFalse(reverted.completed)
        assertEquals(0L, reverted.streakCount)
        assertEquals(1L, reverted.bestStreak)
    }

    @Test
    fun toggleTaskPaused_togglesPermanentTaskPausedState() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        repo.seedStarterTemplates("2026-12").getOrThrow()

        val perm = repo.observeTasks().first().first { it.categoryEnum == TaskCategory.PERMANENT }
        assertFalse(perm.paused)

        repo.toggleTaskPaused(perm).getOrThrow()
        val paused = repo.observeTasks().first().first { it.id == perm.id }
        assertTrue(paused.paused)

        repo.toggleTaskPaused(paused).getOrThrow()
        val resumed = repo.observeTasks().first().first { it.id == perm.id }
        assertFalse(resumed.paused)
    }

    @Test
    fun archiveMonthAndRollOver_archivesMonthlyOnlyAndPreservesPermanentTasks() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        repo.seedStarterTemplates("2026-12").getOrThrow()

        // Mark one permanent task completed so we can verify its streak is preserved
        val permBefore = repo.observeTasks().first().first { it.categoryEnum == TaskCategory.PERMANENT }
        repo.toggleTaskCompleted(permBefore).getOrThrow()

        // Archive December and roll over to January with fresh monthly starters
        val archivedCount = repo.archiveMonthAndRollOver(
            targetMonthKey = "2027-01",
            createStarterTasks = true,
        ).getOrThrow()

        assertEquals(5, archivedCount)
        val profile = repo.observeProfile().first()
        assertEquals("2027-01", profile.activeMonthKey)

        val allTasks = repo.observeTasks().first()
        val permanentAfter = allTasks.filter { it.categoryEnum == TaskCategory.PERMANENT }
        val archivedMonthly = allTasks.filter { it.categoryEnum == TaskCategory.MONTHLY && it.archived }
        val activeMonthly = allTasks.filter { it.categoryEnum == TaskCategory.MONTHLY && !it.archived }

        assertEquals(5, permanentAfter.size)
        assertTrue(permanentAfter.none { it.archived })
        val trackedPerm = permanentAfter.first { it.id == permBefore.id }
        assertTrue(trackedPerm.completed)
        assertEquals(1L, trackedPerm.streakCount)

        assertEquals(5, archivedMonthly.size)
        assertTrue(archivedMonthly.all { it.monthKey == "2026-12" })

        assertEquals(5, activeMonthly.size)
        assertTrue(activeMonthly.all { it.monthKey == "2027-01" && !it.completed })
    }

    @Test
    fun updateMilestone_persistsStatusNotesAndDeliverables() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        repo.seedStarterTemplates("2026-12").getOrThrow()

        val phase1 = repo.observeMilestones().first().first { it.phaseNumber == 1L }
        val firstDeliverable = phase1.deliverables.first()
        repo.updateMilestone(
            milestone = phase1,
            status = MilestoneStatus.IN_PROGRESS,
            notes = "Mapped public onboarding flow and micro-interaction timing.",
            completedDeliverables = listOf(firstDeliverable),
        ).getOrThrow()

        val updated = repo.observeMilestones().first().first { it.id == phase1.id }
        assertEquals(MilestoneStatus.IN_PROGRESS, updated.statusEnum)
        assertEquals("Mapped public onboarding flow and micro-interaction timing.", updated.notes)
        assertEquals(listOf(firstDeliverable), updated.completedDeliverables)
    }

    @Test
    fun deleteTask_and_updateDisplayName_persistChanges() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        repo.createTask(
            title = "Temporary task",
            description = null,
            category = TaskCategory.MONTHLY,
            recurrence = TaskRecurrence.NONE,
            customDays = null,
            priority = TaskPriority.LOW,
            monthKey = "2026-12",
            deadline = "2026-12-31",
            assignedAgent = AgentId.CAREER,
        ).getOrThrow()

        val created = repo.observeTasks().first().first()
        repo.deleteTask(created.id).getOrThrow()
        assertTrue(repo.observeTasks().first().isEmpty())

        repo.updateDisplayName("Kabeesh Dev").getOrThrow()
        assertEquals("Kabeesh Dev", repo.observeProfile().first().displayName)
    }

    @Test
    fun rolloverRetryAndStaleRequest_preserveNewTasks() = runBlocking {
        repo.seedStarterTemplates("2026-12").getOrThrow()
        assertEquals(5, repo.archiveMonthAndRollOver("2027-01", true).getOrThrow())
        val before = repo.observeTasks().first().sortedBy { it.id }

        assertEquals(0, repo.archiveMonthAndRollOver("2027-01", true).getOrThrow())
        assertTrue(repo.archiveMonthAndRollOver("2026-12", false).isFailure)
        assertEquals("2027-01", repo.observeProfile().first().activeMonthKey)
        assertEquals(before, repo.observeTasks().first().sortedBy { it.id })
    }

    @Test
    fun invalidRolloverMonth_doesNotArchiveOrChangeCycle() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        repo.seedStarterTemplates("2026-12").getOrThrow()
        val before = repo.observeTasks().first()
        val month = repo.observeProfile().first().activeMonthKey
        for (invalid in listOf("2027-00", "2027-13", "2027-1", "invalid")) {
            assertTrue(repo.archiveMonthAndRollOver(invalid, true).isFailure)
            assertEquals(before, repo.observeTasks().first())
            assertEquals(month, repo.observeProfile().first().activeMonthKey)
        }
    }

    @Test
    fun rolloverFailure_rollsBackArchivalAndStarterTaskInsertions() = runBlocking {
        repo.ensureInitialized().getOrThrow()
        repo.seedStarterTemplates("2026-12").getOrThrow()

        val tasksBefore = repo.observeTasks().first()
        val monthBefore = repo.observeProfile().first().activeMonthKey

        // Force the final metadata write to fail after task archival and starter insertion.
        // A Room transaction must roll both earlier writes back.
        db.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER fail_rollover_meta_update
            BEFORE INSERT ON local_meta
            WHEN NEW.id = 'workspace_meta'
            BEGIN
                SELECT RAISE(ABORT, 'simulated rollover failure');
            END
            """.trimIndent()
        )

        val result = repo.archiveMonthAndRollOver(
            targetMonthKey = "2027-01",
            createStarterTasks = true,
        )

        assertTrue(result.isFailure)
        assertEquals(tasksBefore, repo.observeTasks().first())
        assertEquals(monthBefore, repo.observeProfile().first().activeMonthKey)
    }

}
