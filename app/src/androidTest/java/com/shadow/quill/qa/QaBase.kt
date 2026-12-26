package com.shadow.quill.qa

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.shadow.quill.AppContainer
import com.shadow.quill.container
import com.shadow.quill.domain.ChecklistItem
import com.shadow.quill.domain.Note
import com.shadow.quill.domain.NoteColor
import com.shadow.quill.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule

open class QaBase {
    @get:Rule val rule: ComposeTestRule = createEmptyComposeRule()
    val ctx: Context get() = ApplicationProvider.getApplicationContext()
    val c: AppContainer get() = ctx.container
    val device: UiDevice get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    var scenario: ActivityScenario<MainActivity>? = null

    @Before fun reset() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(ctx.packageName, Manifest.permission.POST_NOTIFICATIONS)
        runBlocking { c.repo.clearAll() }
        c.settings.reset()
        ctx.getSystemService(NotificationManager::class.java).cancelAll()
    }

    @After fun close() { scenario?.close(); scenario = null }

    fun launch(intent: Intent = Intent(ctx, MainActivity::class.java)) { scenario = ActivityScenario.launch(intent) }

    fun seed(
        title: String, body: String = "", items: List<String> = emptyList(), ticked: Set<Int> = emptySet(), labels: List<String> = emptyList(),
        pinned: Boolean = false, color: NoteColor = NoteColor.WHITE, reminderAt: Long? = null,
    ): Long = runBlocking {
        val ids = labels.map { c.repo.createLabel(it) }.toSet()
        c.repo.save(
            c.repo.newDraft(color, items.isNotEmpty()).copy(
                title = title, body = body, pinned = pinned, labelIds = ids, reminderAt = reminderAt,
                items = items.mapIndexed { i, t -> ChecklistItem(i.toLong(), t, i in ticked) },
            ),
        )
    }

    fun note(id: Long): Note? = runBlocking { c.repo.get(id) }
    fun all(): List<Note> = runBlocking { c.repo.all() }

    fun waitTag(tag: String, timeout: Long = 10_000) = rule.waitUntil(timeout) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    fun waitNoTag(tag: String, timeout: Long = 10_000) = rule.waitUntil(timeout) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }
    fun waitText(text: String, timeout: Long = 10_000) = rule.waitUntil(timeout) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    fun waitNoText(text: String, timeout: Long = 10_000) = rule.waitUntil(timeout) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }
    fun waitFor(timeout: Long = 10_000, what: () -> Boolean) = rule.waitUntil(timeout) { runCatching(what).getOrDefault(false) }

    fun click(tag: String) { waitTag(tag); rule.onNodeWithTag(tag).performClick() }
    fun clickScroll(tag: String) { waitTag(tag); rule.onNodeWithTag(tag).performScrollTo().performClick() }
    fun clickText(text: String) { waitText(text); rule.onAllNodesWithText(text)[0].performClick() }
    fun openMenu(item: String) { click("more_menu"); clickText(item) }
}
