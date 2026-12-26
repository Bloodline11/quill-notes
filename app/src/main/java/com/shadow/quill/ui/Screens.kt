package com.shadow.quill.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadow.quill.R
import com.shadow.quill.container
import com.shadow.quill.data.Backup
import com.shadow.quill.domain.Label
import com.shadow.quill.domain.Note
import com.shadow.quill.domain.NoteColor
import com.shadow.quill.domain.SortOrder
import com.shadow.quill.domain.TrashRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SubScreen(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, actions: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    Column(modifier.fillMaxSize().background(QC.Bg)) {
        Row(Modifier.statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(R.drawable.ic_back, "Back", onBack, size = 24, modifier = Modifier.testTag("back"))
            Text(title, Modifier.weight(1f).padding(start = 4.dp), fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, letterSpacing = (-0.5).sp, color = QC.Ink)
            actions()
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

@Composable
fun NotesGrid(notes: List<Note>, now: Long, onClick: (Note) -> Unit, header: String? = null) {
    LazyVerticalStaggeredGrid(
        StaggeredGridCells.Fixed(2), Modifier.fillMaxSize().testTag("grid"),
        contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 40.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalItemSpacing = 12.dp,
    ) {
        items(notes, key = { it.id }) { n -> NoteCard(n, now, Modifier.fillMaxWidth().testTag("note_${n.id}"), onClick = { onClick(n) }) }
    }
}

@Composable
fun ArchiveScreen(onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val vm = containerViewModel { c, _ -> ListViewModel(c, false) }
    val notes by vm.notes.collectAsState()
    SubScreen("Archive", onBack) {
        val l = notes
        when {
            l == null -> {}
            l.isEmpty() -> EmptyState("Nothing archived", "Swipe a note sideways on the home screen to tuck it away here.")
            else -> NotesGrid(l, System.currentTimeMillis(), { onOpen(it.id) })
        }
    }
}

@Composable
fun TrashScreen(onBack: () -> Unit) {
    val vm = containerViewModel { c, _ -> ListViewModel(c, true) }
    val c = LocalContext.current.container
    val notes by vm.notes.collectAsState()
    val days = c.settings.flow.collectAsState().value.trashDays
    val scope = rememberCoroutineScope()
    val snack = LocalSnacker.current
    var selected by remember { mutableStateOf<Note?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }
    SubScreen("Trash", onBack, actions = {
        if (!notes.isNullOrEmpty()) TextButton({ confirmEmpty = true }, Modifier.heightIn(min = 48.dp).testTag("empty_trash")) { Text("Empty trash", color = QC.Accent, fontWeight = FontWeight.SemiBold) }
    }) {
        val l = notes
        Column(Modifier.fillMaxSize()) {
            Text("Notes in the trash are deleted for good after $days days.", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = QC.Secondary, fontSize = 14.sp)
            when {
                l == null -> {}
                l.isEmpty() -> EmptyState("Trash is empty", "Deleted notes wait here before they are gone for good.")
                else -> NotesGrid(l, System.currentTimeMillis(), { selected = it })
            }
        }
    }
    selected?.let { n ->
        QDialog(n.title.ifBlank { "Note" }, { selected = null }) {
            Text(TrashRules.daysLeft(n.trashedAt ?: 0, System.currentTimeMillis(), days).toString() + " days left before it is deleted.", color = QC.Secondary, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
            DialogRow("Restore", color = QC.Accent, modifier = Modifier.testTag("restore"), onClick = {
                selected = null
                scope.launch { c.repo.restore(n.id); n.reminderAt?.let { if (it > System.currentTimeMillis()) c.scheduler.schedule(n.id, it) }; snack.show("Note restored") }
            })
            DialogRow("Delete forever", color = QC.Danger, modifier = Modifier.testTag("delete_forever"), onClick = { selected = null; scope.launch { c.repo.deleteForever(n.id) } })
        }
    }
    if (confirmEmpty) QDialog("Empty trash?", { confirmEmpty = false }, confirm = {
        TextButton({ confirmEmpty = false; scope.launch { c.repo.emptyTrash() } }, Modifier.heightIn(min = 48.dp).testTag("confirm_empty")) { Text("Delete all", color = QC.Danger, fontWeight = FontWeight.SemiBold) }
    }) { Text("Every note in the trash will be deleted for good.", color = QC.Secondary) }
}

@Composable
fun LabelsScreen(onBack: () -> Unit) {
    val vm = containerViewModel { c, _ -> LabelsViewModel(c) }
    val labels by vm.labels.collectAsState()
    var name by remember { mutableStateOf("") }
    var rename by remember { mutableStateOf<Label?>(null) }
    var delete by remember { mutableStateOf<Label?>(null) }
    SubScreen("Labels", onBack) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
            item {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).background(Color.White, RoundedCornerShape(26.dp)).border(1.dp, QC.Border, RoundedCornerShape(26.dp)).padding(start = 18.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(name, { name = it }, Modifier.weight(1f).testTag("label_name"), singleLine = true, textStyle = TextStyle(fontFamily = Inter, fontSize = 16.sp, color = QC.Ink), cursorBrush = SolidColor(QC.Accent),
                        decorationBox = { inner -> Box { if (name.isEmpty()) Text("Create a label", color = QC.Secondary, fontSize = 16.sp); inner() } })
                    TextButton({ vm.create(name); name = "" }, Modifier.heightIn(min = 48.dp).testTag("label_add")) { Text("Add", color = QC.Accent, fontWeight = FontWeight.SemiBold) }
                }
            }
            if (labels.isEmpty()) item { EmptyState("No labels yet", "Labels group your notes. Create one above, then add it to notes.") }
            items(labels, key = { it.id }) { l ->
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    QIcon(R.drawable.ic_tag, null, QC.Secondary, 20)
                    Text(l.name, Modifier.weight(1f).padding(horizontal = 12.dp), fontSize = 16.sp)
                    IconBtn(R.drawable.ic_edit, "Rename ${l.name}", { rename = l }, tint = QC.Body)
                    IconBtn(R.drawable.ic_trash, "Delete ${l.name}", { delete = l }, tint = QC.Body)
                }
            }
        }
    }
    rename?.let { l ->
        var v by remember(l.id) { mutableStateOf(l.name) }
        QDialog("Rename label", { rename = null }, confirm = { TextButton({ vm.rename(l.id, v); rename = null }, Modifier.heightIn(min = 48.dp).testTag("rename_ok")) { Text("Save", color = QC.Accent, fontWeight = FontWeight.SemiBold) } }) {
            BasicTextField(v, { v = it }, Modifier.fillMaxWidth().heightIn(min = 48.dp).background(QC.Neutral, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp, vertical = 13.dp).testTag("rename_field"), singleLine = true,
                textStyle = TextStyle(fontFamily = Inter, fontSize = 16.sp, color = QC.Ink), cursorBrush = SolidColor(QC.Accent))
        }
    }
    delete?.let { l ->
        QDialog("Delete label?", { delete = null }, confirm = { TextButton({ vm.delete(l.id); delete = null }, Modifier.heightIn(min = 48.dp).testTag("delete_ok")) { Text("Delete", color = QC.Danger, fontWeight = FontWeight.SemiBold) } }) {
            Text("\"${l.name}\" is removed from every note. The notes stay.", color = QC.Secondary)
        }
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String? = null, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = QC.Secondary, modifier = Modifier.padding(top = 2.dp))
        }
        trailing()
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Caption(title, Modifier.padding(top = 24.dp, bottom = 8.dp, start = 4.dp))
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).border(1.dp, QC.Border, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 4.dp)) { content() }
}

@Composable
fun SettingsContent(prefs: com.shadow.quill.data.Prefs, onPrefs: ((com.shadow.quill.data.Prefs) -> com.shadow.quill.data.Prefs) -> Unit, onExport: () -> Unit, onImport: () -> Unit, version: String) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 32.dp)) {
        Group("NEW NOTES") {
            SettingRow("Default colour", "Used for every new note") {}
            Row(Modifier.padding(bottom = 10.dp)) {
                NoteColor.entries.sortedBy { listOf(NoteColor.WHITE, NoteColor.SLATE, NoteColor.SAGE, NoteColor.SKY, NoteColor.BLUSH).indexOf(it) }.forEach { c ->
                    val sel = c == prefs.defaultColor
                    Box(Modifier.size(44.dp).clickable { onPrefs { it.copy(defaultColor = c) } }.androidxSemantics(c.label + if (sel) ", selected" else "").testTag("default_${c.name}"), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(36.dp).background(c.tint(), androidx.compose.foundation.shape.CircleShape).border(if (sel) 2.5.dp else 1.5.dp, if (sel) QC.Accent else Color(0xFFBCC6D1), androidx.compose.foundation.shape.CircleShape))
                    }
                }
            }
        }
        Group("CHECKLISTS") {
            SettingRow("Move ticked items to the bottom", "Ticked items drop below the rest", Modifier.clickable { onPrefs { it.copy(sinkChecked = !it.sinkChecked) } }.testTag("sink_row")) {
                androidx.compose.material3.Switch(
                    prefs.sinkChecked, { onPrefs { p -> p.copy(sinkChecked = it) } },
                    colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = QC.Accent, checkedThumbColor = Color.White, uncheckedTrackColor = QC.Neutral, uncheckedBorderColor = QC.ChipBorder, uncheckedThumbColor = QC.Secondary),
                    modifier = Modifier.testTag("sink_switch"),
                )
            }
        }
        Group("HOME") {
            SettingRow("Sort notes by") {}
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SortOrder.entries.forEach { s ->
                    val sel = prefs.sort == s
                    QChip(s.label, bg = if (sel) QC.Ink else Color.Transparent, border = if (sel) null else QC.ChipBorder, color = if (sel) Color.White else QC.Body, onClick = { onPrefs { it.copy(sort = s) } }, modifier = Modifier.testTag("sort_${s.name}"))
                }
            }
        }
        Group("TRASH") {
            SettingRow("Delete trashed notes after") {}
            Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 14, 30).forEach { d ->
                    val sel = prefs.trashDays == d
                    QChip("$d days", bg = if (sel) QC.Ink else Color.Transparent, border = if (sel) null else QC.ChipBorder, color = if (sel) Color.White else QC.Body, onClick = { onPrefs { it.copy(trashDays = d) } }, modifier = Modifier.testTag("trash_$d"))
                }
            }
        }
        Group("BACKUP") {
            SettingRow("Export all notes", "Saves one JSON file wherever you choose", Modifier.clickable(onClick = onExport).testTag("export_row")) { QIcon(R.drawable.ic_download, null, QC.Body) }
            SettingRow("Import from a backup", "Adds notes from a file. Nothing you have is changed or deleted", Modifier.clickable(onClick = onImport).testTag("import_row")) { QIcon(R.drawable.ic_upload, null, QC.Body) }
        }
        Group("ABOUT") {
            SettingRow("Quill Notes", "Version $version") {}
            SettingRow("Private by design", "No account, no internet access. Your notes stay on this phone, and in your Android backup if that is on.") {}
        }
    }
}

private fun Modifier.androidxSemantics(desc: String): Modifier = this.then(Modifier.semantics { contentDescription = desc })

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val c = ctx.container
    val prefs by c.settings.flow.collectAsState()
    val snack = LocalSnacker.current
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val msg = runCatching {
                withContext(Dispatchers.IO) { val t = Backup.export(c.repo); ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(t.toByteArray()) } }
                "Backup saved"
            }.getOrElse { "Could not save the backup" }
            snack.show(msg)
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val msg = runCatching {
                val text = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }
                val r = Backup.import(c.repo, text)
                r.reminderNoteIds.forEach { id -> c.repo.get(id)?.reminderAt?.let { at -> if (at > System.currentTimeMillis()) c.scheduler.schedule(id, at) } }
                "Imported ${r.added} notes, skipped ${r.skipped} you already have"
            }.getOrElse { it.message ?: "Could not read that file" }
            snack.show(msg)
        }
    }
    SubScreen("Settings", onBack) {
        SettingsContent(prefs, { f -> c.settings.update(f) }, { exportLauncher.launch("quill-backup.json") }, { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0")
    }
}
