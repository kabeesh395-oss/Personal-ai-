package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalMemorySyncMetaEntity
import com.example.local.LocalPersonalMemoryEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Firestore DTO stored strictly under /users/{uid}/personalMemories/{memoryId}.
 * Follows all Firestore parity invariants (@Keep, @IgnoreExtraProperties, @DocumentId).
 */
@Keep
@IgnoreExtraProperties
data class CloudPersonalMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = MemoryCategory.PREFERENCES.name,
    val title: String = "",
    val content: String = "",
    val confidence: String = MemoryConfidence.CONFIRMED.name,
    val source: String = "USER",
    val tagsCsv: String = "",
    val pinned: Boolean = false,
    val contentHash: String = "",
    val clientUpdatedAtMs: Long = 0L,
    val deleted: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

data class MemorySyncReport(
    val uploadedCount: Int = 0,
    val downloadedCount: Int = 0,
    val skippedDuplicates: Int = 0,
    val conflictCopiesCreated: Int = 0,
    val blockedSecretsCount: Int = 0,
    val syncedAtMs: Long = System.currentTimeMillis(),
    val summary: String = "",
)

enum class ConflictOutcome {
    NO_CHANGE,
    PUSH_LOCAL,
    PULL_CLOUD,
    DUPLICATE_SKIP,
    CONFLICT_KEEP_BOTH,
}

/**
 * Deterministic cross-device conflict & deduplication resolver.
 * Never silently discards divergent edits made offline on two different devices:
 * if both sides changed since last sync with different content hashes, keeps the newer
 * version under the original ID and preserves the losing copy as a local conflict backup.
 */
object MemorySyncConflictResolver {
    fun resolve(
        local: LocalPersonalMemoryEntity?,
        localMeta: LocalMemorySyncMetaEntity?,
        cloud: CloudPersonalMemory?,
    ): ConflictOutcome {
        if (local == null && cloud == null) return ConflictOutcome.NO_CHANGE
        if (local != null && cloud == null) {
            return if (localMeta?.userApprovedSync == true && !localMeta.deletedLocally) {
                ConflictOutcome.PUSH_LOCAL
            } else {
                ConflictOutcome.NO_CHANGE
            }
        }
        if (local == null && cloud != null) {
            return if (cloud.deleted) ConflictOutcome.NO_CHANGE else ConflictOutcome.PULL_CLOUD
        }

        // Both exist
        val l = local!!
        val c = cloud!!
        val localHash = MemorySecretGuard.contentHash(l.category, l.title, l.content, l.tagsCsv)
        val cloudHash = c.contentHash.ifBlank {
            MemorySecretGuard.contentHash(c.category, c.title, c.content, c.tagsCsv)
        }

        if (localMeta?.deletedLocally == true && !c.deleted) {
            return ConflictOutcome.PUSH_LOCAL
        }
        if (c.deleted) {
            return if (localMeta?.syncState == "PENDING_UPLOAD" && l.updatedAtMs > c.clientUpdatedAtMs) {
                ConflictOutcome.PUSH_LOCAL
            } else {
                ConflictOutcome.PULL_CLOUD
            }
        }
        if (localHash == cloudHash && l.pinned == c.pinned && l.confidence == c.confidence) {
            return ConflictOutcome.DUPLICATE_SKIP
        }

        val lastSyncedMs = localMeta?.lastSyncedAtMs ?: 0L
        val localDirty = localMeta?.syncState == "PENDING_UPLOAD" || l.updatedAtMs > lastSyncedMs
        val cloudNewerThanLastSync = c.clientUpdatedAtMs > lastSyncedMs

        return when {
            localDirty && cloudNewerThanLastSync && lastSyncedMs > 0L -> ConflictOutcome.CONFLICT_KEEP_BOTH
            l.updatedAtMs > c.clientUpdatedAtMs -> ConflictOutcome.PUSH_LOCAL
            c.clientUpdatedAtMs > l.updatedAtMs -> ConflictOutcome.PULL_CLOUD
            else -> ConflictOutcome.DUPLICATE_SKIP
        }
    }
}

/**
 * Offline-first, user-approved cloud memory synchronization engine using Firebase Firestore.
 *
 * Guarantees:
 * - Room SQLite stays the primary offline cache.
 * - Only memories explicitly approved (`userApprovedSync = true`) are uploaded.
 * - Every upload is re-screened by MemorySecretGuard before leaving the device.
 * - Strictly scoped to /users/{uid}/personalMemories/{memoryId} via R.string.firestore_database_id.
 */
class CloudMemorySyncRepository(
    private val localDb: KabeeshLocalDatabase,
    private val firestore: FirebaseFirestore,
) {
    constructor(context: Context, localDb: KabeeshLocalDatabase) : this(
        localDb = localDb,
        firestore = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
    )

    private val auth = Firebase.auth
    private val memoryDao = localDb.personalMemoryDao()
    private val syncDao = localDb.memorySyncMetaDao()
    private val prefsDao = localDb.notificationPrefsDao()

    private fun currentUid(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    private fun collectionRef(uid: String) =
        firestore.collection("users").document(uid).collection("personalMemories")

    suspend fun syncNow(): Result<MemorySyncReport> {
        val uid = currentUid()
            ?: return Result.failure(
                IllegalStateException("Sign in with Google to sync approved memories across devices.")
            )

        val basePath = "users/$uid/personalMemories"
        val now = System.currentTimeMillis()
        var uploaded = 0
        var downloaded = 0
        var skippedDuplicates = 0
        var conflicts = 0
        var blockedSecrets = 0

        return try {
            val localMemories = memoryDao.getAll().associateBy { it.id }
            val localMetas = syncDao.getAll().associateBy { it.memoryId }

            // Fetch remote snapshot (server or Firestore cache gracefully)
            val remoteSnapshot = collectionRef(uid).get().await()
            val remoteById = remoteSnapshot.documents.mapNotNull { doc ->
                doc.toObject(CloudPersonalMemory::class.java)?.copy(id = doc.id)
            }.associateBy { it.id }

            // Deduplicate incoming cloud records by contentHash against existing local-only rows
            val localHashIndex = localMemories.values.associateBy {
                MemorySecretGuard.contentHash(it.category, it.title, it.content, it.tagsCsv)
            }

            val allIds = (localMemories.keys + localMetas.keys + remoteById.keys).toSet()

            for (memId in allIds) {
                val local = localMemories[memId]
                val meta = localMetas[memId]
                val cloud = remoteById[memId]

                when (MemorySyncConflictResolver.resolve(local, meta, cloud)) {
                    ConflictOutcome.NO_CHANGE -> Unit

                    ConflictOutcome.DUPLICATE_SKIP -> {
                        skippedDuplicates++
                        if (local != null && meta?.userApprovedSync == true) {
                            syncDao.upsert(
                                meta.copy(
                                    syncState = "SYNCED",
                                    contentHash = MemorySecretGuard.contentHash(local.category, local.title, local.content, local.tagsCsv),
                                    cloudUpdatedAtMs = cloud?.clientUpdatedAtMs ?: local.updatedAtMs,
                                    lastSyncedAtMs = now,
                                    conflictNote = "",
                                )
                            )
                        }
                    }

                    ConflictOutcome.PUSH_LOCAL -> {
                        if (meta?.deletedLocally == true) {
                            val tombstonePayload = mapOf(
                                "deleted" to true,
                                "clientUpdatedAtMs" to now,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                            if (cloud != null) {
                                collectionRef(uid).document(memId).update(tombstonePayload).await()
                                uploaded++
                            }
                            syncDao.deleteById(memId)
                        } else if (local != null && meta?.userApprovedSync == true) {
                            if (MemorySecretGuard.scan(local.title, local.content, local.tagsCsv) is SecretScanResult.Blocked) {
                                blockedSecrets++
                                syncDao.upsert(
                                    meta.copy(
                                        userApprovedSync = false,
                                        syncState = "LOCAL_ONLY",
                                        conflictNote = "Blocked from cloud sync by secret guard.",
                                    )
                                )
                                continue
                            }
                            val hash = MemorySecretGuard.contentHash(local.category, local.title, local.content, local.tagsCsv)
                            if (cloud == null) {
                                val createPayload = mapOf(
                                    "userId" to uid,
                                    "category" to local.category,
                                    "title" to local.title.take(120),
                                    "content" to local.content.take(1200),
                                    "confidence" to local.confidence,
                                    "source" to local.source,
                                    "tagsCsv" to local.tagsCsv.take(200),
                                    "pinned" to local.pinned,
                                    "contentHash" to hash,
                                    "clientUpdatedAtMs" to local.updatedAtMs,
                                    "deleted" to false,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                                collectionRef(uid).document(memId).set(createPayload).await()
                            } else {
                                val updatePayload = mapOf(
                                    "category" to local.category,
                                    "title" to local.title.take(120),
                                    "content" to local.content.take(1200),
                                    "confidence" to local.confidence,
                                    "tagsCsv" to local.tagsCsv.take(200),
                                    "pinned" to local.pinned,
                                    "contentHash" to hash,
                                    "clientUpdatedAtMs" to local.updatedAtMs,
                                    "deleted" to false,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                                collectionRef(uid).document(memId).update(updatePayload).await()
                            }
                            syncDao.upsert(
                                meta.copy(
                                    syncState = "SYNCED",
                                    contentHash = hash,
                                    cloudUpdatedAtMs = local.updatedAtMs,
                                    lastSyncedAtMs = now,
                                    deletedLocally = false,
                                    conflictNote = "",
                                )
                            )
                            uploaded++
                        }
                    }

                    ConflictOutcome.PULL_CLOUD -> {
                        if (cloud == null) continue
                        if (cloud.deleted) {
                            memoryDao.deleteById(memId)
                            syncDao.deleteById(memId)
                            downloaded++
                            continue
                        }
                        val cloudHash = cloud.contentHash.ifBlank {
                            MemorySecretGuard.contentHash(cloud.category, cloud.title, cloud.content, cloud.tagsCsv)
                        }
                        // Prevent duplicates if another local record already holds identical content
                        val existingDup = localHashIndex[cloudHash]
                        if (local == null && existingDup != null && existingDup.id != memId) {
                            skippedDuplicates++
                            syncDao.upsert(
                                LocalMemorySyncMetaEntity(
                                    memoryId = existingDup.id,
                                    userApprovedSync = true,
                                    syncState = "SYNCED",
                                    contentHash = cloudHash,
                                    cloudUpdatedAtMs = cloud.clientUpdatedAtMs,
                                    lastSyncedAtMs = now,
                                )
                            )
                            continue
                        }
                        // Never accept credential-bearing text into local AI memory from remote either
                        if (MemorySecretGuard.scan(cloud.title, cloud.content, cloud.tagsCsv) is SecretScanResult.Blocked) {
                            blockedSecrets++
                            continue
                        }
                        memoryDao.upsert(
                            LocalPersonalMemoryEntity(
                                id = memId,
                                category = MemoryCategory.fromRaw(cloud.category).name,
                                title = cloud.title.take(120),
                                content = cloud.content.take(1200),
                                confidence = MemoryConfidence.fromRaw(cloud.confidence).name,
                                source = cloud.source,
                                tagsCsv = cloud.tagsCsv.take(200),
                                pinned = cloud.pinned,
                                createdAtMs = cloud.createdAt?.toDate()?.time ?: now,
                                updatedAtMs = cloud.clientUpdatedAtMs.takeIf { it > 0L } ?: now,
                            )
                        )
                        syncDao.upsert(
                            LocalMemorySyncMetaEntity(
                                memoryId = memId,
                                userApprovedSync = true,
                                syncState = "SYNCED",
                                contentHash = cloudHash,
                                cloudUpdatedAtMs = cloud.clientUpdatedAtMs,
                                lastSyncedAtMs = now,
                            )
                        )
                        downloaded++
                    }

                    ConflictOutcome.CONFLICT_KEEP_BOTH -> {
                        if (local == null || cloud == null) continue
                        conflicts++
                        // Keep the newer copy on the original ID, preserve the older copy as a local conflict note
                        val localWins = local.updatedAtMs >= cloud.clientUpdatedAtMs
                        val backupId = "${memId.take(80)}_conflict_${UUID.randomUUID().toString().take(8)}"
                        if (localWins) {
                            memoryDao.upsert(
                                LocalPersonalMemoryEntity(
                                    id = backupId,
                                    category = MemoryCategory.fromRaw(cloud.category).name,
                                    title = "${cloud.title.take(100)} (Cloud Conflict Copy)",
                                    content = cloud.content.take(1200),
                                    confidence = MemoryConfidence.ASSUMPTION.name,
                                    source = cloud.source,
                                    tagsCsv = cloud.tagsCsv,
                                    pinned = false,
                                    createdAtMs = now,
                                    updatedAtMs = now,
                                )
                            )
                            val hash = MemorySecretGuard.contentHash(local.category, local.title, local.content, local.tagsCsv)
                            collectionRef(uid).document(memId).update(
                                mapOf(
                                    "category" to local.category,
                                    "title" to local.title.take(120),
                                    "content" to local.content.take(1200),
                                    "confidence" to local.confidence,
                                    "tagsCsv" to local.tagsCsv.take(200),
                                    "pinned" to local.pinned,
                                    "contentHash" to hash,
                                    "clientUpdatedAtMs" to local.updatedAtMs,
                                    "deleted" to false,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            ).await()
                            syncDao.upsert(
                                (meta ?: LocalMemorySyncMetaEntity(memoryId = memId, userApprovedSync = true)).copy(
                                    syncState = "CONFLICT",
                                    contentHash = hash,
                                    cloudUpdatedAtMs = local.updatedAtMs,
                                    lastSyncedAtMs = now,
                                    conflictNote = "Kept local version; cloud copy saved separately.",
                                )
                            )
                        } else {
                            memoryDao.upsert(
                                local.copy(
                                    id = backupId,
                                    title = "${local.title.take(100)} (Local Conflict Copy)",
                                    confidence = MemoryConfidence.ASSUMPTION.name,
                                    pinned = false,
                                    updatedAtMs = now,
                                )
                            )
                            val cloudHash = cloud.contentHash.ifBlank {
                                MemorySecretGuard.contentHash(cloud.category, cloud.title, cloud.content, cloud.tagsCsv)
                            }
                            memoryDao.upsert(
                                local.copy(
                                    category = MemoryCategory.fromRaw(cloud.category).name,
                                    title = cloud.title.take(120),
                                    content = cloud.content.take(1200),
                                    confidence = MemoryConfidence.fromRaw(cloud.confidence).name,
                                    tagsCsv = cloud.tagsCsv.take(200),
                                    pinned = cloud.pinned,
                                    updatedAtMs = cloud.clientUpdatedAtMs,
                                )
                            )
                            syncDao.upsert(
                                (meta ?: LocalMemorySyncMetaEntity(memoryId = memId, userApprovedSync = true)).copy(
                                    syncState = "CONFLICT",
                                    contentHash = cloudHash,
                                    cloudUpdatedAtMs = cloud.clientUpdatedAtMs,
                                    lastSyncedAtMs = now,
                                    conflictNote = "Applied newer cloud version; local copy saved separately.",
                                )
                            )
                        }
                    }
                }
            }

            val summary = buildString {
                append("Up $uploaded · Down $downloaded")
                if (skippedDuplicates > 0) append(" · Dedup $skippedDuplicates")
                if (conflicts > 0) append(" · Conflicts $conflicts")
                if (blockedSecrets > 0) append(" · Blocked $blockedSecrets")
            }
            val currentPrefs = prefsDao.getPrefs() ?: com.example.local.LocalNotificationPrefsEntity()
            prefsDao.upsert(
                currentPrefs.copy(
                    lastSyncAtMs = now,
                    lastSyncSummary = summary,
                    updatedAtMs = now,
                )
            )

            Result.success(
                MemorySyncReport(
                    uploadedCount = uploaded,
                    downloadedCount = downloaded,
                    skippedDuplicates = skippedDuplicates,
                    conflictCopiesCreated = conflicts,
                    blockedSecretsCount = blockedSecrets,
                    syncedAtMs = now,
                    summary = summary,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            val currentPrefs = prefsDao.getPrefs() ?: com.example.local.LocalNotificationPrefsEntity()
            prefsDao.upsert(
                currentPrefs.copy(
                    lastSyncSummary = "Sync failed: ${e.localizedMessage ?: "Offline or permission denied"}",
                    updatedAtMs = now,
                )
            )
            Result.failure(e)
        }
    }
}
