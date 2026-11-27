package app.lekas

import android.app.Application
import app.lekas.data.LekasDatabase
import app.lekas.data.SettingsStore
import app.lekas.data.TaskRepository
import app.lekas.reminders.Notifications
import app.lekas.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class LekasApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repo by lazy { TaskRepository(LekasDatabase.get(this).tasks()) }
    val settings by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannels(this)

        repo.listeners += { changed, removed ->
            changed.forEach { ReminderScheduler.schedule(this, it) }
            removed.forEach { ReminderScheduler.cancel(this, it) }
        }

        appScope.launch {
            settings.flow.map { it.morningSummary to it.morningTime }.distinctUntilChanged().collect {
                ReminderScheduler.scheduleMorning(this@LekasApp, settings.current())
            }
        }
    }
}
