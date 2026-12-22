package com.arpit.studytracker.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.arpit.studytracker.MainActivity
import com.arpit.studytracker.R
import com.arpit.studytracker.data.AppDatabase
import com.arpit.studytracker.data.SettingsStore
import com.arpit.studytracker.pomodoro.PomodoroEngine
import com.arpit.studytracker.timer.TimerEngine
import com.arpit.studytracker.util.TimerNotificationLogic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Live timer notification (v1.2): one ongoing, low-importance
 * notification showing the running study timer or Pomodoro phase with
 * a system chronometer (count-up for the normal timer, count-down for
 * a Pomodoro phase), plus Pause/Resume, Stop and Skip-phase actions.
 *
 * No foreground service and no new permissions: the chronometer is
 * rendered by the system, state lives in Room/settings (survives
 * process death), and actions arrive through [TimerActionReceiver].
 * The notification is re-posted on every timer state change and on
 * app start; it is cancelled when no timer is active.
 */
object LiveTimerNotifications {

    const val CHANNEL_ID = "study_timer_live"
    const val NOTIFICATION_ID = 3001

    const val ACTION_PAUSE = "com.arpit.studytracker.timer.PAUSE"
    const val ACTION_RESUME = "com.arpit.studytracker.timer.RESUME"
    const val ACTION_STOP = "com.arpit.studytracker.timer.STOP"
    const val ACTION_SKIP_PHASE = "com.arpit.studytracker.timer.SKIP_PHASE"
    const val EXTRA_KIND = "timer_kind"
    const val KIND_NORMAL = "normal"
    const val KIND_POMODORO = "pomodoro"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Study timer",
                NotificationManager.IMPORTANCE_LOW
            )
            channel.description = "Live study timer and Pomodoro countdown"
            channel.setShowBadge(false)
            manager.createNotificationChannel(channel)
        }
    }

    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /**
     * Recomputes the live notification from persisted state and posts
     * or cancels it. Safe to call after any timer/Pomodoro change and
     * on app start (process-death recovery).
     */
    suspend fun refresh(context: Context) {
        ensureChannel(context)
        val dao = AppDatabase.get(context).studyDao()
        val timerState = dao.getTimerState()
        val pomodoroState = SettingsStore(context).pomodoroState
        val topics = dao.getTopics()
        val subjects = dao.getSubjects()
        val state = TimerNotificationLogic.current(
            timerState = timerState,
            pomodoroState = pomodoroState,
            topicNameById = { id -> topics.firstOrNull { it.id == id }?.name ?: "" },
            subjectNameById = { id -> subjects.firstOrNull { it.id == id }?.name ?: "" },
            nowEpochMs = System.currentTimeMillis()
        )
        if (!state.isVisible) {
            cancel(context)
            return
        }
        if (!hasPermission(context)) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(RevisionNotifications.EXTRA_OPEN_TAB, PomodoroNotifications.TAB_TIMER)
        }
        val contentIntent = PendingIntent.getActivity(
            context, 10, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val kind = if (state.kind == TimerNotificationLogic.Kind.POMODORO) {
            KIND_POMODORO
        } else {
            KIND_NORMAL
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(state.title)
            .setContentText(state.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(state.text))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(state.chronometerBaseEpochMs != null)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        val base = state.chronometerBaseEpochMs
        if (base != null) {
            builder.setWhen(base)
                .setUsesChronometer(true)
                .setChronometerCountDown(state.countDown)
        }

        state.actions.forEach { action ->
            builder.addAction(actionIcon(action), actionLabel(action, kind), actionIntent(context, action, kind))
        }

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
        } catch (e: SecurityException) {
            // Permission revoked between check and post; nothing to do.
        }
    }

    private fun actionIcon(action: TimerNotificationLogic.Action): Int = when (action) {
        TimerNotificationLogic.Action.PAUSE -> R.drawable.ic_pause
        TimerNotificationLogic.Action.RESUME -> R.drawable.ic_play
        TimerNotificationLogic.Action.STOP -> R.drawable.ic_stop
        TimerNotificationLogic.Action.SKIP_PHASE -> R.drawable.ic_refresh
    }

    private fun actionLabel(action: TimerNotificationLogic.Action, kind: String): String =
        when (action) {
            TimerNotificationLogic.Action.PAUSE -> "Pause"
            TimerNotificationLogic.Action.RESUME -> "Resume"
            TimerNotificationLogic.Action.STOP ->
                if (kind == KIND_NORMAL) "Stop & save" else "Stop"
            TimerNotificationLogic.Action.SKIP_PHASE -> "Skip phase"
        }

    private fun actionIntent(
        context: Context,
        action: TimerNotificationLogic.Action,
        kind: String
    ): PendingIntent {
        val intentAction = when (action) {
            TimerNotificationLogic.Action.PAUSE -> ACTION_PAUSE
            TimerNotificationLogic.Action.RESUME -> ACTION_RESUME
            TimerNotificationLogic.Action.STOP -> ACTION_STOP
            TimerNotificationLogic.Action.SKIP_PHASE -> ACTION_SKIP_PHASE
        }
        val intent = Intent(context, TimerActionReceiver::class.java).apply {
            this.action = intentAction
            putExtra(EXTRA_KIND, kind)
        }
        val requestCode = 100 + action.ordinal * 2 + if (kind == KIND_POMODORO) 1 else 0
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * Handles live-notification actions (Pause/Resume/Stop/Skip) by
 * running the exact same engine operations as the in-app controls,
 * including session logging on stop and Pomodoro phase advance.
 * Manifest-declared (not exported) so actions work after the app
 * process has been killed.
 */
class TimerActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val kind = intent.getStringExtra(LiveTimerNotifications.EXTRA_KIND)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val isPomodoro = kind == LiveTimerNotifications.KIND_POMODORO
                when (action) {
                    LiveTimerNotifications.ACTION_PAUSE ->
                        if (isPomodoro) PomodoroEngine.pause(context) else TimerEngine.pause(context)
                    LiveTimerNotifications.ACTION_RESUME ->
                        if (isPomodoro) PomodoroEngine.resume(context) else TimerEngine.resume(context)
                    LiveTimerNotifications.ACTION_STOP ->
                        if (isPomodoro) PomodoroEngine.stop(context) else TimerEngine.stop(context)
                    LiveTimerNotifications.ACTION_SKIP_PHASE ->
                        if (isPomodoro) PomodoroEngine.skip(context)
                }
                // Engines already refresh; refresh once more so a
                // finished Pomodoro phase (worker advance) is current.
                if (isPomodoro) PomodoroEngine.advanceIfDue(context)
                LiveTimerNotifications.refresh(context)
            } finally {
                pending.finish()
            }
        }
    }
}
