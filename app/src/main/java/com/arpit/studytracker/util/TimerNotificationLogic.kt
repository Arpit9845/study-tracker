package com.arpit.studytracker.util

import com.arpit.studytracker.data.TimerState

/**
 * Pure mapping from persisted timer/Pomodoro state to what the live
 * timer notification should show (v1.2). Kept Android-free so the
 * chronometer math is unit-testable.
 *
 * Chronometer rules:
 * - Normal timer running: count-up, base = now − elapsed.
 * - Pomodoro running: count-down, base = phase end epoch.
 * - Paused (either): no chronometer; frozen time in the text.
 */
object TimerNotificationLogic {

    enum class Kind { NONE, NORMAL, POMODORO }

    enum class Action { PAUSE, RESUME, STOP, SKIP_PHASE }

    data class NotificationState(
        val kind: Kind,
        val title: String,
        val text: String,
        val running: Boolean,
        /** Epoch ms for NotificationCompat.setWhen; null when paused/none. */
        val chronometerBaseEpochMs: Long?,
        val countDown: Boolean,
        val actions: List<Action>
    ) {
        val isVisible: Boolean get() = kind != Kind.NONE
    }

    private val NONE = NotificationState(
        kind = Kind.NONE,
        title = "",
        text = "",
        running = false,
        chronometerBaseEpochMs = null,
        countDown = false,
        actions = emptyList()
    )

    fun forNormalTimer(
        state: TimerState?,
        topicName: String,
        subjectName: String,
        nowEpochMs: Long
    ): NotificationState {
        if (state == null || !state.isActive) return NONE
        val elapsed = TimerLogic.elapsedMs(state, nowEpochMs)
        val title = topicName.ifBlank { "Study session" }
        return if (state.isRunning) {
            NotificationState(
                kind = Kind.NORMAL,
                title = title,
                text = if (subjectName.isBlank()) "Studying" else "Studying · $subjectName",
                running = true,
                chronometerBaseEpochMs = nowEpochMs - elapsed,
                countDown = false,
                actions = listOf(Action.PAUSE, Action.STOP)
            )
        } else {
            NotificationState(
                kind = Kind.NORMAL,
                title = title,
                text = "Paused · ${StudyLogic.formatClock(elapsed)} studied",
                running = false,
                chronometerBaseEpochMs = null,
                countDown = false,
                actions = listOf(Action.RESUME, Action.STOP)
            )
        }
    }

    fun forPomodoro(
        state: PomodoroState,
        topicName: String,
        subjectName: String,
        nowEpochMs: Long
    ): NotificationState {
        if (!state.isActive) return NONE
        val topic = topicName.ifBlank { "Study session" }
        val title = "${state.phase} · $topic"
        return if (state.isRunning) {
            NotificationState(
                kind = Kind.POMODORO,
                title = title,
                text = PomodoroLogic.cycleLabel(state) +
                    if (subjectName.isBlank()) "" else " · $subjectName",
                running = true,
                chronometerBaseEpochMs = PomodoroLogic.phaseEndEpochMs(state),
                countDown = true,
                actions = listOf(Action.PAUSE, Action.SKIP_PHASE, Action.STOP)
            )
        } else {
            val remaining = PomodoroLogic.phaseRemainingMs(state, nowEpochMs)
            NotificationState(
                kind = Kind.POMODORO,
                title = title,
                text = "Paused · ${StudyLogic.formatClock(remaining)} left · " +
                    PomodoroLogic.cycleLabel(state),
                running = false,
                chronometerBaseEpochMs = null,
                countDown = false,
                actions = listOf(Action.RESUME, Action.SKIP_PHASE, Action.STOP)
            )
        }
    }

    /**
     * The single live notification to show: the normal timer wins when
     * both somehow exist (the UI prevents that), otherwise Pomodoro.
     */
    fun current(
        timerState: TimerState?,
        pomodoroState: PomodoroState,
        topicNameById: (Long) -> String,
        subjectNameById: (Long) -> String,
        nowEpochMs: Long
    ): NotificationState {
        if (timerState != null && timerState.isActive) {
            return forNormalTimer(
                timerState,
                topicNameById(timerState.topicId),
                subjectNameById(timerState.subjectId),
                nowEpochMs
            )
        }
        if (pomodoroState.isActive) {
            return forPomodoro(
                pomodoroState,
                topicNameById(pomodoroState.topicId),
                subjectNameById(pomodoroState.subjectId),
                nowEpochMs
            )
        }
        return NONE
    }
}
