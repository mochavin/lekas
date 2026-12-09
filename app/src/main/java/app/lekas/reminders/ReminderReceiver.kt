package app.lekas.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.lekas.LekasApp
import kotlinx.coroutines.launch

/** Menerima alarm pengingat dan aksi dari notifikasi (Selesai / Tunda). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as LekasApp
        val id = intent.data?.lastPathSegment?.toLongOrNull()
        val pending = goAsync()
        app.appScope.launch {
            try {
                when (intent.action) {
                    ReminderScheduler.ACTION_REMIND, ReminderScheduler.ACTION_SNOOZE_FIRE -> {
                        val t = id?.let { app.repo.get(it) }
                        if (t != null && !t.done) Notifications.showReminder(context, t)
                    }
                    ReminderScheduler.ACTION_DEADLINE_REMIND -> {
                        val t = id?.let { app.repo.get(it) }
                        if (t != null && !t.done) Notifications.showReminder(context, t, isDeadline = true)
                    }
                    ReminderScheduler.ACTION_DONE -> if (id != null) {
                        Notifications.cancel(context, id)
                        app.repo.complete(id)
                    }
                    ReminderScheduler.ACTION_SNOOZE -> if (id != null) ReminderScheduler.snooze(context, id)
                    ReminderScheduler.ACTION_MORNING -> {
                        val s = app.settings.current()
                        Notifications.showSummary(context, app.repo.openList(), s.taskOrder)
                        ReminderScheduler.scheduleMorning(context, s)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Setelah HP restart, update aplikasi, atau ganti jam/zona waktu: jadwalkan ulang semua alarm. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as LekasApp
        val pending = goAsync()
        app.appScope.launch {
            try {
                val s = app.settings.current()
                ReminderScheduler.rescheduleAll(context, app.repo.openList(), s)
                ReminderScheduler.scheduleMorning(context, s)
            } finally {
                pending.finish()
            }
        }
    }
}
