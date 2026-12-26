package com.shadow.quill.domain

/** Instant search over title, body, checklist items and labels. Every word must match somewhere. */
object Search {
    fun score(note: Note, query: String): Int {
        val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return 1
        var total = 0
        for (w in words) {
            var best = 0
            val title = note.title.lowercase()
            if (title.startsWith(w)) best = maxOf(best, 100)
            else if (title.split(Regex("\\W+")).any { it.startsWith(w) }) best = maxOf(best, 90)
            else if (title.contains(w)) best = maxOf(best, 60)
            if (note.labels.any { it.name.lowercase().contains(w) }) best = maxOf(best, 50)
            if (note.body.lowercase().contains(w)) best = maxOf(best, 30)
            if (note.items.any { it.text.lowercase().contains(w) }) best = maxOf(best, 25)
            if (best == 0) return 0
            total += best
        }
        return total
    }

    fun rank(notes: List<Note>, query: String): List<Note> {
        if (query.isBlank()) return notes
        return notes.map { it to score(it, query) }.filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Note, Int>> { it.second }.thenByDescending { it.first.updatedAt })
            .map { it.first }
    }
}

fun sortNotes(notes: List<Note>, order: SortOrder): List<Note> = when (order) {
    SortOrder.EDITED -> notes.sortedByDescending { it.updatedAt }
    SortOrder.CREATED -> notes.sortedByDescending { it.createdAt }
    SortOrder.COLOUR -> notes.sortedWith(compareBy<Note> { it.color.ordinal }.thenByDescending { it.updatedAt })
}
