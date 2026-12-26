package com.shadow.quill.data

import com.shadow.quill.domain.NoteColor
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class BackupItem(val text: String, val checked: Boolean)

@Serializable
data class BackupNote(
    val uid: String, val title: String, val body: String, val checklist: Boolean, val color: String,
    val pinned: Boolean, val archived: Boolean, val trashedAt: Long? = null,
    val createdAt: Long, val updatedAt: Long, val reminderAt: Long? = null,
    val labels: List<String> = emptyList(), val items: List<BackupItem> = emptyList(),
)

@Serializable
data class BackupFile(
    val app: String = "quill", val version: Int = 1, val exportedAt: Long,
    val labels: List<String>, val notes: List<BackupNote>,
)

data class ImportResult(val added: Int, val skipped: Int, val labelsAdded: Int, val reminderNoteIds: List<Long>)

object Backup {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun export(repo: NoteRepository, now: Long = System.currentTimeMillis()): String {
        val notes = repo.all()
        val file = BackupFile(
            exportedAt = now,
            labels = repo.labels().map { it.name },
            notes = notes.map { n ->
                BackupNote(
                    n.uid, n.title, n.body, n.isChecklist, n.color.name, n.pinned, n.archived, n.trashedAt,
                    n.createdAt, n.updatedAt, n.reminderAt, n.labels.map { it.name },
                    n.items.map { BackupItem(it.text, it.checked) },
                )
            },
        )
        return json.encodeToString(file)
    }

    /** Merge import: nothing existing is changed or deleted. Notes whose uid is already here are skipped. */
    suspend fun import(repo: NoteRepository, text: String): ImportResult {
        val file = try { json.decodeFromString<BackupFile>(text) } catch (e: Exception) {
            throw IllegalArgumentException("That file is not a Quill backup")
        }
        require(file.app == "quill") { "That file is not a Quill backup" }
        var labelsAdded = 0
        val existingLabels = repo.labels().map { it.name.lowercase() }.toMutableSet()
        val names = (file.labels + file.notes.flatMap { it.labels }).filter { it.isNotBlank() }
        for (n in names) if (existingLabels.add(n.lowercase())) { repo.createLabel(n); labelsAdded++ }
        val byName = repo.labels().associateBy { it.name.lowercase() }
        var added = 0; var skipped = 0
        val reminders = ArrayList<Long>()
        for (bn in file.notes) {
            if (repo.dao().noteByUid(bn.uid) != null) { skipped++; continue }
            val d = repo.newDraft(NoteColor.from(bn.color), bn.checklist).copy(
                uid = bn.uid.ifBlank { UUID.randomUUID().toString() }, title = bn.title, body = bn.body, pinned = bn.pinned,
                archived = bn.archived, createdAt = bn.createdAt, reminderAt = bn.reminderAt,
                items = bn.items.mapIndexed { i, it -> com.shadow.quill.domain.ChecklistItem(i + 1L, it.text, it.checked) },
                labelIds = bn.labels.mapNotNull { byName[it.lowercase()]?.id }.toSet(),
            )
            val id = repo.save(d)
            if (bn.trashedAt != null) repo.dao().setTrashed(id, bn.trashedAt)
            if (bn.reminderAt != null && bn.trashedAt == null) reminders += id
            added++
        }
        return ImportResult(added, skipped, labelsAdded, reminders)
    }
}
