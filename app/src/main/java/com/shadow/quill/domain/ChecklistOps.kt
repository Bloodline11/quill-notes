package com.shadow.quill.domain

object ChecklistOps {
    /** Ticks or unticks item [index]. With [sink], ticked items drop to the end of the list. */
    fun toggle(items: List<ChecklistItem>, index: Int, sink: Boolean): List<ChecklistItem> {
        if (index !in items.indices) return items
        val target = items[index].let { it.copy(checked = !it.checked) }
        if (!sink) return items.toMutableList().also { it[index] = target }
        val rest = items.toMutableList().also { it.removeAt(index) }
        val firstChecked = rest.indexOfFirst { it.checked }
        val at = if (target.checked) rest.size else if (firstChecked < 0) rest.size else firstChecked
        rest.add(at, target)
        return rest
    }

    fun move(items: List<ChecklistItem>, from: Int, to: Int): List<ChecklistItem> {
        if (from !in items.indices || to !in items.indices || from == to) return items
        return items.toMutableList().also { it.add(to, it.removeAt(from)) }
    }

    fun remove(items: List<ChecklistItem>, index: Int): List<ChecklistItem> =
        if (index in items.indices) items.toMutableList().also { it.removeAt(index) } else items

    /** Inserts a new empty item after [afterIndex]; with [sink] it never lands inside the ticked block. */
    fun insertAfter(items: List<ChecklistItem>, afterIndex: Int, item: ChecklistItem, sink: Boolean): List<ChecklistItem> {
        var at = (afterIndex + 1).coerceIn(0, items.size)
        if (sink) {
            val firstChecked = items.indexOfFirst { it.checked }
            if (firstChecked in 0 until at) at = firstChecked
        }
        return items.toMutableList().also { it.add(at, item) }
    }

    fun fromText(body: String, startKey: Long = 1): List<ChecklistItem> =
        body.lines().map { it.trim() }.filter { it.isNotEmpty() }
            .mapIndexed { i, t -> ChecklistItem(startKey + i, t, false) }

    fun toText(items: List<ChecklistItem>): String =
        items.map { it.text }.filter { it.isNotBlank() }.joinToString("\n")
}

class UndoHistory<T>(initial: T, private val limit: Int = 200) {
    private val stack = ArrayList<T>().apply { add(initial) }
    private var index = 0
    val canUndo get() = index > 0
    val canRedo get() = index < stack.lastIndex
    val current: T get() = stack[index]
    fun record(value: T) {
        if (value == stack[index]) return
        while (stack.lastIndex > index) stack.removeAt(stack.lastIndex)
        stack.add(value); index++
        if (stack.size > limit) { stack.removeAt(0); index-- }
    }
    fun undo(): T? = if (canUndo) stack[--index] else null
    fun redo(): T? = if (canRedo) stack[++index] else null
}
