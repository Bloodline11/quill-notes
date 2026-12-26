package com.shadow.quill.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadow.quill.R
import com.shadow.quill.domain.Label
import com.shadow.quill.domain.ReminderMath
import java.util.Calendar

@Composable
fun QDialog(title: String, onDismiss: () -> Unit, confirm: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Color.White, shape = RoundedCornerShape(24.dp),
        title = { Text(title, fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = QC.Ink) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { content() } },
        confirmButton = { confirm?.invoke() },
        dismissButton = { TextButton(onClick = onDismiss, Modifier.heightIn(min = 48.dp)) { Text(if (confirm == null) "Close" else "Cancel", color = QC.Accent, fontWeight = FontWeight.SemiBold) } },
    )
}

@Composable
fun DialogRow(text: String, modifier: Modifier = Modifier, selected: Boolean? = null, color: Color = QC.Ink, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (selected != null) QCheck(selected, QC.Secondary, 22, null)
        Text(text, fontSize = 16.sp, color = color)
    }
}

@Composable
fun LabelPickerDialog(labels: List<Label>, selected: Set<Long>, onToggle: (Long) -> Unit, onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    QDialog("Labels", onDismiss, confirm = { TextButton(onClick = onDismiss, Modifier.heightIn(min = 48.dp)) { Text("Done", color = QC.Accent, fontWeight = FontWeight.SemiBold) } }) {
        labels.forEach { l -> DialogRow(l.name, selected = l.id in selected, onClick = { onToggle(l.id) }) }
        if (labels.isEmpty()) Text("No labels yet. Create one below.", color = QC.Secondary, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicTextField(
                name, { name = it }, Modifier.weight(1f).heightIn(min = 48.dp).background(QC.Neutral, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp, vertical = 13.dp).testTag("new_label_field"),
                textStyle = TextStyle(fontFamily = Inter, fontSize = 16.sp, color = QC.Ink), singleLine = true, cursorBrush = SolidColor(QC.Accent),
                decorationBox = { inner -> if (name.isEmpty()) Text("New label", color = QC.Secondary, fontSize = 16.sp); inner() },
            )
            TextButton(onClick = { if (name.isNotBlank()) { onCreate(name.trim()); name = "" } }, Modifier.heightIn(min = 48.dp).testTag("create_label")) { Text("Add", color = QC.Accent, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
fun ReminderDialog(current: Long?, now: Long, onPick: (Long?) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    QDialog("Remind me", onDismiss) {
        ReminderMath.presets(now).forEach { p -> DialogRow(p.label, onClick = { onPick(p.atMs) }) }
        DialogRow("Pick date and time", color = QC.Accent, onClick = {
            val cal = Calendar.getInstance()
            DatePickerDialog(ctx, { _, y, m, d ->
                TimePickerDialog(ctx, { _, h, min ->
                    val at = Calendar.getInstance().apply { set(y, m, d, h, min, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                    if (at <= System.currentTimeMillis()) Toast.makeText(ctx, "Pick a time in the future", Toast.LENGTH_SHORT).show() else onPick(at)
                }, 9, 0, true).show()
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        })
        if (current != null) DialogRow("Remove reminder", color = QC.Danger, onClick = { onPick(null) })
    }
}
