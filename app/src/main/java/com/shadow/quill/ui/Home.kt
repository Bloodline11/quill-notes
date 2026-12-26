package com.shadow.quill.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadow.quill.R
import com.shadow.quill.container
import com.shadow.quill.domain.Label
import com.shadow.quill.domain.Note
import com.shadow.quill.domain.ReminderMath
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object FirstLoad { var played = false }

@Composable
fun Modifier.staggerIn(index: Int): Modifier {
    val motion = LocalMotion.current
    val play = remember { motion && !FirstLoad.played && index < 10 }
    val a = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(Unit) { if (play) { delay(index * 35L); a.animateTo(1f, tween(280)) } }
    return graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 14.dp.toPx() }
}

data class CaptureUi(val text: String, val labelNames: List<String>, val reminderText: String?)

class HomeActions(
    val onQuery: (String) -> Unit = {}, val onLabel: (Long?) -> Unit = {}, val onToggleGrid: () -> Unit = {},
    val onOpen: (Note) -> Unit = {}, val onTakeNote: () -> Unit = {}, val onNewChecklist: () -> Unit = {}, val onNewNote: () -> Unit = {},
    val onMenu: (String) -> Unit = {}, val onArchive: (Note) -> Unit = {}, val onPin: (Note) -> Unit = {}, val onTrash: (Note) -> Unit = {},
    val onCaptureText: (String) -> Unit = {}, val onCaptureSave: () -> Unit = {}, val onCaptureDismiss: () -> Unit = {},
    val onCaptureChecklist: () -> Unit = {}, val onCaptureLabel: () -> Unit = {}, val onCaptureReminder: () -> Unit = {},
)

@Composable
fun HomeContent(ui: HomeUi, now: Long, capture: CaptureUi?, a: HomeActions, modifier: Modifier = Modifier) {
    val motion = LocalMotion.current
    Box(modifier.fillMaxSize().background(QC.Bg)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 24.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Notes", Modifier.weight(1f), fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, letterSpacing = (-0.68).sp, color = QC.Ink)
                IconBtn(if (ui.grid) R.drawable.ic_list_view else R.drawable.ic_grid_view, if (ui.grid) "Switch to list view" else "Switch to grid view", a.onToggleGrid, bg = Color.White, border = QC.Border, size = 20, modifier = Modifier.testTag("toggle_view"))
                Box {
                    var open by remember { mutableStateOf(false) }
                    IconBtn(R.drawable.ic_more, "More", { open = true }, bg = Color.White, border = QC.Border, size = 20, modifier = Modifier.testTag("more_menu"))
                    DropdownMenu(open, { open = false }, containerColor = Color.White) {
                        listOf("Archive" to "archive", "Trash" to "trash", "Labels" to "labels", "Settings" to "settings").forEach { (t, r) ->
                            DropdownMenuItem(text = { Text(t, fontSize = 16.sp) }, onClick = { open = false; a.onMenu(r) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                }
            }
            SearchBar(ui.query, a.onQuery, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp))
            LazyRow(Modifier.padding(top = 14.dp), contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    val sel = ui.selectedLabel == null
                    QChip("All", bg = if (sel) QC.Ink else Color.Transparent, border = if (sel) null else QC.ChipBorder, color = if (sel) Color.White else QC.Body, onClick = { a.onLabel(null) }, modifier = Modifier.testTag("chip_all"))
                }
                items(ui.labels, key = { it.id }) { l ->
                    val sel = ui.selectedLabel == l.id
                    QChip(l.name, bg = if (sel) QC.Ink else Color.Transparent, border = if (sel) null else QC.ChipBorder, color = if (sel) Color.White else QC.Body, onClick = { a.onLabel(if (sel) null else l.id) }, modifier = Modifier.testTag("chip_${l.name}"))
                }
            }
            val empty = ui.pinned.isEmpty() && ui.others.isEmpty()
            if (empty && ui.loaded) {
                when {
                    ui.query.isNotBlank() -> EmptyState("No matches", "Nothing found for \"${ui.query}\". Try another word or a label name.")
                    ui.selectedLabel != null -> EmptyState("Nothing under this label", "Add this label to a note and it will show up here.")
                    else -> EmptyState("Nothing here yet", "Your notes will live here. Tap Take a note below to write the first one.", Modifier.testTag("empty_state"))
                }
            } else {
                LazyVerticalStaggeredGrid(
                    StaggeredGridCells.Fixed(if (ui.grid) 2 else 1), Modifier.fillMaxSize().testTag("grid"),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 170.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalItemSpacing = 12.dp,
                ) {
                    if (ui.pinned.isNotEmpty()) item(span = StaggeredGridItemSpan.FullLine, key = "h_pinned") {
                        Caption("PINNED", Modifier.padding(top = 16.dp, bottom = 0.dp).testTag("pinned_header"))
                    }
                    items(ui.pinned, key = { it.id }) { n -> CardItem(n, now, ui.pinned.indexOf(n), a, Modifier.animateItem()) }
                    if (ui.pinned.isNotEmpty() && ui.others.isNotEmpty()) item(span = StaggeredGridItemSpan.FullLine, key = "h_others") {
                        Caption("OTHERS", Modifier.padding(top = 8.dp))
                    }
                    items(ui.others, key = { it.id }) { n -> CardItem(n, now, ui.pinned.size + ui.others.indexOf(n), a, Modifier.animateItem()) }
                }
            }
        }

        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(150.dp)
                .background(Brush.verticalGradient(0f to QC.Bg.copy(alpha = 0f), 0.55f to QC.Bg, 1f to QC.Bg)),
        )
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.weight(1f).heightIn(min = 56.dp)
                    .shadow(8.dp, RoundedCornerShape(28.dp), ambientColor = QC.Ink.copy(alpha = 0.08f), spotColor = QC.Ink.copy(alpha = 0.12f))
                    .clip(RoundedCornerShape(28.dp)).background(Color.White).border(1.dp, QC.Border, RoundedCornerShape(28.dp))
                    .padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).heightIn(min = 56.dp).clickable(role = Role.Button, onClick = a.onTakeNote).testTag("take_note"), contentAlignment = Alignment.CenterStart) {
                    Text("Take a note", color = QC.Secondary, fontSize = 15.sp)
                }
                IconBtn(R.drawable.ic_checklist, "New checklist", a.onNewChecklist, tint = QC.Body, modifier = Modifier.testTag("new_checklist"))
            }
            Box(
                Modifier.size(56.dp).shadow(10.dp, CircleShape, ambientColor = QC.Accent.copy(alpha = 0.3f), spotColor = QC.Accent.copy(alpha = 0.4f))
                    .clip(CircleShape).background(QC.Accent).clickable(role = Role.Button, onClick = a.onNewNote)
                    .semantics { contentDescription = "New note" }.testTag("fab"),
                contentAlignment = Alignment.Center,
            ) { QIcon(R.drawable.ic_plus, null, Color.White, 26) }
        }

        CaptureOverlay(capture, a)
    }
}

@Composable
fun CardItem(n: Note, now: Long, index: Int, a: HomeActions, modifier: Modifier) {
    var menu by remember { mutableStateOf(false) }
    val dismiss = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        if (v != SwipeToDismissBoxValue.Settled) { a.onArchive(n); true } else false
    })
    Box(modifier.staggerIn(index)) {
        SwipeToDismissBox(
            dismiss,
            backgroundContent = {
                val start = dismiss.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(QC.Neutral).padding(horizontal = 20.dp),
                    contentAlignment = if (start) Alignment.CenterStart else Alignment.CenterEnd,
                ) { QIcon(R.drawable.ic_archive, "Archive", QC.Body) }
            },
        ) {
            NoteCard(n, now, Modifier.fillMaxWidth().testTag("note_${n.id}"), onClick = { a.onOpen(n) }, onLongClick = { menu = true })
        }
        DropdownMenu(menu, { menu = false }, containerColor = Color.White) {
            DropdownMenuItem(text = { Text(if (n.pinned) "Unpin" else "Pin") }, onClick = { menu = false; a.onPin(n) }, modifier = Modifier.heightIn(min = 48.dp))
            DropdownMenuItem(text = { Text("Archive") }, onClick = { menu = false; a.onArchive(n) }, modifier = Modifier.heightIn(min = 48.dp))
            DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; a.onTrash(n) }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}

@Composable
fun SearchBar(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(Color.White).border(1.dp, QC.Border, RoundedCornerShape(24.dp)).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QIcon(R.drawable.ic_search, null, QC.Secondary, 20)
        BasicTextField(
            query, onQuery, Modifier.weight(1f).padding(vertical = 12.dp).testTag("search"), singleLine = true,
            textStyle = TextStyle(fontFamily = Inter, fontSize = 15.sp, color = QC.Ink), cursorBrush = SolidColor(QC.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorationBox = { inner -> Box { if (query.isEmpty()) Text("Search notes, labels, checklists", color = QC.Secondary, fontSize = 15.sp); inner() } },
        )
        if (query.isNotEmpty()) IconBtn(R.drawable.ic_close, "Clear search", { onQuery("") }, tint = QC.Secondary, size = 18)
    }
}

@Composable
fun CaptureOverlay(capture: CaptureUi?, a: HomeActions) {
    val motion = LocalMotion.current
    AnimatedVisibility(capture != null, enter = fadeIn(tween(if (motion) 180 else 0)), exit = fadeOut(tween(if (motion) 120 else 0))) {
        Box(Modifier.fillMaxSize().background(QC.Ink.copy(alpha = 0.38f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = a.onCaptureDismiss))
    }
    AnimatedVisibility(
        capture != null,
        enter = slideInVertically(spring<androidx.compose.ui.unit.IntOffset>(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow).orSnap(motion)) { it },
        exit = slideOutVertically(tween(if (motion) 160 else 0)) { it },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            if (capture != null) CaptureSheet(capture, a)
        }
    }
}

@Composable
fun CaptureSheet(c: CaptureUi, a: HomeActions) {
    val focus = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus(); kb?.show() }
    Column(
        Modifier.fillMaxWidth().imePadding().shadow(24.dp, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), ambientColor = QC.Ink.copy(alpha = 0.18f), spotColor = QC.Ink.copy(alpha = 0.18f))
            .background(Color.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp).testTag("capture_sheet"),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 18.dp).size(40.dp, 4.dp).background(QC.ChipBorder, RoundedCornerShape(2.dp)))
        Caption("NEW NOTE")
        BasicTextField(
            c.text, a.onCaptureText, Modifier.fillMaxWidth().heightIn(min = 120.dp).padding(top = 12.dp).focusRequester(focus).testTag("capture_field"),
            textStyle = TextStyle(fontFamily = Inter, fontSize = 20.sp, lineHeight = 27.sp, color = QC.Ink), cursorBrush = SolidColor(QC.Accent),
            decorationBox = { inner -> Box { if (c.text.isEmpty()) Text("Write something", color = QC.Secondary, fontSize = 20.sp, lineHeight = 27.sp); inner() } },
        )
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QChip(if (c.labelNames.isEmpty()) "Add label" else c.labelNames.joinToString(", "), icon = R.drawable.ic_tag, onClick = a.onCaptureLabel, modifier = Modifier.testTag("capture_label"),
                bg = if (c.labelNames.isEmpty()) Color.Transparent else QC.Neutral)
            QChip(c.reminderText ?: "Add reminder", icon = R.drawable.ic_bell, onClick = a.onCaptureReminder, modifier = Modifier.testTag("capture_reminder"),
                bg = if (c.reminderText != null) QC.AccentSoft else Color.Transparent, border = if (c.reminderText != null) QC.AccentSoftBorder else QC.ChipBorder,
                color = if (c.reminderText != null) QC.AccentDeep else QC.Body)
        }
        Row(Modifier.fillMaxWidth().padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconBtn(R.drawable.ic_checklist, "Make it a checklist", a.onCaptureChecklist, tint = QC.Body, bg = QC.Neutral, modifier = Modifier.testTag("capture_checklist"))
            Box(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(QC.Accent).clickable(role = Role.Button, onClick = a.onCaptureSave).padding(horizontal = 28.dp).testTag("capture_save"),
                contentAlignment = Alignment.Center,
            ) { Text("Save", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
fun HomeScreen(onOpenNote: (Long) -> Unit, onNewEditor: (String) -> Unit, onMenu: (String) -> Unit) {
    val vm = containerViewModel { c, _ -> HomeViewModel(c) }
    val ctx = LocalContext.current
    val c = ctx.container
    val ui by vm.ui.collectAsState()
    val snack = LocalSnacker.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var captureOpen by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    var capLabels by rememberSaveable { mutableStateOf(ArrayList<Long>()) }
    var capReminder by rememberSaveable { mutableStateOf<Long?>(null) }
    var showLabels by remember { mutableStateOf(false) }
    var showReminder by remember { mutableStateOf(false) }
    val labels = remember { mutableStateOf<List<Label>>(emptyList()) }
    val ui2 = ui
    LaunchedEffect(ui2.labels) { labels.value = ui2.labels }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val now = System.currentTimeMillis()

    LaunchedEffect(ui.loaded) { if (ui.loaded) { delay(900); FirstLoad.played = true } }

    fun resetCapture() { captureOpen = false; text = ""; capLabels = ArrayList(); capReminder = null }
    fun saveCapture(asChecklist: Boolean) {
        val t = text; val l = capLabels.toSet(); val r = capReminder
        resetCapture()
        if (t.isBlank() && !asChecklist) return
        scope.launch {
            val id = c.repo.createQuick(if (asChecklist) "" else "", t, asChecklist, c.settings.value.defaultColor, l, r)
            if (r != null) c.scheduler.schedule(id, r)
            if (asChecklist) onOpenNote(id) else snack.show("Note saved")
        }
    }
    BackHandler(captureOpen) { saveCapture(false) }

    val actions = HomeActions(
        onQuery = vm::setQuery, onLabel = vm::selectLabel, onToggleGrid = vm::toggleGrid,
        onOpen = { onOpenNote(it.id) }, onTakeNote = { captureOpen = true }, onNewChecklist = { onNewEditor("checklist") }, onNewNote = { onNewEditor("note") },
        onMenu = onMenu,
        onArchive = { n -> scope.launch { c.repo.setArchived(n.id, true); snack.show("Note archived", "Undo") { scope.launch { c.repo.setArchived(n.id, false); if (n.pinned) c.repo.setPinned(n.id, true) } } } },
        onPin = { n -> scope.launch { c.repo.setPinned(n.id, !n.pinned) } },
        onTrash = { n -> scope.launch { c.repo.trash(n.id); c.scheduler.cancel(n.id); snack.show("Note moved to trash", "Undo") { scope.launch { c.repo.restore(n.id); if (n.reminderAt != null && n.reminderAt > System.currentTimeMillis()) c.scheduler.schedule(n.id, n.reminderAt) } } } },
        onCaptureText = { text = it }, onCaptureSave = { saveCapture(false) }, onCaptureDismiss = { saveCapture(false) },
        onCaptureChecklist = { saveCapture(true) },
        onCaptureLabel = { showLabels = true }, onCaptureReminder = { showReminder = true },
    )
    val capture = if (captureOpen) CaptureUi(text, labels.value.filter { it.id in capLabels }.map { it.name }, capReminder?.let { ReminderMath.chipText(it, now) }) else null
    HomeContent(ui, now, capture, actions)

    if (showLabels) LabelPickerDialog(
        labels.value, capLabels.toSet(),
        onToggle = { id -> capLabels = ArrayList(if (id in capLabels) capLabels - id else capLabels + id) },
        onCreate = { n -> scope.launch { val id = c.repo.createLabel(n); capLabels = ArrayList(capLabels + id) } },
        onDismiss = { showLabels = false },
    )
    if (showReminder) ReminderDialog(capReminder, now, onPick = { at ->
        showReminder = false
        capReminder = at
        if (at != null && Build.VERSION.SDK_INT >= 33 && !c.scheduler.canNotify() && !c.settings.value.askedNotifications) {
            c.settings.update { it.copy(askedNotifications = true) }
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }, onDismiss = { showReminder = false })
}
