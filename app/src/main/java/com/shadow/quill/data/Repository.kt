package com.shadow.quill.data

import androidx.room.withTransaction
import com.shadow.quill.domain.ChecklistItem
import com.shadow.quill.domain.Label
import com.shadow.quill.domain.Note
import com.shadow.quill.domain.NoteColor
import com.shadow.quill.domain.NoteDraft
import com.shadow.quill.domain.TrashRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class NoteRepository(private val db: QuillDatabase, private val clock: () -> Long = System::currentTimeMillis) {
    private val dao = db.dao()

    fun observeNotes(): Flow<List<Note>> = combine(
        dao.observeNotes(), dao.observeItems(), dao.observeLabels(), dao.observeNoteLabels(),
    ) { notes, items, labels, links ->
        assemble(notes, items, labels, links)
    }

    fun observeLabels(): Flow<List<Label>> = dao.observeLabels().map { l -> l.map { Label(it.id, it.name) } }

    private fun assemble(notes: List<NoteEntity>, items: List<ItemEntity>, labels: List<LabelEntity>, links: List<NoteLabelEntity>): List<Note> {
        val itemsBy = items.groupBy { it.noteId }
        val labelById = labels.associateBy { it.id }
        val linksBy = links.groupBy { it.noteId }
        return notes.map { n ->
            Note(
                id = n.id, uid = n.uid, title = n.title, body = n.body, isChecklist = n.isChecklist,
                color = NoteColor.from(n.color), pinned = n.pinned, archived = n.archived, trashedAt = n.trashedAt,
                createdAt = n.createdAt, updatedAt = n.updatedAt, reminderAt = n.reminderAt, reminderFired = n.reminderFired,
                items = itemsBy[n.id].orEmpty().map { ChecklistItem(it.id, it.text, it.checked) },
                labels = linksBy[n.id].orEmpty().mapNotNull { labelById[it.labelId] }.map { Label(it.id, it.name) }.sortedBy { it.name.lowercase() },
            )
        }
    }

    suspend fun get(id: Long): Note? {
        val n = dao.note(id) ?: return null
        val labels = dao.allLabels().associateBy { it.id }
        return assemble(listOf(n), dao.itemsOf(id), labels.values.toList(), dao.labelIdsOf(id).map { NoteLabelEntity(id, it) }).first()
    }

    suspend fun all(): List<Note> =
        assemble(dao.allNotes(), dao.allItems(), dao.allLabels(), dao.allNoteLabels())

    /** Inserts or updates; returns the row id. Updated time is bumped. */
    suspend fun save(d: NoteDraft): Long = db.withTransaction {
        val now = clock()
        val existing = if (d.id != 0L) dao.note(d.id) else null
        val trashedAt = existing?.trashedAt
        val id = dao.upsertNote(
            NoteEntity(
                id = existing?.id ?: 0, uid = existing?.uid ?: d.uid, title = d.title, body = d.body,
                isChecklist = d.isChecklist, color = d.color.name, pinned = d.pinned, archived = d.archived,
                trashedAt = trashedAt, createdAt = existing?.createdAt ?: d.createdAt, updatedAt = now,
                reminderAt = d.reminderAt, reminderFired = d.reminderFired,
            ),
        )
        dao.deleteItemsOf(id)
        dao.insertItems(d.items.mapIndexed { i, it -> ItemEntity(noteId = id, text = it.text, checked = it.checked, position = i) })
        dao.deleteNoteLabelsOf(id)
        dao.insertNoteLabels(d.labelIds.map { NoteLabelEntity(id, it) })
        id
    }

    fun newDraft(color: NoteColor, checklist: Boolean) = NoteDraft(
        0, UUID.randomUUID().toString(), "", "", checklist, color, false, false, clock(), null, false, emptyList(), emptySet(),
    )

    suspend fun createQuick(title: String, body: String, checklist: Boolean, color: NoteColor, labelIds: Set<Long>, reminderAt: Long?): Long {
        val d = newDraft(color, checklist)
        val items = if (checklist) com.shadow.quill.domain.ChecklistOps.fromText(body) else emptyList()
        return save(d.copy(title = title.trim(), body = if (checklist) "" else body.trim(), items = items, labelIds = labelIds, reminderAt = reminderAt))
    }

    suspend fun duplicate(id: Long): Long? {
        val n = get(id) ?: return null
        val d = newDraft(n.color, n.isChecklist).copy(
            title = (n.title + " (copy)").trim(), body = n.body, items = n.items, labelIds = n.labels.map { it.id }.toSet(),
        )
        return save(d)
    }

    suspend fun setPinned(id: Long, v: Boolean) = dao.setPinned(id, v, clock())
    suspend fun setArchived(id: Long, v: Boolean) = dao.setArchived(id, v, clock())
    suspend fun setColor(id: Long, c: NoteColor) = dao.setColor(id, c.name)
    suspend fun trash(id: Long) = dao.setTrashed(id, clock())
    suspend fun restore(id: Long) = dao.setTrashed(id, null)
    suspend fun deleteForever(id: Long) = dao.deleteNote(id)
    suspend fun setReminder(id: Long, at: Long?, fired: Boolean = false) = dao.setReminder(id, at, fired)
    suspend fun setItemChecked(itemId: Long, v: Boolean) = dao.setItemChecked(itemId, v)

    suspend fun emptyTrash(): List<Long> = dao.trashedIds().also { ids -> ids.forEach { dao.deleteNote(it) } }

    /** Permanently removes notes that have been in the trash longer than the retention. Returns removed ids. */
    suspend fun purgeExpired(retentionDays: Int, now: Long = clock()): List<Long> {
        val ids = dao.expiredTrashIds(now - retentionDays * TrashRules.DAY_MS)
        ids.forEach { dao.deleteNote(it) }
        return ids
    }

    /** Removes saved notes that have no content at all (left over from a kill while empty). */
    suspend fun deleteEmpty(exceptId: Long = -1): Int {
        val empties = all().filter { it.isEmpty && it.id != exceptId && it.trashedAt == null }
        empties.forEach { dao.deleteNote(it.id) }
        return empties.size
    }

    suspend fun createLabel(name: String): Long {
        val n = name.trim()
        require(n.isNotEmpty())
        return dao.labelByName(n)?.id ?: dao.insertLabel(LabelEntity(name = n))
    }
    suspend fun renameLabel(id: Long, name: String) {
        val n = name.trim()
        if (n.isNotEmpty() && dao.labelByName(n).let { it == null || it.id == id }) dao.renameLabel(id, n)
    }
    suspend fun deleteLabel(id: Long) = dao.deleteLabel(id)
    suspend fun labels(): List<Label> = dao.allLabels().map { Label(it.id, it.name) }.sortedBy { it.name.lowercase() }
    suspend fun remindersPending(): List<Note> = all().filter { it.reminderAt != null && it.trashedAt == null }
    suspend fun clearAll() = db.clearAllTables()
    suspend fun <T> inTransaction(block: suspend () -> T): T = db.withTransaction { block() }
    internal fun dao() = dao
}
