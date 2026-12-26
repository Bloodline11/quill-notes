package com.shadow.quill.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.shadow.quill.domain.ChecklistItem
import com.shadow.quill.domain.NoteColor
import com.shadow.quill.domain.TrashRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DataTest {
    private lateinit var db: QuillDatabase
    private lateinit var repo: NoteRepository
    private var now = 1_000_000L

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), QuillDatabase::class.java).allowMainThreadQueries().build()
        repo = NoteRepository(db) { now }
    }
    @After fun tearDown() = db.close()

    private fun draft(title: String, body: String = "", items: List<String> = emptyList(), labels: Set<Long> = emptySet()) =
        repo.newDraft(NoteColor.WHITE, items.isNotEmpty()).copy(title = title, body = body, labelIds = labels,
            items = items.mapIndexed { i, t -> ChecklistItem(i.toLong(), t, false) })

    @Test fun saveAndReadBack() = runBlocking {
        val lid = repo.createLabel("Home")
        val id = repo.save(draft("Weekend", items = listOf("bike", "parcels"), labels = setOf(lid)))
        val n = repo.get(id)!!
        assertEquals("Weekend", n.title); assertEquals(listOf("bike", "parcels"), n.items.map { it.text })
        assertEquals(listOf("Home"), n.labels.map { it.name })
        assertEquals(1, repo.observeNotes().first().size)
    }

    @Test fun updateKeepsUidAndCreatedAndReplacesItems() = runBlocking {
        val id = repo.save(draft("A", items = listOf("x", "y")))
        val first = repo.get(id)!!
        now += 5000
        repo.save(draft("B", items = listOf("z")).copy(id = id, uid = "ignored", createdAt = 0))
        val n = repo.get(id)!!
        assertEquals(first.uid, n.uid); assertEquals(first.createdAt, n.createdAt)
        assertEquals("B", n.title); assertEquals(listOf("z"), n.items.map { it.text }); assertEquals(now, n.updatedAt)
        assertEquals(1, repo.all().size)
    }

    @Test fun labelsAreCaseInsensitiveUniqueRenameAndDelete() = runBlocking {
        val a = repo.createLabel("Work"); assertEquals(a, repo.createLabel("work"))
        val b = repo.createLabel("Ideas")
        repo.renameLabel(b, "work")                       // clashes, ignored
        assertEquals("Ideas", repo.labels().first { it.id == b }.name)
        repo.renameLabel(b, "Plans"); assertEquals("Plans", repo.labels().first { it.id == b }.name)
        val id = repo.save(draft("n", labels = setOf(a, b)))
        repo.deleteLabel(a)
        assertEquals(listOf("Plans"), repo.get(id)!!.labels.map { it.name })
    }

    @Test fun pinArchiveColourAndItemTick() = runBlocking {
        val id = repo.save(draft("n", items = listOf("a")))
        repo.setPinned(id, true); assertTrue(repo.get(id)!!.pinned)
        repo.setArchived(id, true); val n = repo.get(id)!!
        assertTrue(n.archived); assertFalse(n.pinned)
        repo.setColor(id, NoteColor.SAGE); assertEquals(NoteColor.SAGE, repo.get(id)!!.color)
        repo.setItemChecked(repo.get(id)!!.items[0].key, true); assertTrue(repo.get(id)!!.items[0].checked)
    }

    @Test fun trashRestoreAndPurge() = runBlocking {
        val a = repo.save(draft("old")); val b = repo.save(draft("recent")); val c = repo.save(draft("kept"))
        now = 0; repo.trash(a)
        now = 20 * TrashRules.DAY_MS; repo.trash(b)
        now = 31 * TrashRules.DAY_MS
        val purged = repo.purgeExpired(30)
        assertEquals(listOf(a), purged)
        assertNull(repo.get(a)); assertNotNull(repo.get(b)); assertNotNull(repo.get(c))
        repo.restore(b); assertNull(repo.get(b)!!.trashedAt)
        now = 100 * TrashRules.DAY_MS; repo.trash(b)
        assertEquals(emptyList<Long>(), repo.purgeExpired(7, now + 6 * TrashRules.DAY_MS))
        assertEquals(listOf(b), repo.purgeExpired(7, now + 7 * TrashRules.DAY_MS))
    }

    @Test fun emptyTrashOnlyRemovesTrashed() = runBlocking {
        val a = repo.save(draft("a")); val b = repo.save(draft("b")); repo.trash(a)
        assertEquals(listOf(a), repo.emptyTrash()); assertNotNull(repo.get(b))
    }

    @Test fun emptyNotesAreDiscarded() = runBlocking {
        repo.save(draft("")); repo.save(draft("", items = listOf(" ", ""))); val keep = repo.save(draft("hello"))
        assertEquals(2, repo.deleteEmpty()); assertEquals(listOf(keep), repo.all().map { it.id })
    }

    @Test fun duplicateAndQuickCreate() = runBlocking {
        val id = repo.createQuick("T", "one\ntwo", true, NoteColor.SKY, emptySet(), 123)
        val n = repo.get(id)!!
        assertTrue(n.isChecklist); assertEquals(listOf("one", "two"), n.items.map { it.text }); assertEquals(123L, n.reminderAt)
        val copy = repo.get(repo.duplicate(id)!!)!!
        assertEquals("T (copy)", copy.title); assertTrue(copy.uid != n.uid); assertEquals(2, copy.items.size)
    }

    @Test fun deleteCascadesItemsAndLinks() = runBlocking {
        val l = repo.createLabel("x"); val id = repo.save(draft("n", items = listOf("a"), labels = setOf(l)))
        repo.deleteForever(id)
        assertTrue(db.dao().allItems().isEmpty()); assertTrue(db.dao().allNoteLabels().isEmpty())
    }

    @Test fun backupRoundTripKeepsEverything() = runBlocking {
        val l = repo.createLabel("Home")
        val a = repo.save(draft("List", items = listOf("a", "b"), labels = setOf(l)).copy(pinned = true, color = NoteColor.SAGE, reminderAt = 5_000_000))
        repo.setItemChecked(repo.get(a)!!.items[0].key, true)
        val b = repo.save(draft("Text", "body \"quoted\" and unicode é ✓")); repo.trash(b)
        val json = Backup.export(repo)
        val before = repo.all().sortedBy { it.uid }

        repo.clearAll()
        assertTrue(repo.all().isEmpty())
        val r = Backup.import(repo, json)
        assertEquals(2, r.added); assertEquals(0, r.skipped)
        val after = repo.all().sortedBy { it.uid }
        assertEquals(before.map { it.uid }, after.map { it.uid })
        val l2 = after.first { it.title == "List" }
        assertTrue(l2.pinned); assertEquals(NoteColor.SAGE, l2.color); assertEquals(5_000_000L, l2.reminderAt)
        assertEquals(listOf("a" to true, "b" to false), l2.items.map { it.text to it.checked })
        assertEquals(listOf("Home"), l2.labels.map { it.name })
        val t2 = after.first { it.title == "Text" }
        assertEquals("body \"quoted\" and unicode é ✓", t2.body); assertNotNull(t2.trashedAt)
    }

    @Test fun importIsMergeNeverDestructive() = runBlocking {
        val mine = repo.save(draft("Mine", "local edit"))
        val json = Backup.export(repo)
        repo.save(draft("Mine", "local edit 2").copy(id = mine))     // local changed after the backup
        val extra = repo.save(draft("Only local"))
        val r = Backup.import(repo, json)
        assertEquals(0, r.added); assertEquals(1, r.skipped)
        assertEquals("local edit 2", repo.get(mine)!!.body)
        assertNotNull(repo.get(extra))
        assertEquals(2, repo.all().size)
        // importing twice never duplicates
        Backup.import(repo, json); assertEquals(2, repo.all().size)
    }

    @Test fun importAddsMissingLabelsAndRejectsGarbage() = runBlocking {
        repo.createLabel("Work")
        val src = NoteRepository(Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), QuillDatabase::class.java).allowMainThreadQueries().build()) { now }
        val l = src.createLabel("work"); val l2 = src.createLabel("Travel")
        src.save(src.newDraft(NoteColor.WHITE, false).copy(title = "t", labelIds = setOf(l, l2)))
        val r = Backup.import(repo, Backup.export(src))
        assertEquals(1, r.added); assertEquals(1, r.labelsAdded)
        assertEquals(listOf("Travel", "Work"), repo.labels().map { it.name })
        assertEquals(2, repo.all().first().labels.size)
        val bad = runCatching { Backup.import(repo, "not json") }
        assertTrue(bad.isFailure)
        assertEquals(1, repo.all().size)
    }
}
