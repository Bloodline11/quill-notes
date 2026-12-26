package com.shadow.quill.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shadow.quill.AppContainer
import com.shadow.quill.container
import com.shadow.quill.data.Prefs
import com.shadow.quill.domain.ChecklistItem
import com.shadow.quill.domain.ChecklistOps
import com.shadow.quill.domain.Label
import com.shadow.quill.domain.Note
import com.shadow.quill.domain.NoteColor
import com.shadow.quill.domain.NoteDraft
import com.shadow.quill.domain.Search
import com.shadow.quill.domain.UndoHistory
import com.shadow.quill.domain.sortNotes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Composable
inline fun <reified T : ViewModel> containerViewModel(key: String? = null, crossinline create: (AppContainer, SavedStateHandle) -> T): T {
    val c = LocalContext.current.container
    return viewModel(key = key, factory = viewModelFactory { initializer { create(c, createSavedStateHandle()) } })
}

data class HomeUi(
    val pinned: List<Note> = emptyList(),
    val others: List<Note> = emptyList(),
    val labels: List<Label> = emptyList(),
    val selectedLabel: Long? = null,
    val query: String = "",
    val grid: Boolean = true,
    val hasAny: Boolean = false,
    val loaded: Boolean = false,
)

class HomeViewModel(private val c: AppContainer) : ViewModel() {
    val query = MutableStateFlow("")
    val labelFilter = MutableStateFlow<Long?>(null)

    val ui: StateFlow<HomeUi> = combine(
        c.repo.observeNotes(), c.repo.observeLabels(), query, labelFilter, c.settings.flow,
    ) { notes, labels, q, lf, prefs ->
        val live = notes.filter { it.trashedAt == null && !it.archived }
        val byLabel = if (lf == null) live else live.filter { n -> n.labels.any { it.id == lf } }
        val validLf = lf?.takeIf { id -> labels.any { it.id == id } }
        if (q.isNotBlank()) {
            HomeUi(emptyList(), Search.rank(byLabel, q), labels, validLf, q, prefs.grid, live.isNotEmpty(), true)
        } else {
            val sorted = sortNotes(byLabel, prefs.sort)
            HomeUi(sorted.filter { it.pinned }, sorted.filter { !it.pinned }, labels, validLf, q, prefs.grid, live.isNotEmpty(), true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUi())

    fun setQuery(q: String) { query.value = q }
    fun selectLabel(id: Long?) { labelFilter.value = id }
    fun toggleGrid() = c.settings.update { it.copy(grid = !it.grid) }
}

class ListViewModel(private val c: AppContainer, private val trash: Boolean) : ViewModel() {
    val notes: StateFlow<List<Note>?> = c.repo.observeNotes().map { all ->
        if (trash) all.filter { it.trashedAt != null }.sortedByDescending { it.trashedAt }
        else all.filter { it.archived && it.trashedAt == null }.sortedByDescending { it.updatedAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}

class LabelsViewModel(private val c: AppContainer) : ViewModel() {
    val labels: StateFlow<List<Label>> = c.repo.observeLabels().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun create(name: String) { if (name.isNotBlank()) c.appScope.launch { c.repo.createLabel(name) } }
    fun rename(id: Long, name: String) { c.appScope.launch { c.repo.renameLabel(id, name) } }
    fun delete(id: Long) { c.appScope.launch { c.repo.deleteLabel(id) } }
}

data class Snap(val title: String, val body: String, val items: List<ChecklistItem>, val isChecklist: Boolean)

class EditorViewModel(private val c: AppContainer, private val handle: SavedStateHandle) : ViewModel() {
    private val repo = c.repo
    private var id: Long = handle.get<Long>("id") ?: -1L
    private val argKind: String = handle.get<String>("kind") ?: "note"

    var loaded by mutableStateOf(false); private set
    var title by mutableStateOf(""); private set
    var body by mutableStateOf(""); private set
    var items by mutableStateOf<List<ChecklistItem>>(emptyList()); private set
    var isChecklist by mutableStateOf(false); private set
    var color by mutableStateOf(NoteColor.WHITE); private set
    var pinned by mutableStateOf(false); private set
    var archived by mutableStateOf(false); private set
    var labelIds by mutableStateOf<Set<Long>>(emptySet()); private set
    var reminderAt by mutableStateOf<Long?>(null); private set
    private var reminderFired = false
    var updatedAt by mutableStateOf(System.currentTimeMillis()); private set
    var focusKey by mutableStateOf<Long?>(null)
    var focusBody by mutableStateOf(false)
    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set
    var inTrash by mutableStateOf(false); private set

    val prefs: Prefs get() = c.settings.value
    val noteId: Long get() = id

    private var uid = java.util.UUID.randomUUID().toString()
    private var createdAt = System.currentTimeMillis()
    private var nextKey = -1L
    private lateinit var history: UndoHistory<Snap>
    private var saveJob: Job? = null
    private var snapJob: Job? = null
    private val mutex = Mutex()

    init {
        viewModelScope.launch {
            val existing = if (id > 0) repo.get(id) else null
            if (existing != null) {
                uid = existing.uid; createdAt = existing.createdAt
                title = existing.title; body = existing.body; items = existing.items; isChecklist = existing.isChecklist
                color = existing.color; pinned = existing.pinned; archived = existing.archived
                labelIds = existing.labels.map { it.id }.toSet(); reminderAt = existing.reminderAt
                reminderFired = existing.reminderFired; updatedAt = existing.updatedAt; inTrash = existing.trashedAt != null
            } else {
                id = -1
                color = prefs.defaultColor
                isChecklist = argKind == "checklist"
                if (isChecklist) { val k = nextKey--; items = listOf(ChecklistItem(k, "", false)); focusKey = k } else focusBody = true
            }
            history = UndoHistory(snap())
            loaded = true
        }
    }

    private fun snap() = Snap(title, body, items, isChecklist)
    private fun applySnap(s: Snap) { title = s.title; body = s.body; items = s.items; isChecklist = s.isChecklist }
    private fun recordNow() { if (::history.isInitialized) { history.record(snap()); canUndo = history.canUndo; canRedo = history.canRedo } }

    private fun textEdited() {
        updatedAt = System.currentTimeMillis()
        scheduleSave()
        snapJob?.cancel()
        snapJob = viewModelScope.launch { delay(700); recordNow() }
    }

    private fun structural(block: () -> Unit) {
        recordNow(); block(); recordNow(); updatedAt = System.currentTimeMillis(); scheduleSave()
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = c.appScope.launch { delay(400); persist() }
    }

    fun flushNow() { saveJob?.cancel(); c.appScope.launch { persist() } }

    private fun draft() = NoteDraft(
        maxOf(id, 0), uid, title, body, isChecklist, color, pinned, archived, createdAt, reminderAt, reminderFired, items, labelIds,
    )

    private fun contentEmpty() = title.isBlank() && body.isBlank() && items.all { it.text.isBlank() }

    suspend fun persist(force: Boolean = false) = mutex.withLock {
        if (!loaded) return@withLock
        if (id <= 0 && contentEmpty() && !force) return@withLock
        val newId = repo.save(draft())
        if (id <= 0) { id = newId; handle["id"] = newId }
    }

    /** Called when the editor is left. Persists, or discards a note that has no content. */
    fun onLeave() {
        saveJob?.cancel(); snapJob?.cancel()
        c.appScope.launch {
            persist()
            if (id > 0 && contentEmpty()) { c.scheduler.cancel(id); repo.deleteForever(id) }
        }
    }

    fun updateTitle(t: String) { title = t; textEdited() }
    fun updateBody(t: String) { body = t; textEdited() }

    fun setItemText(index: Int, text: String) {
        if (index !in items.indices) return
        if (text.contains('\n')) {
            val parts = text.split('\n')
            structural {
                val list = items.toMutableList()
                list[index] = list[index].copy(text = parts.first())
                var at = index + 1
                var last: Long? = null
                for (p in parts.drop(1)) { val k = nextKey--; list.add(at++, ChecklistItem(k, p, false)); last = k }
                items = list; focusKey = last
            }
        } else {
            items = items.toMutableList().also { it[index] = it[index].copy(text = text) }
            textEdited()
        }
    }

    fun toggleItem(index: Int) = structural { items = ChecklistOps.toggle(items, index, prefs.sinkChecked) }
    fun deleteItem(index: Int) = structural { items = ChecklistOps.remove(items, index) }
    fun moveItem(index: Int, delta: Int) = structural { items = ChecklistOps.move(items, index, index + delta) }
    fun addItem() = structural {
        val k = nextKey--
        val lastUnchecked = items.indexOfLast { !it.checked }
        val after = if (prefs.sinkChecked) lastUnchecked else items.lastIndex
        items = ChecklistOps.insertAfter(items, after, ChecklistItem(k, "", false), prefs.sinkChecked)
        focusKey = k
    }

    fun convert() = structural {
        if (isChecklist) { body = (body + "\n" + ChecklistOps.toText(items)).trim(); items = emptyList(); isChecklist = false }
        else { items = ChecklistOps.fromText(body, -1000); body = ""; isChecklist = true; if (items.isEmpty()) addItemRaw() }
    }
    private fun addItemRaw() { val k = nextKey--; items = items + ChecklistItem(k, "", false); focusKey = k }

    fun undo() { recordNow(); history.undo()?.let { applySnap(it); canUndo = history.canUndo; canRedo = history.canRedo; scheduleSave() } }
    fun redo() { history.redo()?.let { applySnap(it); canUndo = history.canUndo; canRedo = history.canRedo; scheduleSave() } }

    fun updateColor(col: NoteColor) { color = col; scheduleSave() }
    fun togglePin() { pinned = !pinned; if (pinned) archived = false; scheduleSave() }
    fun toggleLabel(labelId: Long) { labelIds = if (labelId in labelIds) labelIds - labelId else labelIds + labelId; scheduleSave() }
    fun createLabel(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { val lid = repo.createLabel(name); labelIds = labelIds + lid; scheduleSave() }
    }

    fun setReminder(at: Long?) {
        reminderAt = at; reminderFired = false
        c.appScope.launch {
            persist(force = true)
            if (id > 0) { if (at != null) c.scheduler.schedule(id, at) else c.scheduler.cancel(id) }
        }
    }

    /** Archive or unarchive; returns the id to the callback once stored. */
    fun toggleArchive(done: (id: Long, nowArchived: Boolean) -> Unit) {
        val now = !archived
        archived = now; if (now) pinned = false
        saveJob?.cancel()
        c.appScope.launch {
            persist(force = true)
            withContext(Dispatchers.Main) { done(id, now) }
        }
    }

    fun trash(done: (id: Long) -> Unit) {
        saveJob?.cancel(); snapJob?.cancel()
        c.appScope.launch {
            persist(force = true)
            repo.trash(id); c.scheduler.cancel(id)
            withContext(Dispatchers.Main) { done(id) }
        }
    }

    fun restoreFromTrash(done: () -> Unit) {
        c.appScope.launch { repo.restore(id); withContext(Dispatchers.Main) { inTrash = false; done() } }
    }

    fun duplicate(done: () -> Unit) {
        c.appScope.launch { persist(force = true); repo.duplicate(id); withContext(Dispatchers.Main) { done() } }
    }

    fun plainText(): String = buildString {
        if (title.isNotBlank()) append(title).append('\n')
        if (isChecklist) items.filter { it.text.isNotBlank() }.forEach { append(if (it.checked) "- [x] " else "- [ ] ").append(it.text).append('\n') }
        else append(body)
    }.trim()

    fun wordCount(): Int = (listOf(title, body) + items.map { it.text }).sumOf { t -> t.split(Regex("\\s+")).count { it.isNotBlank() } }

    fun doneText(): String = if (isChecklist) "${items.count { it.checked && it.text.isNotBlank() }} of ${items.count { it.text.isNotBlank() }} done" else ""
}
