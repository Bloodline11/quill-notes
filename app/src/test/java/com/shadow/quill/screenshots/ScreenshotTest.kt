package com.shadow.quill.screenshots

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.shadow.quill.data.Prefs
import com.shadow.quill.domain.ChecklistItem
import com.shadow.quill.domain.Label
import com.shadow.quill.domain.Note
import com.shadow.quill.domain.NoteColor
import com.shadow.quill.ui.CaptureUi
import com.shadow.quill.ui.EditorCallbacks
import com.shadow.quill.ui.EditorContent
import com.shadow.quill.ui.EditorUi
import com.shadow.quill.ui.HomeActions
import com.shadow.quill.ui.HomeContent
import com.shadow.quill.ui.HomeUi
import com.shadow.quill.ui.QC
import com.shadow.quill.ui.QuillTheme
import com.shadow.quill.ui.SettingsContent
import com.shadow.quill.ui.SubScreen
import com.shadow.quill.ui.tint
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

private fun at(d: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, d, h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
private val NOW = at(24, 12)

private fun items(vararg p: Pair<String, Boolean>) = p.mapIndexed { i, (t, c) -> ChecklistItem(i + 1L, t, c) }
private fun n(id: Long, title: String, color: NoteColor, body: String = "", items: List<ChecklistItem> = emptyList(), pinned: Boolean = false, labels: List<String> = emptyList(), reminder: Long? = null) =
    Note(id, "u$id", title, body, items.isNotEmpty(), color, pinned, false, null, 0, NOW, reminder, false, items, labels.mapIndexed { i, l -> Label(i + 1L, l) })

private val weekend = n(1, "Weekend plan", NoteColor.SLATE, items = items("Service the bike" to true, "Pick up parcels" to false, "Call mum" to false), pinned = true, labels = listOf("Home"), reminder = at(26, 10))
private val gym = n(2, "Gym split", NoteColor.SKY, "Mon push\nWed pull\nFri legs and core", pinned = true, reminder = at(28, 7))
private val simple = n(3, "Keep it simple", NoteColor.WHITE, "Opens straight to the keyboard. No folders to dig through, just search and labels.", labels = listOf("Ideas"))
private val shopping = n(4, "Shopping", NoteColor.SAGE, items = items("Oats" to false, "Eggs" to false, "Coffee" to false, "Milk" to false, "Bread" to false, "Rice" to false, "Tea" to false), labels = listOf("Lists"))
private val blush = n(5, "Gift ideas", NoteColor.BLUSH, "Candles, a good notebook, the book about bridges.")
private val DIM = Color(0xFFA0A5AC)
private val labels = listOf("Home", "Ideas", "Work", "Lists").mapIndexed { i, s -> Label(i + 1L, s) }

private val homeUi = HomeUi(listOf(weekend, gym), listOf(simple, shopping, blush), labels, null, "", true, true, true)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w390dp-h844dp-xhdpi")
class ScreenshotTest {
    private val dir = File(System.getProperty("quill.screenshots") ?: "build/screenshots").also { it.mkdirs() }

    private fun shot(name: String, fontScale: Float = 1f, strip: Color = QC.Bg, content: @Composable () -> Unit) {
        val file = File(dir, "$name.png")
        captureRoboImage(file.absolutePath) {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                QuillTheme(motion = false) { Box(Modifier.fillMaxSize().background(strip).padding(top = 32.dp)) { content() } }
            }
        }
        assertTrue("$name.png was not written", file.exists())
    }

    private val editorUi = EditorUi(
        "Weekend plan", "", items("Service the bike" to true, "Pick up parcels from the depot" to false, "Call mum" to false), true, NoteColor.SLATE, true, false,
        listOf("Home"), "Sat 10:00", "Edited 2 min ago · 1 of 3 done", canUndo = true,
    )

    @Test fun home() = shot("01_home") { HomeContent(homeUi, NOW, null, HomeActions()) }
    @Test fun homeList() = shot("01b_home_list") { HomeContent(homeUi.copy(grid = false), NOW, null, HomeActions()) }
    @Test fun homeSearch() = shot("01c_home_search") { HomeContent(homeUi.copy(pinned = emptyList(), others = listOf(shopping), query = "oats"), NOW, null, HomeActions()) }
    @Test fun homeLabel() = shot("01d_home_label_filter") { HomeContent(homeUi.copy(pinned = emptyList(), others = listOf(shopping), selectedLabel = 4), NOW, null, HomeActions()) }
    @Test fun empty() = shot("02_empty") { HomeContent(HomeUi(labels = emptyList(), loaded = true), NOW, null, HomeActions()) }
    @Test fun noMatches() = shot("02b_no_matches") { HomeContent(HomeUi(query = "zzz", hasAny = true, loaded = true), NOW, null, HomeActions()) }
    @Test fun editorChecklist() = shot("03_editor_checklist", strip = NoteColor.SLATE.tint()) { EditorContent(editorUi, EditorCallbacks()) }
    @Test fun editorText() = shot("03b_editor_text", strip = NoteColor.SKY.tint()) {
        EditorContent(EditorUi("Gym split", "Mon push\nWed pull\nFri legs and core\n\nKeep every session under an hour.", emptyList(), false, NoteColor.SKY, false, false, listOf("Home", "Work"), "Mon 07:00", "Edited just now · 17 words", canUndo = true, canRedo = true), EditorCallbacks())
    }
    @Test fun editorWhiteEmpty() = shot("03c_editor_new", strip = Color.White) { EditorContent(EditorUi(subtitle = "Edited just now"), EditorCallbacks()) }
    @Test fun capture() = shot("04_capture", strip = DIM) {
        HomeContent(homeUi, NOW, CaptureUi("Book the MOT for the Astra and ask about the", emptyList(), "Tomorrow 09:00"), HomeActions())
    }
    @Test fun captureEmpty() = shot("04b_capture_empty", strip = DIM) { HomeContent(homeUi, NOW, CaptureUi("", listOf("Work"), null), HomeActions()) }
    @Test fun settings() = shot("05_settings") { SubScreen("Settings", {}) { SettingsContent(Prefs(), {}, {}, {}, "1.0.1") } }

    @Test fun homeFont200() = shot("06_home_font200", 2f) { HomeContent(homeUi, NOW, null, HomeActions()) }
    @Test fun editorFont200() = shot("06b_editor_font200", 2f, NoteColor.SLATE.tint()) { EditorContent(editorUi, EditorCallbacks()) }
    @Test fun captureFont200() = shot("06c_capture_font200", 2f, DIM) { HomeContent(homeUi, NOW, CaptureUi("Book the MOT for the Astra and ask about the", listOf("Work"), "Tomorrow 09:00"), HomeActions()) }
    @Test fun settingsFont200() = shot("06d_settings_font200", 2f) { SubScreen("Settings", {}) { SettingsContent(Prefs(), {}, {}, {}, "1.0.1") } }
}
