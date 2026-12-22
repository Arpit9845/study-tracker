package com.arpit.studytracker.util

import com.arpit.studytracker.data.Confidence
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.data.VideoStatus

/**
 * Subject topic-list filtering, grouping and card badges (v1.3).
 *
 * Pure Kotlin (no Android dependency) so every rule is unit-testable:
 * the five filter dimensions, multi-select values, grouped/flat
 * ordering with parent/subtopic structure, the top-right card badge
 * per dimension, and per-subject preference encode/decode.
 */
object TopicFilterLogic {

    // ---------- Dimensions ----------

    enum class Dimension(val label: String) {
        STATUS("Status"),
        MCQ("MCQ"),
        THEORY("Theory"),
        LECTURE("Lecture"),
        CONFIDENCE("Confidence")
    }

    // Value keys. Status and Confidence reuse the stored strings;
    // MCQ/Theory/Lecture get short display keys.
    const val MCQ_SOLVED = "Solved"
    const val MCQ_NOT_SOLVED = "Not solved"
    const val THEORY_DONE = "Done"
    const val THEORY_NOT_DONE = "Not done"
    const val LECTURE_WATCHED = "Watched"
    const val LECTURE_PARTIAL = "Partial"
    const val LECTURE_NOT_WATCHED = "Not watched"
    const val CONFIDENCE_NOT_RATED = "Not rated"

    /** Value chips in display order for the filter bar. */
    fun filterValues(dimension: Dimension): List<String> = when (dimension) {
        Dimension.STATUS -> listOf(
            TopicStatus.COMPLETED, TopicStatus.IN_PROGRESS, TopicStatus.NOT_STARTED
        )
        Dimension.MCQ -> listOf(MCQ_SOLVED, MCQ_NOT_SOLVED)
        Dimension.THEORY -> listOf(THEORY_DONE, THEORY_NOT_DONE)
        Dimension.LECTURE -> listOf(LECTURE_WATCHED, LECTURE_PARTIAL, LECTURE_NOT_WATCHED)
        Dimension.CONFIDENCE -> listOf(
            Confidence.WEAK, Confidence.AVERAGE, Confidence.STRONG, CONFIDENCE_NOT_RATED
        )
    }

    /** Group order for the Grouped sort: study-priority first. */
    fun groupOrder(dimension: Dimension): List<String> = when (dimension) {
        Dimension.STATUS -> listOf(
            TopicStatus.IN_PROGRESS, TopicStatus.NOT_STARTED, TopicStatus.COMPLETED
        )
        Dimension.MCQ -> listOf(MCQ_NOT_SOLVED, MCQ_SOLVED)
        Dimension.THEORY -> listOf(THEORY_NOT_DONE, THEORY_DONE)
        Dimension.LECTURE -> listOf(LECTURE_NOT_WATCHED, LECTURE_PARTIAL, LECTURE_WATCHED)
        Dimension.CONFIDENCE -> listOf(
            Confidence.WEAK, Confidence.AVERAGE, Confidence.STRONG, CONFIDENCE_NOT_RATED
        )
    }

    /** The value key a topic falls under for [dimension]. */
    fun valueOf(topic: Topic, dimension: Dimension): String = when (dimension) {
        Dimension.STATUS -> topic.status
        Dimension.MCQ -> if (topic.mcqsAttempted) MCQ_SOLVED else MCQ_NOT_SOLVED
        Dimension.THEORY -> if (topic.theoryRead) THEORY_DONE else THEORY_NOT_DONE
        Dimension.LECTURE -> when (topic.videoStatus) {
            VideoStatus.WATCHED -> LECTURE_WATCHED
            VideoStatus.PARTIAL -> LECTURE_PARTIAL
            else -> LECTURE_NOT_WATCHED
        }
        Dimension.CONFIDENCE -> topic.confidence ?: CONFIDENCE_NOT_RATED
    }

    /**
     * Multi-select match. An empty [selectedValues] set means "All"
     * and matches every topic.
     */
    fun matches(topic: Topic, dimension: Dimension, selectedValues: Set<String>): Boolean =
        selectedValues.isEmpty() || valueOf(topic, dimension) in selectedValues

    /** Topics (parents and subtopics alike) matching the filter. */
    fun matchingTopics(
        topics: List<Topic>,
        dimension: Dimension,
        selectedValues: Set<String>
    ): List<Topic> = topics.filter { matches(it, dimension, selectedValues) }

    /** True when a filter is active but nothing matches (empty state). */
    fun isFilterEmpty(
        topics: List<Topic>,
        dimension: Dimension,
        selectedValues: Set<String>
    ): Boolean = topics.isNotEmpty() && matchingTopics(topics, dimension, selectedValues).isEmpty()

    // ---------- Sorting ----------

    enum class Sort(val label: String) {
        GROUPED("Grouped"),
        NAME("Name A–Z"),
        LAST_STUDIED("Last studied"),
        STUDY_TIME("Study time")
    }

    /** One renderable row of the subject topic list. */
    sealed interface Row {
        /** Section header for the Grouped sort: value label + count. */
        data class GroupHeader(val value: String, val count: Int) : Row

        /**
         * Dimmed context row naming the parent of the subtopics that
         * follow, used when the parent itself is not the row above
         * (filtered out, or in another group / sorted position).
         */
        data class ParentHeader(val parent: Topic) : Row

        /** A topic card. [isSubtopic] rows render indented. */
        data class TopicRow(val topic: Topic, val isSubtopic: Boolean) : Row
    }

    private fun byName(topics: List<Topic>): List<Topic> =
        topics.sortedBy { it.name.lowercase() }

    /**
     * Builds the full row list for a subject's topics.
     *
     * Grouped: sections follow [groupOrder]; each topic sits in the
     * group of its own dimension value. Within a group, top-level
     * topics come first (A–Z), each followed by its subtopics in the
     * same group; subtopics whose parent is not a row in the group
     * follow under a dimmed [Row.ParentHeader].
     *
     * Flat sorts order every matching topic by the chosen key; a
     * subtopic whose parent is not the immediately preceding topic
     * row gets a [Row.ParentHeader] so its context is never lost.
     */
    fun buildRows(
        topics: List<Topic>,
        durationsMs: Map<Long, Long>,
        dimension: Dimension,
        selectedValues: Set<String>,
        sort: Sort
    ): List<Row> {
        val matching = matchingTopics(topics, dimension, selectedValues)
        if (matching.isEmpty()) return emptyList()
        val byId = topics.associateBy { it.id }
        return when (sort) {
            Sort.GROUPED -> groupedRows(matching, byId, dimension)
            Sort.NAME, Sort.LAST_STUDIED, Sort.STUDY_TIME ->
                flatRows(matching, byId, durationsMs, sort)
        }
    }

    private fun groupedRows(
        matching: List<Topic>,
        byId: Map<Long, Topic>,
        dimension: Dimension
    ): List<Row> {
        val rows = mutableListOf<Row>()
        for (value in groupOrder(dimension)) {
            val groupTopics = matching.filter { valueOf(it, dimension) == value }
            if (groupTopics.isEmpty()) continue
            rows += Row.GroupHeader(value, groupTopics.size)
            val parentsInGroup = byName(groupTopics.filter { it.parentTopicId == null })
            val parentIdsInGroup = parentsInGroup.map { it.id }.toSet()
            for (parent in parentsInGroup) {
                rows += Row.TopicRow(parent, isSubtopic = false)
                byName(groupTopics.filter { it.parentTopicId == parent.id })
                    .forEach { rows += Row.TopicRow(it, isSubtopic = true) }
            }
            val orphans = groupTopics.filter {
                it.parentTopicId != null && it.parentTopicId !in parentIdsInGroup
            }
            val orphansByParent = orphans.groupBy { it.parentTopicId }
            val orphanParents = orphansByParent.keys
                .mapNotNull { byId[it] }
                .sortedBy { it.name.lowercase() }
            for (parent in orphanParents) {
                rows += Row.ParentHeader(parent)
                byName(orphansByParent[parent.id].orEmpty())
                    .forEach { rows += Row.TopicRow(it, isSubtopic = true) }
            }
            // Subtopics whose parent row is missing entirely (cannot
            // happen for one subject's topics, but never drop a row).
            val covered = parentsInGroup.map { it.id }.toSet() + orphanParents.map { it.id }
            orphans.filter { it.parentTopicId !in covered }
                .let { byName(it) }
                .forEach { rows += Row.TopicRow(it, isSubtopic = true) }
        }
        return rows
    }

    private fun flatRows(
        matching: List<Topic>,
        byId: Map<Long, Topic>,
        durationsMs: Map<Long, Long>,
        sort: Sort
    ): List<Row> {
        val sorted = when (sort) {
            Sort.NAME -> byName(matching)
            Sort.LAST_STUDIED -> matching.sortedWith(
                compareBy<Topic> { it.lastStudiedDate.isBlank() }
                    .thenByDescending { it.lastStudiedDate }
                    .thenBy { it.name.lowercase() }
            )
            Sort.STUDY_TIME -> matching.sortedWith(
                compareByDescending<Topic> { durationsMs[it.id] ?: 0L }
                    .thenBy { it.name.lowercase() }
            )
            Sort.GROUPED -> matching // unreachable; handled by caller
        }
        val rows = mutableListOf<Row>()
        var contextParentId: Long? = null
        for (topic in sorted) {
            val parentId = topic.parentTopicId
            if (parentId == null) {
                rows += Row.TopicRow(topic, isSubtopic = false)
                contextParentId = topic.id
            } else {
                if (contextParentId != parentId) {
                    byId[parentId]?.let { rows += Row.ParentHeader(it) }
                    contextParentId = parentId
                }
                rows += Row.TopicRow(topic, isSubtopic = true)
            }
        }
        return rows
    }

    // ---------- Card badge (top-right pill) ----------

    enum class BadgeTone { POSITIVE, IN_PROGRESS, NEUTRAL, WEAK, AVERAGE, STRONG }

    data class Badge(
        val text: String,
        val tone: BadgeTone,
        /** True when the pill itself carries the confidence dot. */
        val showConfidenceDot: Boolean = false
    )

    /** The top-right pill for [topic] under the active [dimension]. */
    fun badgeFor(topic: Topic, dimension: Dimension): Badge = when (dimension) {
        Dimension.STATUS -> when (topic.status) {
            TopicStatus.COMPLETED -> Badge(TopicStatus.COMPLETED, BadgeTone.POSITIVE)
            TopicStatus.IN_PROGRESS -> Badge(TopicStatus.IN_PROGRESS, BadgeTone.IN_PROGRESS)
            else -> Badge(TopicStatus.NOT_STARTED, BadgeTone.NEUTRAL)
        }
        Dimension.MCQ ->
            if (topic.mcqsAttempted) {
                Badge("MCQ ${topic.mcqCorrect}/${topic.mcqCount}", BadgeTone.POSITIVE)
            } else {
                Badge("MCQ pending", BadgeTone.NEUTRAL)
            }
        Dimension.THEORY ->
            if (topic.theoryRead) Badge("Theory done", BadgeTone.POSITIVE)
            else Badge("Theory pending", BadgeTone.NEUTRAL)
        Dimension.LECTURE -> when (topic.videoStatus) {
            VideoStatus.WATCHED -> Badge(LECTURE_WATCHED, BadgeTone.POSITIVE)
            VideoStatus.PARTIAL -> Badge(LECTURE_PARTIAL, BadgeTone.AVERAGE)
            else -> Badge(LECTURE_NOT_WATCHED, BadgeTone.NEUTRAL)
        }
        Dimension.CONFIDENCE -> when (topic.confidence) {
            Confidence.WEAK -> Badge(Confidence.WEAK, BadgeTone.WEAK, showConfidenceDot = true)
            Confidence.AVERAGE -> Badge(Confidence.AVERAGE, BadgeTone.AVERAGE, showConfidenceDot = true)
            Confidence.STRONG -> Badge(Confidence.STRONG, BadgeTone.STRONG, showConfidenceDot = true)
            else -> Badge(CONFIDENCE_NOT_RATED, BadgeTone.NEUTRAL)
        }
    }

    /**
     * Card subtitle: status · study time, plus MCQ counts when
     * attempted, plus the confidence label when rated (omitted under
     * the Confidence dimension, where the badge already shows it).
     */
    fun subtitleFor(topic: Topic, durationMs: Long, dimension: Dimension): String = buildString {
        append(topic.status)
        append(" · ")
        append(StudyLogic.formatDuration(durationMs))
        if (topic.mcqsAttempted && topic.mcqCount > 0) {
            append(" · MCQ ${topic.mcqCorrect}/${topic.mcqCount}")
        }
        if (topic.confidence != null && dimension != Dimension.CONFIDENCE) {
            append(" · ${topic.confidence}")
        }
        if (topic.parentTopicId != null) append(" · subtopic")
    }

    // ---------- Per-subject preferences ----------

    data class SubjectListPrefs(
        val dimension: Dimension = Dimension.STATUS,
        val sort: Sort = Sort.GROUPED
    )

    /** "STATUS|GROUPED" — tolerant decode: anything unknown → defaults. */
    fun encodePrefs(prefs: SubjectListPrefs): String =
        "${prefs.dimension.name}|${prefs.sort.name}"

    fun decodePrefs(raw: String?): SubjectListPrefs {
        if (raw.isNullOrBlank()) return SubjectListPrefs()
        val parts = raw.split("|")
        val dimension = Dimension.entries.firstOrNull { it.name == parts.getOrNull(0) }
            ?: Dimension.STATUS
        val sort = Sort.entries.firstOrNull { it.name == parts.getOrNull(1) }
            ?: Sort.GROUPED
        return SubjectListPrefs(dimension, sort)
    }

    /** Backup encoding of all per-subject prefs: "1=STATUS|GROUPED;2=MCQ|NAME". */
    fun encodePrefsMap(prefsBySubject: Map<Long, SubjectListPrefs>): String =
        prefsBySubject.entries
            .sortedBy { it.key }
            .joinToString(";") { (subjectId, prefs) -> "$subjectId=${encodePrefs(prefs)}" }

    /** Tolerant decode of [encodePrefsMap]; malformed entries are skipped. */
    fun decodePrefsMap(raw: String?): Map<Long, SubjectListPrefs> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = mutableMapOf<Long, SubjectListPrefs>()
        for (entry in raw.split(";")) {
            val eq = entry.indexOf('=')
            if (eq <= 0) continue
            val subjectId = entry.substring(0, eq).toLongOrNull() ?: continue
            result[subjectId] = decodePrefs(entry.substring(eq + 1))
        }
        return result
    }
}
