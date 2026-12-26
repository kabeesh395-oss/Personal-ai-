package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Bind each repository to its workspace owner; late coroutine resumes must never retarget another UID. */
class WorkspaceRepository(private val db: FirebaseFirestore, private val ownerUid: String) {

    constructor(context: Context, ownerUid: String) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        ownerUid,
    )

    private val auth = Firebase.auth

    internal fun requireActiveOwner(): String = requireWorkspaceOwner(ownerUid, auth.currentUser?.uid)

    private fun requireUserId(): String = requireActiveOwner()

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        op: OperationType,
        path: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    requireActiveOwner()
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeTasks(): Flow<List<WorkspaceTask>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tasks"
        emitAll(
            userDoc(uid).collection("tasks")
                .snapshots()
                .map { snapshot ->
                    requireActiveOwner()
                    snapshot.toObjects(
                        WorkspaceTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeStudyMilestones(): Flow<List<StudyMilestone>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/studyMilestones"
        emitAll(
            userDoc(uid).collection("studyMilestones")
                .orderBy("phaseNumber", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    requireActiveOwner()
                    snapshot.toObjects(
                        StudyMilestone::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeIntegrations(): Flow<List<PlatformIntegration>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/integrations"
        emitAll(
            userDoc(uid).collection("integrations")
                .snapshots()
                .map { snapshot ->
                    requireActiveOwner()
                    snapshot.toObjects(
                        PlatformIntegration::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeChatMessages(): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chatMessages"
        emitAll(
            userDoc(uid).collection("chatMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(200)
                .snapshots()
                .map { snapshot ->
                    requireActiveOwner()
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        var path = "users/$ownerUid"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser?.takeIf { it.uid == uid }
                ?: throw IllegalStateException("Workspace account changed. Sign in again.")
            val docRef = userDoc(uid)
            path = docRef.path
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeDisplayName = (user?.displayName?.takeIf { it.isNotBlank() } ?: "Personal AI user")
                    .take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeDisplayName,
                    "email" to user?.email?.take(200),
                    "activeMonthKey" to currentMonthKey(),
                    "approvalRequiredDefault" to true,
                    "starterSeeded" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        displayName: String,
        approvalRequiredDefault: Boolean,
    ): Result<Unit> {
        var path = "users/$ownerUid"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(120)
            require(cleanName.isNotEmpty()) { "Display name cannot be blank." }
            val docRef = userDoc(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "displayName" to cleanName,
                    "approvalRequiredDefault" to approvalRequiredDefault,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterTemplates(activeMonthKey: String): Result<Int> {
        var path = "users/$ownerUid"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val tasksCol = userDoc(uid).collection("tasks")
            val milestonesCol = userDoc(uid).collection("studyMilestones")
            val integrationsCol = userDoc(uid).collection("integrations")

            val existingTasks = tasksCol.get().await().documents.map { it.id }.toSet()
            val existingMilestones = milestonesCol.get().await().documents.map { it.id }.toSet()
            val existingIntegrations = integrationsCol.get().await().documents.map { it.id }.toSet()

            val batch = db.batch()
            var createdCount = 0

            StarterTemplates.permanentTasks.forEach { seed ->
                if (seed.id !in existingTasks) {
                    val data = mapOf(
                        "userId" to uid,
                        "title" to seed.title,
                        "description" to seed.description,
                        "category" to seed.category.name,
                        "recurrence" to seed.recurrence.name,
                        "priority" to seed.priority.name,
                        "completed" to false,
                        "paused" to false,
                        "archived" to false,
                        "monthKey" to "",
                        "streakCount" to 0L,
                        "bestStreak" to 0L,
                        "assignedAgent" to seed.agent.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(tasksCol.document(seed.id), data)
                    createdCount++
                }
            }

            StarterTemplates.monthlyTasks.forEach { seed ->
                val docId = "${seed.id}_${activeMonthKey.replace("-", "_")}"
                if (docId !in existingTasks) {
                    val data = mapOf(
                        "userId" to uid,
                        "title" to seed.title,
                        "description" to seed.description,
                        "category" to seed.category.name,
                        "recurrence" to seed.recurrence.name,
                        "priority" to seed.priority.name,
                        "completed" to false,
                        "paused" to false,
                        "archived" to false,
                        "monthKey" to activeMonthKey,
                        "streakCount" to 0L,
                        "bestStreak" to 0L,
                        "assignedAgent" to seed.agent.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(tasksCol.document(docId), data)
                    createdCount++
                }
            }

            StarterTemplates.brilliantMilestones.forEach { seed ->
                if (seed.id !in existingMilestones) {
                    val data = mapOf(
                        "userId" to uid,
                        "projectId" to BRILLIANT_PROJECT_ID,
                        "phaseNumber" to seed.phaseNumber,
                        "title" to seed.title,
                        "summary" to seed.summary,
                        "status" to MilestoneStatus.NOT_STARTED.name,
                        "notes" to "",
                        "deliverables" to seed.deliverables,
                        "completedDeliverables" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(milestonesCol.document(seed.id), data)
                    createdCount++
                }
            }

            PlatformId.entries.forEach { platform ->
                val docId = platform.name.lowercase()
                if (docId !in existingIntegrations) {
                    val data = mapOf(
                        "userId" to uid,
                        "platform" to platform.name,
                        "handle" to "",
                        "connectionStatus" to IntegrationStatus.NOT_CONNECTED.name,
                        "requireApproval" to true,
                        "notes" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(integrationsCol.document(docId), data)
                    createdCount++
                }
            }

            batch.update(
                userDoc(uid),
                mapOf(
                    "starterSeeded" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(createdCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createTask(
        title: String,
        description: String?,
        category: TaskCategory,
        recurrence: TaskRecurrence,
        customDays: String?,
        priority: TaskPriority,
        monthKey: String,
        deadline: String?,
        assignedAgent: AgentId,
    ): Result<Unit> {
        var path = "users/$ownerUid/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val docRef = userDoc(uid).collection("tasks").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "description" to description?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                "category" to category.name,
                "recurrence" to if (category == TaskCategory.MONTHLY) TaskRecurrence.NONE.name else recurrence.name,
                "customDays" to customDays?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
                "priority" to priority.name,
                "completed" to false,
                "paused" to false,
                "archived" to false,
                "monthKey" to if (category == TaskCategory.MONTHLY) monthKey.take(7) else "",
                "deadline" to deadline?.trim()?.take(20)?.takeIf { it.isNotEmpty() },
                "streakCount" to 0L,
                "bestStreak" to 0L,
                "assignedAgent" to assignedAgent.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        taskId: String,
        title: String,
        description: String?,
        recurrence: TaskRecurrence,
        customDays: String?,
        priority: TaskPriority,
        deadline: String?,
        assignedAgent: AgentId,
    ): Result<Unit> {
        var path = "users/$ownerUid/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID is required." }
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val docRef = userDoc(uid).collection("tasks").document(taskId)
            path = docRef.path
            val payload = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "recurrence" to recurrence.name,
                "priority" to priority.name,
                "assignedAgent" to assignedAgent.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            description?.trim()?.take(1000)?.let { payload["description"] = it }
            customDays?.trim()?.take(80)?.let { payload["customDays"] = it }
            deadline?.trim()?.take(20)?.let { payload["deadline"] = it }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(task: WorkspaceTask): Result<Unit> {
        var path = "users/$ownerUid/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("tasks").document(task.id)
            path = docRef.path
            val newCompleted = !task.completed
            val today = currentDateKey()
            val newStreak: Long
            val newBest: Long
            val newLastDate: String?
            if (task.categoryEnum == TaskCategory.PERMANENT) {
                if (newCompleted) {
                    val alreadyCountedToday = task.lastCompletedDate == today
                    newStreak = if (alreadyCountedToday) task.streakCount else task.streakCount + 1L
                    newBest = maxOf(task.bestStreak, newStreak)
                    newLastDate = today
                } else {
                    newStreak = if (task.lastCompletedDate == today) maxOf(0L, task.streakCount - 1L) else task.streakCount
                    newBest = task.bestStreak
                    newLastDate = if (task.lastCompletedDate == today) "" else task.lastCompletedDate
                }
            } else {
                newStreak = task.streakCount
                newBest = task.bestStreak
                newLastDate = if (newCompleted) today else task.lastCompletedDate
            }

            val updates = mutableMapOf<String, Any>(
                "completed" to newCompleted,
                "streakCount" to newStreak,
                "bestStreak" to newBest,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (newLastDate != null) {
                updates["lastCompletedDate"] = newLastDate
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskPaused(task: WorkspaceTask): Result<Unit> {
        var path = "users/$ownerUid/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("tasks").document(task.id)
            path = docRef.path
            docRef.update(
                mapOf(
                    "paused" to !task.paused,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "users/$ownerUid/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("tasks").document(taskId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Archives ONLY active MONTHLY tasks and starts a fresh monthly cycle key.
     * PERMANENT tasks are strictly untouched.
     */
    suspend fun archiveMonthAndStartNewCycle(
        currentMonthKey: String,
        targetMonthKey: String,
        createTemplateTasksForNewMonth: Boolean,
    ): Result<Int> {
        var path = "users/$ownerUid/tasks"
        return try {
            val uid = requireUserId()
            val tasksCol = userDoc(uid).collection("tasks")
            val activeMonthlyDocs = tasksCol.get().await().documents.filter { doc ->
                doc.getString("category") == TaskCategory.MONTHLY.name &&
                    doc.getBoolean("archived") != true
            }
            val batch = db.batch()
            activeMonthlyDocs.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "archived" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            if (createTemplateTasksForNewMonth) {
                StarterTemplates.monthlyTasks.forEach { seed ->
                    val newDocId = "${seed.id}_${targetMonthKey.replace("-", "_")}_${System.currentTimeMillis() % 10000}"
                    batch.set(
                        tasksCol.document(newDocId),
                        mapOf(
                            "userId" to uid,
                            "title" to seed.title,
                            "description" to seed.description,
                            "category" to TaskCategory.MONTHLY.name,
                            "recurrence" to TaskRecurrence.NONE.name,
                            "priority" to seed.priority.name,
                            "completed" to false,
                            "paused" to false,
                            "archived" to false,
                            "monthKey" to targetMonthKey,
                            "streakCount" to 0L,
                            "bestStreak" to 0L,
                            "assignedAgent" to seed.agent.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            batch.update(
                userDoc(uid),
                mapOf(
                    "activeMonthKey" to targetMonthKey,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(activeMonthlyDocs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMilestone(
        milestone: StudyMilestone,
        status: MilestoneStatus,
        notes: String,
        completedDeliverables: List<String>,
    ): Result<Unit> {
        var path = "users/$ownerUid/studyMilestones/${milestone.id}"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("studyMilestones").document(milestone.id)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "notes" to notes.take(4000),
                    "completedDeliverables" to completedDeliverables.take(20),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveIntegrationConfig(
        platform: PlatformId,
        handle: String,
        profileUrl: String?,
        requireApproval: Boolean,
        notes: String,
    ): Result<Unit> {
        val docId = platform.name.lowercase()
        var path = "users/$ownerUid/integrations/$docId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("integrations").document(docId)
            path = docRef.path
            val cleanHandle = handle.trim().take(120)
            val cleanUrl = profileUrl?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val status = if (cleanHandle.isNotEmpty() || cleanUrl != null) {
                IntegrationStatus.PROFILE_LINKED_ONLY.name
            } else {
                IntegrationStatus.NOT_CONNECTED.name
            }
            val exists = docRef.get().await().exists()
            if (exists) {
                val updates = mutableMapOf<String, Any>(
                    "handle" to cleanHandle,
                    "connectionStatus" to status,
                    "requireApproval" to requireApproval,
                    "notes" to notes.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (cleanUrl != null) updates["profileUrl"] = cleanUrl
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "platform" to platform.name,
                    "handle" to cleanHandle,
                    "profileUrl" to cleanUrl,
                    "connectionStatus" to status,
                    "requireApproval" to requireApproval,
                    "notes" to notes.trim().take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveChatMessage(
        agentId: AgentId,
        role: MessageRole,
        content: String,
        requiresApproval: Boolean,
        approvalNote: String?,
    ): Result<Unit> {
        var path = "users/$ownerUid/chatMessages"
        return try {
            val uid = requireUserId()
            val cleanContent = content.trim().take(16000)
            require(cleanContent.isNotEmpty()) { "Message content cannot be blank." }
            val docRef = userDoc(uid).collection("chatMessages").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "agentId" to agentId.name,
                "role" to role.name,
                "content" to cleanContent,
                "requiresApproval" to requiresApproval,
                "approvalNote" to approvalNote?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(): Result<Unit> {
        var path = "users/$ownerUid/chatMessages"
        return try {
            val uid = requireUserId()
            val docs = userDoc(uid).collection("chatMessages").get().await().documents
            if (docs.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            docs.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
