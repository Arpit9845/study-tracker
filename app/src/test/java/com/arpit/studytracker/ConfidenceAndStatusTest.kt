package com.arpit.studytracker

import com.arpit.studytracker.data.Confidence
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.util.StudyLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfidenceAndStatusTest {

    private val todayIso = "2026-12-21"

    private fun topic(
        id: Long,
        subjectId: Long = 1,
        name: String = "Topic $id",
        status: String = TopicStatus.IN_PROGRESS,
        confidence: String? = null,
        completedDate: String? = null,
        mcqsAttempted: Boolean = false,
        mcqCount: Int = 0,
        mcqCorrect: Int = 0
    ) = Topic(
        id = id, subjectId = subjectId, name = name, status = status,
        confidence = confidence, completedDate = completedDate,
        mcqsAttempted = mcqsAttempted, mcqCount = mcqCount, mcqCorrect = mcqCorrect
    )

    @Test
    fun applyStatusChange_becomingCompletedStampsDate() {
        val before = topic(1, status = TopicStatus.IN_PROGRESS)
        val after = StudyLogic.applyStatusChange(before, before.copy(status = TopicStatus.COMPLETED), todayIso)
        assertEquals(todayIso, after.completedDate)
    }

    @Test
    fun applyStatusChange_stayingCompletedKeepsDate() {
        val before = topic(1, status = TopicStatus.COMPLETED, completedDate = "2026-12-10")
        val after = StudyLogic.applyStatusChange(before, before.copy(name = "Renamed"), todayIso)
        assertEquals("2026-12-10", after.completedDate)
        // Legacy topic completed before v1.2 (null date) stays null on unrelated edits.
        val legacy = topic(2, status = TopicStatus.COMPLETED, completedDate = null)
        val legacyAfter = StudyLogic.applyStatusChange(legacy, legacy.copy(name = "Renamed"), todayIso)
        assertNull(legacyAfter.completedDate)
    }

    @Test
    fun applyStatusChange_leavingCompletedClearsDate() {
        val before = topic(1, status = TopicStatus.COMPLETED, completedDate = "2026-12-10")
        val after = StudyLogic.applyStatusChange(before, before.copy(status = TopicStatus.IN_PROGRESS), todayIso)
        assertNull(after.completedDate)
    }

    @Test
    fun applyStatusChange_newTopicCompletedStampsDate() {
        val fresh = topic(0, status = TopicStatus.COMPLETED)
        val after = StudyLogic.applyStatusChange(null, fresh, todayIso)
        assertEquals(todayIso, after.completedDate)
        val freshInProgress = topic(0, status = TopicStatus.IN_PROGRESS)
        assertNull(StudyLogic.applyStatusChange(null, freshInProgress, todayIso).completedDate)
    }

    @Test
    fun mcqActivityDelta_increaseLogsPositiveDelta() {
        val before = topic(1, mcqsAttempted = true, mcqCount = 20, mcqCorrect = 15)
        val after = before.copy(mcqCount = 50, mcqCorrect = 40)
        val delta = StudyLogic.mcqActivityDelta(before, after)!!
        assertEquals(30, delta.first)
        assertEquals(25, delta.second)
    }

    @Test
    fun mcqActivityDelta_correctionLogsNegativeDelta() {
        val before = topic(1, mcqsAttempted = true, mcqCount = 50, mcqCorrect = 40)
        val after = before.copy(mcqCount = 45, mcqCorrect = 38)
        val delta = StudyLogic.mcqActivityDelta(before, after)!!
        assertEquals(-5, delta.first)
        assertEquals(-2, delta.second)
    }

    @Test
    fun mcqActivityDelta_noCountChangeLogsNothing() {
        val before = topic(1, mcqsAttempted = true, mcqCount = 50, mcqCorrect = 40)
        assertNull(StudyLogic.mcqActivityDelta(before, before.copy(name = "Renamed")))
        // Toggling MCQs OFF keeps the counts and logs nothing.
        assertNull(StudyLogic.mcqActivityDelta(before, before.copy(mcqsAttempted = false)))
        // Toggling ON with unchanged counts logs nothing either.
        val off = topic(1, mcqsAttempted = false, mcqCount = 50, mcqCorrect = 40)
        assertNull(StudyLogic.mcqActivityDelta(off, off.copy(mcqsAttempted = true)))
    }

    @Test
    fun mcqActivityDelta_newTopicCountsFromZero() {
        val fresh = topic(0, mcqsAttempted = true, mcqCount = 30, mcqCorrect = 21)
        val delta = StudyLogic.mcqActivityDelta(null, fresh)!!
        assertEquals(30, delta.first)
        assertEquals(21, delta.second)
        assertNull(StudyLogic.mcqActivityDelta(null, topic(0)))
    }

    @Test
    fun confidenceValues_validate() {
        assertTrue(Confidence.isValid("Weak"))
        assertTrue(Confidence.isValid("Average"))
        assertTrue(Confidence.isValid("Strong"))
        assertTrue(Confidence.isValid(null)) // null = not rated, valid
        assertFalse(Confidence.isValid("weak"))
        assertFalse(Confidence.isValid("Bogus"))
        assertEquals(listOf("Weak", "Average", "Strong"), Confidence.ALL)
    }

    @Test
    fun filterByConfidence_eachFilter() {
        val topics = listOf(
            topic(1, confidence = "Weak"),
            topic(2, confidence = "Average"),
            topic(3, confidence = "Strong"),
            topic(4, confidence = null),
            topic(5, confidence = "Weak")
        )
        assertEquals(5, StudyLogic.filterByConfidence(topics, StudyLogic.ConfidenceFilter.ALL).size)
        assertEquals(listOf(1L, 5L), StudyLogic.filterByConfidence(topics, "Weak").map { it.id })
        assertEquals(listOf(2L), StudyLogic.filterByConfidence(topics, "Average").map { it.id })
        assertEquals(listOf(3L), StudyLogic.filterByConfidence(topics, "Strong").map { it.id })
        assertEquals(
            listOf(4L),
            StudyLogic.filterByConfidence(topics, StudyLogic.ConfidenceFilter.NOT_RATED).map { it.id }
        )
    }

    @Test
    fun weakTopicsGrouped_groupedBySubjectSorted() {
        val subjectNames = mapOf(1L to "Medicine", 2L to "Anatomy")
        val topics = listOf(
            topic(1, subjectId = 1, name = "Zeta", confidence = "Weak"),
            topic(2, subjectId = 2, name = "Brachial Plexus", confidence = "Weak"),
            topic(3, subjectId = 1, name = "Alpha", confidence = "Weak"),
            topic(4, subjectId = 1, name = "Strong One", confidence = "Strong"),
            topic(5, subjectId = 2, name = "Unrated", confidence = null)
        )
        val grouped = StudyLogic.weakTopicsGrouped(topics, subjectNames)
        assertEquals(listOf("Anatomy", "Medicine"), grouped.map { it.first })
        assertEquals(listOf("Alpha", "Zeta"), grouped[1].second.map { it.name })
        assertEquals(listOf("Brachial Plexus"), grouped[0].second.map { it.name })
    }

    @Test
    fun confidenceCounts_countsEachBucket() {
        val topics = listOf(
            topic(1, confidence = "Weak"),
            topic(2, confidence = "Weak"),
            topic(3, confidence = "Average"),
            topic(4, confidence = "Strong"),
            topic(5, confidence = null),
            topic(6, confidence = null)
        )
        val counts = StudyLogic.confidenceCounts(topics)
        assertEquals(2, counts["Weak"])
        assertEquals(1, counts["Average"])
        assertEquals(1, counts["Strong"])
        assertEquals(2, counts[StudyLogic.ConfidenceFilter.NOT_RATED])
        assertEquals(6, counts.values.sum())
    }

    @Test
    fun pluralAndCountLabel_singularForOne() {
        assertEquals("session", StudyLogic.plural(1, "session"))
        assertEquals("sessions", StudyLogic.plural(0, "session"))
        assertEquals("sessions", StudyLogic.plural(2, "session"))
        assertEquals("1 session", StudyLogic.countLabel(1, "session"))
        assertEquals("2 sessions", StudyLogic.countLabel(2, "session"))
        assertEquals("1 day", StudyLogic.countLabel(1, "day"))
        assertEquals("3 days", StudyLogic.countLabel(3, "day"))
        assertEquals("1 plan item", StudyLogic.countLabel(1, "plan item"))
        assertEquals("4 plan items", StudyLogic.countLabel(4, "plan item"))
    }
}
