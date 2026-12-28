package com.mangotini.lasttime

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.content.FileProvider
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import com.mangotini.lasttime.data.ItemEntity
import com.mangotini.lasttime.data.LastTimeDatabase
import com.mangotini.lasttime.data.LogEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * The full on-device journey: two sections and order, add, one-tap reset with Undo, amber/red
 * states, detail and history, edit, delete with confirm, Settings, What's new, and a real
 * JSON backup round trip through Android's file picker (stubbed to a private app file).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class AppJourneyTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val db get() = LastTimeDatabase.get(context)
    private val zone: ZoneId get() = ZoneId.systemDefault()

    private var overdueId: Long = 0L
    private var dueId: Long = 0L

    @Before
    fun setUp() {
        Intents.init()
        runBlocking {
            db.dao().clearLogs()
            db.dao().clearItems()
        }
    }

    @After
    fun tearDown() {
        Intents.release()
    }

    private fun noonDaysAgo(days: Long): Long =
        LocalDate.now(zone).minusDays(days).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun waitForText(text: String, timeout: Long = 10_000) {
        composeRule.waitUntil(timeout) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTag(tag: String, timeout: Long = 10_000) {
        composeRule.waitUntil(timeout) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForNoText(text: String, timeout: Long = 10_000) {
        composeRule.waitUntil(timeout) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun waitForNoTag(tag: String, timeout: Long = 10_000) {
        composeRule.waitUntil(timeout) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun seedOverdueAndDueToday() {
        runBlocking {
            val tenDaysAgo = noonDaysAgo(10)
            overdueId = db.dao().insertItem(
                ItemEntity(
                    name = "Change filter",
                    iconKey = "filter",
                    colorKey = "blue",
                    intervalDays = 3,
                    note = "Kitchen extractor",
                    lastDoneAt = tenDaysAgo,
                    createdAt = tenDaysAgo
                )
            )
            db.dao().insertLog(LogEntity(itemId = overdueId, doneAt = tenDaysAgo))

            val threeDaysAgo = noonDaysAgo(3)
            dueId = db.dao().insertItem(
                ItemEntity(
                    name = "Take dose",
                    iconKey = "medicine",
                    colorKey = "rose",
                    intervalDays = 3,
                    note = "",
                    lastDoneAt = threeDaysAgo,
                    createdAt = threeDaysAgo
                )
            )
            db.dao().insertLog(LogEntity(itemId = dueId, doneAt = threeDaysAgo))
        }
    }

    @Test
    fun fullJourney() {
        // 1. Empty home first.
        waitForText("Nothing to remember yet")

        // 2. Seed two dated items: one 7 days overdue (red), one due today (amber).
        seedOverdueAndDueToday()
        waitForTag("item_row_$overdueId")
        waitForTag("item_row_$dueId")
        waitForText("7 days overdue")
        waitForText("10 days ago")
        waitForText("Due today")

        val overdueTop = composeRule.onNodeWithTag("item_row_$overdueId").fetchSemanticsNode().boundsInRoot.top
        val dueTop = composeRule.onNodeWithTag("item_row_$dueId").fetchSemanticsNode().boundsInRoot.top
        assertTrue("The most overdue item must be above the item due today", overdueTop < dueTop)

        composeRule.onNodeWithTag("due_section_header").assertExists()
        composeRule.onNodeWithTag("fine_section_header").assertExists()

        // 3. Add a repeating item through the UI: name, repeat, note, icon and colour.
        composeRule.onNodeWithTag("add_item_button").performClick()
        waitForTag("name_field")
        composeRule.onNodeWithTag("name_field").performTextInput("Water plants")
        composeRule.onNodeWithTag("repeat_field").performTextInput("7")
        composeRule.onNodeWithTag("note_field").performTextInput("Balcony and hallway")
        composeRule.onNodeWithTag("edit_list").performScrollToNode(hasTestTag("icon_option_leaf"))
        composeRule.onNodeWithTag("icon_option_leaf").performClick()
        composeRule.onNodeWithTag("edit_list").performScrollToNode(hasTestTag("colour_option_green"))
        composeRule.onNodeWithTag("colour_option_green").performClick()
        composeRule.onNodeWithTag("save_item_button").performClick()

        waitForText("Water plants")
        waitForText("Not done yet")
        waitForText("Due now")
        // Never-done repeating item goes after overdue and due-today items.
        val neverTop = composeRule.onNodeWithText("Water plants").fetchSemanticsNode().boundsInRoot.top
        val dueTopAfterAdd = composeRule.onNodeWithTag("item_row_$dueId").fetchSemanticsNode().boundsInRoot.top
        assertTrue("Never-done item must come after due-today items", dueTopAfterAdd < neverTop)

        // 4. One tap resets to now. Undo brings back "Not done yet".
        composeRule.onNodeWithContentDescription("Mark Water plants done now").performClick()
        waitForText("Undo")
        waitForText("Due in 7 days")
        composeRule.onNodeWithText("Undo").performClick()
        waitForText("Not done yet")
        waitForText("Due now")

        // Reset again and keep it. It moves to Fine.
        composeRule.onNodeWithContentDescription("Mark Water plants done now").performClick()
        waitForText("Due in 7 days")
        composeRule.onNodeWithTag("fine_section_header").assertExists()

        // 5. Open detail: note, interval, history, mark done again, edit.
        composeRule.onNodeWithText("Water plants").performClick()
        waitForText("Details")
        waitForText("Every 7 days")
        waitForText("Balcony and hallway")
        composeRule.onNodeWithText("1 past date").assertIsDisplayed()

        composeRule.onNodeWithTag("detail_done_button").performClick()
        waitForText("2 past dates")

        composeRule.onNodeWithTag("edit_item_button").performClick()
        waitForTag("name_field")
        composeRule.onNodeWithTag("name_field").performTextReplacement("Water the plants")
        composeRule.onNodeWithTag("repeat_field").performTextClearance()
        composeRule.onNodeWithTag("repeat_field").performTextInput("10")
        composeRule.onNodeWithTag("note_field").performTextReplacement("Balcony, hallway and kitchen")
        composeRule.onNodeWithTag("edit_list").performScrollToNode(hasTestTag("icon_option_water"))
        composeRule.onNodeWithTag("icon_option_water").performClick()
        composeRule.onNodeWithTag("edit_list").performScrollToNode(hasTestTag("colour_option_teal"))
        composeRule.onNodeWithTag("colour_option_teal").performClick()
        composeRule.onNodeWithTag("save_item_button").performClick()

        waitForText("Water the plants")
        waitForText("Every 10 days")
        waitForText("Balcony, hallway and kitchen")
        waitForText("2 past dates")

        composeRule.onNodeWithTag("detail_back_button").performClick()
        waitForText("Due in 10 days")
        waitForText("Water the plants")

        // 6. Delete with confirm: Cancel keeps the item, Delete removes it and its history.
        composeRule.onNodeWithText("Change filter").performClick()
        waitForText("Details")
        composeRule.onNodeWithTag("delete_item_button").performClick()
        waitForText("Delete \"Change filter\"?")
        composeRule.onNodeWithTag("cancel_delete_button").performClick()
        waitForNoText("Delete \"Change filter\"?")
        composeRule.onNodeWithText("Change filter").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_item_button").performClick()
        waitForTag("confirm_delete_button")
        composeRule.onNodeWithTag("confirm_delete_button").performClick()
        waitForText("Water the plants")
        waitForNoText("Change filter")
        waitForNoTag("item_row_$overdueId")

        // 7. Settings: version, What's new, export, then delete an item and restore the backup.
        composeRule.onNodeWithTag("settings_button").performClick()
        waitForText("Settings")
        waitForText("LastTime 1.0.0")
        waitForText("Build 1 · GPL-3.0")

        composeRule.onNodeWithTag("whats_new_button").performClick()
        waitForText("Version 1.0.0")
        waitForText("Installed")
        composeRule.onNodeWithTag("changelog_1.0.0").assertExists()
        composeRule.onNodeWithTag("whats_new_back_button").performClick()
        waitForTag("export_backup_button")

        // A real file in the app's own cache, reached through its FileProvider.
        val backupFile = File(context.cacheDir, "updates/ui-test-backup.json")
        backupFile.parentFile?.mkdirs()
        if (backupFile.exists()) backupFile.delete()
        val backupUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", backupFile)
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT)).respondWith(
            Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(backupUri))
        )
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(
            Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(backupUri))
        )

        composeRule.onNodeWithTag("export_backup_button").performClick()
        waitForText("Backup saved.")
        composeRule.waitUntil(10_000) {
            backupFile.exists() && backupFile.length() > 50 && backupFile.readText().trimEnd().endsWith("}")
        }
        val exported = backupFile.readText()
        assertTrue(exported.contains("\"app\": \"LastTime\""))
        assertTrue(exported.contains("Water the plants"))
        assertTrue(exported.contains("Take dose"))

        // Go home, delete Take dose, then import the backup and replace all data.
        composeRule.onNodeWithTag("settings_back_button").performClick()
        waitForText("Water the plants")
        composeRule.onNodeWithText("Take dose").performClick()
        waitForText("Details")
        composeRule.onNodeWithTag("delete_item_button").performClick()
        waitForTag("confirm_delete_button")
        composeRule.onNodeWithTag("confirm_delete_button").performClick()
        waitForText("Water the plants")
        waitForNoText("Take dose")

        composeRule.onNodeWithTag("settings_button").performClick()
        waitForTag("import_backup_button")
        composeRule.onNodeWithTag("import_backup_button").performClick()
        waitForText("Replace all data?")
        waitForText("This backup has 2 items and 3 dates. Importing replaces every item and all history on this phone. This cannot be undone.")
        composeRule.onNodeWithTag("confirm_import_button").performClick()
        waitForText("Backup restored: 2 items and 3 dates.")
        waitForNoText("Replace all data?")

        composeRule.onNodeWithTag("settings_back_button").performClick()
        waitForText("Water the plants")
        waitForText("Take dose")
        waitForTag("item_row_$dueId")
    }
}
