package com.arpit.studytracker

import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.util.StudyLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/**
 * The "MCQs attempted" toggle: OFF keeps the entered counts stored on
 * the topic but excludes them from every aggregate (Dashboard,
 * Analytics, subject stats, Excel all use StudyLogic.mcqTotals).
 */
class McqToggleTest {

    private fun topic(id: Long, attempted: Boolean, count: Int, correct: Int) = Topic(
        id = id, subjectId = 1, name = "T$id",
        status = TopicStatus.COMPLETED,
        mcqsAttempted = attempted, mcqCount = count, mcqCorrect = correct
    )

    @Test
    fun mcqTotals_countsOnlyToggleOn() {
        val topics = listOf(
            topic(1, attempted = true, count = 20, correct = 15),
            topic(2, attempted = false, count = 50, correct = 40),
            topic(3, attempted = true, count = 10, correct = 10)
        )
        val (attempted, correct) = StudyLogic.mcqTotals(topics)
        assertEquals(30, attempted)
        assertEquals(25, correct)
    }

    @Test
    fun mcqTotals_allOffIsZero() {
        val topics = listOf(topic(1, attempted = false, count = 50, correct = 40))
        val (attempted, correct) = StudyLogic.mcqTotals(topics)
        assertEquals(0, attempted)
        assertEquals(0, correct)
        assertNull(StudyLogic.accuracyPercent(attempted, correct))
    }

    @Test
    fun toggleOff_retainsCountsButExcludesFromDashboard() {
        val today = LocalDate.of(2026, 12, 21)
        val onTopic = topic(1, attempted = true, count = 20, correct = 15)
        val statsOn = StudyLogic.dashboardStats(1, listOf(onTopic), emptyList(), emptyList(), today)
        assertEquals(20, statsOn.mcqsAttempted)
        assertEquals(15, statsOn.mcqsCorrect)

        // Turning the toggle OFF retains the counts on the topic...
        val offTopic = onTopic.copy(mcqsAttempted = false)
        assertEquals(20, offTopic.mcqCount)
        assertEquals(15, offTopic.mcqCorrect)
        // ...but the dashboard excludes them.
        val statsOff = StudyLogic.dashboardStats(1, listOf(offTopic), emptyList(), emptyList(), today)
        assertEquals(0, statsOff.mcqsAttempted)
        assertEquals(0, statsOff.mcqsCorrect)

        // Turning it back ON restores the same totals.
        val backOn = offTopic.copy(mcqsAttempted = true)
        val statsBackOn = StudyLogic.dashboardStats(1, listOf(backOn), emptyList(), emptyList(), today)
        assertEquals(20, statsBackOn.mcqsAttempted)
        assertEquals(15, statsBackOn.mcqsCorrect)
    }

    @Test
    fun mcqTotals_clampsCorrectToAttempted() {
        val topics = listOf(topic(1, attempted = true, count = 10, correct = 25))
        val (attempted, correct) = StudyLogic.mcqTotals(topics)
        assertEquals(10, attempted)
        assertEquals(10, correct)
    }
}
