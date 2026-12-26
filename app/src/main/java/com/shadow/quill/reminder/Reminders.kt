package com.shadow.quill.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.shadow.quill.R
import com.shadow.quill.container
import com.shadow.quill.domain.ReminderMath
import com.shadow.quill.ui.MainActivity
import kotlinx.coroutines.launch

const val CHANNEL_ID = "reminders"
const val ACTION_FIRE = "com.shadow.quill.REMINDER_FIRE"
const val ACTION_DONE = "com.shadow.quill.REMINDER_DONE"
const val ACTION_SNOOZE = "com.shadow.quill.REMINDER_SNOOZE"
const val EXTRA_NOTE_ID = "noteId"

class ReminderScheduler(private val context: Context) {
    private val am get() = context.getSystemService(AlarmManager::class.java)

    fun pending(noteId: Long, action: String = ACTION_FIRE, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? =
        PendingIntent.getBroadcast(
            context, requestCode(noteId, action),
            Intent(context, ReminderReceiver::class.java).setAction(action).putExtra(EXTRA_NOTE_ID, noteId),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun requestCode(noteId: Long, action: String) = (noteId.toInt() * 4) + when (action) { ACTION_FIRE -> 0; ACTION_DONE -> 1; else -> 2 }

    fun schedule(noteId: Long, atMs: Long) {
        val pi = pending(noteId)!!
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        }
    }

    fun cancel(noteId: Long) {
        pending(noteId, flags = PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
        NotificationManagerCompat.from(context).cancel(noteId.toInt())
    }

    fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}

object Notifications {
    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminders you set on notes"
            },
        )
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun show(context: Context, noteId: Long, title: String, text: String) {
        ensureChannel(context)
        val scheduler = context.container.scheduler
        val open = PendingIntent.getActivity(
            context, noteId.toInt(),
            Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN).putExtra(EXTRA_NOTE_ID, noteId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_quill)
            .setContentTitle(title.ifBlank { "Reminder" })
            .setContentText(text.ifBlank { "Open your note" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.ifBlank { "Open your note" }))
            .setContentIntent(open).setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER).setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "Done", scheduler.pending(noteId, ACTION_DONE))
            .addAction(0, "Snooze", scheduler.pending(noteId, ACTION_SNOOZE))
            .build()
        if (scheduler.canNotify()) NotificationManagerCompat.from(context).notify(noteId.toInt(), n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_NOTE_ID, -1)
        if (id < 0) return
        val c = context.container
        val pr = goAsync()
        c.appScope.launch {
            try {
                when (intent.action) {
                    ACTION_FIRE -> fire(context, id)
                    ACTION_DONE -> { c.repo.setReminder(id, null); c.scheduler.cancel(id) }
                    ACTION_SNOOZE -> {
                        val at = ReminderMath.snoozeTime(System.currentTimeMillis())
                        c.repo.setReminder(id, at, false); c.scheduler.cancel(id); c.scheduler.schedule(id, at)
                    }
                }
            } finally { pr.finish() }
        }
    }

    companion object {
        suspend fun fire(context: Context, id: Long) {
            val c = context.container
            val n = c.repo.get(id) ?: return
            if (n.trashedAt != null || n.reminderAt == null) return
            c.repo.setReminder(id, n.reminderAt, true)
            val text = if (n.isChecklist) n.items.filter { !it.checked }.joinToString(", ") { it.text } else n.body
            Notifications.show(context, id, n.title, text)
        }
    }
}

/** Re-arms reminders after reboot, app update, clock or timezone change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pr = goAsync()
        val c = context.container
        c.appScope.launch {
            try { rearm(context) } finally { pr.finish() }
        }
    }

    companion object {
        suspend fun rearm(context: Context) {
            val c = context.container
            val rems = c.repo.remindersPending()
            val plan = ReminderMath.planAfterBoot(rems.map { Triple(it.id, it.reminderAt!!, it.reminderFired) }, System.currentTimeMillis())
            plan.toSchedule.forEach { (id, at) -> c.scheduler.schedule(id, at) }
            plan.fireNow.forEach { ReminderReceiver.fire(context, it) }
        }
    }
}
