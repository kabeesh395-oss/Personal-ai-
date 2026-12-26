package com.example.data

/**
 * Keep an operation tied to the identity that opened its workspace.
 * The caller must recheck before a delayed request or persistence operation.
 */
internal fun requireWorkspaceOwner(expectedUid: String, currentUid: String?): String {
    check(expectedUid.isNotBlank() && expectedUid == currentUid) {
        "Workspace account changed. Sign in again."
    }
    return expectedUid
}

