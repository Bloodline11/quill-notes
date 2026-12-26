package com.shadow.quill.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shadow.quill.container
import com.shadow.quill.reminder.EXTRA_NOTE_ID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface LaunchRequest {
    data class Editor(val id: Long, val kind: String) : LaunchRequest
}

class MainActivity : ComponentActivity() {
    private var request by mutableStateOf<LaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (savedInstanceState == null) handle(intent)
        setContent { QuillTheme { QuillRoot(request) { request = null } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        i ?: return
        when (i.action) {
            ACTION_NEW_NOTE -> request = LaunchRequest.Editor(-1, "note")
            ACTION_NEW_CHECKLIST -> request = LaunchRequest.Editor(-1, "checklist")
            ACTION_OPEN -> i.getLongExtra(EXTRA_NOTE_ID, -1).takeIf { it > 0 }?.let { request = LaunchRequest.Editor(it, "note") }
            Intent.ACTION_SEND -> {
                val text = i.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                val subject = i.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
                if (text.isNotBlank() || subject.isNotBlank()) {
                    val c = container
                    c.appScope.launch {
                        val id = c.repo.createQuick(subject, text, false, c.settings.value.defaultColor, emptySet(), null)
                        withContext(Dispatchers.Main) { request = LaunchRequest.Editor(id, "note") }
                    }
                }
            }
        }
        i.action = null
    }

    companion object {
        const val ACTION_NEW_NOTE = "com.shadow.quill.NEW_NOTE"
        const val ACTION_NEW_CHECKLIST = "com.shadow.quill.NEW_CHECKLIST"
        const val ACTION_OPEN = "com.shadow.quill.OPEN"
    }
}

@androidx.compose.runtime.Composable
fun QuillRoot(request: LaunchRequest?, consume: () -> Unit) {
    val nav = rememberNavController()
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val snacker = remember { Snacker(host, scope) }
    LaunchedEffect(request) {
        when (val r = request) {
            is LaunchRequest.Editor -> { nav.navigate("editor?id=${r.id}&kind=${r.kind}") { launchSingleTop = true }; consume() }
            null -> {}
        }
    }
    CompositionLocalProvider(LocalSnacker provides snacker) {
        Box(Modifier.fillMaxSize()) {
            NavHost(nav, "home", Modifier.fillMaxSize()) {
                composable("home") {
                    HomeScreen(
                        onOpenNote = { nav.navigate("editor?id=$it&kind=note") },
                        onNewEditor = { nav.navigate("editor?id=-1&kind=$it") },
                        onMenu = { nav.navigate(it) },
                    )
                }
                composable(
                    "editor?id={id}&kind={kind}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }, navArgument("kind") { type = NavType.StringType; defaultValue = "note" }),
                ) { EditorScreen(onBack = { nav.popBackStack() }) }
                composable("archive") { ArchiveScreen({ nav.popBackStack() }, { nav.navigate("editor?id=$it&kind=note") }) }
                composable("trash") { TrashScreen { nav.popBackStack() } }
                composable("labels") { LabelsScreen { nav.popBackStack() } }
                composable("settings") { SettingsScreen { nav.popBackStack() } }
            }
            SnackbarHost(host, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 104.dp, start = 20.dp, end = 20.dp)) { data ->
                Snackbar(
                    data, containerColor = QC.Ink, contentColor = androidx.compose.ui.graphics.Color.White, actionColor = androidx.compose.ui.graphics.Color(0xFFB9C4FF),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                )
            }
        }
    }
}

