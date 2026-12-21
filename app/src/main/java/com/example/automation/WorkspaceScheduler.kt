package com.example.automation

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Coordinates WorkManager periodic & manual jobs with battery/network constraints
 * and duplicate-job prevention (`ExistingPeriodicWorkPolicy.KEEP` / unique work names).
 */
object WorkspaceScheduler {
    const val WORK_DAILY_MAINTENANCE = "kabeesh_daily_maintenance_periodic"
    const val WORK_RESEARCH_SYNC = "kabeesh_research_sync_periodic"
    const val WORK_MANUAL_CHECK = "kabeesh_manual_maintenance_once"
    const val WORK_MANUAL_SYNC = "kabeesh_manual_research_sync_once"

    fun computeInitialDelayMinutes(targetHour: Int, targetMinute: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val safeHour = targetHour.coerceIn(0, 23)
        val safeMin = targetMinute.coerceIn(0, 59)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMin)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return ((target.timeInMillis - cal.timeInMillis) / 60_000L).coerceAtLeast(1L)
    }

    fun schedulePeriodicJobs(
        context: Context,
        dailyBriefHour: Int = 8,
        dailyBriefMinute: Int = 30,
        replaceExisting: Boolean = false,
    ) {
        val wm = WorkManager.getInstance(context)
        val policy = if (replaceExisting) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }

        val dailyConstraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()

        val initialDelayMin = computeInitialDelayMinutes(dailyBriefHour, dailyBriefMinute)
        val dailyRequest = PeriodicWorkRequestBuilder<DailyBriefAndMaintenanceWorker>(24, TimeUnit.HOURS)
            .setConstraints(dailyConstraints)
            .setInitialDelay(initialDelayMin, TimeUnit.MINUTES)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()

        wm.enqueueUniquePeriodicWork(WORK_DAILY_MAINTENANCE, policy, dailyRequest)

        val syncConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val syncRequest = PeriodicWorkRequestBuilder<ResearchAndSyncWorker>(12, TimeUnit.HOURS)
            .setConstraints(syncConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()

        wm.enqueueUniquePeriodicWork(WORK_RESEARCH_SYNC, policy, syncRequest)
    }

    fun cancelPeriodicJobs(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(WORK_DAILY_MAINTENANCE)
        wm.cancelUniqueWork(WORK_RESEARCH_SYNC)
    }

    fun runManualMaintenanceNow(context: Context) {
        val req = OneTimeWorkRequestBuilder<DailyBriefAndMaintenanceWorker>()
            .setInputData(workDataOf(DailyBriefAndMaintenanceWorker.KEY_FORCE_MANUAL to true))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_MANUAL_CHECK, ExistingWorkPolicy.REPLACE, req)
    }

    fun runManualResearchSyncNow(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = OneTimeWorkRequestBuilder<ResearchAndSyncWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(DailyBriefAndMaintenanceWorker.KEY_FORCE_MANUAL to true))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_MANUAL_SYNC, ExistingWorkPolicy.REPLACE, req)
    }
}
