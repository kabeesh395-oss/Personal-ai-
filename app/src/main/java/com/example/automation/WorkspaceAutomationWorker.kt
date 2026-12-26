package com.example.automation

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.AgentId
import com.example.data.CloudMemorySyncRepository
import com.example.data.DailyAssistantEngine
import com.example.data.DevToPublicRepository
import com.example.data.EligibilityMatcher
import com.example.data.currentDateKey
import com.example.data.currentMonthKey
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalAgentActivityEntity
import com.example.local.LocalNotificationPrefsEntity
import com.example.local.LocalWorkspaceRepository
import com.example.local.Phase2And3Repository
import com.example.notifications.KabeeshNotificationManager
import com.example.notifications.NotificationCategory
import com.example.study.StudyPersonalizationEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Pure helper to determine whether a background automation job already executed for a dedupe key today.
 */
object AutomationDedupeGuard {
    fun buildDailyKey(jobPrefix: String, dateKey: String): String = "${jobPrefix}_${dateKey}"

    fun alreadyCompletedToday(
        recentLogs: List<LocalAgentActivityEntity>,
        dedupeKey: String,
    ): Boolean = recentLogs.any { it.dedupeKey == dedupeKey && it.status == "COMPLETED" }
}

/**
 * Periodic / manual background worker handling:
 * - Permanent recurring task check
 * - Monthly task cycle refresh check
 * - Saved opportunity deadline checks (<= 7d / <= 1d)
 * - Deduplicated Daily Assistant Brief generation
 * - Android notifications (only when enabled & permitted)
 *
 * Honest caveat: Android Doze & OEM battery optimizers may defer WorkManager jobs;
 * exact-to-the-minute delivery is not guaranteed.
 */
class DailyBriefAndMaintenanceWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val forceManual = inputData.getBoolean(KEY_FORCE_MANUAL, false)
        val db = KabeeshLocalDatabase.getInstance(applicationContext)
        val localRepo = LocalWorkspaceRepository(db)
        val prefsDao = db.notificationPrefsDao()
        val activityDao = db.agentControlDao()
        val today = currentDateKey()
        val monthKey = currentMonthKey()
        val dedupeKey = AutomationDedupeGuard.buildDailyKey("daily_maintenance", today)
        val now = System.currentTimeMillis()

        val prefs = prefsDao.getPrefs() ?: LocalNotificationPrefsEntity()
        if (!forceManual && !prefs.backgroundAutomationEnabled) {
            return Result.success()
        }

        return try {
            val recentLogs = activityDao.observeActivityLog().first()
            if (!forceManual && AutomationDedupeGuard.alreadyCompletedToday(recentLogs, dedupeKey)) {
                return Result.success()
            }

            // 1. Ensure monthly cycle refresh if YYYY-MM rolled over
            localRepo.ensureInitialized()
            val meta = db.metaDao().getMeta()
            var cycleRefreshed = false
            if (meta != null && meta.activeMonthKey != monthKey) {
                localRepo.archiveMonthAndRollOver(targetMonthKey = monthKey, createStarterTasks = false)
                cycleRefreshed = true
            }

            // 2. Inspect real tasks, opportunities, mistakes, repos, and memories
            val tasks = db.taskDao().observeAllTasks().first().map { it.toDomain() }
            val pendingPerm = tasks.count { !it.archived && !it.paused && !it.completed && it.category == "PERMANENT" }
            val pendingMonthly = tasks.count { !it.archived && !it.completed && it.category == "MONTHLY" }
            val opportunities = db.opportunityDao().observeAll().first()
            val dueSoonOpps = opportunities.filter { opp ->
                val days = EligibilityMatcher.daysUntilDeadline(opp.deadline, today)
                opp.trackerStatus !in setOf("ARCHIVED", "REJECTED") && days != null && days in 0..7
            }
            val progressMap = db.studyDao().observeAllProgress().first().associate { it.lessonId to it.toDomain() }
            val mistakes = db.studyMistakeDao().getUnresolved()
            val studyPlan = StudyPersonalizationEngine.buildPlan(progressMap, mistakes)
            val repos = db.monitoredRepoDao().observeAll().first()
            val memories = db.personalMemoryDao().getAll()

            val brief = DailyAssistantEngine.buildDailyBrief(
                tasks = tasks,
                opportunities = opportunities,
                studyPlan = studyPlan,
                monitoredRepos = repos,
                activityLog = recentLogs,
                memories = memories,
                todayDate = today,
            )

            // 3. Fire real Android notifications honestly (respecting prefs + Android 13+ permission)
            val summaryText = buildString {
                append("Pending: $pendingPerm daily, $pendingMonthly monthly")
                if (dueSoonOpps.isNotEmpty()) append(" · ${dueSoonOpps.size} deadline(s) in 7d")
                if (cycleRefreshed) append(" · Refreshed cycle $monthKey")
                if (brief.studyRecommendations.isNotEmpty()) {
                    append(" · Study: ${brief.studyRecommendations.first().title}")
                }
            }

            KabeeshNotificationManager.sendNotification(
                context = applicationContext,
                db = db,
                category = NotificationCategory.DAILY_BRIEF,
                title = "Personal AI Daily Brief",
                body = summaryText,
                prefsOverride = prefs,
            )

            if (dueSoonOpps.isNotEmpty()) {
                val top = dueSoonOpps.first()
                KabeeshNotificationManager.sendNotification(
                    context = applicationContext,
                    db = db,
                    category = NotificationCategory.DEADLINE,
                    title = "Upcoming Deadline: ${top.title}",
                    body = "${dueSoonOpps.size} saved opportunity(s) due within 7 days. Earliest: ${top.deadline}.",
                    prefsOverride = prefs,
                )
            }

            if (pendingPerm > 0 && prefs.pendingTasksEnabled) {
                KabeeshNotificationManager.sendNotification(
                    context = applicationContext,
                    db = db,
                    category = NotificationCategory.TASK,
                    title = "$pendingPerm daily habit(s) waiting",
                    body = "Protect your streak — check your Permanent Tasks tab.",
                    prefsOverride = prefs,
                )
            }

            if (mistakes.isNotEmpty() && prefs.studyRemindersEnabled) {
                KabeeshNotificationManager.sendNotification(
                    context = applicationContext,
                    db = db,
                    category = NotificationCategory.STUDY,
                    title = "Study reminder: ${mistakes.first().stepTitle}",
                    body = "${mistakes.size} weak topic(s) ready for quick revision.",
                    prefsOverride = prefs,
                )
            }

            // 4. Record honest execution log & update prefs
            activityDao.upsertActivity(
                LocalAgentActivityEntity(
                    id = UUID.randomUUID().toString(),
                    agentId = AgentId.MANAGER.name,
                    triggerType = if (forceManual) "MANUAL" else "SCHEDULED",
                    dedupeKey = dedupeKey,
                    title = "Daily Brief & Maintenance",
                    status = "COMPLETED",
                    summary = summaryText,
                    createdAtMs = now,
                    finishedAtMs = System.currentTimeMillis(),
                )
            )
            prefsDao.upsert(
                prefs.copy(
                    lastBriefGeneratedDate = today,
                    lastAutomationRunAtMs = System.currentTimeMillis(),
                    lastAutomationSummary = summaryText,
                    updatedAtMs = System.currentTimeMillis(),
                )
            )
            Result.success()
        } catch (e: Exception) {
            activityDao.upsertActivity(
                LocalAgentActivityEntity(
                    id = UUID.randomUUID().toString(),
                    agentId = AgentId.MANAGER.name,
                    triggerType = if (forceManual) "MANUAL" else "SCHEDULED",
                    dedupeKey = "${dedupeKey}_err",
                    title = "Daily Brief & Maintenance failed",
                    status = "FAILED",
                    summary = "Background check encountered an error.",
                    errorMessage = e.localizedMessage ?: "Unknown error",
                    createdAtMs = now,
                    finishedAtMs = System.currentTimeMillis(),
                )
            )
            KabeeshNotificationManager.sendNotification(
                context = applicationContext,
                db = db,
                category = NotificationCategory.FAILURE,
                title = "Background Check Failed",
                body = e.localizedMessage ?: "Check Agent Activity log for details.",
                prefsOverride = prefs,
            )
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_FORCE_MANUAL = "force_manual"
    }
}

/**
 * Connected-network background worker handling:
 * - Cross-device cloud memory sync (only if signed in with Firebase Auth)
 * - Research Agent public Dev.to feed discovery check
 * - Failure alerts & safe retry backoff
 */
class ResearchAndSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val forceManual = inputData.getBoolean(DailyBriefAndMaintenanceWorker.KEY_FORCE_MANUAL, false)
        val db = KabeeshLocalDatabase.getInstance(applicationContext)
        val prefsDao = db.notificationPrefsDao()
        val activityDao = db.agentControlDao()
        val today = currentDateKey()
        val dedupeKey = AutomationDedupeGuard.buildDailyKey("research_sync", today)
        val now = System.currentTimeMillis()

        val prefs = prefsDao.getPrefs() ?: LocalNotificationPrefsEntity()
        if (!forceManual && !prefs.backgroundAutomationEnabled) {
            return Result.success()
        }

        return try {
            val recentLogs = activityDao.observeActivityLog().first()
            if (!forceManual && AutomationDedupeGuard.alreadyCompletedToday(recentLogs, dedupeKey)) {
                return Result.success()
            }

            val parts = mutableListOf<String>()

            // 1. Sync user-approved personal memories when genuinely signed in
            val user = runCatching { Firebase.auth.currentUser }.getOrNull()
            if (user != null) {
                val syncRepo = CloudMemorySyncRepository(applicationContext, db)
                val syncRes = syncRepo.syncNow()
                if (syncRes.isSuccess) {
                    parts.add("Memory sync: ${syncRes.getOrThrow().summary}")
                } else {
                    parts.add("Memory sync deferred: ${syncRes.exceptionOrNull()?.localizedMessage ?: "error"}")
                }
            } else {
                parts.add("Memory sync skipped (local-only mode)")
            }

            // 2. Refresh public Dev.to articles safely (no auth/keys required)
            val hubRepo = Phase2And3Repository(db)
            val feedRes = DevToPublicRepository().fetchPublicArticles(tag = "ai").map { list ->
                list.take(6).onEach { article -> hubRepo.saveDevToArticle(article) }
            }
            if (feedRes.isSuccess) {
                val count = feedRes.getOrThrow().size
                parts.add("Refreshed $count public AI articles")
                if (count > 0) {
                    KabeeshNotificationManager.sendNotification(
                        context = applicationContext,
                        db = db,
                        category = NotificationCategory.OPPORTUNITY,
                        title = "Research Agent updated feed",
                        body = "Fetched $count latest public AI/developer articles from Dev.to.",
                        prefsOverride = prefs,
                    )
                }
            } else {
                parts.add("Public feed skipped (${feedRes.exceptionOrNull()?.localizedMessage ?: "offline"})")
            }

            val summary = parts.joinToString(" · ")
            activityDao.upsertActivity(
                LocalAgentActivityEntity(
                    id = UUID.randomUUID().toString(),
                    agentId = AgentId.RESEARCH.name,
                    triggerType = if (forceManual) "MANUAL" else "SCHEDULED",
                    dedupeKey = dedupeKey,
                    title = "Research & Cloud Sync",
                    status = "COMPLETED",
                    summary = summary,
                    createdAtMs = now,
                    finishedAtMs = System.currentTimeMillis(),
                )
            )
            Result.success()
        } catch (e: Exception) {
            activityDao.upsertActivity(
                LocalAgentActivityEntity(
                    id = UUID.randomUUID().toString(),
                    agentId = AgentId.RESEARCH.name,
                    triggerType = if (forceManual) "MANUAL" else "SCHEDULED",
                    dedupeKey = "${dedupeKey}_err",
                    title = "Research & Sync failed",
                    status = "FAILED",
                    summary = "Connected background job failed.",
                    errorMessage = e.localizedMessage ?: "Unknown error",
                    createdAtMs = now,
                    finishedAtMs = System.currentTimeMillis(),
                )
            )
            KabeeshNotificationManager.sendNotification(
                context = applicationContext,
                db = db,
                category = NotificationCategory.FAILURE,
                title = "Research / Sync Job Failed",
                body = e.localizedMessage ?: "Will retry when battery & network allow.",
                prefsOverride = prefs,
            )
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
