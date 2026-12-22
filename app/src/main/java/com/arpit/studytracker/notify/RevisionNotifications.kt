package com.arpit.studytracker.notify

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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arpit.studytracker.MainActivity
import com.arpit.studytracker.R
import com.arpit.studytracker.data.AppDatabase
import com.arpit.studytracker.data.SettingsStore
import com.arpit.studytracker.util.StudyLogic
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

object RevisionNotifications {

    const val CHANNEL_ID = "revision_reminders"
    const val EXTRA_OPEN_TAB = "open_tab"
    const val TAB_REVISIONS = "revisions"
    private const val NOTIFICATION_ID = 1001
    private const val TEST_NOTIFICATION_ID = 1002
    private const val WORK_NAME = "daily_revision_check"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Revision reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            channel.description = "Daily reminder when revisions are due or overdue"
            manager.createNotificationChannel(channel)
        }
    }

    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** Posts the due/overdue reminder. Returns false when permission is denied. */
    fun postDueNotification(context: Context, dueToday: Int, overdue: Int): Boolean {
        if (dueToday <= 0 && overdue <= 0) return false
        ensureChannel(context)
        if (!hasPermission(context)) return false
        val text = buildString {
            if (dueToday > 0) append("$dueToday revision${if (dueToday == 1) "" else "s"} due today")
            if (dueToday > 0 && overdue > 0) append(" · ")
            if (overdue > 0) append("$overdue overdue")
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_REVISIONS)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle("Study Tracker revisions")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    fun postTestNotification(context: Context): Boolean {
        ensureChannel(context)
        if (!hasPermission(context)) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_REVISIONS)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 1, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle("Study Tracker")
            .setContentText("Test notification — revision reminders are working.")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    /** Daily inexact periodic check aimed at about 8 AM local time. */
    fun scheduleDailyCheck(context: Context) {
        val now = LocalDateTime.now()
        var nextRun = LocalDateTime.of(LocalDate.now(), LocalTime.of(8, 0))
        if (!nextRun.isAfter(now)) nextRun = nextRun.plusDays(1)
        val delayMinutes = ChronoUnit.MINUTES.between(now, nextRun).coerceAtLeast(1)
        val request = PeriodicWorkRequestBuilder<RevisionCheckWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}

class RevisionCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext)
        if (!settings.notificationsEnabled) return Result.success()
        val dao = AppDatabase.get(applicationContext).studyDao()
        val revisions = dao.getRevisions()
        val today = LocalDate.now()
        val dueToday = revisions.count { StudyLogic.isDueToday(it, today) }
        val overdue = revisions.count { StudyLogic.isOverdue(it, today) }
        RevisionNotifications.postDueNotification(applicationContext, dueToday, overdue)
        return Result.success()
    }
}
