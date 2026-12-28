package com.mangotini.lasttime.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** One thing the user tracks: water plants, call a friend, take a dose. */
data class TrackedItem(
    val id: Long,
    val name: String,
    val iconKey: String?,
    val colorKey: String?,
    val intervalDays: Int?,
    val note: String,
    val lastDoneAt: Long?,
    val createdAt: Long
)

/** One logged reset for an item. */
data class LogEntry(
    val id: Long,
    val itemId: Long,
    val doneAt: Long
)

data class ItemWithHistory(
    val item: TrackedItem,
    val history: List<LogEntry>
)

data class IconOption(val key: String, val label: String)

data class ColorOption(val key: String, val label: String, val argb: Long)

/** Built-in icons and colours. Keys are stored in the database and backup files. */
object Appearance {
    val icons: List<IconOption> = listOf(
        IconOption("leaf", "Leaf"),
        IconOption("water", "Water"),
        IconOption("medicine", "Medicine"),
        IconOption("phone", "Phone"),
        IconOption("filter", "Air filter"),
        IconOption("clean", "Cleaning"),
        IconOption("pet", "Pet"),
        IconOption("car", "Car"),
        IconOption("home", "Home"),
        IconOption("heart", "Heart"),
        IconOption("star", "Star"),
        IconOption("note", "Note")
    )

    val colors: List<ColorOption> = listOf(
        ColorOption("teal", "Teal", 0xFF2A7F76),
        ColorOption("green", "Green", 0xFF4E7D4A),
        ColorOption("blue", "Blue", 0xFF3F6F9B),
        ColorOption("purple", "Purple", 0xFF765A9E),
        ColorOption("rose", "Rose", 0xFFA4526A),
        ColorOption("orange", "Orange", 0xFFB36A32),
        ColorOption("brown", "Brown", 0xFF7A6048),
        ColorOption("slate", "Slate", 0xFF5C6670)
    )

    val iconKeys: Set<String> = icons.mapTo(LinkedHashSet()) { it.key }
    val colorKeys: Set<String> = colors.mapTo(LinkedHashSet()) { it.key }

    fun icon(key: String?): IconOption? = icons.firstOrNull { it.key == key }
    fun color(key: String?): ColorOption? = colors.firstOrNull { it.key == key }
}

enum class ItemStatus { NOT_DONE, FINE, DUE_TODAY, OVERDUE }

enum class HomeSection { DUE_TODAY, FINE }

/** An item placed on the home screen for a given local day. */
data class ItemSchedule(
    val item: TrackedItem,
    val status: ItemStatus,
    val section: HomeSection,
    val dueDate: LocalDate?,
    val daysOverdue: Long,
    val daysUntilDue: Long?
)

/** All date rules. A repeat interval is a gentle line, not a fixed alarm. */
object Schedule {
    const val MAX_INTERVAL_DAYS = 3650

    fun today(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()

    fun localDate(atMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(atMillis).atZone(zone).toLocalDate()

    /**
     * The local date on which the item next reaches its interval.
     * Null when the item has no interval or has never been done.
     */
    fun dueDate(item: TrackedItem, zone: ZoneId = ZoneId.systemDefault()): LocalDate? {
        val interval = item.intervalDays ?: return null
        val last = item.lastDoneAt ?: return null
        return localDate(last, zone).plusDays(interval.toLong())
    }

    fun evaluate(item: TrackedItem, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): ItemSchedule {
        val today = today(nowMillis, zone)
        val interval = item.intervalDays
        if (interval == null) {
            return ItemSchedule(
                item = item,
                status = if (item.lastDoneAt == null) ItemStatus.NOT_DONE else ItemStatus.FINE,
                section = HomeSection.FINE,
                dueDate = null,
                daysOverdue = 0,
                daysUntilDue = null
            )
        }
        val last = item.lastDoneAt
        if (last == null) {
            // Never done, but it repeats: it needs doing once. This is not "overdue".
            return ItemSchedule(
                item = item,
                status = ItemStatus.NOT_DONE,
                section = HomeSection.DUE_TODAY,
                dueDate = null,
                daysOverdue = 0,
                daysUntilDue = 0
            )
        }
        val due = localDate(last, zone).plusDays(interval.toLong())
        return when {
            today.isAfter(due) -> ItemSchedule(
                item = item,
                status = ItemStatus.OVERDUE,
                section = HomeSection.DUE_TODAY,
                dueDate = due,
                daysOverdue = ChronoUnit.DAYS.between(due, today),
                daysUntilDue = null
            )
            today == due -> ItemSchedule(
                item = item,
                status = ItemStatus.DUE_TODAY,
                section = HomeSection.DUE_TODAY,
                dueDate = due,
                daysOverdue = 0,
                daysUntilDue = 0
            )
            else -> ItemSchedule(
                item = item,
                status = ItemStatus.FINE,
                section = HomeSection.FINE,
                dueDate = due,
                daysOverdue = 0,
                daysUntilDue = ChronoUnit.DAYS.between(today, due)
            )
        }
    }

    /**
     * Builds both home sections.
     *
     * Due today: overdue first (most overdue at the top), then due today, then never-done
     * repeating items. Fine: soonest due first, then items without an interval by name.
     * Ties always fall back to name, then id, so the order never jumps around.
     */
    fun evaluateAll(
        items: List<TrackedItem>,
        history: List<LogEntry> = emptyList(),
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<ItemSchedule> {
        val byItem = history.groupBy { it.itemId }
        return items
            .map { item ->
                val logsForItem = byItem[item.id].orEmpty()
                // History wins when it has entries. With no history, trust the stored last date;
                // undo clears both together, and import checks that they agree.
                val newest = logsForItem.maxOfOrNull { it.doneAt } ?: item.lastDoneAt
                evaluate(item.copy(lastDoneAt = newest), nowMillis, zone)
            }
            .sortedWith(scheduleComparator)
    }

    private val scheduleComparator: Comparator<ItemSchedule> = Comparator { a, b ->
        if (a.section != b.section) {
            return@Comparator if (a.section == HomeSection.DUE_TODAY) -1 else 1
        }
        val cmp = if (a.section == HomeSection.DUE_TODAY) {
            compareDue(a, b)
        } else {
            compareFine(a, b)
        }
        if (cmp != 0) cmp else compareBy<ItemSchedule>(
            { it.item.name.lowercase() },
            { it.item.id }
        ).compare(a, b)
    }

    private fun compareDue(a: ItemSchedule, b: ItemSchedule): Int {
        val rankA = when (a.status) {
            ItemStatus.OVERDUE -> 0
            ItemStatus.DUE_TODAY -> 1
            else -> 2
        }
        val rankB = when (b.status) {
            ItemStatus.OVERDUE -> 0
            ItemStatus.DUE_TODAY -> 1
            else -> 2
        }
        if (rankA != rankB) return rankA.compareTo(rankB)
        if (a.status == ItemStatus.OVERDUE) return b.daysOverdue.compareTo(a.daysOverdue)
        return 0
    }

    private fun compareFine(a: ItemSchedule, b: ItemSchedule): Int {
        val untilA = a.daysUntilDue
        val untilB = b.daysUntilDue
        return when {
            untilA == null && untilB == null -> 0
            untilA == null -> 1
            untilB == null -> -1
            else -> untilA.compareTo(untilB)
        }
    }

    fun lastDoneLabel(item: TrackedItem, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val last = item.lastDoneAt ?: return "Not done yet"
        val days = ChronoUnit.DAYS.between(localDate(last, zone), today(nowMillis, zone)).coerceAtLeast(0)
        return when (days) {
            0L -> "Today"
            1L -> "1 day ago"
            else -> "$days days ago"
        }
    }

    fun statusLabel(schedule: ItemSchedule): String = when (schedule.status) {
        ItemStatus.OVERDUE -> when (schedule.daysOverdue) {
            1L -> "1 day overdue"
            else -> "${schedule.daysOverdue} days overdue"
        }
        ItemStatus.DUE_TODAY -> "Due today"
        ItemStatus.NOT_DONE -> if (schedule.item.intervalDays != null) "Due now" else "No schedule"
        ItemStatus.FINE -> when (val days = schedule.daysUntilDue) {
            null -> "No schedule"
            1L -> "Due tomorrow"
            else -> "Due in $days days"
        }
    }

    fun intervalLabel(intervalDays: Int?): String = when (intervalDays) {
        null -> "No repeat"
        1 -> "Every day"
        else -> "Every $intervalDays days"
    }
}
