package app.lekas.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.lekas.LekasApp
import app.lekas.R
import app.lekas.data.RecurrenceScope
import app.lekas.data.Settings
import app.lekas.data.Task
import app.lekas.data.Undo
import app.lekas.domain.Strings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val lekas = app as LekasApp
    private val repo = lekas.repo
    private val store = lekas.settings

    val open: StateFlow<List<Task>> = repo.open.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val done: StateFlow<List<Task>> = repo.done.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val settings: StateFlow<Settings> = store.flow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val today = MutableStateFlow(LocalDate.now())
    val now = MutableStateFlow(LocalTime.now())

    private val _messages = MutableSharedFlow<Undo>(extraBufferCapacity = 8)
    val messages: SharedFlow<Undo> = _messages

    init {
        viewModelScope.launch { repo.prune(store.current().keepDays) }
    }

    fun refreshClock() {
        today.value = LocalDate.now()
        now.value = LocalTime.now()
    }

    private fun withUndo(block: suspend () -> Undo?) {
        viewModelScope.launch { block()?.let { _messages.emit(it) } }
    }

    fun add(task: Task) { viewModelScope.launch { repo.add(task) } }
    fun save(task: Task, occurrenceDate: LocalDate? = null, scope: RecurrenceScope = RecurrenceScope.THIS_AND_FOLLOWING) =
        withUndo { repo.save(task, occurrenceDate, scope) }
    fun complete(id: Long, occurrenceDate: LocalDate? = null) = withUndo { repo.complete(id, occurrenceDate) }
    fun reopen(id: Long) = withUndo { repo.reopen(id) }
    fun delete(id: Long, occurrenceDate: LocalDate? = null, scope: RecurrenceScope = RecurrenceScope.THIS_AND_FOLLOWING) =
        withUndo { repo.delete(id, occurrenceDate, scope) }
    fun moveTo(id: Long, date: LocalDate, occurrenceDate: LocalDate? = null) = withUndo { repo.moveTo(id, date, occurrenceDate) }
    fun rescheduleOverdue(to: LocalDate) = withUndo { repo.rescheduleOverdue(to) }
    fun undo(u: Undo) { viewModelScope.launch { repo.undo(u) } }
    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistory()
            _messages.emit(Undo(emptyList(), message = Strings.get(R.string.msg_history_cleared)))
        }
    }

    fun updateSettings(block: (Settings) -> Settings) {
        viewModelScope.launch {
            store.edit(block)
            repo.prune(store.current().keepDays)
        }
    }
}
