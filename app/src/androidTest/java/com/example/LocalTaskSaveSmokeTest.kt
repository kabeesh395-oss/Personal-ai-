package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.local.KabeeshLocalDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalTaskSaveSmokeTest {
    @get:Rule
    val app = createAndroidComposeRule<MainActivity>()

    @Test
    fun doubleTapAndRepeatedSaveAfterReopenLeaveOneOfflineTask() {
        val title = "QA review notes ${System.nanoTime()}"
        openTasks()
        submit(title, doubleTap = true)
        assertOneTask(title)

        // Stop and recreate the activity, then reach the list the way a user would.
        app.activityRule.scenario.recreate()
        openTasks()
        assertOneTask(title)
        submit(title, doubleTap = false)
        assertOneTask(title)
    }

    private fun openTasks() {
        app.onNodeWithTag("local_bottom_tasks").performClick()
        app.onNodeWithTag("add_task_fab").assertIsDisplayed()
    }

    private fun submit(title: String, doubleTap: Boolean) {
        // A restored snackbar can sit above the FAB after Activity recreation.
        app.waitUntil(timeoutMillis = 10_000) {
            app.onAllNodesWithText("Permanent task saved locally.").fetchSemanticsNodes().isEmpty()
        }
        app.onNodeWithTag("add_task_fab").performClick()
        app.waitUntil(timeoutMillis = 10_000) {
            app.onAllNodesWithTag("task_title_input").fetchSemanticsNodes().size == 1
        }
        app.onNodeWithTag("task_title_input").performTextInput(title)
        if (doubleTap) {
            app.onNodeWithTag("save_task_button").performTouchInput { doubleClick() }
        } else {
            app.onNodeWithTag("save_task_button").performClick()
        }
        app.waitUntil(timeoutMillis = 10_000) {
            app.onAllNodesWithText("Permanent task saved locally.").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun assertOneTask(title: String) {
        val context = app.activity.applicationContext
        val count = runBlocking {
            KabeeshLocalDatabase.getInstance(context).taskDao().observeAllTasks()
                .first().count { it.title == title }
        }
        assertEquals("Exactly one local database row for the task", 1, count)
        app.onAllNodesWithText(title).assertCountEquals(1)
        app.onNodeWithText(title).assertIsDisplayed()
    }
}
