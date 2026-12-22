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
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arpit.studytracker.MainActivity
import com.arpit.studytracker.R
import com.arpit.studytracker.pomodoro.PomodoroEngine
import java.util.concurrent.TimeUnit

/**
 * Pomodoro phase-end alerts, using the same notification setup as the
 * revision reminders (NotificationCompat + WorkManager, no extra
 * permissions). A one-time WorkManager job is scheduled for the phase
 * end so the alert and phase advance still happen if the app is closed;
 * WorkManager timing is inexact, like the daily revision check.
 */
object PomodoroNotifications {

    const val CHANNEL_ID = "pomodoro_timer"
    const val TAB_TIMER = "timer"
    private const val NOTIFICATION_ID = 2001
    private const val WORK_NAME = "pomodoro_phase_end"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pomodoro timer",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            channel.description = "Alerts when a Pomodoro focus or break phase ends"
            manager.createNotificationChannel(channel)
        }
    }

    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** Posts a phase-end notification. Returns false when permission is denied. */
    fun postPhaseEnd(context: Context, title: String, text: String): Boolean {
        ensureChannel(context)
        if (!hasPermission(context)) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(RevisionNotifications.EXTRA_OPEN_TAB, TAB_TIMER)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 2, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(title)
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

    /** Schedules (or replaces) the phase-end job [delayMs] from now. */
    fun schedulePhaseEnd(context: Context, delayMs: Long) {
        val request = OneTimeWorkRequestBuilder<PomodoroPhaseWorker>()
            .setInitialDelay(delayMs.coerceAtLeast(1000L), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelPhaseEnd(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}

class PomodoroPhaseWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // Advance (logs focus time + notifies) if the phase is due;
        // otherwise re-arm for the remaining time (inexact early run).
        val advanced = PomodoroEngine.advanceIfDue(applicationContext)
        if (advanced == null) {
            PomodoroEngine.rescheduleIfRunning(applicationContext)
        }
        return Result.success()
    }
}
