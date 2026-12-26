package com.example

import com.example.data.requireWorkspaceOwner
import org.junit.Assert.*
import org.junit.Test

class WorkspaceOwnerGuardTest {
    @Test fun activeOwnerIsReturnedUnchanged() {
        assertEquals("synthetic-a", requireWorkspaceOwner("synthetic-a", "synthetic-a"))
    }

    @Test fun signOutOrAccountSwitchCannotRetargetAnExistingWorkspace() {
        for (current in listOf(null, "", "synthetic-b")) {
            val failure = runCatching { requireWorkspaceOwner("synthetic-a", current) }.exceptionOrNull()
            assertTrue(failure is IllegalStateException)
            assertEquals("Workspace account changed. Sign in again.", failure?.message)
        }
        assertTrue(runCatching { requireWorkspaceOwner("", "") }.isFailure)
    }
}
