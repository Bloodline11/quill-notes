package com.shadow.quill.e2e

import android.Manifest
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.shadow.quill.container
import com.shadow.quill.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Step 1 of kill-and-relaunch: type a note, background the app, and stop. The script then kills the process. */
@RunWith(AndroidJUnit4::class)
class E2eSeed {
    @get:Rule val rule = createEmptyComposeRule()
    @Test fun typeThenBackground() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { ctx.container.repo.clearAll() }
        ActivityScenario.launch<MainActivity>(Intent(ctx, MainActivity::class.java))
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("fab").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("fab").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("title").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("title").performTextInput("Survives the kill")
        rule.onNodeWithTag("body").performTextInput("typed a moment before the process died")
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressHome()   // no waiting: the stop must flush
        Thread.sleep(300)
    }
}

/** Step 2: a fresh process must show the text on home and in the editor. */
@RunWith(AndroidJUnit4::class)
class E2eVerify {
    @get:Rule val rule = createEmptyComposeRule()
    @Test fun textIsStillThere() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val notes = runBlocking { ctx.container.repo.all() }
        assertEquals(1, notes.size)
        assertEquals("Survives the kill", notes[0].title)
        assertEquals("typed a moment before the process died", notes[0].body)
        ActivityScenario.launch<MainActivity>(Intent(ctx, MainActivity::class.java))
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Survives the kill").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Survives the kill")[0].performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithTag("body").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("body").assertTextContains("typed a moment before the process died")
    }
}
