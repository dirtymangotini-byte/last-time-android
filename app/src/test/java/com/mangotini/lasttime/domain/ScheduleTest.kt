package com.mangotini.lasttime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ScheduleTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private val today: LocalDate = LocalDate.of(2026, 12, 27)

    private fun millisAtNoon(date: LocalDate): Long =
        date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun now(): Long = millisAtNoon(today)

    private fun item(
        id: Long = 1,
        name: String = "Water plants",
        intervalDays: Int? = 7,
        lastDoneAt: Long? = millisAtNoon(today.minusDays(7)),
        note: String = "",
        iconKey: String? = null,
        colorKey: String? = null
    ) = TrackedItem(
        id = id,
        name = name,
        iconKey = iconKey,
        colorKey = colorKey,
        intervalDays = intervalDays,
        note = note,
        lastDoneAt = lastDoneAt,
        createdAt = millisAtNoon(today.minusDays(30))
    )

    @Test
    fun noInterval_isAlwaysFine_andNotDoneWhenNeverLogged() {
        val done = Schedule.evaluate(item(intervalDays = null, lastDoneAt = now()), now(), zone)
        assertEquals(ItemStatus.FINE, done.status)
        assertEquals(HomeSection.FINE, done.section)
        assertEquals(null, done.dueDate)

        val never = Schedule.evaluate(item(intervalDays = null, lastDoneAt = null), now(), zone)
        assertEquals(ItemStatus.NOT_DONE, never.status)
        assertEquals(HomeSection.FINE, never.section)
        assertEquals("No schedule", Schedule.statusLabel(never))
    }

    @Test
    fun repeatingNeverDone_isDueNow_andNotOverdue() {
        val result = Schedule.evaluate(item(intervalDays = 5, lastDoneAt = null), now(), zone)
        assertEquals(ItemStatus.NOT_DONE, result.status)
        assertEquals(HomeSection.DUE_TODAY, result.section)
        assertEquals(0L, result.daysOverdue)
        assertEquals("Due now", Schedule.statusLabel(result))
    }

    @Test
    fun statusChangesOnTheDueDateAndTheDayAfter() {
        // Done 7 days ago, repeats every 7 days: due today.
        val todaySchedule = Schedule.evaluate(item(intervalDays = 7, lastDoneAt = millisAtNoon(today.minusDays(7))), now(), zone)
        assertEquals(ItemStatus.DUE_TODAY, todaySchedule.status)
        assertEquals(HomeSection.DUE_TODAY, todaySchedule.section)
        assertEquals(today, todaySchedule.dueDate)
        assertEquals(0L, todaySchedule.daysOverdue)
        assertEquals("Due today", Schedule.statusLabel(todaySchedule))

        // Done 6 days ago, repeats every 7 days: due tomorrow, so fine.
        val fine = Schedule.evaluate(item(intervalDays = 7, lastDoneAt = millisAtNoon(today.minusDays(6))), now(), zone)
        assertEquals(ItemStatus.FINE, fine.status)
        assertEquals(HomeSection.FINE, fine.section)
        assertEquals(1L, fine.daysUntilDue)
        assertEquals("Due tomorrow", Schedule.statusLabel(fine))

        // Done 8 days ago, repeats every 7 days: one day overdue.
        val overdue = Schedule.evaluate(item(intervalDays = 7, lastDoneAt = millisAtNoon(today.minusDays(8))), now(), zone)
        assertEquals(ItemStatus.OVERDUE, overdue.status)
        assertEquals(HomeSection.DUE_TODAY, overdue.section)
        assertEquals(1L, overdue.daysOverdue)
        assertEquals("1 day overdue", Schedule.statusLabel(overdue))

        // Done 11 days ago, repeats every 7 days: four days overdue.
        val moreOverdue = Schedule.evaluate(item(intervalDays = 7, lastDoneAt = millisAtNoon(today.minusDays(11))), now(), zone)
        assertEquals(4L, moreOverdue.daysOverdue)
        assertEquals("4 days overdue", Schedule.statusLabel(moreOverdue))
    }

    @Test
    fun dueIsBasedOnLocalCalendarDates_notExactHours() {
        // 23:50 local on the 20th, evaluated at 00:05 local on the 27th with a 7-day repeat.
        val london = ZoneId.of("Europe/London")
        val last = LocalDate.of(2026, 12, 20).atTime(23, 50).atZone(london).toInstant().toEpochMilli()
        val nowMillis = LocalDate.of(2026, 12, 27).atTime(0, 5).atZone(london).toInstant().toEpochMilli()
        val result = Schedule.evaluate(item(intervalDays = 7, lastDoneAt = last), nowMillis, london)
        assertEquals(ItemStatus.DUE_TODAY, result.status)
        assertEquals("7 days ago", Schedule.lastDoneLabel(item(intervalDays = 7, lastDoneAt = last), nowMillis, london))
    }

    @Test
    fun relativeLabelsUseLocalCalendarDays() {
        val doneToday = item(lastDoneAt = now())
        assertEquals("Today", Schedule.lastDoneLabel(doneToday, now(), zone))
        assertEquals("1 day ago", Schedule.lastDoneLabel(doneToday.copy(lastDoneAt = millisAtNoon(today.minusDays(1))), now(), zone))
        assertEquals("3 days ago", Schedule.lastDoneLabel(doneToday.copy(lastDoneAt = millisAtNoon(today.minusDays(3))), now(), zone))
        assertEquals("Not done yet", Schedule.lastDoneLabel(doneToday.copy(lastDoneAt = null), now(), zone))
        // A clock moved backwards never shows a negative day count.
        assertEquals("Today", Schedule.lastDoneLabel(doneToday.copy(lastDoneAt = millisAtNoon(today.plusDays(2))), now(), zone))
    }

    @Test
    fun fineItems_areSortedSoonestDueThenNoScheduleByName() {
        val items = listOf(
            item(id = 1, name = "Zebra plants", intervalDays = 7, lastDoneAt = millisAtNoon(today)),
            item(id = 2, name = "No schedule B", intervalDays = null, lastDoneAt = millisAtNoon(today)),
            item(id = 3, name = "Due in 2 days", intervalDays = 3, lastDoneAt = millisAtNoon(today)),
            item(id = 4, name = "No schedule A", intervalDays = null, lastDoneAt = null),
            item(id = 5, name = "Due tomorrow", intervalDays = 2, lastDoneAt = millisAtNoon(today))
        )
        val result = Schedule.evaluateAll(items, emptyList(), now(), zone)
        assertTrue(result.all { it.section == HomeSection.FINE })
        assertEquals(
            listOf("Due tomorrow", "Due in 2 days", "Zebra plants", "No schedule A", "No schedule B"),
            result.map { it.item.name }
        )
    }

    @Test
    fun dueSection_putsMostOverdueFirst_thenDueToday_thenNeverDone() {
        val items = listOf(
            item(id = 1, name = "Never done repeat", intervalDays = 3, lastDoneAt = null),
            item(id = 2, name = "Due today", intervalDays = 7, lastDoneAt = millisAtNoon(today.minusDays(7))),
            item(id = 3, name = "Two days overdue", intervalDays = 7, lastDoneAt = millisAtNoon(today.minusDays(9))),
            item(id = 4, name = "Seven days overdue", intervalDays = 3, lastDoneAt = millisAtNoon(today.minusDays(10))),
            item(id = 5, name = "Fine item", intervalDays = 2, lastDoneAt = millisAtNoon(today))
        )
        val result = Schedule.evaluateAll(items, emptyList(), now(), zone)
        assertEquals(
            listOf("Seven days overdue", "Two days overdue", "Due today", "Never done repeat", "Fine item"),
            result.map { it.item.name }
        )
        assertEquals(HomeSection.FINE, result.last().section)
        assertEquals(7L, result.first().daysOverdue)
    }

    @Test
    fun historyIsTheSourceOfTruthForLastDone() {
        val old = item(id = 9, name = "Call Mum", intervalDays = 7, lastDoneAt = millisAtNoon(today.minusDays(2)))
        val history = listOf(
            LogEntry(id = 1, itemId = 9, doneAt = millisAtNoon(today.minusDays(20))),
            LogEntry(id = 2, itemId = 9, doneAt = millisAtNoon(today.minusDays(10)))
        )
        val result = Schedule.evaluateAll(listOf(old), history, now(), zone).single()
        assertEquals(ItemStatus.OVERDUE, result.status)
        assertEquals(3L, result.daysOverdue)
        assertEquals(millisAtNoon(today.minusDays(10)), result.item.lastDoneAt)
    }

    @Test
    fun intervalLabelsArePlainEnglish() {
        assertEquals("No repeat", Schedule.intervalLabel(null))
        assertEquals("Every day", Schedule.intervalLabel(1))
        assertEquals("Every 7 days", Schedule.intervalLabel(7))
    }
}
