package com.arpit.studytracker.pomodoro

import android.content.Context
import com.arpit.studytracker.data.AppDatabase
import com.arpit.studytracker.data.SettingsStore
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.notify.LiveTimerNotifications
import com.arpit.studytracker.notify.PomodoroNotifications
import com.arpit.studytracker.timer.TimerEngine
import com.arpit.studytracker.util.PomodoroLogic
import com.arpit.studytracker.util.PomodoroPhase
import com.arpit.studytracker.util.PomodoroState
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId

/**
 * Orchestrates the Pomodoro timer: persists state in the settings
 * store, logs completed focus time as study sessions (exactly like the
 * normal timer: session + topic duration/last-studied/status update),
 * posts phase-end notifications and arms the WorkManager phase-end job.
 * All entry points are serialized with a mutex so the UI tick and the
 * worker can never double-log a phase.
 */
object PomodoroEngine {

    /** Session source label stored in study_sessions (String column, no schema change). */
    const val SOURCE_POMODORO = "Pomodoro"

    private val mutex = Mutex()

    fun currentState(context: Context): PomodoroState =
        SettingsStore(context).pomodoroState

    suspend fun start(
        context: Context,
        topicId: Long,
        subjectId: Long,
        focusMinutes: Int,
        breakMinutes: Int
    ): PomodoroState = mutex.withLock {
        val store = SettingsStore(context)
        val state = PomodoroLogic.start(
            topicId, subjectId, focusMinutes, breakMinutes, System.currentTimeMillis()
        )
        store.pomodoroState = state
        store.pomodoroFocusMinutes = state.focusMinutes
        store.pomodoroBreakMinutes = state.breakMinutes
        PomodoroNotifications.schedulePhaseEnd(
            context, PomodoroLogic.phaseRemainingMs(state, System.currentTimeMillis())
        )
        LiveTimerNotifications.refresh(context)
        state
    }

    suspend fun pause(context: Context): PomodoroState = mutex.withLock {
        val store = SettingsStore(context)
        val state = store.pomodoroState
        if (!state.isActive || !state.isRunning) return@withLock state
        val paused = PomodoroLogic.pause(state, System.currentTimeMillis())
        store.pomodoroState = paused
        PomodoroNotifications.cancelPhaseEnd(context)
        LiveTimerNotifications.refresh(context)
        paused
    }

    suspend fun resume(context: Context): PomodoroState = mutex.withLock {
        val store = SettingsStore(context)
        val state = store.pomodoroState
        if (!state.isActive || state.isRunning) return@withLock state
        val now = System.currentTimeMillis()
        val resumed = PomodoroLogic.resume(state, now)
        store.pomodoroState = resumed
        PomodoroNotifications.schedulePhaseEnd(
            context, PomodoroLogic.phaseRemainingMs(resumed, now)
        )
        LiveTimerNotifications.refresh(context)
        resumed
    }

    /**
     * Stops the Pomodoro. Mid-focus stops log the whole minutes studied
     * when at least 1 minute elapsed. Returns the logged minutes.
     */
    suspend fun stop(context: Context): Int = mutex.withLock {
        val store = SettingsStore(context)
        val state = store.pomodoroState
        if (!state.isActive) return@withLock 0
        val now = System.currentTimeMillis()
        val minutes = PomodoroLogic.stopLogMinutes(state, now)
        if (minutes >= 1) {
            logFocusSession(context, state, minutes, state.focusStartEpochMs, now)
        }
        store.pomodoroState = PomodoroState(
            focusMinutes = state.focusMinutes,
            breakMinutes = state.breakMinutes,
            longBreakMinutes = state.longBreakMinutes
        )
        PomodoroNotifications.cancelPhaseEnd(context)
        LiveTimerNotifications.refresh(context)
        minutes
    }

    /** Skips the current phase; returns the outcome (for UI messaging). */
    suspend fun skip(context: Context): PomodoroLogic.SkipOutcome? = mutex.withLock {
        val store = SettingsStore(context)
        val state = store.pomodoroState
        if (!state.isActive) return@withLock null
        val now = System.currentTimeMillis()
        val outcome = PomodoroLogic.skip(state, now)
        if (outcome.logFocusMinutes >= 1) {
            logFocusSession(
                context, state, outcome.logFocusMinutes, outcome.logFocusStartEpochMs, now
            )
        }
        store.pomodoroState = outcome.state
        if (outcome.state.isRunning) {
            PomodoroNotifications.schedulePhaseEnd(
                context, PomodoroLogic.phaseRemainingMs(outcome.state, now)
            )
        } else {
            PomodoroNotifications.cancelPhaseEnd(context)
        }
        LiveTimerNotifications.refresh(context)
        outcome
    }

    /** Discards the Pomodoro without logging anything. */
    suspend fun discard(context: Context): Unit = mutex.withLock {
        val store = SettingsStore(context)
        val state = store.pomodoroState
        store.pomodoroState = PomodoroState(
            focusMinutes = state.focusMinutes,
            breakMinutes = state.breakMinutes,
            longBreakMinutes = state.longBreakMinutes
        )
        PomodoroNotifications.cancelPhaseEnd(context)
        LiveTimerNotifications.refresh(context)
    }

    /**
     * Advances to the next phase if the current one has ended (logging
     * focus time and notifying). Returns the outcome, or null when no
     * phase was due. Safe to call repeatedly and after process death.
     */
    suspend fun advanceIfDue(context: Context): PomodoroLogic.AdvanceOutcome? = mutex.withLock {
        val store = SettingsStore(context)
        val state = store.pomodoroState
        val now = System.currentTimeMillis()
        if (!PomodoroLogic.isPhaseDue(state, now)) return@withLock null
        val outcome = PomodoroLogic.advance(state, now)
        if (outcome.logFocusMinutes >= 1) {
            logFocusSession(
                context,
                state,
                outcome.logFocusMinutes,
                outcome.logFocusStartEpochMs,
                outcome.logFocusEndEpochMs
            )
        }
        store.pomodoroState = outcome.state
        notifyPhaseEnd(context, state, outcome)
        PomodoroNotifications.schedulePhaseEnd(
            context, PomodoroLogic.phaseRemainingMs(outcome.state, now)
        )
        LiveTimerNotifications.refresh(context)
        outcome
    }

    /** Re-arms the phase-end job for the remaining time, if running. */
    suspend fun rescheduleIfRunning(context: Context): Unit = mutex.withLock {
        val state = SettingsStore(context).pomodoroState
        if (state.isActive && state.isRunning) {
            PomodoroNotifications.schedulePhaseEnd(
                context, PomodoroLogic.phaseRemainingMs(state, System.currentTimeMillis())
            )
        }
        LiveTimerNotifications.refresh(context)
    }

    private suspend fun notifyPhaseEnd(
        context: Context,
        previous: PomodoroState,
        outcome: PomodoroLogic.AdvanceOutcome
    ) {
        val topicName = AppDatabase.get(context).studyDao().getTopics()
            .firstOrNull { it.id == previous.topicId }?.name ?: "your topic"
        val (title, text) = when (outcome.finishedPhase) {
            PomodoroPhase.FOCUS -> {
                val breakLabel = if (outcome.nextPhase == PomodoroPhase.LONG_BREAK) {
                    "Long break (${outcome.state.longBreakMinutes}m) — set complete!"
                } else {
                    "Break time (${outcome.state.breakMinutes}m)"
                }
                "Focus complete" to
                    "${outcome.logFocusMinutes}m saved for $topicName. $breakLabel"
            }
            PomodoroPhase.LONG_BREAK ->
                "Long break over" to "Back to focus on $topicName — new set, cycle 1 of 4."
            else ->
                "Break over" to "Back to focus on $topicName — ${PomodoroLogic.cycleLabel(outcome.state)}."
        }
        PomodoroNotifications.postPhaseEnd(context, title, text)
    }

    private suspend fun logFocusSession(
        context: Context,
        state: PomodoroState,
        minutes: Int,
        startEpochMs: Long,
        endEpochMs: Long
    ) {
        if (state.topicId == 0L || minutes < 1) return
        val dao = AppDatabase.get(context).studyDao()
        val date = Instant.ofEpochMilli(endEpochMs)
            .atZone(ZoneId.systemDefault()).toLocalDate().toString()
        dao.insertSession(
            StudySession(
                topicId = state.topicId,
                startEpochMs = startEpochMs,
                endEpochMs = startEpochMs + minutes * 60000L,
                durationMs = minutes * 60000L,
                date = date,
                source = SOURCE_POMODORO
            )
        )
        touchTopicAfterStudy(context, state.topicId, date)
    }

    /** Same topic update the normal timer performs after saving a session. */
    private suspend fun touchTopicAfterStudy(context: Context, topicId: Long, dateIso: String) {
        TimerEngine.touchTopicAfterStudy(context, topicId, dateIso)
    }
}
