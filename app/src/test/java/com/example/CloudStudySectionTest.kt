package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import com.example.data.MilestoneStatus
import com.example.data.StudyMilestone
import com.example.ui.CloudStudySection
import com.example.viewmodel.DataUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CloudStudySectionTest {
    @get:Rule
    val compose = createComposeRule()

    private val state = mutableStateOf<DataUiState<List<StudyMilestone>>>(DataUiState.Loading)
    private val writes = mutableListOf<StudyMilestone>()
    private var seeds = 0

    private fun openMilestones() {
        compose.setContent {
            MaterialTheme {
                CloudStudySection(
                    state = state.value,
                    isSeeding = false,
                    onSeedStarters = { seeds++ },
                    onUpdateMilestone = { phase, status, notes, completed ->
                        val saved = phase.copy(status = status.name, notes = notes, completedDeliverables = completed)
                        writes.add(saved)
                        state.value = DataUiState.Success(listOf(saved))
                    },
                    onAskStudyAgent = {},
                ) { entry -> entry() }
            }
        }
        compose.onNodeWithText("Milestones").assertIsDisplayed().performClick()
    }

    @Test
    fun editAndReopenUsesTheLatestMilestoneSnapshot() {
        val phase = StudyMilestone(
            id = "brilliant_p1",
            title = "Research",
            status = MilestoneStatus.IN_PROGRESS.name,
            notes = "Keep these notes",
            deliverables = listOf("Read brief", "Review findings"),
            completedDeliverables = listOf("Read brief"),
        )
        state.value = DataUiState.Success(listOf(phase))
        openMilestones()
        compose.onNodeWithTag("study_screen").performScrollToIndex(1)
        compose.onNodeWithText("Save Phase").assertIsNotEnabled()
        compose.onNodeWithText("Review findings").performClick()
        compose.onNodeWithText("Save Phase").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(listOf(phase.copy(completedDeliverables = phase.deliverables)), writes)
            assertEquals(0, seeds)
        }
        compose.onNodeWithText("Back to lessons").performClick()
        compose.onNodeWithText("Milestones").performClick()
        compose.onNodeWithTag("study_screen").performScrollToIndex(1)
        compose.onNodeWithText("2/2 deliverables").assertIsDisplayed()
        compose.onNodeWithText("Save Phase").assertIsNotEnabled()
    }

    @Test
    fun setupRequiresAnEmptySuccessfulReadAndExplicitTap() {
        openMilestones()
        compose.onNodeWithText("Add workspace starters").assertDoesNotExist()
        compose.runOnIdle { state.value = DataUiState.Error("Offline") }
        compose.onNodeWithText("Could not load milestones. Offline").assertIsDisplayed()
        compose.onNodeWithText("Add workspace starters").assertDoesNotExist()
        compose.runOnIdle { state.value = DataUiState.Success(emptyList()) }
        compose.onNodeWithText("Add workspace starters").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, seeds) }
        compose.onNodeWithText("Add workspace starters").performClick()
        compose.runOnIdle { assertEquals(1, seeds) }
    }
}
