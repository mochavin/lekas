package app.lekas

import android.app.Application
import android.content.res.Configuration
import app.lekas.domain.Strings
import app.lekas.data.LekasDatabase
import app.lekas.data.SettingsStore
import app.lekas.data.TaskRepository
import app.lekas.reminders.Notifications
import app.lekas.reminders.ReminderScheduler
import app.lekas.widget.CalendarWidget
import app.lekas.widget.LekasWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class LekasApp : Application() {
    private suspend fun refreshWidgets() {
        LekasWidget.refresh(this)
        CalendarWidget.refresh(this)
    }

    /** Bahasa berubah: perbarui nama channel notifikasi dan teks widget. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Notifications.ensureChannels(this)
        appScope.launch { refreshWidgets() }
    }

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repo by lazy { TaskRepository(LekasDatabase.get(this).tasks()) }
    val settings by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        Strings.init(this)
        Notifications.ensureChannels(this)

        repo.listeners += { changed, removed ->
            val s = settings.current()
            changed.forEach { ReminderScheduler.schedule(this, it, s.defaultRemind, s.morningTime) }
            removed.forEach { ReminderScheduler.cancel(this, it) }
            refreshWidgets()
        }

        // Widget ikut berubah saat tema, warna aksen, ukuran teks, atau urutan tugas diganti.
        appScope.launch {
            settings.flow.map { listOf(it.theme, it.accent, it.textScale, it.taskOrder) }.distinctUntilChanged().collect {
                refreshWidgets()
            }
        }

        appScope.launch {
            settings.flow.map { Triple(it.morningSummary, it.morningTime, it.defaultRemind) }.distinctUntilChanged().collect {
                val s = settings.current()
                ReminderScheduler.scheduleMorning(this@LekasApp, s)
                ReminderScheduler.rescheduleAll(this@LekasApp, repo.openList(), s)
            }
        }
    }
}
