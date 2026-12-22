package com.arpit.studytracker.util

import com.arpit.studytracker.data.McqActivity
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.StudyTargets
import com.arpit.studytracker.data.Topic
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/**
 * Daily/weekly target computation and yearly analytics (v1.2).
 * Study minutes come from sessions, MCQs from mcq_activity net
 * deltas (corrections included), completed topics from each topic's
 * completedDate. Weeks run Monday–Sunday.
 */
object TargetLogic {

    data class MetricProgress(
        val achieved: Int,
        val target: Int
    ) {
        /** 0..100. A zero target counts as fully met. */
        val percent: Int
            get() = when {
                target <= 0 -> 100
                achieved <= 0 -> 0
                else -> (achieved * 100 / target).coerceIn(0, 100)
            }

        val fraction: Float get() = percent / 100f
    }

    data class TargetProgress(
        val study: MetricProgress,
        val mcqs: MetricProgress,
        val topics: MetricProgress
    ) {
        /** Average of the three capped percentages. */
        val overallPercent: Int
            get() = (study.percent + mcqs.percent + topics.percent) / 3
    }

    fun mondayOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun studyMinutesInRange(
        sessions: List<StudySession>,
        from: LocalDate,
        to: LocalDate
    ): Int {
        val ms = sessions.filter { session ->
            val date = Dates.parse(session.date)
            date != null && !date.isBefore(from) && !date.isAfter(to)
        }.sumOf { it.durationMs }
        return (ms / 60000L).toInt()
    }

    /** Net attempted MCQs in range (negative when corrections dominate). */
    fun mcqNetInRange(activity: List<McqActivity>, from: LocalDate, to: LocalDate): Pair<Int, Int> {
        val inRange = activity.filter { entry ->
            val date = Dates.parse(entry.date)
            date != null && !date.isBefore(from) && !date.isAfter(to)
        }
        return inRange.sumOf { it.deltaAttempted } to inRange.sumOf { it.deltaCorrect }
    }

    fun topicsCompletedInRange(topics: List<Topic>, from: LocalDate, to: LocalDate): Int =
        topics.count { topic ->
            val date = Dates.parse(topic.completedDate ?: "")
            date != null && !date.isBefore(from) && !date.isAfter(to)
        }

    fun progressInRange(
        sessions: List<StudySession>,
        activity: List<McqActivity>,
        topics: List<Topic>,
        from: LocalDate,
        to: LocalDate,
        studyTargetMinutes: Int,
        mcqTarget: Int,
        topicTarget: Int
    ): TargetProgress {
        val (mcqNet, _) = mcqNetInRange(activity, from, to)
        return TargetProgress(
            study = MetricProgress(studyMinutesInRange(sessions, from, to), studyTargetMinutes),
            mcqs = MetricProgress(mcqNet, mcqTarget),
            topics = MetricProgress(topicsCompletedInRange(topics, from, to), topicTarget)
        )
    }

    fun todayProgress(
        sessions: List<StudySession>,
        activity: List<McqActivity>,
        topics: List<Topic>,
        targets: StudyTargets,
        today: LocalDate
    ): TargetProgress = progressInRange(
        sessions, activity, topics, today, today,
        targets.dailyStudyMinutes, targets.dailyMcqs, targets.dailyTopics
    )

    fun weekProgress(
        sessions: List<StudySession>,
        activity: List<McqActivity>,
        topics: List<Topic>,
        targets: StudyTargets,
        today: LocalDate
    ): TargetProgress {
        val monday = mondayOf(today)
        return progressInRange(
            sessions, activity, topics, monday, monday.plusDays(6),
            targets.weeklyStudyMinutes, targets.weeklyMcqs, targets.weeklyTopics
        )
    }

    data class DayTarget(
        val date: LocalDate,
        val studyMinutes: Int,
        val studyTargetMinutes: Int,
        val mcqs: Int,
        val mcqTarget: Int,
        val topicsCompleted: Int,
        val topicTarget: Int
    ) {
        val studyHit: Boolean get() = studyMinutes >= studyTargetMinutes
        val mcqHit: Boolean get() = mcqs >= mcqTarget
        val topicHit: Boolean get() = topicsCompleted >= topicTarget
    }

    /** Per-day target results for the last [days] days, oldest first. */
    fun lastDays(
        sessions: List<StudySession>,
        activity: List<McqActivity>,
        topics: List<Topic>,
        targets: StudyTargets,
        today: LocalDate,
        days: Int = 7
    ): List<DayTarget> = (days - 1 downTo 0).map { offset ->
        val date = today.minusDays(offset.toLong())
        val (mcqNet, _) = mcqNetInRange(activity, date, date)
        DayTarget(
            date = date,
            studyMinutes = studyMinutesInRange(sessions, date, date),
            studyTargetMinutes = targets.dailyStudyMinutes,
            mcqs = mcqNet,
            mcqTarget = targets.dailyMcqs,
            topicsCompleted = topicsCompletedInRange(topics, date, date),
            topicTarget = targets.dailyTopics
        )
    }

    // ---------- Yearly analytics ----------

    /** 12 monthly buckets (Jan..Dec) for [year]; future months are 0. */
    fun yearlyBuckets(sessions: List<StudySession>, year: Int): List<StudyLogic.Bucket> =
        (1..12).map { month ->
            val ym = YearMonth.of(year, month)
            val ms = sessions.filter { session ->
                val date = Dates.parse(session.date)
                date != null && YearMonth.from(date) == ym
            }.sumOf { it.durationMs }
            StudyLogic.Bucket(
                label = ym.month.name.take(3),
                start = ym.atDay(1),
                durationMs = ms
            )
        }

    data class YearStats(
        val year: Int,
        val totalMs: Long,
        val sessionCount: Int,
        val topicsCompleted: Int,
        val mcqAttempted: Int,
        val mcqCorrect: Int,
        val bestMonthLabel: String?,
        val bestMonthMs: Long,
        val monthlyAverageMs: Long
    ) {
        val accuracyPercent: Int?
            get() = StudyLogic.accuracyPercent(mcqAttempted, mcqCorrect)
    }

    fun yearStats(
        sessions: List<StudySession>,
        topics: List<Topic>,
        activity: List<McqActivity>,
        year: Int,
        today: LocalDate
    ): YearStats {
        val from = LocalDate.of(year, 1, 1)
        val to = LocalDate.of(year, 12, 31)
        val yearSessions = sessions.filter { session ->
            val date = Dates.parse(session.date)
            date != null && !date.isBefore(from) && !date.isAfter(to)
        }
        val totalMs = yearSessions.sumOf { it.durationMs }
        val (mcqAttempted, mcqCorrect) = mcqNetInRange(activity, from, to)
        val buckets = yearlyBuckets(sessions, year)
        val best = buckets.maxByOrNull { it.durationMs }
        // For the current year, average over the months elapsed so far
        // (including the current month); past years average over 12.
        val divisor = if (year == today.year) today.monthValue else 12
        return YearStats(
            year = year,
            totalMs = totalMs,
            sessionCount = yearSessions.size,
            topicsCompleted = topicsCompletedInRange(topics, from, to),
            mcqAttempted = mcqAttempted,
            mcqCorrect = mcqCorrect,
            bestMonthLabel = if (best != null && best.durationMs > 0) best.label else null,
            bestMonthMs = best?.durationMs ?: 0L,
            monthlyAverageMs = if (divisor > 0) totalMs / divisor else 0L
        )
    }
}
