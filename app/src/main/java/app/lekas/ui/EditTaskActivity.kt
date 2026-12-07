package app.lekas.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lekas.LekasApp
import app.lekas.data.Settings
import app.lekas.data.Task
import app.lekas.ui.theme.LekasTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Edit tugas langsung di atas home screen saat tugas di widget diketuk, tanpa membuka aplikasi. */
class EditTaskActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OCCURRENCE_DATE = "occurrence_date"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as LekasApp
        val id = intent.data?.lastPathSegment?.toLongOrNull()
        val occDate = intent.getStringExtra(EXTRA_OCCURRENCE_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (id == null) {
            finish()
            return
        }
        setContent {
            val settings by app.settings.flow.collectAsStateWithLifecycle(Settings())
            var task by remember { mutableStateOf<Task?>(null) }
            LaunchedEffect(id) {
                val t = app.repo.get(id)
                if (t == null || t.done) finish() else task = t
            }
            LekasTheme(settings.theme, settings.accent, settings.textScale) {
                SyncSystemBars()
                task?.let { t ->
                    EditSheet(
                        task = t,
                        today = LocalDate.now(),
                        defaultRemind = settings.defaultRemind,
                        occurrenceDate = occDate,
                        onSave = { updated, scope ->
                            app.appScope.launch { app.repo.save(updated, occDate, scope) }
                            finish()
                        },
                        onDelete = { scope ->
                            app.appScope.launch { app.repo.delete(id, occDate, scope) }
                            finish()
                        },
                        onDismiss = { finish() },
                    )
                }
            }
        }
    }
}
