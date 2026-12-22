package com.arpit.studytracker

import com.arpit.studytracker.data.TimerState
import com.arpit.studytracker.util.TimerLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerLogicTest {

    @Test
    fun start_elapsedGrowsWithTime() {
        val state = TimerLogic.start(topicId = 7, subjectId = 2, nowEpochMs = 1_000_000L)
        assertTrue(state.isActive)
        assertTrue(state.isRunning)
        assertEquals(7L, state.topicId)
        assertEquals(60_000L, TimerLogic.elapsedMs(state, 1_060_000L))
    }

    @Test
    fun pause_freezesElapsed() {
        val started = TimerLogic.start(7, 2, 1_000_000L)
        val paused = TimerLogic.pause(started, 1_090_000L)
        assertFalse(paused.isRunning)
        assertEquals(90_000L, TimerLogic.elapsedMs(paused, 5_000_000L))
    }

    @Test
    fun resume_continuesFromAccumulated() {
        val started = TimerLogic.start(7, 2, 1_000_000L)
        val paused = TimerLogic.pause(started, 1_060_000L)
        val resumed = TimerLogic.resume(paused, 2_000_000L)
        assertEquals(90_000L, TimerLogic.elapsedMs(resumed, 2_030_000L))
    }

    @Test
    fun processDeath_recomputeFromPersistedState() {
        // Simulate: state persisted while running, app killed, relaunched later.
        val persisted = TimerState(
            id = 1, topicId = 3, subjectId = 1, isRunning = true, isActive = true,
            resumedAtEpochMs = 10_000_000L, accumulatedMs = 300_000L,
            sessionStartEpochMs = 9_700_000L
        )
        // 10 minutes of wall-clock later the elapsed must include the gap.
        assertEquals(900_000L, TimerLogic.elapsedMs(persisted, 10_600_000L))
    }

    @Test
    fun processDeath_pausedStateDoesNotGrow() {
        val persisted = TimerState(
            id = 1, topicId = 3, subjectId = 1, isRunning = false, isActive = true,
            resumedAtEpochMs = 10_000_000L, accumulatedMs = 300_000L,
            sessionStartEpochMs = 9_700_000L
        )
        assertEquals(300_000L, TimerLogic.elapsedMs(persisted, 99_000_000L))
    }

    @Test
    fun inactiveState_elapsedIsZero() {
        assertEquals(0L, TimerLogic.elapsedMs(TimerState(), 123_456_789L))
    }

    @Test
    fun stopDuration_matchesElapsed() {
        val started = TimerLogic.start(1, 1, 0L)
        val paused = TimerLogic.pause(started, 120_000L)
        assertEquals(120_000L, TimerLogic.stopDurationMs(paused, 999_999L))
    }

    @Test
    fun clockSkewBackwards_neverNegative() {
        val started = TimerLogic.start(1, 1, 5_000L)
        assertEquals(0L, TimerLogic.elapsedMs(started, 4_000L))
    }
}
