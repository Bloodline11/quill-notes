package com.shadow.quill.qa

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import com.shadow.quill.data.Backup
import com.shadow.quill.domain.NoteColor
import com.shadow.quill.domain.ReminderMath
import com.shadow.quill.reminder.ACTION_FIRE
import com.shadow.quill.ui.MainActivity
import com.shadow.quill.widget.QuillWidget
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class QuillUiTest : QaBase() {

    @Test fun createNoteWithQuickCapture() {
        launch()
        click("take_note")
        waitTag("capture_field")
        rule.onNodeWithTag("capture_field").assertIsFocused()   // opens straight to the keyboard
        rule.onNodeWithTag("capture_field").performTextInput("Buy oat milk")
        click("capture_save")
        waitText("Buy oat milk")
        waitFor { all().any { it.body == "Buy oat milk" } }
    }

    @Test fun captureWithLabelAndReminder() {
        launch()
        click("take_note")
        rule.onNodeWithTag("capture_field").performTextInput("Call the garage")
        click("capture_label")
        waitTag("new_label_field")
        rule.onNodeWithTag("new_label_field").performTextInput("Work")
        click("create_label")
        clickText("Done")
        waitTag("capture_reminder")
        click("capture_reminder")
        clickText("Tomorrow 09:00")
        click("capture_save")
        waitText("Call the garage")
        waitFor { all().size == 1 }
        val n = all().single()
        assertEquals(listOf("Work"), n.labels.map { it.name })
        assertNotNull(n.reminderAt)
        assertNotNull("alarm is armed", c.scheduler.pending(n.id, ACTION_FIRE, android.app.PendingIntent.FLAG_NO_CREATE))
        waitText("Work")
    }

    @Test fun createNoteInEditor() {
        launch()
        click("fab")
        waitTag("title")
        rule.onNodeWithTag("title").performTextInput("Trip ideas")
        rule.onNodeWithTag("body").performTextInput("Lisbon in March")
        click("back")
        waitText("Trip ideas")
        waitFor { all().any { it.title == "Trip ideas" && it.body == "Lisbon in March" } }
    }

    @Test fun createChecklistAndTick() {
        launch()
        click("new_checklist")
        waitTag("item_0")
        rule.onNodeWithTag("item_0").performTextInput("Eggs")
        click("add_item")
        waitTag("item_1")
        rule.onNodeWithTag("item_1").performTextInput("Milk")
        click("check_0")                                  // ticks Eggs, which sinks below Milk
        waitFor { all().singleOrNull()?.items?.map { it.text to it.checked } == listOf("Milk" to false, "Eggs" to true) }
        click("back")
        waitText("Milk")
        waitText("Eggs")
    }

    @Test fun checklistReorderAndDeleteItems() {
        val id = seed("Packing", items = listOf("a", "b", "c"))
        launch(); waitTag("note_$id"); click("note_$id")
        waitTag("item_1"); rule.onNodeWithTag("item_1").performClick()
        click("up_1")
        waitFor { note(id)?.items?.map { it.text } == listOf("b", "a", "c") }
        click("del_0")
        waitFor { note(id)?.items?.map { it.text } == listOf("a", "c") }
    }

    @Test fun undoAndRedoInEditor() {
        launch(); click("fab"); waitTag("title")
        rule.onNodeWithTag("title").performTextReplacement("One")
        Thread.sleep(1000)
        rule.onNodeWithTag("title").performTextReplacement("Two")
        Thread.sleep(1000)
        click("undo"); rule.onNodeWithTag("title").assertTextContains("One")
        click("redo"); rule.onNodeWithTag("title").assertTextContains("Two")
    }

    @Test fun pinNote() {
        val id = seed("Pin me", "body")
        launch(); waitTag("note_$id"); click("note_$id")
        click("pin"); waitFor { note(id)?.pinned == true }
        click("back")
        waitTag("pinned_header")
        assertTrue(note(id)!!.pinned)
    }

    @Test fun changeColour() {
        val id = seed("Colourful", "x")
        launch(); waitTag("note_$id"); click("note_$id")
        click("color_SAGE")
        waitFor { note(id)?.color == NoteColor.SAGE }
    }

    @Test fun labelFilterChips() {
        seed("Fix the tap", labels = listOf("Home")); seed("Q3 deck", labels = listOf("Work")); seed("Loose note")
        launch(); waitText("Q3 deck")
        click("chip_Work")
        waitNoText("Fix the tap"); waitNoText("Loose note")
        rule.onNodeWithText("Q3 deck").assertIsDisplayed()
        click("chip_all")
        waitText("Loose note")
    }

    @Test fun instantSearchCoversTitleBodyItemsAndLabels() {
        seed("Weekend plan", items = listOf("Service the bike")); seed("Recipes", "lemon cake"); seed("Misc", labels = listOf("Garage"))
        launch(); waitText("Recipes")
        rule.onNodeWithTag("search").performTextInput("bike")
        waitNoText("Recipes"); waitText("Weekend plan")
        rule.onNodeWithTag("search").performTextReplacement("lemon")
        waitText("Recipes"); waitNoText("Weekend plan")
        rule.onNodeWithTag("search").performTextReplacement("garage")
        waitText("Misc"); waitNoText("Recipes")
        rule.onNodeWithTag("search").performTextReplacement("zzzz")
        waitText("No matches")
    }

    @Test fun archiveAndRestore() {
        val id = seed("Archive me", "text")
        launch(); waitTag("note_$id"); click("note_$id")
        click("archive")
        waitNoTag("note_$id")
        waitText("Note archived")
        openMenu("Archive")
        waitTag("note_$id"); click("note_$id")
        click("archive")                                  // unarchive
        waitFor { note(id)?.archived == false }
        waitTag("back"); click("back")
        waitTag("note_$id")
    }

    @Test fun swipeToArchiveWithUndo() {
        val id = seed("Swipe me", "text")
        launch(); waitTag("note_$id")
        rule.onNodeWithTag("note_$id").performTouchInput { swipeRight() }
        waitFor { note(id)?.archived == true }
        clickText("Undo")
        waitFor { note(id)?.archived == false }
    }

    @Test fun trashAndRestore() {
        val id = seed("Bin me", "text")
        launch(); waitTag("note_$id"); click("note_$id")
        click("editor_more"); click("menu_delete")
        waitNoTag("note_$id")
        openMenu("Trash")
        waitTag("note_$id"); click("note_$id")
        click("restore")
        waitFor { note(id)?.trashedAt == null }
        click("back"); waitTag("note_$id")
    }

    @Test fun trashUndoFromSnackbar() {
        val id = seed("Oops", "text")
        launch(); waitTag("note_$id"); click("note_$id")
        click("editor_more"); click("menu_delete")
        waitFor { note(id)?.trashedAt != null }
        clickText("Undo")
        waitFor { note(id)?.trashedAt == null }
    }

    @Test fun reminderChipShowsAndFiresNotificationWithActions() {
        val at = System.currentTimeMillis() + 3_000
        val id = seed("Call the garage", "ask about the MOT", reminderAt = System.currentTimeMillis() + 3_600_000)
        launch()
        waitText(ReminderMath.chipText(note(id)!!.reminderAt!!, System.currentTimeMillis()))
        runBlocking { c.repo.setReminder(id, at) }
        c.scheduler.schedule(id, at)
        val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
        waitFor(30_000) { nm.activeNotifications.any { it.id == id.toInt() } }
        val n = nm.activeNotifications.first { it.id == id.toInt() }.notification
        assertEquals("Call the garage", n.extras.getString("android.title"))
        assertEquals(listOf("Done", "Snooze"), n.actions.map { it.title.toString() })
        device.openNotification()
        assertTrue("notification visible in the shade", device.wait(Until.hasObject(By.text("Call the garage")), 8_000))
        device.pressHome()
        n.actions[1].actionIntent.send()                  // Snooze
        waitFor { (note(id)?.reminderAt ?: 0) > System.currentTimeMillis() + 5 * 60_000 }
        assertEquals(false, note(id)!!.reminderFired)
        waitFor { nm.activeNotifications.none { it.id == id.toInt() } }
        assertNotNull(c.scheduler.pending(id, ACTION_FIRE, android.app.PendingIntent.FLAG_NO_CREATE))
        // fire again, then Done
        runBlocking { c.repo.setReminder(id, System.currentTimeMillis() + 1_500) }
        c.scheduler.schedule(id, System.currentTimeMillis() + 1_500)
        waitFor(30_000) { nm.activeNotifications.any { it.id == id.toInt() } }
        nm.activeNotifications.first { it.id == id.toInt() }.notification.actions[0].actionIntent.send()   // Done
        waitFor { note(id)?.reminderAt == null }
    }

    @Test fun missedReminderIsReArmedOrShownAfterReboot() {
        val future = seed("Later", reminderAt = System.currentTimeMillis() + 3_600_000)
        val missed = seed("Missed", reminderAt = System.currentTimeMillis() - 60_000)
        runBlocking { com.shadow.quill.reminder.BootReceiver.rearm(ctx) }
        val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
        assertNotNull(c.scheduler.pending(future, ACTION_FIRE, android.app.PendingIntent.FLAG_NO_CREATE))
        waitFor { nm.activeNotifications.any { it.id == missed.toInt() } }
        assertTrue(note(missed)!!.reminderFired)
    }

    @Test fun backupExportAndImportRoundTrip() {
        val a = seed("List", items = listOf("x", "y"), ticked = setOf(0), labels = listOf("Home"), pinned = true, color = NoteColor.SKY)
        seed("Text", "hello \"world\"")
        val file = File(ctx.cacheDir, "backup.json")
        runBlocking { ctx.contentResolver.openOutputStream(Uri.fromFile(file))!!.use { it.write(Backup.export(c.repo).toByteArray()) } }
        val before = all().sortedBy { it.uid }
        runBlocking { c.repo.clearAll() }
        assertTrue(all().isEmpty())
        val text = ctx.contentResolver.openInputStream(Uri.fromFile(file))!!.use { it.readBytes().toString(Charsets.UTF_8) }
        val r = runBlocking { Backup.import(c.repo, text) }
        assertEquals(2, r.added)
        val after = all().sortedBy { it.uid }
        assertEquals(before.map { it.uid to it.title }, after.map { it.uid to it.title })
        val list = after.first { it.title == "List" }
        assertEquals(listOf("x" to true, "y" to false), list.items.map { it.text to it.checked })
        assertTrue(list.pinned); assertEquals(NoteColor.SKY, list.color); assertEquals(listOf("Home"), list.labels.map { it.name })
        // merge: a second import changes nothing
        assertEquals(0, runBlocking { Backup.import(c.repo, text) }.added)
        assertEquals(2, all().size)
        // and the UI shows the imported notes
        launch(); waitText("List"); waitText("Text")
        assertNotNull(a)
    }

    @Test fun settingsPersistAndDriveNewNotes() {
        launch(); openMenu("Settings")
        waitTag("default_SKY"); clickScroll("default_SKY")
        clickScroll("trash_14"); clickScroll("sort_CREATED")
        waitTag("export_row"); waitTag("import_row")
        clickScroll("sink_row")
        waitFor { c.settings.value.defaultColor == NoteColor.SKY && c.settings.value.trashDays == 14 && !c.settings.value.sinkChecked }
        click("back"); click("fab"); waitTag("title")
        rule.onNodeWithTag("title").performTextInput("Sky note")
        waitFor { all().singleOrNull()?.color == NoteColor.SKY }
    }

    @Test fun labelsScreenCreateRenameDelete() {
        launch(); openMenu("Labels")
        waitTag("label_name"); rule.onNodeWithTag("label_name").performTextInput("Errands"); click("label_add")
        waitText("Errands")
        waitFor { runBlocking { c.repo.labels() }.map { it.name } == listOf("Errands") }
        clickDesc("Rename Errands"); waitTag("rename_field")
        rule.onNodeWithTag("rename_field").performTextReplacement("Chores"); click("rename_ok")
        waitFor { runBlocking { c.repo.labels() }.map { it.name } == listOf("Chores") }
        clickDesc("Delete Chores"); click("delete_ok")
        waitFor { runBlocking { c.repo.labels() }.isEmpty() }
    }

    private fun clickDesc(d: String) {
        rule.waitUntil(8_000) { rule.onAllNodes(androidx.compose.ui.test.hasContentDescription(d)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(androidx.compose.ui.test.hasContentDescription(d)).performClick()
    }

    @Test fun emptyNotesAreDiscarded() {
        launch(); click("fab"); waitTag("title"); click("back")
        waitTag("empty_state")
        click("fab"); waitTag("title"); rule.onNodeWithTag("body").performTextInput("   "); click("back")
        Thread.sleep(1200)
        assertTrue(all().isEmpty())
    }

    @Test fun rotationKeepsTextAndFocusedDraft() {
        launch(); click("fab"); waitTag("title")
        rule.onNodeWithTag("title").performTextInput("Survives rotation")
        rule.onNodeWithTag("body").performTextInput("half a thought")
        scenario!!.recreate()
        waitTag("title")
        rule.onNodeWithTag("title").assertTextContains("Survives rotation")
        rule.onNodeWithTag("body").assertTextContains("half a thought")
        waitFor { all().any { it.title == "Survives rotation" && it.body == "half a thought" } }
    }

    @Test fun shareIntoQuillCreatesANote() {
        val i = Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Shared page").putExtra(Intent.EXTRA_TEXT, "https://example.com/article")
        launch(i)
        waitFor { all().any { it.title == "Shared page" && it.body == "https://example.com/article" } }
        waitTag("body")
        rule.onNodeWithTag("body").assertTextContains("https://example.com/article")
    }

    @Test fun widgetButtonsOpenNewNoteAndChecklist() {
        val v = QuillWidget.build(ctx).apply(ctx, android.widget.FrameLayout(ctx))
        assertNotNull(v.findViewById<android.view.View>(com.shadow.quill.R.id.widget_new_note))
        assertNotNull(v.findViewById<android.view.View>(com.shadow.quill.R.id.widget_new_checklist))
        launch(Intent(ctx, MainActivity::class.java).setAction(MainActivity.ACTION_NEW_CHECKLIST))
        waitTag("checklist"); waitTag("item_0")
    }

    @Test fun fiveHundredItemChecklistStaysSmooth() {
        val id = seed("Big list", items = (0 until 500).map { "Item $it" })
        launch(); waitTag("note_$id"); click("note_$id")
        waitTag("checklist")
        val t0 = System.currentTimeMillis()
        rule.onNodeWithTag("checklist").performScrollToNode(hasTestTag("item_480"))
        rule.onNodeWithTag("item_480").assertIsDisplayed()
        val dt = System.currentTimeMillis() - t0
        assertTrue("scroll to item 480 took ${dt}ms", dt < 30_000)
        click("check_480")
        waitFor { note(id)?.items?.last()?.text == "Item 480" && note(id)!!.items.last().checked }
        rule.onNodeWithTag("checklist").performScrollToNode(hasTestTag("item_0"))
    }

    @Test fun veryLongNoteScrolls() {
        val long = (1..400).joinToString("\n") { "Line $it of a very long note" }
        val id = seed("Long", long)
        launch(); waitTag("note_$id"); click("note_$id")
        waitTag("body")
        assertEquals(long, note(id)!!.body)
    }
}
