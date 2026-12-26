package com.shadow.quill

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.shadow.quill.data.NoteRepository
import com.shadow.quill.data.QuillDatabase
import com.shadow.quill.data.SettingsStore
import com.shadow.quill.reminder.Notifications
import com.shadow.quill.reminder.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(val context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val db: QuillDatabase = Room.databaseBuilder(context, QuillDatabase::class.java, "quill.db").build()
    val repo = NoteRepository(db)
    val settings = SettingsStore(context)
    val scheduler = ReminderScheduler(context)
}

class QuillApp : Application() {
    val container by lazy { AppContainer(this) }
    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannel(this)
        container.appScope.launch {
            container.repo.deleteEmpty()
            container.repo.purgeExpired(container.settings.value.trashDays)
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as QuillApp).container
