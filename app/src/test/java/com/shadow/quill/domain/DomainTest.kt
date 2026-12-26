package com.shadow.quill.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

private fun note(id: Long, title: String = "", body: String = "", items: List<String> = emptyList(), labels: List<String> = emptyList(), updated: Long = id) =
    Note(id, "u$id", title, body, items.isNotEmpty(), NoteColor.WHITE, false, false, null, 0, updated, null, false,
        items.mapIndexed { i, t -> ChecklistItem(i.toLong(), t, false) }, labels.mapIndexed { i, n -> Label(i.toLong(), n) })

class SearchTest {
    @Test fun titleBeatsBodyBeatsItem() {
        val a = note(1, body = "buy milk today")
        val b = note(2, title = "Milk run")
        val c = note(3, items = listOf("oat milk"))
        assertEquals(listOf(2L, 1L, 3L), Search.rank(listOf(a, b, c), "milk").map { it.id })
    }
    @Test fun searchesLabelsAndItemsAndIsCaseInsensitive() {
        val n = note(1, title = "x", items = listOf("Eggs"), labels = listOf("Groceries"))
        assertEquals(1, Search.rank(listOf(n), "GROCER").size)
        assertEquals(1, Search.rank(listOf(n), "eggs").size)
    }
    @Test fun everyWordMustMatch() {
        val n = note(1, title = "Weekend plan", body = "bike")
        assertEquals(1, Search.rank(listOf(n), "plan bike").size)
        assertEquals(0, Search.rank(listOf(n), "plan car").size)
    }
    @Test fun blankQueryKeepsOrderAndNoMatchIsEmpty() {
        val l = listOf(note(1, "a"), note(2, "b"))
        assertEquals(l, Search.rank(l, "  "))
        assertTrue(Search.rank(l, "zzz").isEmpty())
    }
    @Test fun equalScoreNewestFirst() {
        val a = note(1, title = "milk", updated = 5); val b = note(2, title = "milk", updated = 9)
        assertEquals(listOf(2L, 1L), Search.rank(listOf(a, b), "milk").map { it.id })
    }
    @Test fun wordStartBeatsMidWord() {
        val a = note(1, title = "Salmon"); val b = note(2, title = "Mon plan")
        assertEquals(2L, Search.rank(listOf(a, b), "mon").first().id)
    }
    @Test fun sortOrders() {
        val a = note(1).copy(createdAt = 9, updatedAt = 1, color = NoteColor.SKY); val b = note(2).copy(createdAt = 1, updatedAt = 9, color = NoteColor.SLATE)
        assertEquals(listOf(2L, 1L), sortNotes(listOf(a, b), SortOrder.EDITED).map { it.id })
        assertEquals(listOf(1L, 2L), sortNotes(listOf(a, b), SortOrder.CREATED).map { it.id })
        assertEquals(listOf(2L, 1L), sortNotes(listOf(a, b), SortOrder.COLOUR).map { it.id })
    }
}

class ChecklistOpsTest {
    private fun l(vararg p: Pair<String, Boolean>) = p.mapIndexed { i, (t, c) -> ChecklistItem(i.toLong(), t, c) }
    @Test fun tickSinksToBottom() {
        val r = ChecklistOps.toggle(l("a" to false, "b" to false, "c" to false), 0, true)
        assertEquals(listOf("b", "c", "a"), r.map { it.text }); assertTrue(r.last().checked)
    }
    @Test fun tickStaysInPlaceWhenSinkOff() {
        val r = ChecklistOps.toggle(l("a" to false, "b" to false), 0, false)
        assertEquals(listOf("a", "b"), r.map { it.text }); assertTrue(r[0].checked)
    }
    @Test fun untickReturnsToEndOfOpenBlock() {
        val r = ChecklistOps.toggle(l("a" to false, "b" to true, "c" to true), 2, true)
        assertEquals(listOf("a", "c", "b"), r.map { it.text }); assertFalse(r[1].checked)
    }
    @Test fun moveAndRemove() {
        val items = l("a" to false, "b" to false, "c" to false)
        assertEquals(listOf("b", "a", "c"), ChecklistOps.move(items, 0, 1).map { it.text })
        assertEquals(items, ChecklistOps.move(items, 0, 9))
        assertEquals(listOf("a", "c"), ChecklistOps.remove(items, 1).map { it.text })
    }
    @Test fun insertNeverLandsInsideTickedBlock() {
        val items = l("a" to false, "b" to true)
        val r = ChecklistOps.insertAfter(items, 1, ChecklistItem(9, "n", false), true)
        assertEquals(listOf("a", "n", "b"), r.map { it.text })
    }
    @Test fun textConversionRoundTrip() {
        val items = ChecklistOps.fromText("one\n\n two \nthree")
        assertEquals(listOf("one", "two", "three"), items.map { it.text })
        assertEquals("one\ntwo\nthree", ChecklistOps.toText(items))
    }
}

class UndoHistoryTest {
    @Test fun undoRedo() {
        val h = UndoHistory("a")
        h.record("b"); h.record("c")
        assertEquals("b", h.undo()); assertEquals("a", h.undo()); assertNull(h.undo())
        assertEquals("b", h.redo()); assertTrue(h.canRedo)
    }
    @Test fun recordAfterUndoDropsRedo() {
        val h = UndoHistory(1); h.record(2); h.undo(); h.record(3)
        assertFalse(h.canRedo); assertEquals(1, h.undo())
    }
    @Test fun duplicatesIgnoredAndLimitHolds() {
        val h = UndoHistory(0, limit = 3); h.record(0)
        assertFalse(h.canUndo)
        for (i in 1..10) h.record(i)
        var n = 0; while (h.undo() != null) n++
        assertEquals(2, n)
    }
}

class ReminderMathTest {
    private val zone = ZoneId.of("Europe/London")
    private fun ms(y: Int, m: Int, d: Int, h: Int, min: Int = 0) = LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    @Test fun presetsMorning() {
        val p = ReminderMath.presets(ms(2026, 12, 24, 10), zone)   // Thursday
        assertEquals(ms(2026, 12, 24, 18), p[0].atMs)
        assertEquals(ms(2026, 12, 25, 9), p[1].atMs)
        assertEquals(ms(2026, 12, 26, 9), p[2].atMs)               // Saturday
        assertEquals(ms(2026, 12, 28, 9), p[3].atMs)               // Monday
    }
    @Test fun lateEveningOffersOneHour() {
        val now = ms(2026, 12, 24, 20)
        assertEquals(now + 3_600_000, ReminderMath.presets(now, zone)[0].atMs)
    }
    @Test fun saturdayPresetIsNextSaturdayWhenToday() {
        val p = ReminderMath.presets(ms(2026, 12, 26, 8), zone)
        assertEquals(ms(2027, 1, 2, 9), p[2].atMs)
    }
    @Test fun snooze() = assertEquals(1_600_000 + 600_000L, ReminderMath.snoozeTime(1_600_000))
    @Test fun chipText() {
        val now = ms(2026, 12, 24, 12)
        assertEquals("Today 15:30", ReminderMath.chipText(ms(2026, 12, 24, 15, 30), now, zone))
        assertEquals("Tomorrow 09:00", ReminderMath.chipText(ms(2026, 12, 25, 9), now, zone))
        assertEquals("Sat 10:00", ReminderMath.chipText(ms(2026, 12, 26, 10), now, zone))
        assertEquals("12 Jan 09:00", ReminderMath.chipText(ms(2027, 1, 12, 9), now, zone))
    }
    @Test fun editedText() {
        val now = ms(2026, 12, 24, 12)
        assertEquals("Edited just now", ReminderMath.relativeEdited(now - 10_000, now, zone))
        assertEquals("Edited 2 min ago", ReminderMath.relativeEdited(now - 120_000, now, zone))
        assertEquals("Edited 3 h ago", ReminderMath.relativeEdited(now - 3 * 3_600_000, now, zone))
    }
    @Test fun bootPlanArmsFutureAndFiresMissed() {
        val plan = ReminderMath.planAfterBoot(listOf(Triple(1L, 2000L, false), Triple(2L, 500L, false), Triple(3L, 500L, true)), 1000)
        assertEquals(listOf(1L to 2000L), plan.toSchedule)
        assertEquals(listOf(2L), plan.fireNow)
    }
    @Test fun trashRules() {
        val day = TrashRules.DAY_MS
        assertFalse(TrashRules.isExpired(0, 29 * day, 30)); assertTrue(TrashRules.isExpired(0, 30 * day, 30))
        assertEquals(30, TrashRules.daysLeft(0, 0, 30)); assertEquals(0, TrashRules.daysLeft(0, 40 * day, 30))
    }
}
