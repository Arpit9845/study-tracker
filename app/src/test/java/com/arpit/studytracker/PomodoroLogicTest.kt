package com.arpit.studytracker

import com.arpit.studytracker.util.PomodoroLogic
import com.arpit.studytracker.util.PomodoroPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PomodoroLogicTest {

    private val t0 = 1_000_000L
    private val min = 60000L

    @Test
    fun start_focusPhaseRunningWithFullRemaining() {
        val state = PomodoroLogic.start(7, 2, 25, 5, t0)
        assertTrue(state.isActive)
        assertTrue(state.isRunning)
        assertEquals(PomodoroPhase.FOCUS, state.phase)
        assertEquals(25 * min, PomodoroLogic.phaseRemainingMs(state, t0))
        assertEquals(20 * min, PomodoroLogic.phaseRemainingMs(state, t0 + 5 * min))
        assertEquals("Cycle 1 of 4", PomodoroLogic.cycleLabel(state))
    }

    @Test
    fun pause_freezesRemaining_resumeContinues() {
        val started = PomodoroLogic.start(7, 2, 25, 5, t0)
        val paused = PomodoroLogic.pause(started, t0 + 10 * min)
        assertFalse(paused.isRunning)
        assertEquals(15 * min, PomodoroLogic.phaseRemainingMs(paused, t0 + 999 * min))
        assertFalse(PomodoroLogic.isPhaseDue(paused, t0 + 999 * min))
        val resumed = PomodoroLogic.resume(paused, t0 + 100 * min)
        assertEquals(14 * min, PomodoroLogic.phaseRemainingMs(resumed, t0 + 101 * min))
        assertTrue(PomodoroLogic.isPhaseDue(resumed, t0 + 115 * min))
    }

    @Test
    fun advance_focusToBreak_logsFocusMinutes() {
        val started = PomodoroLogic.start(7, 2, 25, 5, t0)
        val outcome = PomodoroLogic.advance(started, t0 + 25 * min)
        assertEquals(PomodoroPhase.FOCUS, outcome.finishedPhase)
        assertEquals(PomodoroPhase.BREAK, outcome.nextPhase)
        assertEquals(25, outcome.logFocusMinutes)
        assertEquals(t0, outcome.logFocusStartEpochMs)
        assertEquals(t0 + 25 * min, outcome.logFocusEndEpochMs)
        assertEquals(1, outcome.state.cyclesInSet)
        assertEquals(1, outcome.state.totalCompletedFocus)
        // Break starts at the focus end time.
        assertEquals(5 * min, PomodoroLogic.phaseRemainingMs(outcome.state, t0 + 25 * min))
        assertEquals("Break after cycle 1 of 4", PomodoroLogic.cycleLabel(outcome.state))
    }

    @Test
    fun advance_breakToFocus_logsNothing() {
        val started = PomodoroLogic.start(7, 2, 25, 5, t0)
        val breakState = PomodoroLogic.advance(started, t0 + 25 * min).state
        val outcome = PomodoroLogic.advance(breakState, t0 + 30 * min)
        assertEquals(PomodoroPhase.BREAK, outcome.finishedPhase)
        assertEquals(PomodoroPhase.FOCUS, outcome.nextPhase)
        assertEquals(0, outcome.logFocusMinutes)
        assertEquals(t0 + 30 * min, outcome.state.focusStartEpochMs)
        assertEquals("Cycle 2 of 4", PomodoroLogic.cycleLabel(outcome.state))
    }

    @Test
    fun advance_longBreakAfterFourCycles_thenSetResets() {
        var state = PomodoroLogic.start(7, 2, 25, 5, t0)
        var now = t0
        // Complete 4 focus cycles (with short breaks between 1-3).
        repeat(4) { cycle ->
            now += 25 * min
            val outcome = PomodoroLogic.advance(state, now)
            assertEquals(25, outcome.logFocusMinutes)
            state = outcome.state
            if (cycle < 3) {
                assertEquals(PomodoroPhase.BREAK, state.phase)
                now += 5 * min
                state = PomodoroLogic.advance(state, now).state
                assertEquals(PomodoroPhase.FOCUS, state.phase)
            }
        }
        assertEquals(PomodoroPhase.LONG_BREAK, state.phase)
        assertEquals(4, state.cyclesInSet)
        assertEquals(4, state.totalCompletedFocus)
        assertEquals(15 * min, PomodoroLogic.phaseDurationMs(state))
        assertEquals("Set complete · long break", PomodoroLogic.cycleLabel(state))
        // Long break ends: back to focus, set reset.
        now += 15 * min
        val afterLong = PomodoroLogic.advance(state, now)
        assertEquals(PomodoroPhase.LONG_BREAK, afterLong.finishedPhase)
        assertEquals(PomodoroPhase.FOCUS, afterLong.state.phase)
        assertEquals(0, afterLong.state.cyclesInSet)
        assertEquals(4, afterLong.state.totalCompletedFocus)
        assertEquals("Cycle 1 of 4", PomodoroLogic.cycleLabel(afterLong.state))
    }

    @Test
    fun stop_midFocusLogsWholeMinutes() {
        val started = PomodoroLogic.start(7, 2, 25, 5, t0)
        // 12m 40s elapsed -> 12 whole minutes.
        assertEquals(12, PomodoroLogic.stopLogMinutes(started, t0 + 12 * min + 40000L))
        // Under one minute -> 0 (caller logs nothing).
        assertEquals(0, PomodoroLogic.stopLogMinutes(started, t0 + 30000L))
        // Paused mid-focus counts accumulated time only.
        val paused = PomodoroLogic.pause(started, t0 + 3 * min)
        assertEquals(3, PomodoroLogic.stopLogMinutes(paused, t0 + 500 * min))
    }

    @Test
    fun stop_duringBreakLogsNothing() {
        val started = PomodoroLogic.start(7, 2, 25, 5, t0)
        val breakState = PomodoroLogic.advance(started, t0 + 25 * min).state
        assertEquals(0, PomodoroLogic.stopLogMinutes(breakState, t0 + 28 * min))
    }

    @Test
    fun skip_focusLogsWholeMinutesButDoesNotCompleteCycle() {
        val started = PomodoroLogic.start(7, 2, 25, 5, t0)
        val outcome = PomodoroLogic.skip(started, t0 + 9 * min + 10000L)
        assertEquals(9, outcome.logFocusMinutes)
        assertEquals(t0, outcome.logFocusStartEpochMs)
        assertEquals(PomodoroPhase.BREAK, outcome.state.phase)
        assertEquals(0, outcome.state.cyclesInSet)
        assertEquals(0, outcome.state.totalCompletedFocus)
    }

    @Test
    fun skip_breakStartsFocus_skipLongBreakResetsSet() {
        val started = PomodoroLogic.start(7, 2, 25, 5, t0)
        val breakState = PomodoroLogic.advance(started, t0 + 25 * min).state
        val skipped = PomodoroLogic.skip(breakState, t0 + 26 * min)
        assertEquals(PomodoroPhase.FOCUS, skipped.state.phase)
        assertEquals(0, skipped.logFocusMinutes)
        assertEquals(1, skipped.state.cyclesInSet)

        val longBreakState = breakState.copy(
            phase = PomodoroPhase.LONG_BREAK, cyclesInSet = 4
        )
        val skippedLong = PomodoroLogic.skip(longBreakState, t0 + 26 * min)
        assertEquals(PomodoroPhase.FOCUS, skippedLong.state.phase)
        assertEquals(0, skippedLong.state.cyclesInSet)
    }

    @Test
    fun processDeath_recomputeFromPersistedState() {
        // Persisted mid-focus; app killed; relaunched 10 minutes later.
        val started = PomodoroLogic.start(7, 2, 25, 5, t0)
        val persisted = PomodoroLogic.decode(PomodoroLogic.encode(started))
        assertEquals(started, persisted)
        assertEquals(15 * min, PomodoroLogic.phaseRemainingMs(persisted, t0 + 10 * min))
        assertFalse(PomodoroLogic.isPhaseDue(persisted, t0 + 24 * min))
        assertTrue(PomodoroLogic.isPhaseDue(persisted, t0 + 25 * min))
    }

    @Test
    fun processDeath_advanceAfterGapStartsBreakAtPhaseEnd() {
        // App was dead for 40 minutes: focus ended at +25m, so the
        // break began then and is itself already over at +30m.
        val started = PomodoroLogic.start(7, 2, 25, 5, t0)
        val first = PomodoroLogic.advance(started, t0 + 40 * min)
        assertEquals(25, first.logFocusMinutes)
        assertEquals(t0 + 25 * min, first.state.phaseStartEpochMs)
        // The break is due immediately at recompute time.
        assertTrue(PomodoroLogic.isPhaseDue(first.state, t0 + 40 * min))
        val second = PomodoroLogic.advance(first.state, t0 + 40 * min)
        assertEquals(PomodoroPhase.FOCUS, second.state.phase)
        assertEquals(t0 + 30 * min, second.state.phaseStartEpochMs)
    }

    @Test
    fun encodeDecode_roundTripAndGarbageSafe() {
        val state = PomodoroLogic.start(3, 1, 45, 10, t0)
        val paused = PomodoroLogic.pause(state, t0 + 5 * min)
        assertEquals(paused, PomodoroLogic.decode(PomodoroLogic.encode(paused)))
        assertEquals(
            com.arpit.studytracker.util.PomodoroState(),
            PomodoroLogic.decode("garbage")
        )
        assertEquals(
            com.arpit.studytracker.util.PomodoroState(),
            PomodoroLogic.decode(null)
        )
    }

    @Test
    fun clamps_customMinutes() {
        assertEquals(1, PomodoroLogic.clampFocus(0))
        assertEquals(240, PomodoroLogic.clampFocus(999))
        assertEquals(1, PomodoroLogic.clampBreak(-5))
        assertEquals(120, PomodoroLogic.clampBreak(999))
        val state = PomodoroLogic.start(1, 1, 0, 999, t0)
        assertEquals(1, state.focusMinutes)
        assertEquals(120, state.breakMinutes)
        assertEquals(15, state.longBreakMinutes)
    }
}
