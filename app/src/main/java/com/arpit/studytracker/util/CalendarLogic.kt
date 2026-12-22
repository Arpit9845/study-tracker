package com.arpit.studytracker.util

import com.arpit.studytracker.data.McqActivity
import com.arpit.studytracker.data.PlannerItem
import com.arpit.studytracker.data.Revision
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.Topic
import java.time.LocalDate
import java.time.YearMonth

/**
 * Calendar aggregation from stored data only: study sessions,
 * topics' last-studied dates, revisions, planner items and (since
 * v1.2) per-day MCQ activity. Nothing is fabricated.
 */
object CalendarLogic {

    /** Monday-first month grid; null cells pad the first/last weeks. */
    fun monthCells(month: YearMonth): List<LocalDate?> {
        val first = month.atDay(1)
        // DayOfWeek.value: Monday=1 .. Sunday=7, so Monday-first offset is value-1.
        val offset = first.dayOfWeek.value - 1
        val days = month.lengthOfMonth()
        val weeks = (offset + days + 6) / 7
        return (0 until weeks * 7).map { index ->
            val day = index - offset + 1
            if (day in 1..days) month.atDay(day) else null
        }
    }

    data class DayActivity(
        val date: LocalDate,
        val studyMs: Long,
        val sessionCount: Int,
        /** Revisions due that day and still pending. */
        val revisionsDue: Int,
        /** Revisions completed that day. */
        val revisionsCompleted: Int,
        /** Planner items for that day (v1.2). */
        val plannedItems: Int = 0,
        val plannedDone: Int = 0
    ) {
        val studyMinutes: Long get() = studyMs / 60000
        val hasRevisionDue: Boolean get() = revisionsDue > 0
        val hasRevisionCompleted: Boolean get() = revisionsCompleted > 0
        val hasPlan: Boolean get() = plannedItems > 0
    }

    fun dayActivity(
        date: LocalDate,
        sessions: List<StudySession>,
        revisions: List<Revision>,
        plannerItems: List<PlannerItem> = emptyList()
    ): DayActivity {
        val daySessions = sessions.filter { Dates.parse(it.date) == date }
        val dayPlan = plannerItems.filter { Dates.parse(it.date) == date }
        return DayActivity(
            date = date,
            studyMs = daySessions.sumOf { it.durationMs },
            sessionCount = daySessions.size,
            revisionsDue = revisions.count { !it.completed && Dates.parse(it.dueDate) == date },
            revisionsCompleted = revisions.count { it.completed && Dates.parse(it.completedDate) == date },
            plannedItems = dayPlan.size,
            plannedDone = dayPlan.count { it.done }
        )
    }

    fun monthActivity(
        month: YearMonth,
        sessions: List<StudySession>,
        revisions: List<Revision>,
        plannerItems: List<PlannerItem> = emptyList()
    ): Map<LocalDate, DayActivity> {
        val result = mutableMapOf<LocalDate, DayActivity>()
        for (day in 1..month.lengthOfMonth()) {
            val date = month.atDay(day)
            result[date] = dayActivity(date, sessions, revisions, plannerItems)
        }
        return result
    }

    data class DayDetail(
        val date: LocalDate,
        val totalMs: Long,
        /** Sessions that day, earliest first. */
        val sessions: List<StudySession>,
        /**
         * Topics studied that day: topics with a session that day plus
         * topics whose last-studied date is that day (deduplicated).
         */
        val topicsStudied: List<Topic>,
        /** Revisions completed that day. */
        val revisionsCompleted: List<Revision>,
        /** Revisions whose due date is that day (any status). */
        val revisionsDue: List<Revision>,
        /** Planner items for that day, in plan order (v1.2). */
        val plannerItems: List<PlannerItem> = emptyList(),
        /** Net MCQs attempted that day from mcq_activity (v1.2). */
        val mcqAttemptedNet: Int = 0,
        val mcqCorrectNet: Int = 0
    ) {
        val isEmpty: Boolean
            get() = sessions.isEmpty() && topicsStudied.isEmpty() &&
                revisionsCompleted.isEmpty() && revisionsDue.isEmpty() &&
                plannerItems.isEmpty() && mcqAttemptedNet == 0 && mcqCorrectNet == 0
    }

    fun dayDetail(
        date: LocalDate,
        topics: List<Topic>,
        sessions: List<StudySession>,
        revisions: List<Revision>,
        plannerItems: List<PlannerItem> = emptyList(),
        mcqActivity: List<McqActivity> = emptyList()
    ): DayDetail {
        val daySessions = sessions
            .filter { Dates.parse(it.date) == date }
            .sortedBy { it.startEpochMs }
        val topicById = topics.associateBy { it.id }
        val studiedIds = LinkedHashSet<Long>()
        daySessions.forEach { studiedIds.add(it.topicId) }
        topics.filter { Dates.parse(it.lastStudiedDate) == date }
            .forEach { studiedIds.add(it.id) }
        val topicsStudied = studiedIds.mapNotNull { topicById[it] }
            .sortedBy { it.name.lowercase() }
        return DayDetail(
            date = date,
            totalMs = daySessions.sumOf { it.durationMs },
            sessions = daySessions,
            topicsStudied = topicsStudied,
            revisionsCompleted = revisions
                .filter { it.completed && Dates.parse(it.completedDate) == date }
                .sortedBy { it.dueDate },
            revisionsDue = revisions
                .filter { Dates.parse(it.dueDate) == date }
                .sortedBy { it.id },
            plannerItems = PlannerLogic.itemsForDate(plannerItems, date),
            mcqAttemptedNet = mcqActivity
                .filter { Dates.parse(it.date) == date }
                .sumOf { it.deltaAttempted },
            mcqCorrectNet = mcqActivity
                .filter { Dates.parse(it.date) == date }
                .sumOf { it.deltaCorrect }
        )
    }
}
