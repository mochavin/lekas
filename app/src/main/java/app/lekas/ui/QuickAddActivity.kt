package app.lekas.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lekas.LekasApp
import app.lekas.data.Settings
import app.lekas.ui.theme.LekasTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Jendela tambah cepat yang muncul di atas home screen saat tombol + di widget ditekan. */
class QuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as LekasApp
        val inbox = intent.getBooleanExtra(EXTRA_INBOX, false)
        val initialDate = if (inbox) null else intent.getStringExtra(EXTRA_DATE)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: LocalDate.now()
        setContent {
            val settings by app.settings.flow.collectAsStateWithLifecycle(Settings())
            LekasTheme(settings.theme, settings.accent, settings.textScale) {
                SyncSystemBars()
                QuickAddSheet(
                    defaultDate = initialDate,
                    defaultRemind = settings.defaultRemind,
                    onAdd = { t -> app.appScope.launch { app.repo.add(t) } },
                    onDismiss = { finish() },
                )
            }
        }
    }

    companion object {
        const val EXTRA_INBOX = "inbox"
        const val EXTRA_DATE = "date"
    }
}
