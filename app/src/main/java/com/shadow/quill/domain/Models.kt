package com.shadow.quill.domain

enum class NoteColor(val label: String) {
    SLATE("Slate"), SAGE("Sage"), SKY("Sky"), BLUSH("Blush"), WHITE("White");

    companion object {
        fun from(name: String?): NoteColor = entries.firstOrNull { it.name == name } ?: WHITE
    }
}

enum class SortOrder(val label: String) {
    EDITED("Last edited"), CREATED("Date created"), COLOUR("Colour");

    companion object {
        fun from(name: String?): SortOrder = entries.firstOrNull { it.name == name } ?: EDITED
    }
}

data class ChecklistItem(val key: Long, val text: String, val checked: Boolean)

data class Label(val id: Long, val name: String)

data class Note(
    val id: Long,
    val uid: String,
    val title: String,
    val body: String,
    val isChecklist: Boolean,
    val color: NoteColor,
    val pinned: Boolean,
    val archived: Boolean,
    val trashedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val reminderAt: Long?,
    val reminderFired: Boolean,
    val items: List<ChecklistItem>,
    val labels: List<Label>,
) {
    val isEmpty: Boolean get() = title.isBlank() && body.isBlank() && items.all { it.text.isBlank() }
    val doneCount: Int get() = items.count { it.checked && it.text.isNotBlank() }
    val itemCount: Int get() = items.count { it.text.isNotBlank() }
    val wordCount: Int
        get() = (listOf(title, body) + items.map { it.text }).sumOf { s -> s.split(Regex("\\s+")).count { it.isNotBlank() } }
}

/** What the editor persists. id == 0 means "not saved yet". */
data class NoteDraft(
    val id: Long,
    val uid: String,
    val title: String,
    val body: String,
    val isChecklist: Boolean,
    val color: NoteColor,
    val pinned: Boolean,
    val archived: Boolean,
    val createdAt: Long,
    val reminderAt: Long?,
    val reminderFired: Boolean,
    val items: List<ChecklistItem>,
    val labelIds: Set<Long>,
)
