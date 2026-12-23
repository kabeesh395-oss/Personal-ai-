package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AgentId
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalWorkspaceRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalTaskDuplicateSaveTest {
    @Test
    fun duplicateSavesAreCoalescedAcrossConcurrentRequestsAndReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "task-duplicate-${System.nanoTime()}.db"
        fun openDb() = Room.databaseBuilder(context, KabeeshLocalDatabase::class.java, dbName).build()

        try {
            val originalDb = openDb()
            try {
                val repo = LocalWorkspaceRepository(originalDb)
                coroutineScope {
                    val first = async { save(repo, "  Review synthetic notes  ") }
                    val same = async { save(repo, "Review synthetic notes") }
                    first.await()
                    same.await()
                }
                assertEquals("Repeated saves must produce exactly one row", 1, repo.observeTasks().first().size)
            } finally {
                originalDb.close()
            }
            val reopenedDb = openDb()
            try {
                val repo = LocalWorkspaceRepository(reopenedDb)
                save(repo, "Review synthetic notes")
                assertEquals("The same input after restart must not add another row", 1, repo.observeTasks().first().size)
                save(repo, "Review synthetic notes", description = "Different notes for a separate task")
                save(repo, "Review synthetic notes", monthKey = "2027-02")
                assertEquals("Different notes or month must remain separate", 3, repo.observeTasks().first().size)
                val original = repo.observeTasks().first().single {
                    it.monthKey == "2027-01" && it.description == null
                }
                repo.toggleTaskCompleted(original).getOrThrow()
                save(repo, "Review synthetic notes")
                val rows = repo.observeTasks().first()
                assertEquals("An intentional recreation after completion is allowed", 4, rows.size)
                assertEquals(
                    1,
                    rows.count { it.monthKey == "2027-01" && it.description == null && !it.completed },
                )
            } finally {
                reopenedDb.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    private suspend fun save(
        repo: LocalWorkspaceRepository,
        title: String,
        description: String? = null,
        monthKey: String = "2027-01",
    ) = repo.createTask(
        title = title,
        description = description,
        category = TaskCategory.MONTHLY,
        recurrence = TaskRecurrence.NONE,
        customDays = null,
        priority = TaskPriority.MEDIUM,
        monthKey = monthKey,
        deadline = null,
        assignedAgent = AgentId.DAILY_TASK,
    ).getOrThrow()
}
