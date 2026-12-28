package com.mangotini.lasttime.data

import androidx.room.withTransaction
import com.mangotini.lasttime.domain.BackupData
import com.mangotini.lasttime.domain.LogEntry
import com.mangotini.lasttime.domain.TrackedItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LastTimeRepository(private val database: LastTimeDatabase) {
    private val dao = database.dao()

    fun observeItems(): Flow<List<TrackedItem>> = dao.observeItems().map { list -> list.map { it.toModel() } }

    fun observeLogs(): Flow<List<LogEntry>> = dao.observeLogs().map { list -> list.map { it.toModel() } }

    suspend fun addItem(
        name: String,
        iconKey: String?,
        colorKey: String?,
        intervalDays: Int?,
        note: String,
        nowMillis: Long
    ): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Name is required." }
        return dao.insertItem(
            ItemEntity(
                name = cleanName,
                iconKey = iconKey,
                colorKey = colorKey,
                intervalDays = intervalDays,
                note = note.trim(),
                lastDoneAt = null,
                createdAt = nowMillis
            )
        )
    }

    suspend fun updateItem(
        id: Long,
        name: String,
        iconKey: String?,
        colorKey: String?,
        intervalDays: Int?,
        note: String
    ) {
        val existing = dao.getItem(id) ?: return
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Name is required." }
        dao.updateItem(
            existing.copy(
                name = cleanName,
                iconKey = iconKey,
                colorKey = colorKey,
                intervalDays = intervalDays,
                note = note.trim()
            )
        )
    }

    suspend fun deleteItem(id: Long) = dao.deleteItem(id)

    /** Resets last done to now and logs it. Returns the new log ID, or null if the item is gone. */
    suspend fun resetItem(id: Long, nowMillis: Long): Long? = database.withTransaction {
        val item = dao.getItem(id) ?: return@withTransaction null
        val logId = dao.insertLog(LogEntity(itemId = item.id, doneAt = nowMillis))
        dao.setLastDoneAt(item.id, nowMillis)
        logId
    }

    /**
     * Removes one reset and rebuilds "last done" from the remaining history.
     * If another reset happened after this one, that newer reset stays and becomes the last date.
     */
    suspend fun undoReset(itemId: Long, logId: Long) = database.withTransaction {
        val log = dao.getLog(logId) ?: return@withTransaction
        if (log.itemId != itemId) return@withTransaction
        dao.deleteLog(logId)
        dao.setLastDoneAt(itemId, dao.newestLogTime(itemId))
    }

    suspend fun snapshot(): Pair<List<TrackedItem>, List<LogEntry>> = database.withTransaction {
        dao.allItems().map { it.toModel() } to dao.allLogs().map { it.toModel() }
    }

    /** Replaces every item and history entry in one transaction. */
    suspend fun replaceAll(data: BackupData) = database.withTransaction {
        dao.clearLogs()
        dao.clearItems()
        dao.insertItems(
            data.items.map {
                ItemEntity(
                    id = it.id,
                    name = it.name,
                    iconKey = it.iconKey,
                    colorKey = it.colorKey,
                    intervalDays = it.intervalDays,
                    note = it.note,
                    lastDoneAt = it.lastDoneAt,
                    createdAt = it.createdAt
                )
            }
        )
        dao.insertLogs(
            data.history.map { LogEntity(id = it.id, itemId = it.itemId, doneAt = it.doneAt) }
        )
    }
}

private fun ItemEntity.toModel() = TrackedItem(
    id = id,
    name = name,
    iconKey = iconKey,
    colorKey = colorKey,
    intervalDays = intervalDays,
    note = note,
    lastDoneAt = lastDoneAt,
    createdAt = createdAt
)

private fun LogEntity.toModel() = LogEntry(id = id, itemId = itemId, doneAt = doneAt)
