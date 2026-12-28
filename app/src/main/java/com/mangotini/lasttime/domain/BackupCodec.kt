package com.mangotini.lasttime.domain

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

class BackupException(message: String) : Exception(message)

data class BackupData(
    val items: List<TrackedItem>,
    val history: List<LogEntry>,
    val exportedAt: String
)

data class BackupPreview(
    val itemCount: Int,
    val historyCount: Int,
    val oldestLoggedAt: Long?,
    val newestLoggedAt: Long?
)

/**
 * Reads and writes LastTime's JSON backup. Pure Kotlin + org.json, so it is tested on the JVM.
 * Import validates the whole file before any data on the phone is replaced.
 */
object BackupCodec {
    const val APP_NAME = "LastTime"
    const val FORMAT_VERSION = 1
    const val MAX_BYTES = 5 * 1024 * 1024
    const val MAX_NAME_LENGTH = 80
    const val MAX_NOTE_LENGTH = 1000

    fun defaultFileName(today: LocalDate = LocalDate.now()): String =
        "lasttime-backup-$today.json"

    fun encode(
        items: List<TrackedItem>,
        history: List<LogEntry>,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val root = JSONObject()
        root.put("app", APP_NAME)
        root.put("format", FORMAT_VERSION)
        root.put("exportedAt", Instant.ofEpochMilli(nowMillis).atZone(zone).toOffsetDateTime().format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME))

        val itemArray = JSONArray()
        for (item in items.sortedBy { it.id }) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("icon", item.iconKey ?: JSONObject.NULL)
            obj.put("colour", item.colorKey ?: JSONObject.NULL)
            obj.put("repeatDays", item.intervalDays ?: JSONObject.NULL)
            obj.put("note", item.note)
            obj.put("lastDoneAt", item.lastDoneAt?.let { iso(it, zone) } ?: JSONObject.NULL)
            obj.put("createdAt", iso(item.createdAt, zone))
            itemArray.put(obj)
        }
        root.put("items", itemArray)

        val logArray = JSONArray()
        for (log in history.sortedWith(compareBy({ it.doneAt }, { it.id }))) {
            val obj = JSONObject()
            obj.put("id", log.id)
            obj.put("itemId", log.itemId)
            obj.put("doneAt", iso(log.doneAt, zone))
            logArray.put(obj)
        }
        root.put("history", logArray)
        return root.toString(2)
    }

    fun preview(data: BackupData): BackupPreview = BackupPreview(
        itemCount = data.items.size,
        historyCount = data.history.size,
        oldestLoggedAt = data.history.minOfOrNull { it.doneAt },
        newestLoggedAt = data.history.maxOfOrNull { it.doneAt }
    )

    fun decode(text: String): BackupData {
        if (text.toByteArray(Charsets.UTF_8).size > MAX_BYTES) {
            throw BackupException("That backup file is too large for LastTime.")
        }
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw BackupException("That file is not valid JSON. It may not be a LastTime backup.")
        }
        if (root.optString("app") != APP_NAME) {
            throw BackupException("That file is not a LastTime backup.")
        }
        if (root.optInt("format", -1) != FORMAT_VERSION) {
            throw BackupException("That backup uses a different LastTime format.")
        }
        val exportedAt = root.optString("exportedAt").takeIf { it.isNotBlank() } ?: ""
        try {
            val rawItems = root.optJSONArray("items") ?: throw BackupException("The backup is missing its item list.")
            val rawHistory = root.optJSONArray("history") ?: throw BackupException("The backup is missing its history.")
            if (rawItems.length() > 10_000 || rawHistory.length() > 200_000) {
                throw BackupException("That backup is too large for LastTime.")
            }

            val seenItemIds = HashSet<Long>()
            val items = ArrayList<TrackedItem>(rawItems.length())
            for (i in 0 until rawItems.length()) {
                val obj = rawItems.optJSONObject(i) ?: throw BackupException("An item in this backup is damaged.")
                val id = obj.getLong("id")
                if (id <= 0 || !seenItemIds.add(id)) {
                    throw BackupException("An item in this backup has a bad ID.")
                }
                val name = obj.getString("name").trim()
                if (name.isEmpty() || name.length > MAX_NAME_LENGTH) {
                    throw BackupException("An item in this backup has an empty or very long name.")
                }
                val note = obj.optString("note", "")
                if (note.length > MAX_NOTE_LENGTH) {
                    throw BackupException("A note in this backup is too long.")
                }
                val iconKey = optionalString(obj, "icon")
                if (iconKey != null && iconKey !in Appearance.iconKeys) {
                    throw BackupException("An item in this backup has an unknown icon.")
                }
                val colorKey = optionalString(obj, "colour") ?: optionalString(obj, "color")
                if (colorKey != null && colorKey !in Appearance.colorKeys) {
                    throw BackupException("An item in this backup has an unknown colour.")
                }
                val intervalDays = if (obj.isNull("repeatDays")) null else obj.getInt("repeatDays")
                if (intervalDays != null && intervalDays !in 1..Schedule.MAX_INTERVAL_DAYS) {
                    throw BackupException("An item in this backup has an invalid repeat interval.")
                }
                val createdAt = parseTime(obj.getString("createdAt"))
                val lastDoneAt = optionalTime(obj, "lastDoneAt")
                items += TrackedItem(
                    id = id,
                    name = name,
                    iconKey = iconKey,
                    colorKey = colorKey,
                    intervalDays = intervalDays,
                    note = note,
                    lastDoneAt = lastDoneAt,
                    createdAt = createdAt
                )
            }

            val seenLogIds = HashSet<Long>()
            val history = ArrayList<LogEntry>(rawHistory.length())
            for (i in 0 until rawHistory.length()) {
                val obj = rawHistory.optJSONObject(i) ?: throw BackupException("A history entry in this backup is damaged.")
                val id = obj.getLong("id")
                if (id <= 0 || !seenLogIds.add(id)) {
                    throw BackupException("A history entry in this backup has a bad ID.")
                }
                val itemId = obj.getLong("itemId")
                if (itemId !in seenItemIds) {
                    throw BackupException("A history entry belongs to an item that is not in this backup.")
                }
                history += LogEntry(
                    id = id,
                    itemId = itemId,
                    doneAt = parseTime(obj.getString("doneAt"))
                )
            }

            // The newest history entry is the source of truth for "last done".
            // A file where the two disagree is damaged, so refuse it before changing anything.
            val newestByItem = history.groupBy { it.itemId }.mapValues { (_, logs) -> logs.maxOf { it.doneAt } }
            for (item in items) {
                val newest = newestByItem[item.id]
                if (newest != item.lastDoneAt) {
                    throw BackupException("Some item dates in this backup do not match its history.")
                }
            }
            return BackupData(items = items, history = history, exportedAt = exportedAt)
        } catch (e: BackupException) {
            throw e
        } catch (e: JSONException) {
            throw BackupException("Some data in this backup is damaged or missing.")
        } catch (e: DateTimeParseException) {
            throw BackupException("A date in this backup cannot be read.")
        } catch (e: IllegalArgumentException) {
            throw BackupException("A date or number in this backup cannot be read.")
        }
    }

    private fun optionalString(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.getString(key)
    }

    private fun optionalTime(obj: JSONObject, key: String): Long? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return parseTime(obj.getString(key))
    }

    private fun parseTime(text: String): Long = try {
        Instant.parse(text).toEpochMilli()
    } catch (e: DateTimeParseException) {
        java.time.OffsetDateTime.parse(text).toInstant().toEpochMilli()
    }

    private fun iso(millis: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(millis).atZone(zone).toOffsetDateTime()
            .format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME)
}
