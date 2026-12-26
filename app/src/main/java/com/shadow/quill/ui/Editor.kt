package com.shadow.quill.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shadow.quill.R
import com.shadow.quill.container
import com.shadow.quill.domain.ChecklistItem
import com.shadow.quill.domain.NoteColor
import com.shadow.quill.domain.ReminderMath

data class EditorUi(
    val title: String = "", val body: String = "", val items: List<ChecklistItem> = emptyList(), val isChecklist: Boolean = false,
    val color: NoteColor = NoteColor.WHITE, val pinned: Boolean = false, val archived: Boolean = false,
    val labels: List<String> = emptyList(), val reminderText: String? = null, val subtitle: String = "",
    val canUndo: Boolean = false, val canRedo: Boolean = false, val focusKey: Long? = null, val focusBody: Boolean = false, val words: Int = 0,
)

class EditorCallbacks(
    val onBack: () -> Unit = {}, val onTitle: (String) -> Unit = {}, val onBody: (String) -> Unit = {}, val onItemText: (Int, String) -> Unit = { _, _ -> },
    val onToggle: (Int) -> Unit = {}, val onDelete: (Int) -> Unit = {}, val onMove: (Int, Int) -> Unit = { _, _ -> }, val onAddItem: () -> Unit = {},
    val onUndo: () -> Unit = {}, val onRedo: () -> Unit = {}, val onPin: () -> Unit = {}, val onReminder: () -> Unit = {}, val onArchive: () -> Unit = {},
    val onColor: (NoteColor) -> Unit = {}, val onLabels: () -> Unit = {}, val onShare: () -> Unit = {}, val onCopy: () -> Unit = {},
    val onDuplicate: () -> Unit = {}, val onConvert: () -> Unit = {}, val onTrash: () -> Unit = {}, val onFocusConsumed: () -> Unit = {},
)

private val titleStyle = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp, color = QC.Ink)

@Composable
fun EditorContent(ui: EditorUi, cb: EditorCallbacks, modifier: Modifier = Modifier) {
    val motion = LocalMotion.current
    val bg by animateColorAsState(ui.color.tint(), tween(if (motion) 250 else 0), label = "editorBg")
    Column(modifier.fillMaxSize().background(bg).imePadding()) {
        Row(Modifier.statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(R.drawable.ic_back, "Back", cb.onBack, size = 24, modifier = Modifier.testTag("back"))
            Box(Modifier.weight(1f))
            IconBtn(R.drawable.ic_undo, "Undo", cb.onUndo, enabled = ui.canUndo, modifier = Modifier.testTag("undo"))
            IconBtn(R.drawable.ic_redo, "Redo", cb.onRedo, enabled = ui.canRedo, modifier = Modifier.testTag("redo"))
            IconBtn(if (ui.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin, if (ui.pinned) "Unpin" else "Pin", cb.onPin, tint = if (ui.pinned) QC.Accent else QC.Ink, modifier = Modifier.testTag("pin"))
            IconBtn(R.drawable.ic_bell, "Reminder", cb.onReminder, tint = if (ui.reminderText != null) QC.Accent else QC.Ink, modifier = Modifier.testTag("reminder"))
            IconBtn(if (ui.archived) R.drawable.ic_unarchive else R.drawable.ic_archive, if (ui.archived) "Unarchive" else "Archive", cb.onArchive, modifier = Modifier.testTag("archive"))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (ui.isChecklist) ChecklistBody(ui, cb) else TextBody(ui, cb)
        }
        ColourBar(ui, cb)
    }
}

@Composable
private fun Header(ui: EditorUi, cb: EditorCallbacks, modifier: Modifier = Modifier) {
    Column(modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
        BasicTextField(
            ui.title, cb.onTitle, Modifier.fillMaxWidth().testTag("title"), textStyle = titleStyle, cursorBrush = SolidColor(QC.Accent),
            decorationBox = { inner -> Box { if (ui.title.isEmpty()) Text("Title", style = titleStyle, color = QC.Secondary); inner() } },
        )
        Text(ui.subtitle, Modifier.padding(top = 6.dp), fontSize = 13.sp, color = QC.Secondary)
    }
}

@Composable
private fun Chips(ui: EditorUi, cb: EditorCallbacks, modifier: Modifier = Modifier) {
    if (ui.labels.isEmpty() && ui.reminderText == null) return
    androidx.compose.foundation.layout.FlowRow(modifier.padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ui.labels.forEach { QChip(it, icon = R.drawable.ic_tag, bg = Color.White.copy(alpha = 0.75f), border = null, onClick = cb.onLabels) }
        ui.reminderText?.let { QChip(it, icon = R.drawable.ic_bell, bg = Color.White.copy(alpha = 0.75f), border = null, onClick = cb.onReminder, modifier = Modifier.testTag("reminder_chip")) }
    }
}

@Composable
private fun TextBody(ui: EditorUi, cb: EditorCallbacks) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(ui.focusBody) { if (ui.focusBody) { runCatching { focus.requestFocus() }; cb.onFocusConsumed() } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        Header(ui, cb)
        BasicTextField(
            ui.body, cb.onBody, Modifier.fillMaxWidth().heightIn(min = 220.dp).padding(start = 14.dp, end = 14.dp, top = 18.dp).focusRequester(focus).testTag("body"),
            textStyle = TextStyle(fontFamily = Inter, fontSize = 17.sp, lineHeight = 26.sp, color = QC.Ink), cursorBrush = SolidColor(QC.Accent),
            decorationBox = { inner -> Box { if (ui.body.isEmpty()) Text("Note", fontSize = 17.sp, lineHeight = 26.sp, color = QC.Secondary); inner() } },
        )
        Chips(ui, cb)
    }
}

@Composable
private fun ChecklistBody(ui: EditorUi, cb: EditorCallbacks) {
    var focusedKey by remember { mutableStateOf<Long?>(null) }
    val state = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize().testTag("checklist"), state, contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 24.dp)) {
        item(key = "header") { Header(ui, cb) }
        item(key = "gap") { Box(Modifier.size(22.dp)) }
        itemsIndexed(ui.items, key = { _, it -> it.key }) { index, item ->
            ItemRow(index, item, ui, focusedKey == item.key, ui.focusKey == item.key, cb, { focusedKey = it }, Modifier)
        }
        item(key = "add") {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = cb.onAddItem).padding(start = 4.dp, end = 14.dp).testTag("add_item"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { QIcon(R.drawable.ic_plus, null, QC.Secondary, 20) }
                Text("Add item", fontSize = 17.sp, color = QC.Secondary)
            }
        }
        item(key = "chips") { Chips(ui, cb, Modifier.padding(top = 4.dp)) }
    }
}

@Composable
private fun ItemRow(
    index: Int, item: ChecklistItem, ui: EditorUi, focused: Boolean, requestFocus: Boolean, cb: EditorCallbacks,
    setFocused: (Long?) -> Unit, modifier: Modifier,
) {
    val motion = LocalMotion.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(requestFocus) { if (requestFocus) { runCatching { focus.requestFocus() }; cb.onFocusConsumed() } }
    val color by animateColorAsState(if (item.checked) QC.Struck else QC.Ink, tween(if (motion) 220 else 0), label = "struck")
    val divider = QC.Ink.copy(alpha = 0.1f)
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).drawBehind {
            drawLine(divider, Offset(4.dp.toPx(), size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        }.padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        QCheck(item.checked, Color(0xFF738093), 24, { cb.onToggle(index) }, Modifier.testTag("check_$index"), desc = "Tick item ${index + 1}")
        BasicTextField(
            item.text, { cb.onItemText(index, it) },
            Modifier.weight(1f).padding(vertical = 12.dp).focusRequester(focus).onFocusChanged { if (it.isFocused) setFocused(item.key) else if (focused) setFocused(null) }.testTag("item_$index"),
            textStyle = TextStyle(fontFamily = Inter, fontSize = 17.sp, lineHeight = 24.sp, color = color, textDecoration = if (item.checked) TextDecoration.LineThrough else null),
            cursorBrush = SolidColor(QC.Accent),
        )
        if (focused) {
            IconBtn(R.drawable.ic_arrow_up, "Move up", { cb.onMove(index, -1) }, enabled = index > 0, size = 18, modifier = Modifier.testTag("up_$index"))
            IconBtn(R.drawable.ic_arrow_down, "Move down", { cb.onMove(index, 1) }, enabled = index < ui.items.lastIndex, size = 18, modifier = Modifier.testTag("down_$index"))
            IconBtn(R.drawable.ic_close, "Delete item", { cb.onDelete(index) }, size = 18, modifier = Modifier.testTag("del_$index"))
        }
    }
}

@Composable
private fun ColourBar(ui: EditorUi, cb: EditorCallbacks) {
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().background(ui.color.barTint()).drawBehind { drawLine(QC.Ink.copy(alpha = 0.08f), Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
    ) {
        Caption("COLOUR", Modifier.padding(start = 4.dp, bottom = 6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row {
                NoteColor.entries.sortedBy { listOf(NoteColor.WHITE, NoteColor.SLATE, NoteColor.SAGE, NoteColor.SKY, NoteColor.BLUSH).indexOf(it) }.forEach { c ->
                    val sel = c == ui.color
                    Box(
                        Modifier.size(44.dp).clickable(role = Role.RadioButton) { cb.onColor(c) }.semantics { contentDescription = c.label + if (sel) ", selected" else "" }.testTag("color_${c.name}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(36.dp).background(c.tint(), CircleShape).border(if (sel) 2.5.dp else 1.5.dp, if (sel) QC.Accent else Color(0xFFBCC6D1), CircleShape))
                    }
                }
            }
            Box {
                IconBtn(R.drawable.ic_more, "More options", { menu = true }, modifier = Modifier.testTag("editor_more"))
                DropdownMenu(menu, { menu = false }, containerColor = Color.White) {
                    @Composable fun item(t: String, tag: String, onClick: () -> Unit) =
                        DropdownMenuItem(text = { Text(t, fontSize = 16.sp) }, onClick = { menu = false; onClick() }, modifier = Modifier.heightIn(min = 48.dp).testTag(tag))
                    item("Labels", "menu_labels", cb.onLabels)
                    item("Share", "menu_share", cb.onShare)
                    item("Copy to clipboard", "menu_copy", cb.onCopy)
                    item("Make a copy", "menu_duplicate", cb.onDuplicate)
                    item(if (ui.isChecklist) "Show as text" else "Show as checklist", "menu_convert", cb.onConvert)
                    DropdownMenuItem(text = { Text("${ui.words} words", fontSize = 14.sp, color = QC.Secondary) }, onClick = {}, enabled = false, modifier = Modifier.heightIn(min = 48.dp).testTag("menu_words"))
                    item("Delete", "menu_delete", cb.onTrash)
                }
            }
        }
    }
}

@Composable
fun EditorScreen(onBack: () -> Unit) {
    val vm = containerViewModel<EditorViewModel> { c, h -> EditorViewModel(c, h) }
    val ctx = LocalContext.current
    val c = ctx.container
    val snack = LocalSnacker.current
    var showLabels by remember { mutableStateOf(false) }
    var showReminder by remember { mutableStateOf(false) }
    val labelFlow = remember { c.repo.observeLabels() }
    val labels by labelFlow.collectAsStateOrEmpty()
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.flushNow() }
    fun leave() { vm.onLeave(); onBack() }
    BackHandler { leave() }
    if (!vm.loaded) { Box(Modifier.fillMaxSize().background(QC.Bg)); return }

    val now = System.currentTimeMillis()
    val ui = EditorUi(
        vm.title, vm.body, vm.items, vm.isChecklist, vm.color, vm.pinned, vm.archived,
        labels.filter { it.id in vm.labelIds }.map { it.name }, vm.reminderAt?.let { ReminderMath.chipText(it, now) },
        ReminderMath.relativeEdited(vm.updatedAt, now) + (if (vm.isChecklist) " · " + vm.doneText() else ""),
        vm.canUndo, vm.canRedo, vm.focusKey, vm.focusBody, vm.wordCount(),
    )
    val cb = EditorCallbacks(
        onBack = ::leave, onTitle = vm::updateTitle, onBody = vm::updateBody, onItemText = vm::setItemText, onToggle = vm::toggleItem,
        onDelete = vm::deleteItem, onMove = vm::moveItem, onAddItem = vm::addItem, onUndo = vm::undo, onRedo = vm::redo,
        onPin = vm::togglePin, onReminder = { showReminder = true },
        onArchive = {
            vm.toggleArchive { id, nowArchived ->
                onBack()
                snack.show(if (nowArchived) "Note archived" else "Note unarchived", "Undo") { c.appScope.launchArchive(c, id, !nowArchived) }
            }
        },
        onColor = vm::updateColor, onLabels = { showLabels = true },
        onShare = {
            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, vm.plainText()).putExtra(Intent.EXTRA_SUBJECT, vm.title), "Share note"))
        },
        onCopy = {
            ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Quill note", vm.plainText()))
            snack.show("Copied to clipboard")
        },
        onDuplicate = { vm.duplicate { snack.show("Copy made") } },
        onConvert = vm::convert,
        onTrash = {
            vm.trash { id ->
                onBack()
                snack.show("Note moved to trash", "Undo") { c.appScope.launchRestore(c, id) }
            }
        },
        onFocusConsumed = { vm.focusKey = null; vm.focusBody = false },
    )
    EditorContent(ui, cb)
    if (showLabels) LabelPickerDialog(labels, vm.labelIds, vm::toggleLabel, vm::createLabel) { showLabels = false }
    if (showReminder) ReminderDialog(vm.reminderAt, now, onPick = { at ->
        showReminder = false
        vm.setReminder(at)
        if (at != null && Build.VERSION.SDK_INT >= 33 && !c.scheduler.canNotify() && !c.settings.value.askedNotifications) {
            c.settings.update { it.copy(askedNotifications = true) }
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }, onDismiss = { showReminder = false })
}
