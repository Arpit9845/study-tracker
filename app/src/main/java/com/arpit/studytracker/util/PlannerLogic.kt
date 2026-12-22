package com.arpit.studytracker.util

import com.arpit.studytracker.data.PlannerItem
import java.time.LocalDate

/**
 * Pure study-planner operations (v1.2). All functions take and return
 * plain lists so they are unit-testable without Room.
 */
object PlannerLogic {

    /** Canonical ordering inside one date: sortOrder, then creation. */
    val ITEM_ORDER: Comparator<PlannerItem> =
        compareBy<PlannerItem> { it.sortOrder }
            .thenBy { it.createdAt }
            .thenBy { it.id }

    fun itemsForDate(items: List<PlannerItem>, date: LocalDate): List<PlannerItem> =
        items.filter { Dates.parse(it.date) == date }.sortedWith(ITEM_ORDER)

    /** Not-done items dated before [today], oldest first. */
    fun overdueItems(items: List<PlannerItem>, today: LocalDate): List<PlannerItem> =
        items.filter { item ->
            val date = Dates.parse(item.date)
            !item.done && date != null && date.isBefore(today)
        }.sortedWith(compareBy<PlannerItem> { it.date }.then(ITEM_ORDER))

    fun doneCount(items: List<PlannerItem>): Int = items.count { it.done }

    /** Next free sortOrder at the end of [date]'s list. */
    fun nextSortOrder(items: List<PlannerItem>, date: LocalDate): Int =
        (itemsForDate(items, date).maxOfOrNull { it.sortOrder } ?: -1) + 1

    /**
     * Moves every not-done item dated today or earlier (overdue ones
     * included) to tomorrow. Moved items keep their relative order
     * (oldest date first, then list order) and are appended after
     * tomorrow's existing items. Done items and future items are
     * untouched. Returns the full updated list.
     */
    fun movePendingToTomorrow(items: List<PlannerItem>, today: LocalDate): List<PlannerItem> {
        val tomorrow = today.plusDays(1)
        val moving = items.filter { item ->
            val date = Dates.parse(item.date)
            !item.done && date != null && !date.isAfter(today)
        }.sortedWith(compareBy<PlannerItem> { it.date }.then(ITEM_ORDER))
        if (moving.isEmpty()) return items
        var nextOrder = nextSortOrder(items, tomorrow)
        val movedById = moving.associate { item ->
            item.id to item.copy(date = tomorrow.toString(), sortOrder = nextOrder++)
        }
        return items.map { movedById[it.id] ?: it }
    }

    /** Moves one item to [newDate], appended at the end of that day. */
    fun reschedule(items: List<PlannerItem>, item: PlannerItem, newDate: LocalDate): PlannerItem =
        item.copy(date = newDate.toString(), sortOrder = nextSortOrder(items, newDate))

    fun reschedulePlusOneDay(items: List<PlannerItem>, item: PlannerItem): PlannerItem {
        val current = Dates.parse(item.date) ?: return item
        return reschedule(items, item, current.plusDays(1))
    }

    /**
     * Upcoming plan grouped by date for [days] days starting at
     * [from] (inclusive). Only dates with items are returned, in
     * chronological order.
     */
    fun upcomingGrouped(
        items: List<PlannerItem>,
        from: LocalDate,
        days: Int = 14
    ): List<Pair<LocalDate, List<PlannerItem>>> {
        val end = from.plusDays((days - 1).coerceAtLeast(0).toLong())
        return items
            .mapNotNull { item -> Dates.parse(item.date)?.let { it to item } }
            .filter { (date, _) -> !date.isBefore(from) && !date.isAfter(end) }
            .groupBy { it.first }
            .toSortedMap()
            .map { (date, pairs) -> date to pairs.map { it.second }.sortedWith(ITEM_ORDER) }
    }

    /** Plan counts per date, for calendar day indicators. */
    fun planCountsByDate(items: List<PlannerItem>): Map<LocalDate, Pair<Int, Int>> =
        items.mapNotNull { item -> Dates.parse(item.date)?.let { it to item } }
            .groupBy { it.first }
            .mapValues { (_, pairs) ->
                val dayItems = pairs.map { it.second }
                dayItems.size to dayItems.count { it.done }
            }
}
