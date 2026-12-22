package com.arpit.studytracker.util

import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.RevisionStatus
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.TimerState
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.data.VideoStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

object Dates {
    fun parse(iso: String): LocalDate? =
        try {
            if (iso.isBlank()) null else LocalDate.parse(iso)
        } catch (e: Exception) {
            null
        }

    fun todayIso(): String = LocalDate.now().toString()

    fun formatDisplay(iso: String): String {
        val d = parse(iso) ?: return "—"
        return "${d.dayOfMonth} ${d.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${d.year}"
    }
}

object StudyLogic {

    /** Subject completion: completed topics / total topics. 0 topics = 0%. */
    fun completionPercent(topics: List<Topic>): Int {
        if (topics.isEmpty()) return 0
        val done = topics.count { it.status == TopicStatus.COMPLETED }
        return (done * 100) / topics.size
    }

    fun completionFraction(topics: List<Topic>): Float {
        if (topics.isEmpty()) return 0f
        return topics.count { it.status == TopicStatus.COMPLETED }.toFloat() / topics.size
    }

    /** MCQ accuracy in percent (0..100). Null when nothing attempted. */
    fun accuracyPercent(attempted: Int, correct: Int): Int? {
        if (attempted <= 0) return null
        val safeCorrect = correct.coerceIn(0, attempted)
        return (safeCorrect * 100) / attempted
    }

    fun isValidMcq(attempted: Int, correct: Int): Boolean =
        attempted >= 0 && correct >= 0 && correct <= attempted

    /**
     * MCQ totals (attempted, correct) counting only topics whose
     * "MCQs attempted" toggle is ON. A topic with the toggle OFF keeps
     * its entered counts in the database but contributes nothing here,
     * so Dashboard, Analytics, subject stats and Excel all agree.
     */
    fun mcqTotals(topics: List<Topic>): Pair<Int, Int> {
        val counted = topics.filter { it.mcqsAttempted }
        val attempted = counted.sumOf { it.mcqCount.coerceAtLeast(0) }
        val correct = counted.sumOf { it.mcqCorrect.coerceIn(0, it.mcqCount.coerceAtLeast(0)) }
        return attempted to correct
    }

    /** "1 session" / "2 sessions" — correct singular/plural for counts. */
    fun plural(count: Int, singular: String, plural: String = singular + "s"): String =
        if (count == 1) singular else plural

    fun countLabel(count: Int, singular: String, plural: String = singular + "s"): String =
        "$count ${plural(count, singular, plural)}"

    // ---------- Topic completion date (v1.2) ----------

    /**
     * Applies a status change to [topic], maintaining completedDate:
     * becoming Completed stamps [todayIso]; leaving Completed clears
     * it; staying Completed keeps the existing stamp (topics completed
     * before v1.2 keep null — their completion day is unknown).
     * [previous] is the stored topic, or null for a brand-new topic.
     */
    fun applyStatusChange(previous: Topic?, topic: Topic, todayIso: String): Topic {
        val wasCompleted = previous?.status == TopicStatus.COMPLETED
        val completedDate = when {
            topic.status != TopicStatus.COMPLETED -> null
            wasCompleted -> previous?.completedDate
            else -> todayIso
        }
        return topic.copy(completedDate = completedDate)
    }

    // ---------- MCQ activity (v1.2) ----------

    /**
     * The mcq_activity delta for a count change, or null when the
     * counts did not change. Based on the raw stored counts: flipping
     * the MCQs-attempted toggle alone logs nothing (history is kept),
     * increases log positive deltas and corrections log negative ones.
     * [previous] null (new topic) counts from zero.
     */
    fun mcqActivityDelta(
        previous: Topic?,
        updated: Topic
    ): Pair<Int, Int>? {
        val oldAttempted = (previous?.mcqCount ?: 0).coerceAtLeast(0)
        val oldCorrect = (previous?.mcqCorrect ?: 0).coerceAtLeast(0)
        val newAttempted = updated.mcqCount.coerceAtLeast(0)
        val newCorrect = updated.mcqCorrect.coerceAtLeast(0)
        val deltaAttempted = newAttempted - oldAttempted
        val deltaCorrect = newCorrect - oldCorrect
        if (deltaAttempted == 0 && deltaCorrect == 0) return null
        return deltaAttempted to deltaCorrect
    }

    // ---------- Confidence (v1.2) ----------

    /** Confidence filter values used by the subject topic list. */
    object ConfidenceFilter {
        const val ALL = "All"
        const val NOT_RATED = "Not rated"
        val ALL_FILTERS = listOf(ALL, "Weak", "Average", "Strong", NOT_RATED)
    }

    fun filterByConfidence(topics: List<Topic>, filter: String): List<Topic> = when (filter) {
        ConfidenceFilter.ALL -> topics
        ConfidenceFilter.NOT_RATED -> topics.filter { it.confidence == null }
        else -> topics.filter { it.confidence == filter }
    }

    /** Weak topics grouped by subject name, subjects and topics sorted. */
    fun weakTopicsGrouped(
        topics: List<Topic>,
        subjectNameById: Map<Long, String>
    ): List<Pair<String, List<Topic>>> =
        topics.filter { it.confidence == "Weak" }
            .groupBy { subjectNameById[it.subjectId] ?: "Subject" }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
            .map { (subject, weak) -> subject to weak.sortedBy { it.name.lowercase() } }

    /** Counts per confidence level: Weak, Average, Strong, Not rated. */
    fun confidenceCounts(topics: List<Topic>): Map<String, Int> = mapOf(
        "Weak" to topics.count { it.confidence == "Weak" },
        "Average" to topics.count { it.confidence == "Average" },
        "Strong" to topics.count { it.confidence == "Strong" },
        ConfidenceFilter.NOT_RATED to topics.count { it.confidence == null }
    )

    fun topicDurationMs(topicId: Long, sessions: List<StudySession>): Long =
        sessions.filter { it.topicId == topicId }.sumOf { it.durationMs }

    fun subjectDurationMs(subjectTopicIds: Set<Long>, sessions: List<StudySession>): Long =
        sessions.filter { it.topicId in subjectTopicIds }.sumOf { it.durationMs }

    fun formatDuration(ms: Long): String {
        if (ms <= 0) return "0m"
        val totalMinutes = ms / 60000
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    fun formatDurationHm(ms: Long): String {
        val totalMinutes = ms / 60000
        return "${totalMinutes / 60}:${(totalMinutes % 60).toString().padStart(2, '0')}"
    }

    fun formatClock(ms: Long): String {
        val totalSeconds = ms / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) {
            "%d:%02d:%02d".format(h, m, s)
        } else {
            "%02d:%02d".format(m, s)
        }
    }

    // ---------- Revisions ----------

    fun revisionStatus(revision: Revision, today: LocalDate): String {
        if (revision.completed) return RevisionStatus.COMPLETED
        val due = Dates.parse(revision.dueDate) ?: return RevisionStatus.PENDING
        return if (due.isBefore(today)) RevisionStatus.OVERDUE else RevisionStatus.PENDING
    }

    fun isDueToday(revision: Revision, today: LocalDate): Boolean =
        !revision.completed && Dates.parse(revision.dueDate) == today

    fun isOverdue(revision: Revision, today: LocalDate): Boolean =
        revisionStatus(revision, today) == RevisionStatus.OVERDUE

    /** Revision number per topic, ordered by due date then id (1-based). */
    fun revisionNumbers(revisions: List<Revision>): Map<Long, Int> {
        val result = mutableMapOf<Long, Int>()
        revisions.groupBy { it.topicId }.forEach { (_, list) ->
            list.sortedWith(compareBy<Revision> { it.dueDate }.thenBy { it.id })
                .forEachIndexed { index, rev -> result[rev.id] = index + 1 }
        }
        return result
    }

    fun completedRevisionCount(topicId: Long, revisions: List<Revision>): Int =
        revisions.count { it.topicId == topicId && it.completed }

    fun lastRevisionDate(topicId: Long, revisions: List<Revision>): String? =
        revisions.filter { it.topicId == topicId && it.completed }
            .mapNotNull { Dates.parse(it.completedDate) }
            .maxOrNull()?.toString()

    fun nextRevisionDate(topicId: Long, revisions: List<Revision>): String? =
        revisions.filter { it.topicId == topicId && !it.completed }
            .mapNotNull { Dates.parse(it.dueDate) }
            .minOrNull()?.toString()

    fun parseIntervals(text: String): List<Int> =
        text.split(",").mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }.distinct().sorted()

    fun spacedDates(from: LocalDate, intervals: List<Int>): List<LocalDate> =
        intervals.filter { it > 0 }.sorted().map { from.plusDays(it.toLong()) }

    // ---------- Analytics bucketing ----------

    data class Bucket(val label: String, val start: LocalDate, val durationMs: Long)

    fun dailyBuckets(sessions: List<StudySession>, today: LocalDate, days: Int = 14): List<Bucket> {
        val byDate = sessions.groupBy { Dates.parse(it.date) }
        return (days - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            Bucket(
                label = "${date.dayOfMonth}/${date.monthValue}",
                start = date,
                durationMs = byDate[date]?.sumOf { it.durationMs } ?: 0L
            )
        }
    }

    fun weeklyBuckets(sessions: List<StudySession>, today: LocalDate, weeks: Int = 8): List<Bucket> {
        val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (weeks - 1 downTo 0).map { offset ->
            val monday = thisMonday.minusWeeks(offset.toLong())
            val sunday = monday.plusDays(6)
            val ms = sessions.filter {
                val d = Dates.parse(it.date)
                d != null && !d.isBefore(monday) && !d.isAfter(sunday)
            }.sumOf { it.durationMs }
            Bucket(label = "${monday.dayOfMonth}/${monday.monthValue}", start = monday, durationMs = ms)
        }
    }

    fun monthlyBuckets(sessions: List<StudySession>, today: LocalDate, months: Int = 6): List<Bucket> {
        val thisMonth = YearMonth.from(today)
        return (months - 1 downTo 0).map { offset ->
            val ym = thisMonth.minusMonths(offset.toLong())
            val ms = sessions.filter {
                val d = Dates.parse(it.date)
                d != null && YearMonth.from(d) == ym
            }.sumOf { it.durationMs }
            Bucket(
                label = ym.month.name.take(3),
                start = ym.atDay(1),
                durationMs = ms
            )
        }
    }

    fun durationOnDate(sessions: List<StudySession>, date: LocalDate): Long =
        sessions.filter { Dates.parse(it.date) == date }.sumOf { it.durationMs }

    // ---------- Dashboard aggregates ----------

    data class DashboardStats(
        val todayMs: Long,
        val totalMs: Long,
        val subjectCount: Int,
        val topicCount: Int,
        val completedTopics: Int,
        val pendingTopics: Int,
        val videosWatched: Int,
        val mcqsAttempted: Int,
        val mcqsCorrect: Int,
        val testsCompleted: Int,
        val revisionsDueToday: Int,
        val revisionsOverdue: Int,
        val revisionsUpcoming7: Int
    )

    fun dashboardStats(
        subjectCount: Int,
        topics: List<Topic>,
        sessions: List<StudySession>,
        revisions: List<Revision>,
        today: LocalDate
    ): DashboardStats {
        val completed = topics.count { it.status == TopicStatus.COMPLETED }
        val (mcqAttempted, mcqCorrect) = mcqTotals(topics)
        return DashboardStats(
            todayMs = durationOnDate(sessions, today),
            totalMs = sessions.sumOf { it.durationMs },
            subjectCount = subjectCount,
            topicCount = topics.size,
            completedTopics = completed,
            pendingTopics = topics.size - completed,
            videosWatched = topics.count { it.videoStatus == VideoStatus.WATCHED },
            mcqsAttempted = mcqAttempted,
            mcqsCorrect = mcqCorrect,
            testsCompleted = topics.count { it.testCompleted },
            revisionsDueToday = revisions.count { isDueToday(it, today) },
            revisionsOverdue = revisions.count { isOverdue(it, today) },
            revisionsUpcoming7 = revisions.count {
                if (it.completed) {
                    false
                } else {
                    val due = Dates.parse(it.dueDate)
                    due != null && due.isAfter(today) && !due.isAfter(today.plusDays(7))
                }
            }
        )
    }

    fun revisionCompletionRate(revisions: List<Revision>): Int {
        if (revisions.isEmpty()) return 0
        return (revisions.count { it.completed } * 100) / revisions.size
    }
}

object TimerLogic {

    /** Elapsed ms for a persisted timer state at [nowEpochMs]. Works after process death. */
    fun elapsedMs(state: TimerState, nowEpochMs: Long): Long {
        if (!state.isActive) return 0L
        val runningStretch = if (state.isRunning) {
            (nowEpochMs - state.resumedAtEpochMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return state.accumulatedMs + runningStretch
    }

    fun start(topicId: Long, subjectId: Long, nowEpochMs: Long): TimerState =
        TimerState(
            id = 1,
            topicId = topicId,
            subjectId = subjectId,
            isRunning = true,
            isActive = true,
            resumedAtEpochMs = nowEpochMs,
            accumulatedMs = 0L,
            sessionStartEpochMs = nowEpochMs
        )

    fun pause(state: TimerState, nowEpochMs: Long): TimerState =
        state.copy(
            isRunning = false,
            accumulatedMs = elapsedMs(state, nowEpochMs),
            resumedAtEpochMs = nowEpochMs
        )

    fun resume(state: TimerState, nowEpochMs: Long): TimerState =
        state.copy(isRunning = true, resumedAtEpochMs = nowEpochMs)

    /** Duration to persist when stopping. */
    fun stopDurationMs(state: TimerState, nowEpochMs: Long): Long = elapsedMs(state, nowEpochMs)
}
