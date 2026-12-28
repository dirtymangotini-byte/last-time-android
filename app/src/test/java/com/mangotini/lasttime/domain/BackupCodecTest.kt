package com.mangotini.lasttime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BackupCodecTest {
    private val zone = ZoneOffset.UTC
    private val now = LocalDate.of(2026, 12, 27).atTime(15, 30).atZone(zone).toInstant().toEpochMilli()

    private fun item(
        id: Long = 1,
        name: String = "Water plants",
        iconKey: String? = "leaf",
        colorKey: String? = "green",
        intervalDays: Int? = 7,
        note: String = "Balcony",
        lastDoneAt: Long? = 1_800_000_000_000L,
        createdAt: Long = 1_700_000_000_000L
    ) = TrackedItem(id, name, iconKey, colorKey, intervalDays, note, lastDoneAt, createdAt)

    private fun log(id: Long = 1, itemId: Long = 1, doneAt: Long = 1_800_000_000_000L) =
        LogEntry(id, itemId, doneAt)

    @Test
    fun roundTripKeepsItemsHistoryAndOptionalFields() {
        val items = listOf(
            item(),
            item(id = 2, name = "Call Mum", iconKey = null, colorKey = null, intervalDays = null, note = "", lastDoneAt = null, createdAt = 1_700_000_000_100L)
        )
        val history = listOf(
            log(id = 10, itemId = 1, doneAt = 1_700_000_100_000L),
            log(id = 11, itemId = 1, doneAt = 1_800_000_000_000L)
        )
        val encoded = BackupCodec.encode(items, history, now, zone)
        assertTrue(encoded.contains("\"app\": \"LastTime\""))
        assertTrue(encoded.contains("\"format\": 1"))

        val decoded = BackupCodec.decode(encoded)
        assertEquals(items, decoded.items)
        assertEquals(history, decoded.history)
        assertEquals(2, BackupCodec.preview(decoded).itemCount)
        assertEquals(2, BackupCodec.preview(decoded).historyCount)
        assertEquals(1_700_000_100_000L, BackupCodec.preview(decoded).oldestLoggedAt)
        assertEquals(1_800_000_000_000L, BackupCodec.preview(decoded).newestLoggedAt)
    }

    @Test
    fun emptyBackupIsValidAndHasNoDates() {
        val decoded = BackupCodec.decode(BackupCodec.encode(emptyList(), emptyList(), now, zone))
        assertEquals(emptyList<TrackedItem>(), decoded.items)
        assertEquals(emptyList<LogEntry>(), decoded.history)
        assertNull(BackupCodec.preview(decoded).oldestLoggedAt)
    }

    @Test
    fun wrongAppOrFormatIsRefusedWithAPlainMessage() {
        val notJson = assertThrows(BackupException::class.java) { BackupCodec.decode("hello") }
        assertTrue(notJson.message!!.contains("not valid JSON"))
        val wrongApp = assertThrows(BackupException::class.java) {
            BackupCodec.decode("""{"app":"Willow","format":1,"items":[],"history":[]}""")
        }
        assertTrue(wrongApp.message!!.contains("not a LastTime backup"))
        val wrongFormat = assertThrows(BackupException::class.java) {
            BackupCodec.decode("""{"app":"LastTime","format":2,"items":[],"history":[]}""")
        }
        assertTrue(wrongFormat.message!!.contains("different LastTime format"))
    }

    @Test
    fun damagedOrUnsafeValuesAreRefused() {
        fun file(itemJson: String, historyJson: String = "[]") =
            """{"app":"LastTime","format":1,"items":[$itemJson],"history":$historyJson}"""

        val missingName = file("""{"id":1,"name":" ","icon":null,"colour":null,"repeatDays":null,"note":"","lastDoneAt":null,"createdAt":"2026-12-27T10:00:00Z"}""")
        assertThrows(BackupException::class.java) { BackupCodec.decode(missingName) }

        val badIcon = file("""{"id":1,"name":"Plant","icon":"rocket","colour":null,"repeatDays":null,"note":"","lastDoneAt":null,"createdAt":"2026-12-27T10:00:00Z"}""")
        assertTrue(assertThrows(BackupException::class.java) { BackupCodec.decode(badIcon) }.message!!.contains("unknown icon"))

        val badColour = file("""{"id":1,"name":"Plant","icon":null,"colour":"neon","repeatDays":null,"note":"","lastDoneAt":null,"createdAt":"2026-12-27T10:00:00Z"}""")
        assertTrue(assertThrows(BackupException::class.java) { BackupCodec.decode(badColour) }.message!!.contains("unknown colour"))

        val badInterval = file("""{"id":1,"name":"Plant","icon":null,"colour":null,"repeatDays":0,"note":"","lastDoneAt":null,"createdAt":"2026-12-27T10:00:00Z"}""")
        assertTrue(assertThrows(BackupException::class.java) { BackupCodec.decode(badInterval) }.message!!.contains("invalid repeat interval"))

        val badDate = file("""{"id":1,"name":"Plant","icon":null,"colour":null,"repeatDays":null,"note":"","lastDoneAt":null,"createdAt":"yesterday"}""")
        assertThrows(BackupException::class.java) { BackupCodec.decode(badDate) }
    }

    @Test
    fun orphanHistoryAndMismatchedLastDoneAreRefused() {
        val orphan = """{"app":"LastTime","format":1,"items":[],"history":[{"id":1,"itemId":7,"doneAt":"2026-12-27T10:00:00Z"}]}"""
        assertTrue(assertThrows(BackupException::class.java) { BackupCodec.decode(orphan) }.message!!.contains("not in this backup"))

        val mismatch = """{"app":"LastTime","format":1,"items":[{"id":1,"name":"Plant","icon":null,"colour":null,"repeatDays":null,"note":"","lastDoneAt":"2026-12-26T10:00:00Z","createdAt":"2026-12-20T10:00:00Z"}],"history":[{"id":1,"itemId":1,"doneAt":"2026-12-27T10:00:00Z"}]}"""
        assertTrue(assertThrows(BackupException::class.java) { BackupCodec.decode(mismatch) }.message!!.contains("do not match"))
    }

    @Test
    fun defaultFileNameIsDated() {
        assertEquals("lasttime-backup-2026-12-27.json", BackupCodec.defaultFileName(LocalDate.of(2026, 12, 27)))
    }
}
