package com.arpit.studytracker

import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.util.CalendarLogic
import com.arpit.studytracker.util.SearchLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SearchLogicTest {

    private val subjects = listOf(
        Subject(id = 1, name = "Medicine", colorArgb = 1, iconKey = "medical"),
        Subject(id = 2, name = "Surgery", colorArgb = 2, iconKey = "bolt"),
        Subject(id = 3, name = "Obstetrics & Gynaecology", colorArgb = 3, iconKey = "heart")
    )
    private val topics = listOf(
        Topic(id = 10, subjectId = 1, name = "Heart Failure", notes = "Diuretics first"),
        Topic(id = 11, subjectId = 1, parentTopicId = 10, name = "Diuretics", notes = "Furosemide dose"),
        Topic(id = 12, subjectId = 2, name = "Hernia", notes = "Mesh repair"),
        Topic(id = 13, subjectId = 3, name = "Partogram", notes = "Labour monitoring chart")
    )

    @Test
    fun search_matchesSubjectNameCaseInsensitive() {
        val results = SearchLogic.search("medicine", subjects, topics)
        assertEquals(listOf("Medicine"), results.subjects.map { it.name })
        assertTrue(results.topics.isEmpty())
    }

    @Test
    fun search_matchesTopicNameAndIncludesSubtopics() {
        val results = SearchLogic.search("DIURETICS", subjects, topics)
        // Topic 10 matches via notes, topic 11 (subtopic) via name.
        assertEquals(listOf(11L, 10L), results.topics.map { it.topic.id })
        val subtopicHit = results.topics.first { it.topic.id == 11L }
        assertFalse(subtopicHit.matchedInNotes)
        assertEquals("Medicine", subtopicHit.subjectName)
        val notesHit = results.topics.first { it.topic.id == 10L }
        assertTrue(notesHit.matchedInNotes)
    }

    @Test
    fun search_matchesNotesOnly() {
        val results = SearchLogic.search("mesh", subjects, topics)
        assertEquals(listOf(12L), results.topics.map { it.topic.id })
        assertTrue(results.topics.first().matchedInNotes)
        assertEquals("Surgery", results.topics.first().subjectName)
    }

    @Test
    fun search_groupsSubjectsAndTopics() {
        val results = SearchLogic.search("o", subjects, topics)
        // Subjects containing "o": Obstetrics & Gynaecology only.
        assertEquals(listOf(3L), results.subjects.map { it.id })
        // Topics containing "o" in name or notes: Diuretics (notes
        // "Furosemide dose") and Partogram (name). Sorted by name.
        assertEquals(listOf(11L, 13L), results.topics.map { it.topic.id })
    }

    @Test
    fun search_blankQueryReturnsEmpty() {
        assertTrue(SearchLogic.search("", subjects, topics).isEmpty)
        assertTrue(SearchLogic.search("   ", subjects, topics).isEmpty)
    }

    @Test
    fun search_noMatchReturnsEmpty() {
        val results = SearchLogic.search("zzzz", subjects, topics)
        assertTrue(results.isEmpty)
    }
}

class CalendarLogicTest {

    private fun session(id: Long, topicId: Long, date: String, minutes: Long, start: Long = 0) =
        StudySession(
            id = id, topicId = topicId, startEpochMs = start,
            endEpochMs = start + minutes * 60000, durationMs = minutes * 60000, date = date
        )

    @Test
    fun monthCells_mondayFirstDecember2026() {
        // 21 Dec 2026 is a Monday, so 1 Dec 2026 is a Tuesday -> offset 1.
        val cells = CalendarLogic.monthCells(YearMonth.of(2026, 12))
        assertEquals(null, cells[0])
        assertEquals(LocalDate.of(2026, 12, 1), cells[1])
        assertEquals(LocalDate.of(2026, 12, 21), cells[21])
        assertEquals(0, cells.size % 7)
        assertEquals(31, cells.count { it != null })
    }

    @Test
    fun monthCells_monthStartingOnMonday() {
        // 1 Jun 2026 is a Monday.
        val cells = CalendarLogic.monthCells(YearMonth.of(2026, 6))
        assertEquals(LocalDate.of(2026, 6, 1), cells[0])
        assertEquals(30, cells.count { it != null })
    }

    @Test
    fun dayActivity_minutesAndRevisionIndicators() {
        val date = LocalDate.of(2026, 12, 21)
        val sessions = listOf(
            session(1, 10, "2026-12-21", 45),
            session(2, 11, "2026-12-21", 30),
            session(3, 10, "2026-12-20", 60)
        )
        val revisions = listOf(
            Revision(id = 1, topicId = 10, dueDate = "2026-12-21"),
            Revision(id = 2, topicId = 11, dueDate = "2026-12-19", completed = true, completedDate = "2026-12-21"),
            Revision(id = 3, topicId = 10, dueDate = "2026-12-24")
        )
        val activity = CalendarLogic.dayActivity(date, sessions, revisions)
        assertEquals(75 * 60000L, activity.studyMs)
        assertEquals(75L, activity.studyMinutes)
        assertEquals(2, activity.sessionCount)
        assertEquals(1, activity.revisionsDue)
        assertTrue(activity.hasRevisionDue)
        assertEquals(1, activity.revisionsCompleted)
        assertTrue(activity.hasRevisionCompleted)
    }

    @Test
    fun monthActivity_coversEveryDay() {
        val activity = CalendarLogic.monthActivity(
            YearMonth.of(2026, 12),
            listOf(session(1, 10, "2026-12-05", 20)),
            emptyList()
        )
        assertEquals(31, activity.size)
        assertEquals(20L, activity.getValue(LocalDate.of(2026, 12, 5)).studyMinutes)
        assertEquals(0L, activity.getValue(LocalDate.of(2026, 12, 6)).studyMinutes)
    }

    @Test
    fun dayDetail_sessionsTopicsAndRevisions() {
        val date = LocalDate.of(2026, 12, 21)
        val topics = listOf(
            Topic(id = 10, subjectId = 1, name = "Heart Failure", lastStudiedDate = "2026-12-21"),
            Topic(id = 11, subjectId = 1, name = "Diuretics", lastStudiedDate = "2026-12-20"),
            Topic(id = 12, subjectId = 2, name = "Hernia", lastStudiedDate = "2026-12-21")
        )
        val sessions = listOf(
            session(2, 11, "2026-12-21", 30, start = 2000),
            session(1, 10, "2026-12-21", 45, start = 1000),
            session(3, 12, "2026-12-19", 15, start = 500)
        )
        val revisions = listOf(
            Revision(id = 1, topicId = 10, dueDate = "2026-12-21"),
            Revision(id = 2, topicId = 11, dueDate = "2026-12-18", completed = true, completedDate = "2026-12-21"),
            Revision(id = 3, topicId = 12, dueDate = "2026-12-21", completed = true, completedDate = "2026-12-21")
        )
        val detail = CalendarLogic.dayDetail(date, topics, sessions, revisions)
        assertEquals(75 * 60000L, detail.totalMs)
        // Sessions earliest first.
        assertEquals(listOf(1L, 2L), detail.sessions.map { it.id })
        // Topics: from sessions (10, 11) plus last-studied that day (10, 12), deduplicated.
        assertEquals(listOf(11L, 10L, 12L), detail.topicsStudied.map { it.id })
        assertEquals(listOf(2L, 3L), detail.revisionsCompleted.map { it.id })
        assertEquals(listOf(1L, 3L), detail.revisionsDue.map { it.id })
        assertFalse(detail.isEmpty)
    }

    @Test
    fun dayDetail_emptyDay() {
        val detail = CalendarLogic.dayDetail(
            LocalDate.of(2026, 12, 25), emptyList(), emptyList(), emptyList()
        )
        assertTrue(detail.isEmpty)
        assertEquals(0L, detail.totalMs)
    }
}
