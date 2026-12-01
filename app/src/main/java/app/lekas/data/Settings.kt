package app.lekas.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.lekas.domain.TaskGroup
import app.lekas.ui.theme.AccentColor
import app.lekas.ui.theme.TextScale
import app.lekas.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalTime

data class Settings(
    val theme: ThemeMode = ThemeMode.System,
    val accent: AccentColor = AccentColor.Brass,
    val textScale: TextScale = TextScale.Default,
    /** Urutan prioritas kategori tugas dari atas ke bawah. */
    val taskOrder: List<TaskGroup> = TaskGroup.DEFAULT,
    /** Pengingat bawaan untuk tugas baru yang punya jam; null = tanpa pengingat. */
    val defaultRemind: Int? = 0,
    val morningSummary: Boolean = true,
    val morningTime: LocalTime = LocalTime.of(7, 0),
    /** Lama riwayat selesai disimpan; null = selamanya (bawaan). */
    val keepDays: Int? = null,
)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    private object K {
        val theme = stringPreferencesKey("theme")
        val accent = stringPreferencesKey("accent")
        val textScale = stringPreferencesKey("text_scale")
        val taskOrder = stringPreferencesKey("task_order")
        val remind = intPreferencesKey("default_remind")
        val morning = booleanPreferencesKey("morning_summary")
        val morningTime = stringPreferencesKey("morning_time")
        val keep = intPreferencesKey("keep_days")
    }

    private fun read(p: Preferences) = Settings(
        theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.System,
        accent = p[K.accent]?.let { runCatching { AccentColor.valueOf(it) }.getOrNull() } ?: AccentColor.Brass,
        textScale = p[K.textScale]?.let { runCatching { TextScale.valueOf(it) }.getOrNull() } ?: TextScale.Default,
        taskOrder = TaskGroup.decode(p[K.taskOrder]),
        defaultRemind = p[K.remind].let { if (it == null) 0 else if (it < 0) null else it },
        morningSummary = p[K.morning] ?: true,
        morningTime = p[K.morningTime]?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: LocalTime.of(7, 0),
        keepDays = p[K.keep]?.takeIf { it > 0 },
    )

    private fun write(p: MutablePreferences, s: Settings) {
        p[K.theme] = s.theme.name
        p[K.accent] = s.accent.name
        p[K.textScale] = s.textScale.name
        p[K.taskOrder] = TaskGroup.encode(s.taskOrder)
        p[K.remind] = s.defaultRemind ?: -1
        p[K.morning] = s.morningSummary
        p[K.morningTime] = s.morningTime.toString()
        p[K.keep] = s.keepDays ?: 0
    }

    val flow: Flow<Settings> = context.dataStore.data.map(::read)

    suspend fun current(): Settings = flow.first()

    suspend fun edit(block: (Settings) -> Settings) {
        context.dataStore.edit { p -> write(p, block(read(p))) }
    }
}
