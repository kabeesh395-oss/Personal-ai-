package com.example

import com.example.data.AgentId
import com.example.data.BRILLIANT_PROJECT_ID
import com.example.data.IntegrationStatus
import com.example.data.MilestoneStatus
import com.example.data.MultiAgentAiRepository
import com.example.data.PlatformId
import com.example.data.StarterTemplates
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.nextMonthKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceModelsTest {

    @Test
    fun nextMonthKey_rollsOverDecemberCorrectly() {
        assertEquals("2027-01", nextMonthKey("2026-12"))
        assertEquals("2026-06", nextMonthKey("2026-05"))
        assertEquals("2026-10", nextMonthKey("2026-09"))
    }

    @Test
    fun safeEnumDeserialization_handlesUnknownValuesGracefully() {
        assertEquals(AgentId.MANAGER, AgentId.fromRaw("UNKNOWN_AGENT"))
        assertEquals(TaskCategory.PERMANENT, TaskCategory.fromRaw(null))
        assertEquals(TaskPriority.MEDIUM, TaskPriority.fromRaw("INVALID"))
        assertEquals(TaskRecurrence.DAILY, TaskRecurrence.fromRaw("NOPE"))
        assertEquals(MilestoneStatus.NOT_STARTED, MilestoneStatus.fromRaw("BAD"))
        assertEquals(IntegrationStatus.NOT_CONNECTED, IntegrationStatus.fromRaw("CONNECTED_FAKE"))
        assertEquals(PlatformId.GITHUB, PlatformId.fromRaw("UNKNOWN"))
    }

    @Test
    fun starterTemplates_coverPermanentMonthlyAndSevenBrilliantPhases() {
        assertEquals(5, StarterTemplates.permanentTasks.size)
        assertEquals(5, StarterTemplates.monthlyTasks.size)
        assertTrue(StarterTemplates.permanentTasks.all { it.category == TaskCategory.PERMANENT })
        assertTrue(StarterTemplates.monthlyTasks.all { it.category == TaskCategory.MONTHLY })
        assertEquals(7, StarterTemplates.brilliantMilestones.size)
        assertEquals((1L..7L).toList(), StarterTemplates.brilliantMilestones.map { it.phaseNumber })
        assertEquals("brilliant_re", BRILLIANT_PROJECT_ID)
    }

    @Test
    fun detectRequiresApproval_flagsGithubAndCareerExternalDrafts() {
        val repo = MultiAgentAiRepository()
        assertNotNull(repo.detectRequiresApproval(AgentId.GITHUB, "push README", "Here is a draft"))
        assertNotNull(repo.detectRequiresApproval(AgentId.CAREER, "post to LinkedIn", "Draft post"))
        assertNull(repo.detectRequiresApproval(AgentId.STUDY, "explain recursion", "Recursion is..."))
    }
}
