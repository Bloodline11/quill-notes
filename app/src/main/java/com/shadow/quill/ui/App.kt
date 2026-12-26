package com.shadow.quill.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.staticCompositionLocalOf
import com.shadow.quill.AppContainer
import com.shadow.quill.domain.Label
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class Snacker(val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(message: String, action: String? = null, onAction: () -> Unit = {}) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val r = host.showSnackbar(message, action, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) onAction()
        }
    }
}

val LocalSnacker = staticCompositionLocalOf<Snacker> { Snacker(SnackbarHostState(), CoroutineScope(kotlinx.coroutines.Dispatchers.Main)) }

@Composable
fun Flow<List<Label>>.collectAsStateOrEmpty(): State<List<Label>> = collectAsState(initial = emptyList())

fun CoroutineScope.launchArchive(c: AppContainer, id: Long, archived: Boolean) { launch { c.repo.setArchived(id, archived) } }
fun CoroutineScope.launchRestore(c: AppContainer, id: Long) {
    launch {
        c.repo.restore(id)
        c.repo.get(id)?.let { n -> n.reminderAt?.let { if (it > System.currentTimeMillis()) c.scheduler.schedule(id, it) } }
    }
}
