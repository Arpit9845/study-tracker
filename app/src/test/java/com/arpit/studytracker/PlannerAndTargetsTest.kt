package com.arpit.studytracker

import com.arpit.studytracker.data.McqActivity
import com.arpit.studytracker.data.PlannerItem
import com.arpit.studytracker.data.StudySession
import com.arpit.studytracker.data.StudyTargets
import com.arpit.studytracker.data.Topic
import com.arpit.studytracker.data.TopicStatus
import com.arpit.studytracker.util.CalendarLogic
import com.arpit.studytracker.util.PlannerLogic
import com.arpit.studytracker.util.TargetLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlannerLogicTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 21) // Monday

    private fun item(
        id: Long,
        date: LocalDate,
        done: Boolean = false,
        sortOrder: Int = 0,
        title: String = "Item $id",
        topicId: Long? = null
    ) = PlannerItem(
        id = id, date = date.toString(), topicId = topicId, title = title,
        done = done, sortOrder = sortOrder, createdAt = id
    )

    @Test
    fun itemsForDate_ordersBySortOrderThenCreation() {
        val items = listOf(
            item(3, today, sortOrder = 2),
            item(1, today, sortOrder = 0),
            item(2, today, sortOrder = 1),
            item(4, today.plusDays(1), sortOrder = 0)
        )
        assertEquals(listOf(1L, 2L, 3L), PlannerLogic.itemsForDate(items, today).map { it.id })
        assertEquals(listOf(4L), PlannerLogic.itemsForDate(items, today.plusDays(1)).map { it.id })
    }

    @Test
    fun nextSortOrder_appendsAfterLast() {
        val items = listOf(item(1, today, sortOrder = 0), item(2, today, sortOrder = 5))
        assertEquals(6, PlannerLogic.nextSortOrder(items, today))
        assertEquals(0, PlannerLogic.nextSortOrder(items, today.plusDays(3)))
    }

    @Test
    fun overdueItems_onlyPastNotDoneOldestFirst() {
        val items = listOf(
            item(1, today.minusDays(2)),
            item(2, today.minusDays(1), done = true),
            item(3, today),
            item(4, today.plusDays(1)),
            item(5, today.minusDays(5))
        )
        assertEquals(listOf(5L, 1L), PlannerLogic.overdueItems(items, today).map { it.id })
    }

    @Test
    fun movePendingToTomorrow_movesTodayAndOverduePreservingOrder() {
        val tomorrow = today.plusDays(1)
        val items = listOf(
            item(1, today.minusDays(3), sortOrder = 0),          // overdue pending
            item(2, today, sortOrder = 0),                        // today pending
            item(3, today, done = true, sortOrder = 1),           // today done: stays
            item(4, today, sortOrder = 2),                        // today pending
            item(5, tomorrow, sortOrder = 0),                     // already tomorrow
            item(6, today.plusDays(4), sortOrder = 0)             // future: stays
        )
        val updated = PlannerLogic.movePendingToTomorrow(items, today)
        val byId = updated.associateBy { it.id }
        // Pending today + overdue moved to tomorrow, appended after item 5.
        assertEquals(tomorrow.toString(), byId.getValue(1).date)
        assertEquals(tomorrow.toString(), byId.getValue(2).date)
        assertEquals(tomorrow.toString(), byId.getValue(4).date)
        assertEquals(listOf(1, 2, 3), listOf(1L, 2L, 4L).map { byId.getValue(it).sortOrder })
        // Done and future items untouched.
        assertEquals(today.toString(), byId.getValue(3).date)
        assertTrue(byId.getValue(3).done)
        assertEquals(0, byId.getValue(5).sortOrder)
        assertEquals(today.plusDays(4).toString(), byId.getValue(6).date)
        // Nothing pending left for today or earlier; tomorrow order is 5,1,2,4.
        assertTrue(PlannerLogic.overdueItems(updated, today).isEmpty())
        assertTrue(PlannerLogic.itemsForDate(updated, today).none { !it.done })
        assertEquals(
            listOf(5L, 1L, 2L, 4L),
            PlannerLogic.itemsForDate(updated, tomorrow).map { it.id }
        )
    }

    @Test
    fun movePendingToTomorrow_nothingPendingReturnsSame() {
        val items = listOf(item(1, today, done = true), item(2, today.plusDays(1)))
        assertEquals(items, PlannerLogic.movePendingToTomorrow(items, today))
    }

    @Test
    fun reschedulePlusOneDay_movesOneDayAndAppends() {
        val items = listOf(
            item(1, today, sortOrder = 0),
            item(2, today.plusDays(1), sortOrder = 0),
            item(3, today.plusDays(1), sortOrder = 1)
        )
        val moved = PlannerLogic.reschedulePlusOneDay(items, items[0])
        assertEquals(today.plusDays(1).toString(), moved.date)
        assertEquals(2, moved.sortOrder)
        assertEquals("Item 1", moved.title)
    }

    @Test
    fun upcomingGrouped_next14DaysGroupedAndSorted() {
        val items = listOf(
            item(1, today.plusDays(2)),
            item(2, today),
            item(3, today.plusDays(2), sortOrder = 1),
            item(4, today.plusDays(14)),  // day 15: outside the 14-day window
            item(5, today.minusDays(1))   // past: excluded
        )
        val grouped = PlannerLogic.upcomingGrouped(items, today)
        assertEquals(listOf(today, today.plusDays(2)), grouped.map { it.first })
        assertEquals(listOf(1L, 3L), grouped[1].second.map { it.id })
    }

    @Test
    fun planCountsByDate_countsTotalAndDone() {
        val items = listOf(
            item(1, today),
            item(2, today, done = true),
            item(3, today.plusDays(1))
        )
        val counts = PlannerLogic.planCountsByDate(items)
        assertEquals(2 to 1, counts[today])
        assertEquals(1 to 0, counts[today.plusDays(1)])
    }
}

class TargetLogicTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 21) // Monday

    private fun session(id: Long, date: String, minutes: Long) = StudySession(
        id = id, topicId = 10, startEpochMs = 0, endEpochMs = minutes * 60000,
        durationMs = minutes * 60000, date = date
    )

    private fun activity(id: Long, date: String, attempted: Int, correct: Int) = McqActivity(
        id = id, date = date, topicId = 10, deltaAttempted = attempted,
        deltaCorrect = correct, createdAt = id
    )

    private fun topic(id: Long, completedDate: String?) = Topic(
        id = id, subjectId = 1, name = "Topic $id",
        status = if (completedDate != null) TopicStatus.COMPLETED else TopicStatus.IN_PROGRESS,
        completedDate = completedDate
    )

    @Test
    fun mondayOf_weekStartsMonday() {
        assertEquals(today, TargetLogic.mondayOf(today)) // Monday itself
        assertEquals(today, TargetLogic.mondayOf(LocalDate.of(2026, 12, 27))) // Sunday
        assertEquals(LocalDate.of(2026, 12, 14), TargetLogic.mondayOf(LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun studyMinutesInRange_sumsSessionsInRangeOnly() {
        val sessions = listOf(
            session(1, "2026-12-21", 45),
            session(2, "2026-12-21", 30),
            session(3, "2026-12-20", 60),
            session(4, "2026-12-27", 15)
        )
        assertEquals(75, TargetLogic.studyMinutesInRange(sessions, today, today))
        assertEquals(90, TargetLogic.studyMinutesInRange(sessions, today, today.plusDays(6)))
        assertEquals(0, TargetLogic.studyMinutesInRange(sessions, today.plusDays(1), today.plusDays(5)))
    }

    @Test
    fun mcqNetInRange_includesCorrections() {
        val rows = listOf(
            activity(1, "2026-12-21", 50, 30),
            activity(2, "2026-12-21", 20, 10),
            activity(3, "2026-12-21", -5, -2), // correction
            activity(4, "2026-12-22", 10, 5)
        )
        val todayNet = TargetLogic.mcqNetInRange(rows, today, today)
        assertEquals(65, todayNet.first)
        assertEquals(38, todayNet.second)
        val weekNet = TargetLogic.mcqNetInRange(rows, today, today.plusDays(6))
        assertEquals(75, weekNet.first)
        assertEquals(43, weekNet.second)
    }

    @Test
    fun topicsCompletedInRange_usesCompletedDateAndIgnoresNull() {
        val topics = listOf(
            topic(1, "2026-12-21"),
            topic(2, "2026-12-25"),
            topic(3, null), // completed before v1.2: no date, never counted
            topic(4, "2026-12-14")
        )
        assertEquals(1, TargetLogic.topicsCompletedInRange(topics, today, today))
        assertEquals(2, TargetLogic.topicsCompletedInRange(topics, today, today.plusDays(6)))
    }

    @Test
    fun metricProgress_capsAt100AndZeroTargetIsComplete() {
        val over = TargetLogic.MetricProgress(achieved = 150, target = 100)
        assertEquals(100, over.percent)
        assertEquals(1f, over.fraction, 0.001f)
        val half = TargetLogic.MetricProgress(achieved = 25, target = 50)
        assertEquals(50, half.percent)
        assertEquals(0.5f, half.fraction, 0.001f)
        val zeroTarget = TargetLogic.MetricProgress(achieved = 0, target = 0)
        assertEquals(100, zeroTarget.percent)
        assertEquals(1f, zeroTarget.fraction, 0.001f)
        val negative = TargetLogic.MetricProgress(achieved = -10, target = 50)
        assertEquals(0, negative.percent)
        assertEquals(0f, negative.fraction, 0.001f)
    }

    @Test
    fun overallPercent_isAverageOfCappedPercents() {
        val progress = TargetLogic.TargetProgress(
            study = TargetLogic.MetricProgress(120, 120), // 100
            mcqs = TargetLogic.MetricProgress(25, 50),     // 50
            topics = TargetLogic.MetricProgress(1, 4)      // 25
        )
        assertEquals(58, progress.overallPercent) // (100 + 50 + 25) / 3
    }

    @Test
    fun todayAndWeekProgress_endToEnd() {
        val targets = StudyTargets() // daily 120/50/2, weekly 840/350/14
        val sessions = listOf(
            session(1, "2026-12-21", 80),
            session(2, "2026-12-23", 60),
            session(3, "2026-12-28", 500) // next week: excluded from this week
        )
        val rows = listOf(
            activity(1, "2026-12-21", 35, 20),
            activity(2, "2026-12-26", 100, 60)
        )
        val topics = listOf(topic(1, "2026-12-21"), topic(2, "2026-12-24"))

        val day = TargetLogic.todayProgress(sessions, rows, topics, targets, today)
        assertEquals(80, day.study.achieved)
        assertEquals(120, day.study.target)
        assertEquals(35, day.mcqs.achieved)
        assertEquals(1, day.topics.achieved)

        val week = TargetLogic.weekProgress(sessions, rows, topics, targets, today)
        assertEquals(140, week.study.achieved)
        assertEquals(840, week.study.target)
        assertEquals(135, week.mcqs.achieved)
        assertEquals(2, week.topics.achieved)
    }

    @Test
    fun lastDays_hitFlagsPerMetric() {
        val targets = StudyTargets()
        val sessions = listOf(session(1, "2026-12-21", 130), session(2, "2026-12-20", 60))
        val rows = listOf(activity(1, "2026-12-21", 55, 40))
        val topics = listOf(topic(1, "2026-12-21"), topic(2, "2026-12-21"))
        val days = TargetLogic.lastDays(sessions, rows, topics, targets, today, 7)
        assertEquals(7, days.size)
        assertEquals(LocalDate.of(2026, 12, 15), days.first().date)
        assertEquals(today, days.last().date)
        val last = days.last()
        assertTrue(last.studyHit)
        assertTrue(last.mcqHit)
        assertTrue(last.topicHit)
        val yesterday = days[5]
        assertEquals(LocalDate.of(2026, 12, 20), yesterday.date)
        assertFalse(yesterday.studyHit)
        assertFalse(yesterday.mcqHit)
    }

    @Test
    fun yearlyBuckets_twelveMonthsWithTotals() {
        val sessions = listOf(
            session(1, "2026-01-10", 60),
            session(2, "2026-01-20", 30),
            session(3, "2026-03-05", 120),
            session(4, "2026-12-21", 45),
            session(5, "2025-12-31", 999) // other year
        )
        val buckets = TargetLogic.yearlyBuckets(sessions, 2026)
        assertEquals(12, buckets.size)
        assertEquals(90 * 60000L, buckets[0].durationMs)
        assertEquals(0L, buckets[1].durationMs)
        assertEquals(120 * 60000L, buckets[2].durationMs)
        assertEquals(45 * 60000L, buckets[11].durationMs)
        assertEquals(255 * 60000L, buckets.sumOf { it.durationMs })
        assertEquals(LocalDate.of(2026, 3, 1), buckets[2].start)
    }

    @Test
    fun yearStats_totalsBestMonthAndAverages() {
        val sessions = listOf(
            session(1, "2026-01-10", 60),
            session(2, "2026-03-05", 120),
            session(3, "2026-12-21", 45)
        )
        val topics = listOf(topic(1, "2026-02-01"), topic(2, "2026-12-21"), topic(3, "2025-06-01"))
        val rows = listOf(
            activity(1, "2026-03-05", 100, 70),
            activity(2, "2026-12-21", 50, 40),
            activity(3, "2025-01-01", 999, 999)
        )
        val stats = TargetLogic.yearStats(sessions, topics, rows, 2026, today)
        assertEquals(225 * 60000L, stats.totalMs)
        assertEquals(3, stats.sessionCount)
        assertEquals(2, stats.topicsCompleted)
        assertEquals(150, stats.mcqAttempted)
        assertEquals(110, stats.mcqCorrect)
        assertEquals(73, stats.accuracyPercent) // 110*100/150
        assertEquals("MAR", stats.bestMonthLabel)
        assertEquals(120 * 60000L, stats.bestMonthMs)
        // December of the current year: average over 12 elapsed months.
        assertEquals(225 * 60000L / 12, stats.monthlyAverageMs)

        // Mid-year current year divides by the current month number.
        val juneStats = TargetLogic.yearStats(sessions, topics, rows, 2026, LocalDate.of(2026, 6, 15))
        assertEquals(225 * 60000L / 6, juneStats.monthlyAverageMs)
    }

    @Test
    fun yearStats_emptyYearHasNoBestMonth() {
        val stats = TargetLogic.yearStats(emptyList(), emptyList(), emptyList(), 2024, today)
        assertEquals(0L, stats.totalMs)
        assertNull(stats.bestMonthLabel)
        assertNull(stats.accuracyPercent)
    }

    @Test
    fun targets_sanitizedClampsNegatives() {
        val messy = StudyTargets(
            dailyStudyMinutes = -5, dailyMcqs = -1, dailyTopics = 3,
            weeklyStudyMinutes = 840, weeklyMcqs = -10, weeklyTopics = 14
        ).sanitized()
        assertEquals(0, messy.dailyStudyMinutes)
        assertEquals(0, messy.dailyMcqs)
        assertEquals(3, messy.dailyTopics)
        assertEquals(840, messy.weeklyStudyMinutes)
        assertEquals(0, messy.weeklyMcqs)
        assertEquals(14, messy.weeklyTopics)
        val defaults = StudyTargets()
        assertEquals(120, defaults.dailyStudyMinutes)
        assertEquals(50, defaults.dailyMcqs)
        assertEquals(2, defaults.dailyTopics)
        assertEquals(840, defaults.weeklyStudyMinutes)
        assertEquals(350, defaults.weeklyMcqs)
        assertEquals(14, defaults.weeklyTopics)
    }
}

class CalendarPlannerTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 21)

    @Test
    fun dayActivity_includesPlanCounts() {
        val planner = listOf(
            PlannerItem(id = 1, date = "2026-12-21", topicId = 10, title = "HF", done = true, sortOrder = 0, createdAt = 1),
            PlannerItem(id = 2, date = "2026-12-21", topicId = null, title = "Notes", done = false, sortOrder = 1, createdAt = 2),
            PlannerItem(id = 3, date = "2026-12-22", topicId = null, title = "Later", done = false, sortOrder = 0, createdAt = 3)
        )
        val activity = CalendarLogic.dayActivity(today, emptyList(), emptyList(), planner)
        assertEquals(2, activity.plannedItems)
        assertEquals(1, activity.plannedDone)
        assertTrue(activity.hasPlan)
        val empty = CalendarLogic.dayActivity(today.plusDays(5), emptyList(), emptyList(), planner)
        assertFalse(empty.hasPlan)
    }

    @Test
    fun dayDetail_includesPlannerAndMcqNet() {
        val planner = listOf(
            PlannerItem(id = 2, date = "2026-12-21", topicId = null, title = "Second", done = false, sortOrder = 1, createdAt = 2),
            PlannerItem(id = 1, date = "2026-12-21", topicId = 10, title = "First", done = true, sortOrder = 0, createdAt = 1)
        )
        val mcq = listOf(
            McqActivity(id = 1, date = "2026-12-21", topicId = 10, deltaAttempted = 30, deltaCorrect = 20, createdAt = 1),
            McqActivity(id = 2, date = "2026-12-21", topicId = 10, deltaAttempted = -5, deltaCorrect = -2, createdAt = 2)
        )
        val detail = CalendarLogic.dayDetail(today, emptyList(), emptyList(), emptyList(), planner, mcq)
        assertEquals(listOf(1L, 2L), detail.plannerItems.map { it.id })
        assertEquals(25, detail.mcqAttemptedNet)
        assertEquals(18, detail.mcqCorrectNet)
        assertFalse(detail.isEmpty)
    }
}
