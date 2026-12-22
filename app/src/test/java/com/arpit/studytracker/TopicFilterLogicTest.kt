package com.arpit.studytracker

import com.arpit.studytracker.data.Subject
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.data.VideoStatus
import com.arpit.studytracker.util.BackupJson
import com.arpit.studytracker.util.TopicFilterLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopicFilterLogicTest {

    private fun topic(
        id: Long,
        name: String = "Topic $id",
        parentTopicId: Long? = null,
        status: String = TopicStatus.NOT_STARTED,
        videoStatus: String = VideoStatus.NOT_WATCHED,
        theoryRead: Boolean = false,
        mcqsAttempted: Boolean = false,
        mcqCount: Int = 0,
        mcqCorrect: Int = 0,
        confidence: String? = null,
        lastStudiedDate: String = ""
    ) = Topic(
        id = id, subjectId = 1, parentTopicId = parentTopicId, name = name,
        status = status, videoStatus = videoStatus, theoryRead = theoryRead,
        mcqsAttempted = mcqsAttempted, mcqCount = mcqCount, mcqCorrect = mcqCorrect,
        confidence = confidence, lastStudiedDate = lastStudiedDate
    )

    // ---------- valueOf / matches ----------

    @Test
    fun valueOf_statusDimension() {
        val t = topic(1, status = TopicStatus.IN_PROGRESS)
        assertEquals(
            TopicStatus.IN_PROGRESS,
            TopicFilterLogic.valueOf(t, TopicFilterLogic.Dimension.STATUS)
        )
    }

    @Test
    fun valueOf_mcqDimensionUsesAttemptedFlag() {
        assertEquals(
            TopicFilterLogic.MCQ_SOLVED,
            TopicFilterLogic.valueOf(topic(1, mcqsAttempted = true), TopicFilterLogic.Dimension.MCQ)
        )
        assertEquals(
            TopicFilterLogic.MCQ_NOT_SOLVED,
            TopicFilterLogic.valueOf(
                topic(2, mcqsAttempted = false, mcqCount = 40, mcqCorrect = 30),
                TopicFilterLogic.Dimension.MCQ
            )
        )
    }

    @Test
    fun valueOf_theoryDimension() {
        assertEquals(
            TopicFilterLogic.THEORY_DONE,
            TopicFilterLogic.valueOf(topic(1, theoryRead = true), TopicFilterLogic.Dimension.THEORY)
        )
        assertEquals(
            TopicFilterLogic.THEORY_NOT_DONE,
            TopicFilterLogic.valueOf(topic(2), TopicFilterLogic.Dimension.THEORY)
        )
    }

    @Test
    fun valueOf_lectureDimensionMapsVideoStatus() {
        assertEquals(
            TopicFilterLogic.LECTURE_WATCHED,
            TopicFilterLogic.valueOf(topic(1, videoStatus = VideoStatus.WATCHED), TopicFilterLogic.Dimension.LECTURE)
        )
        assertEquals(
            TopicFilterLogic.LECTURE_PARTIAL,
            TopicFilterLogic.valueOf(topic(2, videoStatus = VideoStatus.PARTIAL), TopicFilterLogic.Dimension.LECTURE)
        )
        assertEquals(
            TopicFilterLogic.LECTURE_NOT_WATCHED,
            TopicFilterLogic.valueOf(topic(3, videoStatus = VideoStatus.NOT_WATCHED), TopicFilterLogic.Dimension.LECTURE)
        )
    }

    @Test
    fun valueOf_confidenceDimensionNullIsNotRated() {
        assertEquals(
            "Weak",
            TopicFilterLogic.valueOf(topic(1, confidence = "Weak"), TopicFilterLogic.Dimension.CONFIDENCE)
        )
        assertEquals(
            TopicFilterLogic.CONFIDENCE_NOT_RATED,
            TopicFilterLogic.valueOf(topic(2, confidence = null), TopicFilterLogic.Dimension.CONFIDENCE)
        )
    }

    @Test
    fun matches_emptySelectionMeansAll() {
        val t = topic(1, status = TopicStatus.COMPLETED)
        assertTrue(TopicFilterLogic.matches(t, TopicFilterLogic.Dimension.STATUS, emptySet()))
    }

    @Test
    fun matches_multiSelectIsUnion() {
        val completed = topic(1, status = TopicStatus.COMPLETED)
        val inProgress = topic(2, status = TopicStatus.IN_PROGRESS)
        val notStarted = topic(3, status = TopicStatus.NOT_STARTED)
        val selected = setOf(TopicStatus.COMPLETED, TopicStatus.IN_PROGRESS)
        assertTrue(TopicFilterLogic.matches(completed, TopicFilterLogic.Dimension.STATUS, selected))
        assertTrue(TopicFilterLogic.matches(inProgress, TopicFilterLogic.Dimension.STATUS, selected))
        assertFalse(TopicFilterLogic.matches(notStarted, TopicFilterLogic.Dimension.STATUS, selected))
    }

    @Test
    fun filterValues_andGroupOrder_coverEveryValue() {
        for (dimension in TopicFilterLogic.Dimension.entries) {
            assertEquals(
                "dimension $dimension",
                TopicFilterLogic.filterValues(dimension).toSet(),
                TopicFilterLogic.groupOrder(dimension).toSet()
            )
        }
    }

    @Test
    fun groupOrder_statusIsStudyPriority() {
        assertEquals(
            listOf(TopicStatus.IN_PROGRESS, TopicStatus.NOT_STARTED, TopicStatus.COMPLETED),
            TopicFilterLogic.groupOrder(TopicFilterLogic.Dimension.STATUS)
        )
        assertEquals(
            listOf("Weak", "Average", "Strong", TopicFilterLogic.CONFIDENCE_NOT_RATED),
            TopicFilterLogic.groupOrder(TopicFilterLogic.Dimension.CONFIDENCE)
        )
    }

    @Test
    fun isFilterEmpty_onlyWhenTopicsExistAndNoneMatch() {
        val topics = listOf(topic(1, status = TopicStatus.COMPLETED))
        assertTrue(
            TopicFilterLogic.isFilterEmpty(
                topics, TopicFilterLogic.Dimension.STATUS, setOf(TopicStatus.NOT_STARTED)
            )
        )
        assertFalse(
            TopicFilterLogic.isFilterEmpty(
                topics, TopicFilterLogic.Dimension.STATUS, setOf(TopicStatus.COMPLETED)
            )
        )
        assertFalse(
            TopicFilterLogic.isFilterEmpty(
                emptyList(), TopicFilterLogic.Dimension.STATUS, setOf(TopicStatus.COMPLETED)
            )
        )
    }

    // ---------- Grouped rows ----------

    private fun rowSummary(rows: List<TopicFilterLogic.Row>): List<String> = rows.map { row ->
        when (row) {
            is TopicFilterLogic.Row.GroupHeader -> "H:${row.value}:${row.count}"
            is TopicFilterLogic.Row.ParentHeader -> "P:${row.parent.name}"
            is TopicFilterLogic.Row.TopicRow ->
                (if (row.isSubtopic) "  " else "") + "T:${row.topic.name}"
        }
    }

    @Test
    fun grouped_statusOrderHeadersAndCounts() {
        val topics = listOf(
            topic(1, "Done topic", status = TopicStatus.COMPLETED),
            topic(2, "Fresh topic", status = TopicStatus.NOT_STARTED),
            topic(3, "Active topic", status = TopicStatus.IN_PROGRESS)
        )
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.STATUS, emptySet(),
            TopicFilterLogic.Sort.GROUPED
        )
        assertEquals(
            listOf(
                "H:${TopicStatus.IN_PROGRESS}:1", "T:Active topic",
                "H:${TopicStatus.NOT_STARTED}:1", "T:Fresh topic",
                "H:${TopicStatus.COMPLETED}:1", "T:Done topic"
            ),
            rowSummary(rows)
        )
    }

    @Test
    fun grouped_subtopicFollowsParentInSameGroup() {
        val topics = listOf(
            topic(1, "Parent", status = TopicStatus.IN_PROGRESS),
            topic(2, "Child", parentTopicId = 1, status = TopicStatus.IN_PROGRESS)
        )
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.STATUS, emptySet(),
            TopicFilterLogic.Sort.GROUPED
        )
        assertEquals(
            listOf("H:${TopicStatus.IN_PROGRESS}:2", "T:Parent", "  T:Child"),
            rowSummary(rows)
        )
    }

    @Test
    fun grouped_subtopicInOtherGroupGetsParentHeader() {
        val topics = listOf(
            topic(1, "Parent", status = TopicStatus.COMPLETED),
            topic(2, "Child", parentTopicId = 1, status = TopicStatus.NOT_STARTED)
        )
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.STATUS, emptySet(),
            TopicFilterLogic.Sort.GROUPED
        )
        assertEquals(
            listOf(
                "H:${TopicStatus.NOT_STARTED}:1", "P:Parent", "  T:Child",
                "H:${TopicStatus.COMPLETED}:1", "T:Parent"
            ),
            rowSummary(rows)
        )
    }

    @Test
    fun grouped_filteredOutParentStillShowsMatchingSubtopic() {
        val topics = listOf(
            topic(1, "Parent", status = TopicStatus.COMPLETED),
            topic(2, "Child", parentTopicId = 1, status = TopicStatus.NOT_STARTED)
        )
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.STATUS,
            setOf(TopicStatus.NOT_STARTED), TopicFilterLogic.Sort.GROUPED
        )
        assertEquals(
            listOf("H:${TopicStatus.NOT_STARTED}:1", "P:Parent", "  T:Child"),
            rowSummary(rows)
        )
    }

    @Test
    fun grouped_mcqDimension() {
        val topics = listOf(
            topic(1, "Solved topic", mcqsAttempted = true, mcqCount = 50, mcqCorrect = 35),
            topic(2, "Pending topic")
        )
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.MCQ, emptySet(),
            TopicFilterLogic.Sort.GROUPED
        )
        assertEquals(
            listOf(
                "H:${TopicFilterLogic.MCQ_NOT_SOLVED}:1", "T:Pending topic",
                "H:${TopicFilterLogic.MCQ_SOLVED}:1", "T:Solved topic"
            ),
            rowSummary(rows)
        )
    }

    @Test
    fun grouped_confidenceWeakFirst() {
        val topics = listOf(
            topic(1, "Strong topic", confidence = "Strong"),
            topic(2, "Weak topic", confidence = "Weak"),
            topic(3, "Unrated topic")
        )
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.CONFIDENCE, emptySet(),
            TopicFilterLogic.Sort.GROUPED
        )
        assertEquals(
            listOf(
                "H:Weak:1", "T:Weak topic",
                "H:Strong:1", "T:Strong topic",
                "H:${TopicFilterLogic.CONFIDENCE_NOT_RATED}:1", "T:Unrated topic"
            ),
            rowSummary(rows)
        )
    }

    @Test
    fun grouped_withinGroupAlphabetical() {
        val topics = listOf(
            topic(1, "Zeta", status = TopicStatus.IN_PROGRESS),
            topic(2, "alpha", status = TopicStatus.IN_PROGRESS),
            topic(3, "Mid", status = TopicStatus.IN_PROGRESS)
        )
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.STATUS, emptySet(),
            TopicFilterLogic.Sort.GROUPED
        )
        assertEquals(
            listOf("H:${TopicStatus.IN_PROGRESS}:3", "T:alpha", "T:Mid", "T:Zeta"),
            rowSummary(rows)
        )
    }

    // ---------- Flat sorts ----------

    @Test
    fun flat_nameSortIsAlphabeticalWithParentContext() {
        val topics = listOf(
            topic(1, "Zulu parent"),
            topic(2, "Alpha child", parentTopicId = 1),
            topic(3, "Middle")
        )
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.STATUS, emptySet(),
            TopicFilterLogic.Sort.NAME
        )
        assertEquals(
            listOf("P:Zulu parent", "  T:Alpha child", "T:Middle", "T:Zulu parent"),
            rowSummary(rows)
        )
    }

    @Test
    fun flat_lastStudiedMostRecentFirstNeverStudiedLast() {
        val topics = listOf(
            topic(1, "Old", lastStudiedDate = "2026-12-10"),
            topic(2, "Never"),
            topic(3, "Recent", lastStudiedDate = "2026-12-20")
        )
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.STATUS, emptySet(),
            TopicFilterLogic.Sort.LAST_STUDIED
        )
        assertEquals(listOf("T:Recent", "T:Old", "T:Never"), rowSummary(rows))
    }

    @Test
    fun flat_studyTimeHighestFirst() {
        val topics = listOf(topic(1, "Light"), topic(2, "Heavy"), topic(3, "None"))
        val durations = mapOf(1L to 30 * 60_000L, 2L to 120 * 60_000L)
        val rows = TopicFilterLogic.buildRows(
            topics, durations, TopicFilterLogic.Dimension.STATUS, emptySet(),
            TopicFilterLogic.Sort.STUDY_TIME
        )
        assertEquals(listOf("T:Heavy", "T:Light", "T:None"), rowSummary(rows))
    }

    @Test
    fun flat_filterAppliesToSubtopicsAndParentsAlike() {
        val topics = listOf(
            topic(1, "Parent", theoryRead = true),
            topic(2, "Child", parentTopicId = 1, theoryRead = false)
        )
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.THEORY,
            setOf(TopicFilterLogic.THEORY_NOT_DONE), TopicFilterLogic.Sort.NAME
        )
        assertEquals(listOf("P:Parent", "  T:Child"), rowSummary(rows))
    }

    @Test
    fun buildRows_noMatchesReturnsEmpty() {
        val topics = listOf(topic(1, status = TopicStatus.COMPLETED))
        val rows = TopicFilterLogic.buildRows(
            topics, emptyMap(), TopicFilterLogic.Dimension.STATUS,
            setOf(TopicStatus.NOT_STARTED), TopicFilterLogic.Sort.GROUPED
        )
        assertTrue(rows.isEmpty())
    }

    // ---------- Badge ----------

    @Test
    fun badge_statusDimension() {
        val dim = TopicFilterLogic.Dimension.STATUS
        assertEquals(
            TopicFilterLogic.Badge(TopicStatus.COMPLETED, TopicFilterLogic.BadgeTone.POSITIVE),
            TopicFilterLogic.badgeFor(topic(1, status = TopicStatus.COMPLETED), dim)
        )
        assertEquals(
            TopicFilterLogic.Badge(TopicStatus.IN_PROGRESS, TopicFilterLogic.BadgeTone.IN_PROGRESS),
            TopicFilterLogic.badgeFor(topic(2, status = TopicStatus.IN_PROGRESS), dim)
        )
        assertEquals(
            TopicFilterLogic.Badge(TopicStatus.NOT_STARTED, TopicFilterLogic.BadgeTone.NEUTRAL),
            TopicFilterLogic.badgeFor(topic(3), dim)
        )
    }

    @Test
    fun badge_mcqDimensionShowsCorrectOverAttempted() {
        val dim = TopicFilterLogic.Dimension.MCQ
        assertEquals(
            TopicFilterLogic.Badge("MCQ 35/50", TopicFilterLogic.BadgeTone.POSITIVE),
            TopicFilterLogic.badgeFor(topic(1, mcqsAttempted = true, mcqCount = 50, mcqCorrect = 35), dim)
        )
        assertEquals(
            TopicFilterLogic.Badge("MCQ pending", TopicFilterLogic.BadgeTone.NEUTRAL),
            TopicFilterLogic.badgeFor(topic(2), dim)
        )
        // Toggled on with no counts recorded yet: literal 0/0.
        assertEquals(
            "MCQ 0/0",
            TopicFilterLogic.badgeFor(topic(3, mcqsAttempted = true), dim).text
        )
    }

    @Test
    fun badge_theoryDimension() {
        val dim = TopicFilterLogic.Dimension.THEORY
        assertEquals(
            TopicFilterLogic.Badge("Theory done", TopicFilterLogic.BadgeTone.POSITIVE),
            TopicFilterLogic.badgeFor(topic(1, theoryRead = true), dim)
        )
        assertEquals(
            TopicFilterLogic.Badge("Theory pending", TopicFilterLogic.BadgeTone.NEUTRAL),
            TopicFilterLogic.badgeFor(topic(2), dim)
        )
    }

    @Test
    fun badge_lectureDimension() {
        val dim = TopicFilterLogic.Dimension.LECTURE
        assertEquals(
            TopicFilterLogic.Badge("Watched", TopicFilterLogic.BadgeTone.POSITIVE),
            TopicFilterLogic.badgeFor(topic(1, videoStatus = VideoStatus.WATCHED), dim)
        )
        assertEquals(
            TopicFilterLogic.Badge("Partial", TopicFilterLogic.BadgeTone.AVERAGE),
            TopicFilterLogic.badgeFor(topic(2, videoStatus = VideoStatus.PARTIAL), dim)
        )
        assertEquals(
            TopicFilterLogic.Badge("Not watched", TopicFilterLogic.BadgeTone.NEUTRAL),
            TopicFilterLogic.badgeFor(topic(3), dim)
        )
    }

    @Test
    fun badge_confidenceDimensionCarriesDot() {
        val dim = TopicFilterLogic.Dimension.CONFIDENCE
        assertEquals(
            TopicFilterLogic.Badge("Weak", TopicFilterLogic.BadgeTone.WEAK, showConfidenceDot = true),
            TopicFilterLogic.badgeFor(topic(1, confidence = "Weak"), dim)
        )
        assertEquals(
            TopicFilterLogic.Badge("Average", TopicFilterLogic.BadgeTone.AVERAGE, showConfidenceDot = true),
            TopicFilterLogic.badgeFor(topic(2, confidence = "Average"), dim)
        )
        assertEquals(
            TopicFilterLogic.Badge("Strong", TopicFilterLogic.BadgeTone.STRONG, showConfidenceDot = true),
            TopicFilterLogic.badgeFor(topic(3, confidence = "Strong"), dim)
        )
        assertEquals(
            TopicFilterLogic.Badge("Not rated", TopicFilterLogic.BadgeTone.NEUTRAL),
            TopicFilterLogic.badgeFor(topic(4), dim)
        )
    }

    // ---------- Subtitle ----------

    @Test
    fun subtitle_statusTimeMcqAndConfidence() {
        val t = topic(
            1, status = TopicStatus.COMPLETED, mcqsAttempted = true,
            mcqCount = 50, mcqCorrect = 35, confidence = "Strong"
        )
        assertEquals(
            "Completed · 1h 30m · MCQ 35/50 · Strong",
            TopicFilterLogic.subtitleFor(t, 90 * 60_000L, TopicFilterLogic.Dimension.STATUS)
        )
    }

    @Test
    fun subtitle_confidenceOmittedUnderConfidenceDimension() {
        val t = topic(1, status = TopicStatus.IN_PROGRESS, confidence = "Weak")
        assertEquals(
            "In Progress · 0m",
            TopicFilterLogic.subtitleFor(t, 0L, TopicFilterLogic.Dimension.CONFIDENCE)
        )
    }

    @Test
    fun subtitle_mcqOmittedWhenNoCountsAndSubtopicSuffix() {
        val t = topic(2, parentTopicId = 1, mcqsAttempted = true, mcqCount = 0)
        assertEquals(
            "Not Started · 0m · subtopic",
            TopicFilterLogic.subtitleFor(t, 0L, TopicFilterLogic.Dimension.MCQ)
        )
    }

    // ---------- Preferences ----------

    @Test
    fun prefs_encodeDecodeRoundTrip() {
        val prefs = TopicFilterLogic.SubjectListPrefs(
            TopicFilterLogic.Dimension.MCQ, TopicFilterLogic.Sort.STUDY_TIME
        )
        assertEquals(prefs, TopicFilterLogic.decodePrefs(TopicFilterLogic.encodePrefs(prefs)))
    }

    @Test
    fun prefs_decodeDefaultsForMissingOrGarbage() {
        val defaults = TopicFilterLogic.SubjectListPrefs()
        assertEquals(TopicFilterLogic.Dimension.STATUS, defaults.dimension)
        assertEquals(TopicFilterLogic.Sort.GROUPED, defaults.sort)
        assertEquals(defaults, TopicFilterLogic.decodePrefs(null))
        assertEquals(defaults, TopicFilterLogic.decodePrefs(""))
        assertEquals(defaults, TopicFilterLogic.decodePrefs("nonsense"))
        assertEquals(
            TopicFilterLogic.SubjectListPrefs(
                TopicFilterLogic.Dimension.THEORY, TopicFilterLogic.Sort.GROUPED
            ),
            TopicFilterLogic.decodePrefs("THEORY|bogus")
        )
    }

    @Test
    fun prefsMap_encodeDecodeRoundTrip() {
        val map = mapOf(
            2L to TopicFilterLogic.SubjectListPrefs(
                TopicFilterLogic.Dimension.MCQ, TopicFilterLogic.Sort.NAME
            ),
            1L to TopicFilterLogic.SubjectListPrefs()
        )
        val encoded = TopicFilterLogic.encodePrefsMap(map)
        assertEquals("1=STATUS|GROUPED;2=MCQ|NAME", encoded)
        assertEquals(map, TopicFilterLogic.decodePrefsMap(encoded))
    }

    @Test
    fun prefsMap_decodeSkipsMalformedEntries() {
        val decoded = TopicFilterLogic.decodePrefsMap("junk;3=LECTURE|LAST_STUDIED;=MCQ|NAME;x=THEORY|NAME")
        assertEquals(
            mapOf(
                3L to TopicFilterLogic.SubjectListPrefs(
                    TopicFilterLogic.Dimension.LECTURE, TopicFilterLogic.Sort.LAST_STUDIED
                )
            ),
            decoded
        )
        assertTrue(TopicFilterLogic.decodePrefsMap(null).isEmpty())
        assertTrue(TopicFilterLogic.decodePrefsMap("").isEmpty())
    }

    // ---------- Backup integration ----------

    private fun backupData(
        prefs: Map<Long, TopicFilterLogic.SubjectListPrefs>
    ): BackupJson.BackupData = BackupJson.BackupData(
        subjects = listOf(Subject(id = 1, name = "Medicine", colorArgb = 0xFF42A5F5, iconKey = "book")),
        topics = listOf(topic(10, "ABG")),
        sessions = emptyList(),
        revisions = emptyList(),
        themeMode = "System",
        spacedIntervals = "1,3,7,15,30",
        notificationsEnabled = true,
        subjectListPrefs = prefs
    )

    @Test
    fun backup_subjectListPrefsRoundTrip() {
        val prefs = mapOf(
            1L to TopicFilterLogic.SubjectListPrefs(
                TopicFilterLogic.Dimension.CONFIDENCE, TopicFilterLogic.Sort.LAST_STUDIED
            )
        )
        val json = BackupJson.encode(backupData(prefs), "2026-12-21")
        val parsed = BackupJson.parse(json)
        assertTrue(parsed.isValid)
        assertEquals(prefs, parsed.data!!.subjectListPrefs)
    }

    @Test
    fun backup_withoutPrefsKeyRestoresWithDefaults() {
        // A v1.2-era backup: no subjectListPrefs in settings.
        val json = BackupJson.encode(backupData(emptyMap()), "2026-12-21")
            .replace(Regex(", \"subjectListPrefs\": \"[^\"]*\""), "")
        assertFalse(json.contains("subjectListPrefs"))
        val parsed = BackupJson.parse(json)
        assertTrue(parsed.isValid)
        assertTrue(parsed.data!!.subjectListPrefs.isEmpty())
    }

    @Test
    fun backup_prefsForMissingSubjectsAreDropped() {
        val prefs = mapOf(
            1L to TopicFilterLogic.SubjectListPrefs(),
            99L to TopicFilterLogic.SubjectListPrefs(
                TopicFilterLogic.Dimension.MCQ, TopicFilterLogic.Sort.NAME
            )
        )
        val json = BackupJson.encode(backupData(prefs), "2026-12-21")
        val parsed = BackupJson.parse(json)
        assertTrue(parsed.isValid)
        assertEquals(setOf(1L), parsed.data!!.subjectListPrefs.keys)
    }
}
