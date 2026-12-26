package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.local.KabeeshLocalDatabase
import com.example.local.LocalNotificationHistoryEntity
import com.example.local.LocalNotificationPrefsEntity
import java.util.UUID

enum class NotificationCategory(
    val channelId: String,
    val channelName: String,
    val channelDescription: String,
    val importance: Int,
) {
    DEADLINE(
        channelId = "kabeesh_deadlines",
        channelName = "Upcoming Deadlines",
        channelDescription = "Hackathon, competition, and monthly task deadline reminders.",
        importance = NotificationManager.IMPORTANCE_HIGH,
    ),
    TASK(
        channelId = "kabeesh_tasks",
        channelName = "Pending Tasks",
        channelDescription = "Daily habit and pending priority task reminders.",
        importance = NotificationManager.IMPORTANCE_DEFAULT,
    ),
    STUDY(
        channelId = "kabeesh_study",
        channelName = "Daily Study Reminders",
        channelDescription = "Gentle reminders for daily practice and weak-topic revision.",
        importance = NotificationManager.IMPORTANCE_DEFAULT,
    ),
    OPPORTUNITY(
        channelId = "kabeesh_opportunities",
        channelName = "New Opportunities",
        channelDescription = "Alerts for newly discovered matching opportunities.",
        importance = NotificationManager.IMPORTANCE_DEFAULT,
    ),
    FAILURE(
        channelId = "kabeesh_failures",
        channelName = "Agent Execution Alerts",
        channelDescription = "Alerts when a background automation or sync job fails.",
        importance = NotificationManager.IMPORTANCE_HIGH,
    ),
    PROJECT(
        channelId = "kabeesh_projects",
        channelName = "Project Updates",
        channelDescription = "Updates on monitored GitHub repositories and milestones.",
        importance = NotificationManager.IMPORTANCE_LOW,
    ),
    DAILY_BRIEF(
        channelId = "kabeesh_daily_brief",
        channelName = "Daily Assistant Brief",
        channelDescription = "Morning summary of tasks, deadlines, study picks, and updates.",
        importance = NotificationManager.IMPORTANCE_DEFAULT,
    );

    fun isEnabledIn(prefs: LocalNotificationPrefsEntity): Boolean {
        if (!prefs.notificationsEnabled) return false
        return when (this) {
            DEADLINE -> prefs.deadlinesEnabled
            TASK -> prefs.pendingTasksEnabled
            STUDY -> prefs.studyRemindersEnabled
            OPPORTUNITY -> prefs.opportunitiesEnabled
            FAILURE -> prefs.agentFailuresEnabled
            PROJECT -> prefs.projectUpdatesEnabled
            DAILY_BRIEF -> prefs.notificationsEnabled
        }
    }
}

/**
 * Manages real Android NotificationChannels, Android 13+ permission checks,
 * category preferences, and honest delivery history logging.
 * Never fabricates system delivery when permission is denied or channel is muted.
 */
object KabeeshNotificationManager {

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        NotificationCategory.entries.forEach { cat ->
            val channel = NotificationChannel(cat.channelId, cat.channelName, cat.importance).apply {
                description = cat.channelDescription
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Dispatches a real system notification if allowed by both user prefs and Android OS permissions,
     * and always logs the honest outcome to `local_notification_history`.
     */
    suspend fun sendNotification(
        context: Context,
        db: KabeeshLocalDatabase,
        category: NotificationCategory,
        title: String,
        body: String,
        prefsOverride: LocalNotificationPrefsEntity? = null,
    ): Boolean {
        val prefs = prefsOverride ?: db.notificationPrefsDao().getPrefs() ?: LocalNotificationPrefsEntity()
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().take(120)
        val cleanBody = body.trim().take(400)

        if (!category.isEnabledIn(prefs)) {
            db.notificationHistoryDao().insert(
                LocalNotificationHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    category = category.name,
                    title = cleanTitle,
                    body = cleanBody,
                    createdAtMs = now,
                    deliveredToSystem = false,
                    deliveryNote = "Muted in Personal AI notification preferences.",
                )
            )
            return false
        }

        if (!hasNotificationPermission(context)) {
            db.notificationHistoryDao().insert(
                LocalNotificationHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    category = category.name,
                    title = cleanTitle,
                    body = cleanBody,
                    createdAtMs = now,
                    deliveredToSystem = false,
                    deliveryNote = "Android 13+ notification permission not granted.",
                )
            )
            return false
        }

        val notifManager = NotificationManagerCompat.from(context)
        if (!notifManager.areNotificationsEnabled()) {
            db.notificationHistoryDao().insert(
                LocalNotificationHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    category = category.name,
                    title = cleanTitle,
                    body = cleanBody,
                    createdAtMs = now,
                    deliveredToSystem = false,
                    deliveryNote = "Notifications disabled in Android system settings.",
                )
            )
            return false
        }

        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            category.ordinal,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, category.channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(cleanTitle)
            .setContentText(cleanBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(cleanBody))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(
                if (category == NotificationCategory.DEADLINE || category == NotificationCategory.FAILURE) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .build()

        return try {
            val notificationId = (category.ordinal + 1) * 1000 + ((now % 900).toInt())
            notifManager.notify(notificationId, notification)
            db.notificationHistoryDao().insert(
                LocalNotificationHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    category = category.name,
                    title = cleanTitle,
                    body = cleanBody,
                    createdAtMs = now,
                    deliveredToSystem = true,
                    deliveryNote = "Delivered to Android notification shade.",
                )
            )
            true
        } catch (se: SecurityException) {
            db.notificationHistoryDao().insert(
                LocalNotificationHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    category = category.name,
                    title = cleanTitle,
                    body = cleanBody,
                    createdAtMs = now,
                    deliveredToSystem = false,
                    deliveryNote = "SecurityException: ${se.localizedMessage ?: "permission denied"}",
                )
            )
            false
        }
    }
}
