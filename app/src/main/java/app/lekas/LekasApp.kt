package app.lekas

import android.app.Application
import app.lekas.data.LekasDatabase
import app.lekas.data.SettingsStore
import app.lekas.data.TaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class LekasApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repo by lazy { TaskRepository(LekasDatabase.get(this).tasks()) }
    val settings by lazy { SettingsStore(this) }
}
