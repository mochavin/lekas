package app.lekas.data

import app.lekas.R
import app.lekas.domain.Format
import app.lekas.domain.Strings
import app.lekas.domain.nextAfterCompletion
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Hal yang perlu dikembalikan kalau pengguna menekan "Urungkan". */
data class Undo(val restore: List<Task>, val removeIds: List<Long> = emptyList(), val message: String)

class TaskRepository(
    private val dao: TaskDao,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    val open: Flow<List<Task>> = dao.observeOpen()
    val done: Flow<List<Task>> = dao.observeDone()

    /** Dipanggil setelah setiap perubahan: (tugas yang berubah, id yang dihapus). Dipakai pengingat & widget. */
    val listeners = mutableListOf<suspend (changed: List<Task>, removedIds: List<Long>) -> Unit>()

    private suspend fun changed(tasks: List<Task>, removed: List<Long> = emptyList()) {
        listeners.forEach { it(tasks, removed) }
    }

    suspend fun get(id: Long): Task? = dao.get(id)
    suspend fun openList(): List<Task> = dao.open()

    suspend fun add(task: Task): Task {
        val saved = task.copy(id = dao.insert(task))
        changed(listOf(saved))
        return saved
    }

    suspend fun save(task: Task): Undo? {
        val old = dao.get(task.id) ?: return null
        dao.update(task)
        changed(listOf(task))
        return Undo(listOf(old), message = Strings.get(R.string.msg_saved))
    }

    suspend fun complete(id: Long, now: Long = System.currentTimeMillis()): Undo? {
        val t = dao.get(id) ?: return null
        if (t.done) return null
        val repeat = t.repeat
        val date = t.date
        return if (repeat != null && date != null) {
            val historyId = dao.insert(
                t.copy(id = 0, repeat = null, remindMinutes = null, done = true, doneAt = now, fromId = t.id)
            )
            val next = t.copy(date = repeat.nextAfterCompletion(date, today()))
            dao.update(next)
            changed(listOf(next))
            Undo(listOf(t), listOf(historyId), Strings.get(R.string.msg_next, Format.dateLabel(next.date, next.time, today())))
        } else {
            val doneTask = t.copy(done = true, doneAt = now)
            dao.update(doneTask)
            changed(listOf(doneTask))
            Undo(listOf(t), message = Strings.get(R.string.msg_done))
        }
    }

    /** Membuka lagi tugas dari riwayat. Entri riwayat tugas berulang mengembalikan tugas asli ke tanggal itu. */
    suspend fun reopen(id: Long): Undo? {
        val t = dao.get(id) ?: return null
        if (!t.done) return null
        val source = t.fromId?.let { dao.get(it) }
        return if (source != null && !source.done) {
            val moved = source.copy(date = t.date)
            dao.update(moved)
            dao.deleteIds(listOf(t.id))
            changed(listOf(moved))
            Undo(listOf(source, t), message = Strings.get(R.string.msg_reopened))
        } else {
            val reopened = t.copy(done = false, doneAt = null, fromId = null)
            dao.update(reopened)
            changed(listOf(reopened))
            Undo(listOf(t), message = Strings.get(R.string.msg_reopened))
        }
    }

    suspend fun delete(id: Long): Undo? {
        val t = dao.get(id) ?: return null
        dao.deleteIds(listOf(id))
        changed(emptyList(), listOf(id))
        return Undo(listOf(t), message = Strings.get(R.string.msg_deleted))
    }

    suspend fun moveTo(id: Long, date: LocalDate): Undo? {
        val t = dao.get(id) ?: return null
        val moved = t.copy(date = date)
        dao.update(moved)
        changed(listOf(moved))
        return Undo(listOf(t), message = Strings.get(R.string.msg_moved, Format.dateLabel(date, null, today())))
    }

    suspend fun rescheduleOverdue(to: LocalDate): Undo? {
        val now = today()
        val overdue = dao.open().filter { it.date != null && it.date < now }
        if (overdue.isEmpty()) return null
        val moved = overdue.map { it.copy(date = to) }
        dao.updateAll(moved)
        changed(moved)
        return Undo(overdue, message = Strings.get(R.string.msg_rescheduled))
    }

    suspend fun clearHistory() = dao.clearDone()

    suspend fun prune(keepDays: Int?) {
        if (keepDays != null) dao.pruneDone(System.currentTimeMillis() - keepDays * 86_400_000L)
    }

    suspend fun undo(u: Undo) {
        if (u.removeIds.isNotEmpty()) dao.deleteIds(u.removeIds)
        dao.upsertAll(u.restore)
        changed(u.restore, u.removeIds)
    }
}
