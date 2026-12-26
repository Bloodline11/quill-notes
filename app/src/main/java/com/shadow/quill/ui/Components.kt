package com.shadow.quill.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shadow.quill.R
import com.shadow.quill.domain.Note
import com.shadow.quill.domain.ReminderMath

@Composable
fun QIcon(res: Int, desc: String?, tint: Color = QC.Ink, size: Int = 22, modifier: Modifier = Modifier) =
    Icon(painterResource(res), desc, modifier.size(size.dp), tint = tint)

@Composable
fun IconBtn(
    res: Int, desc: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = QC.Ink,
    bg: Color = Color.Transparent, border: Color? = null, enabled: Boolean = true, size: Int = 22,
) {
    Box(
        modifier.size(44.dp).clip(CircleShape)
            .then(if (border != null) Modifier.border(1.dp, border, CircleShape) else Modifier)
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) { QIcon(res, null, tint, size) }
}

@Composable
fun QChip(
    text: String, modifier: Modifier = Modifier, icon: Int? = null, bg: Color = Color.Transparent,
    border: Color? = QC.ChipBorder, color: Color = QC.Body, onClick: (() -> Unit)? = null,
) {
    Row(
        modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(18.dp))
            .background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, RoundedCornerShape(18.dp)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) QIcon(icon, null, color, 16)
        Text(text, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Checkbox whose tick draws as a quick stroke. */
@Composable
fun QCheck(checked: Boolean, outline: Color, size: Int, onToggle: (() -> Unit)?, modifier: Modifier = Modifier, desc: String = "Tick") {
    val motion = LocalMotion.current
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        if (motion) progress.animateTo(target, tween(if (checked) 220 else 120)) else progress.snapTo(target)
    }
    val corner = (size * 0.29f).dp
    val bgColor by animateColorAsState(if (checked) QC.Accent else Color.Transparent, tween(if (motion) 160 else 0), label = "check")
    val touch = if (onToggle != null) Modifier.size(44.dp).clickable(role = Role.Checkbox, onClick = onToggle) else Modifier.size(size.dp)
    Box(modifier.then(touch).semantics { contentDescription = if (checked) "$desc, ticked" else desc }, contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size.dp).clip(RoundedCornerShape(corner)).background(bgColor)
                .then(if (checked) Modifier else Modifier.border(if (size >= 22) 2.dp else 1.5.dp, outline, RoundedCornerShape(corner))),
        ) {
            Canvas(Modifier.size(size.dp)) {
                if (progress.value > 0f) {
                    val s = this.size.width / 24f
                    val p = Path().apply {
                        moveTo(5f * s, 12.5f * s); lineTo(9.5f * s, 17f * s); lineTo(19f * s, 7.5f * s)
                    }
                    val out = Path()
                    val pm = PathMeasure().apply { setPath(p, false) }
                    pm.getSegment(0f, pm.length * progress.value, out, true)
                    drawPath(out, Color.White, style = Stroke(width = (if (size >= 22) 3f else 3.2f) * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

@Composable
fun Caption(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = QC.Secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.96.sp)

@Composable
fun EmptyState(title: String, hint: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_empty_notes), null, Modifier.size(96.dp), tint = Color.Unspecified)
        Text(title, Modifier.padding(top = 16.dp), fontFamily = Grotesk, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = QC.Ink)
        Text(hint, Modifier.padding(top = 8.dp), color = QC.Secondary, fontSize = 15.sp, lineHeight = 22.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
fun NoteCard(
    note: Note, now: Long, modifier: Modifier = Modifier, onClick: () -> Unit = {}, onLongClick: () -> Unit = {},
) {
    val motion = LocalMotion.current
    val tint by animateColorAsState(note.color.tint(), tween(if (motion) 250 else 0), label = "tint")
    val scale = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(note.pinned) {
        if (first) { first = false; return@LaunchedEffect }
        if (motion) { scale.snapTo(0.95f); scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) }
    }
    val white = note.color == com.shadow.quill.domain.NoteColor.WHITE
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.scale(scale.value).clip(shape).background(tint)
            .then(if (white) Modifier.border(1.dp, QC.Border, shape) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(16.dp)
            .semantics { contentDescription = "Note: " + note.title.ifBlank { note.body.take(40) } },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (note.title.isNotBlank()) Text(note.title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, color = QC.Ink)
        if (note.isChecklist) {
            val shown = note.items.filter { it.text.isNotBlank() }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.take(3).forEach { item ->
                    Row(verticalAlignment = Alignment.Top) {
                        QCheck(item.checked, note.color.boxBorder(), 18, null, Modifier.padding(top = 1.dp, end = 10.dp))
                        val c by animateColorAsState(if (item.checked) QC.Struck else QC.Body, tween(if (motion) 200 else 0), label = "strike")
                        Text(
                            item.text, Modifier.weight(1f), fontSize = 14.sp, lineHeight = 18.sp, color = c,
                            textDecoration = if (item.checked) TextDecoration.LineThrough else null, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (shown.size > 3) Text("+ ${shown.size - 3} more", Modifier.padding(start = 28.dp), fontSize = 13.sp, color = QC.Secondary)
            }
        } else if (note.body.isNotBlank()) {
            Text(note.body, fontSize = 14.sp, lineHeight = 20.sp, color = QC.Body, maxLines = 8, overflow = TextOverflow.Ellipsis)
        }
        val chips = note.labels.map { it.name } + listOfNotNull(note.reminderAt?.let { ReminderMath.chipText(it, now) })
        if (chips.isNotEmpty()) {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                chips.forEach {
                    Text(
                        it, color = QC.Body, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (white) QC.Neutral else Color.White.copy(alpha = 0.7f)).padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
        if (note.title.isBlank() && note.body.isBlank() && note.items.none { it.text.isNotBlank() }) Text("Empty note", color = QC.Secondary, fontSize = 14.sp)
    }
}

