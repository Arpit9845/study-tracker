package com.arpit.studytracker.util

object PomodoroPhase {
    const val FOCUS = "Focus"
    const val BREAK = "Break"
    const val LONG_BREAK = "Long break"
}

/**
 * Persisted Pomodoro state. Stored in the settings store (SharedPreferences),
 * not Room, so the Room schema stays at version 1. All timing is derived
 * from epoch timestamps, so the state recomputes correctly after the app
 * process is killed and relaunched.
 */
data class PomodoroState(
    val isActive: Boolean = false,
    val isRunning: Boolean = false,
    val topicId: Long = 0,
    val subjectId: Long = 0,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val phase: String = PomodoroPhase.FOCUS,
    /** Completed focus sessions in the current set of 4 (0..3 while a set runs). */
    val cyclesInSet: Int = 0,
    /** Total completed focus sessions since this Pomodoro was started. */
    val totalCompletedFocus: Int = 0,
    /** Epoch ms when the current phase was last (re)started. */
    val phaseResumedAtEpochMs: Long = 0,
    /** Milliseconds accumulated in the current phase before the running stretch. */
    val phaseAccumulatedMs: Long = 0,
    /** Epoch ms when the current phase originally began (wall clock). */
    val phaseStartEpochMs: Long = 0,
    /** Epoch ms when the current focus phase began; used as the session start. */
    val focusStartEpochMs: Long = 0
)

object PomodoroLogic {

    const val CYCLES_PER_SET = 4
    const val DEFAULT_LONG_BREAK_MINUTES = 15

    val PRESETS: List<Pair<Int, Int>> = listOf(25 to 5, 45 to 10, 50 to 10)

    fun clampFocus(minutes: Int): Int = minutes.coerceIn(1, 240)
    fun clampBreak(minutes: Int): Int = minutes.coerceIn(1, 120)

    fun phaseDurationMs(state: PomodoroState): Long {
        val minutes = when (state.phase) {
            PomodoroPhase.BREAK -> state.breakMinutes
            PomodoroPhase.LONG_BREAK -> state.longBreakMinutes
            else -> state.focusMinutes
        }
        return minutes.coerceAtLeast(1) * 60000L
    }

    /** Elapsed ms in the current phase at [nowEpochMs]. Works after process death. */
    fun phaseElapsedMs(state: PomodoroState, nowEpochMs: Long): Long {
        if (!state.isActive) return 0L
        val runningStretch = if (state.isRunning) {
            (nowEpochMs - state.phaseResumedAtEpochMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return (state.phaseAccumulatedMs + runningStretch).coerceAtMost(phaseDurationMs(state))
    }

    fun phaseRemainingMs(state: PomodoroState, nowEpochMs: Long): Long =
        (phaseDurationMs(state) - phaseElapsedMs(state, nowEpochMs)).coerceAtLeast(0L)

    fun phaseProgress(state: PomodoroState, nowEpochMs: Long): Float {
        val duration = phaseDurationMs(state)
        if (duration <= 0) return 0f
        return (phaseElapsedMs(state, nowEpochMs).toFloat() / duration).coerceIn(0f, 1f)
    }

    /** Epoch ms at which the running phase ends; [Long.MAX_VALUE] when paused/inactive. */
    fun phaseEndEpochMs(state: PomodoroState): Long {
        if (!state.isActive || !state.isRunning) return Long.MAX_VALUE
        return state.phaseResumedAtEpochMs + (phaseDurationMs(state) - state.phaseAccumulatedMs)
    }

    fun isPhaseDue(state: PomodoroState, nowEpochMs: Long): Boolean =
        state.isActive && state.isRunning && nowEpochMs >= phaseEndEpochMs(state)

    fun start(
        topicId: Long,
        subjectId: Long,
        focusMinutes: Int,
        breakMinutes: Int,
        nowEpochMs: Long,
        longBreakMinutes: Int = DEFAULT_LONG_BREAK_MINUTES
    ): PomodoroState = PomodoroState(
        isActive = true,
        isRunning = true,
        topicId = topicId,
        subjectId = subjectId,
        focusMinutes = clampFocus(focusMinutes),
        breakMinutes = clampBreak(breakMinutes),
        longBreakMinutes = clampBreak(longBreakMinutes),
        phase = PomodoroPhase.FOCUS,
        cyclesInSet = 0,
        totalCompletedFocus = 0,
        phaseResumedAtEpochMs = nowEpochMs,
        phaseAccumulatedMs = 0L,
        phaseStartEpochMs = nowEpochMs,
        focusStartEpochMs = nowEpochMs
    )

    fun pause(state: PomodoroState, nowEpochMs: Long): PomodoroState =
        state.copy(
            isRunning = false,
            phaseAccumulatedMs = phaseElapsedMs(state, nowEpochMs),
            phaseResumedAtEpochMs = nowEpochMs
        )

    fun resume(state: PomodoroState, nowEpochMs: Long): PomodoroState =
        state.copy(isRunning = true, phaseResumedAtEpochMs = nowEpochMs)

    data class AdvanceOutcome(
        val state: PomodoroState,
        /** Focus minutes to log as a study session (0 when a break finished). */
        val logFocusMinutes: Int,
        val logFocusStartEpochMs: Long,
        val logFocusEndEpochMs: Long,
        val finishedPhase: String,
        val nextPhase: String
    )

    /**
     * Moves to the next phase after the current one ended. The next phase
     * starts at the previous phase's end time (not "now"), so a late
     * recompute after process death keeps the schedule honest. A completed
     * focus logs its planned focus minutes; after every 4th completed
     * focus the next phase is the long break.
     */
    fun advance(state: PomodoroState, nowEpochMs: Long): AdvanceOutcome {
        val endEpoch = phaseEndEpochMs(state).coerceAtMost(nowEpochMs)
        return when (state.phase) {
            PomodoroPhase.FOCUS -> {
                val cycles = state.cyclesInSet + 1
                val nextPhase = if (cycles >= CYCLES_PER_SET) {
                    PomodoroPhase.LONG_BREAK
                } else {
                    PomodoroPhase.BREAK
                }
                AdvanceOutcome(
                    state = state.copy(
                        phase = nextPhase,
                        cyclesInSet = cycles,
                        totalCompletedFocus = state.totalCompletedFocus + 1,
                        phaseResumedAtEpochMs = endEpoch,
                        phaseAccumulatedMs = 0L,
                        phaseStartEpochMs = endEpoch
                    ),
                    logFocusMinutes = state.focusMinutes,
                    logFocusStartEpochMs = state.focusStartEpochMs,
                    logFocusEndEpochMs = endEpoch,
                    finishedPhase = PomodoroPhase.FOCUS,
                    nextPhase = nextPhase
                )
            }
            PomodoroPhase.LONG_BREAK -> AdvanceOutcome(
                state = state.copy(
                    phase = PomodoroPhase.FOCUS,
                    cyclesInSet = 0,
                    phaseResumedAtEpochMs = endEpoch,
                    phaseAccumulatedMs = 0L,
                    phaseStartEpochMs = endEpoch,
                    focusStartEpochMs = endEpoch
                ),
                logFocusMinutes = 0,
                logFocusStartEpochMs = 0L,
                logFocusEndEpochMs = 0L,
                finishedPhase = PomodoroPhase.LONG_BREAK,
                nextPhase = PomodoroPhase.FOCUS
            )
            else -> AdvanceOutcome(
                state = state.copy(
                    phase = PomodoroPhase.FOCUS,
                    phaseResumedAtEpochMs = endEpoch,
                    phaseAccumulatedMs = 0L,
                    phaseStartEpochMs = endEpoch,
                    focusStartEpochMs = endEpoch
                ),
                logFocusMinutes = 0,
                logFocusStartEpochMs = 0L,
                logFocusEndEpochMs = 0L,
                finishedPhase = PomodoroPhase.BREAK,
                nextPhase = PomodoroPhase.FOCUS
            )
        }
    }

    data class SkipOutcome(
        val state: PomodoroState,
        /** Whole focus minutes studied before skipping (0 when a break was skipped). */
        val logFocusMinutes: Int,
        val logFocusStartEpochMs: Long
    )

    /**
     * Skips the current phase. Skipping a focus logs the whole minutes
     * studied so far but does not count the cycle as completed; the next
     * phase is a short break. Skipping a break starts the next focus;
     * skipping the long break also resets the set.
     */
    fun skip(state: PomodoroState, nowEpochMs: Long): SkipOutcome {
        return when (state.phase) {
            PomodoroPhase.FOCUS -> SkipOutcome(
                state = state.copy(
                    phase = PomodoroPhase.BREAK,
                    phaseResumedAtEpochMs = nowEpochMs,
                    phaseAccumulatedMs = 0L,
                    phaseStartEpochMs = nowEpochMs
                ),
                logFocusMinutes = wholeElapsedMinutes(state, nowEpochMs),
                logFocusStartEpochMs = state.focusStartEpochMs
            )
            PomodoroPhase.LONG_BREAK -> SkipOutcome(
                state = state.copy(
                    phase = PomodoroPhase.FOCUS,
                    cyclesInSet = 0,
                    phaseResumedAtEpochMs = nowEpochMs,
                    phaseAccumulatedMs = 0L,
                    phaseStartEpochMs = nowEpochMs,
                    focusStartEpochMs = nowEpochMs
                ),
                logFocusMinutes = 0,
                logFocusStartEpochMs = 0L
            )
            else -> SkipOutcome(
                state = state.copy(
                    phase = PomodoroPhase.FOCUS,
                    phaseResumedAtEpochMs = nowEpochMs,
                    phaseAccumulatedMs = 0L,
                    phaseStartEpochMs = nowEpochMs,
                    focusStartEpochMs = nowEpochMs
                ),
                logFocusMinutes = 0,
                logFocusStartEpochMs = 0L
            )
        }
    }

    /** Whole minutes elapsed in the current phase (floor). */
    fun wholeElapsedMinutes(state: PomodoroState, nowEpochMs: Long): Int =
        (phaseElapsedMs(state, nowEpochMs) / 60000L).toInt()

    /**
     * Minutes to log when stopping mid-Pomodoro: whole minutes of the
     * current focus phase; breaks log nothing. Caller logs only when >= 1.
     */
    fun stopLogMinutes(state: PomodoroState, nowEpochMs: Long): Int =
        if (state.phase == PomodoroPhase.FOCUS) wholeElapsedMinutes(state, nowEpochMs) else 0

    fun cycleLabel(state: PomodoroState): String = when (state.phase) {
        PomodoroPhase.FOCUS -> "Cycle ${state.cyclesInSet + 1} of $CYCLES_PER_SET"
        PomodoroPhase.LONG_BREAK -> "Set complete · long break"
        else -> "Break after cycle ${state.cyclesInSet} of $CYCLES_PER_SET"
    }

    // ---------- Persistence (single settings string) ----------

    fun encode(state: PomodoroState): String = listOf(
        "v1",
        if (state.isActive) "1" else "0",
        if (state.isRunning) "1" else "0",
        state.topicId.toString(),
        state.subjectId.toString(),
        state.focusMinutes.toString(),
        state.breakMinutes.toString(),
        state.longBreakMinutes.toString(),
        state.phase,
        state.cyclesInSet.toString(),
        state.totalCompletedFocus.toString(),
        state.phaseResumedAtEpochMs.toString(),
        state.phaseAccumulatedMs.toString(),
        state.phaseStartEpochMs.toString(),
        state.focusStartEpochMs.toString()
    ).joinToString("|")

    fun decode(text: String?): PomodoroState {
        if (text.isNullOrBlank()) return PomodoroState()
        return try {
            val p = text.split("|")
            if (p.size != 15 || p[0] != "v1") return PomodoroState()
            PomodoroState(
                isActive = p[1] == "1",
                isRunning = p[2] == "1",
                topicId = p[3].toLong(),
                subjectId = p[4].toLong(),
                focusMinutes = p[5].toInt(),
                breakMinutes = p[6].toInt(),
                longBreakMinutes = p[7].toInt(),
                phase = p[8],
                cyclesInSet = p[9].toInt(),
                totalCompletedFocus = p[10].toInt(),
                phaseResumedAtEpochMs = p[11].toLong(),
                phaseAccumulatedMs = p[12].toLong(),
                phaseStartEpochMs = p[13].toLong(),
                focusStartEpochMs = p[14].toLong()
            )
        } catch (e: Exception) {
            PomodoroState()
        }
    }
}
