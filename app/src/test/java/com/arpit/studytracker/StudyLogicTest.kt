package com.arpit.studytracker

import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.util.StudyLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StudyLogicTest {

    private fun topic(
        id: Long = 1,
        status: String = TopicStatus.NOT_STARTED,
        mcqCount: Int = 0,
        mcqCorrect: Int = 0,
        mcqsAttempted: Boolean = false
    ) = Topic(
        id = id, subjectId = 1, name = "T$id", status = status,
        mcqsAttempted = mcqsAttempted, mcqCount = mcqCount, mcqCorrect = mcqCorrect
    )

    private fun session(id: Long, topicId: Long, date: String, minutes: Long) = StudySession(
        id = id, topicId = topicId, startEpochMs = 0, endEpochMs = minutes * 60000,
        durationMs = minutes * 60000, date = date
    )

    @Test
    fun completionPercent_emptyIsZero() {
        assertEquals(0, StudyLogic.completionPercent(emptyList()))
    }

    @Test
    fun completionPercent_countsOnlyCompleted() {
        val topics = listOf(
            topic(1, TopicStatus.COMPLETED),
            topic(2, TopicStatus.IN_PROGRESS),
            topic(3, TopicStatus.COMPLETED),
            topic(4, TopicStatus.NOT_STARTED)
        )
        assertEquals(50, StudyLogic.completionPercent(topics))
    }

    @Test
    fun completionPercent_allCompleted() {
        val topics = listOf(topic(1, TopicStatus.COMPLETED), topic(2, TopicStatus.COMPLETED))
        assertEquals(100, StudyLogic.completionPercent(topics))
    }

    @Test
    fun accuracyPercent_basic() {
        assertEquals(75, StudyLogic.accuracyPercent(20, 15))
    }

    @Test
    fun accuracyPercent_noneAttemptedIsNull() {
        assertNull(StudyLogic.accuracyPercent(0, 0))
    }

    @Test
    fun accuracyPercent_clampsCorrectAboveAttempted() {
        assertEquals(100, StudyLogic.accuracyPercent(10, 25))
    }

    @Test
    fun isValidMcq_rejectsCorrectAboveAttempted() {
        assertFalse(StudyLogic.isValidMcq(10, 11))
        assertTrue(StudyLogic.isValidMcq(10, 10))
        assertTrue(StudyLogic.isValidMcq(0, 0))
        assertFalse(StudyLogic.isValidMcq(-1, 0))
    }

    @Test
    fun formatDuration_hoursAndMinutes() {
        assertEquals("4h 25m", StudyLogic.formatDuration((4 * 60 + 25) * 60000L))
        assertEquals("45m", StudyLogic.formatDuration(45 * 60000L))
        assertEquals("0m", StudyLogic.formatDuration(0))
    }

    @Test
    fun formatClock_mmssAndHmmss() {
        assertEquals("25:30", StudyLogic.formatClock(25 * 60000L + 30000L))
        assertEquals("1:05:09", StudyLogic.formatClock(3600000L + 5 * 60000L + 9000L))
    }

    @Test
    fun revisionStatus_overdueDerivedFromDate() {
        val today = LocalDate.of(2026, 12, 21)
        val overdue = Revision(id = 1, topicId = 1, dueDate = "2026-12-20")
        val dueToday = Revision(id = 2, topicId = 1, dueDate = "2026-12-21")
        val future = Revision(id = 3, topicId = 1, dueDate = "2026-12-25")
        val done = Revision(id = 4, topicId = 1, dueDate = "2026-12-10", completed = true, completedDate = "2026-12-11")
        assertEquals("Overdue", StudyLogic.revisionStatus(overdue, today))
        assertEquals("Pending", StudyLogic.revisionStatus(dueToday, today))
        assertEquals("Pending", StudyLogic.revisionStatus(future, today))
        assertEquals("Completed", StudyLogic.revisionStatus(done, today))
        assertTrue(StudyLogic.isDueToday(dueToday, today))
        assertFalse(StudyLogic.isDueToday(done, today))
    }

    @Test
    fun revisionNumbers_orderedByDueDate() {
        val revisions = listOf(
            Revision(id = 10, topicId = 1, dueDate = "2026-12-28"),
            Revision(id = 11, topicId = 1, dueDate = "2026-12-22"),
            Revision(id = 12, topicId = 1, dueDate = "2026-12-24"),
            Revision(id = 20, topicId = 2, dueDate = "2026-12-23")
        )
        val numbers = StudyLogic.revisionNumbers(revisions)
        assertEquals(1, numbers[11])
        assertEquals(2, numbers[12])
        assertEquals(3, numbers[10])
        assertEquals(1, numbers[20])
    }

    @Test
    fun revisionDates_lastAndNext() {
        val revisions = listOf(
            Revision(id = 1, topicId = 5, dueDate = "2026-12-10", completed = true, completedDate = "2026-12-10"),
            Revision(id = 2, topicId = 5, dueDate = "2026-12-15", completed = true, completedDate = "2026-12-16"),
            Revision(id = 3, topicId = 5, dueDate = "2026-12-28"),
            Revision(id = 4, topicId = 5, dueDate = "2026-12-24")
        )
        assertEquals(2, StudyLogic.completedRevisionCount(5, revisions))
        assertEquals("2026-12-16", StudyLogic.lastRevisionDate(5, revisions))
        assertEquals("2026-12-24", StudyLogic.nextRevisionDate(5, revisions))
    }

    @Test
    fun spacedDates_defaultIntervals() {
        val from = LocalDate.of(2026, 12, 21)
        val dates = StudyLogic.spacedDates(from, listOf(1, 3, 7, 15, 30))
        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 22),
                LocalDate.of(2026, 12, 24),
                LocalDate.of(2026, 12, 28),
                LocalDate.of(2027, 1, 5),
                LocalDate.of(2027, 1, 20)
            ),
            dates
        )
    }

    @Test
    fun parseIntervals_sortsDedupesAndDropsInvalid() {
        assertEquals(listOf(1, 3, 7, 30), StudyLogic.parseIntervals("7, 1,3,7, x, -2, 30"))
        assertEquals(emptyList<Int>(), StudyLogic.parseIntervals("abc"))
    }

    @Test
    fun dailyBuckets_last14Days() {
        val today = LocalDate.of(2026, 12, 21)
        val sessions = listOf(
            session(1, 1, "2026-12-21", 60),
            session(2, 1, "2026-12-21", 30),
            session(3, 1, "2026-12-20", 45),
            session(4, 1, "2026-12-01", 999) // outside 14-day window (starts 8 Dec)
        )
        val buckets = StudyLogic.dailyBuckets(sessions, today, 14)
        assertEquals(14, buckets.size)
        assertEquals(LocalDate.of(2026, 12, 8), buckets.first().start)
        assertEquals(90 * 60000L, buckets.last().durationMs)
        assertEquals(45 * 60000L, buckets[buckets.size - 2].durationMs)
        assertEquals((90 + 45) * 60000L, buckets.sumOf { it.durationMs })
    }

    @Test
    fun weeklyBuckets_mondayWeeks() {
        // 21 Dec 2026 is a Monday.
        val today = LocalDate.of(2026, 12, 21)
        val sessions = listOf(
            session(1, 1, "2026-12-21", 60), // this week
            session(2, 1, "2026-12-20", 30), // Sunday: previous week
            session(3, 1, "2026-12-14", 15)  // previous Monday
        )
        val buckets = StudyLogic.weeklyBuckets(sessions, today, 8)
        assertEquals(8, buckets.size)
        assertEquals(LocalDate.of(2026, 12, 21), buckets.last().start)
        assertEquals(60 * 60000L, buckets.last().durationMs)
        assertEquals(45 * 60000L, buckets[buckets.size - 2].durationMs)
    }

    @Test
    fun monthlyBuckets_last6Months() {
        val today = LocalDate.of(2026, 12, 21)
        val sessions = listOf(
            session(1, 1, "2026-12-05", 60),
            session(2, 1, "2026-11-30", 30),
            session(3, 1, "2026-06-15", 999) // outside 6 months (Jul..Dec)
        )
        val buckets = StudyLogic.monthlyBuckets(sessions, today, 6)
        assertEquals(6, buckets.size)
        assertEquals(LocalDate.of(2026, 7, 1), buckets.first().start)
        assertEquals(60 * 60000L, buckets.last().durationMs)
        assertEquals(30 * 60000L, buckets[buckets.size - 2].durationMs)
    }

    @Test
    fun dashboardStats_aggregates() {
        val today = LocalDate.of(2026, 12, 21)
        val topics = listOf(
            topic(1, TopicStatus.COMPLETED, mcqCount = 20, mcqCorrect = 15, mcqsAttempted = true),
            topic(2, TopicStatus.IN_PROGRESS, mcqCount = 10, mcqCorrect = 10, mcqsAttempted = true)
        )
        val sessions = listOf(
            session(1, 1, "2026-12-21", 60),
            session(2, 2, "2026-12-19", 30)
        )
        val revisions = listOf(
            Revision(id = 1, topicId = 1, dueDate = "2026-12-21"),
            Revision(id = 2, topicId = 1, dueDate = "2026-12-18"),
            Revision(id = 3, topicId = 2, dueDate = "2026-12-25"),
            Revision(id = 4, topicId = 2, dueDate = "2027-02-01")
        )
        val stats = StudyLogic.dashboardStats(1, topics, sessions, revisions, today)
        assertEquals(60 * 60000L, stats.todayMs)
        assertEquals(90 * 60000L, stats.totalMs)
        assertEquals(1, stats.completedTopics)
        assertEquals(1, stats.pendingTopics)
        assertEquals(30, stats.mcqsAttempted)
        assertEquals(25, stats.mcqsCorrect)
        assertEquals(1, stats.revisionsDueToday)
        assertEquals(1, stats.revisionsOverdue)
        assertEquals(1, stats.revisionsUpcoming7)
    }

    @Test
    fun revisionCompletionRate() {
        val revisions = listOf(
            Revision(id = 1, topicId = 1, dueDate = "2026-12-21", completed = true),
            Revision(id = 2, topicId = 1, dueDate = "2026-12-22"),
            Revision(id = 3, topicId = 1, dueDate = "2026-12-23", completed = true),
            Revision(id = 4, topicId = 1, dueDate = "2026-12-24")
        )
        assertEquals(50, StudyLogic.revisionCompletionRate(revisions))
        assertEquals(0, StudyLogic.revisionCompletionRate(emptyList()))
    }

    @Test
    fun topicAndSubjectDuration() {
        val sessions = listOf(
            session(1, 1, "2026-12-21", 60),
            session(2, 1, "2026-12-20", 30),
            session(3, 2, "2026-12-21", 15)
        )
        assertEquals(90 * 60000L, StudyLogic.topicDurationMs(1, sessions))
        assertEquals(105 * 60000L, StudyLogic.subjectDurationMs(setOf(1L, 2L), sessions))
    }
}
