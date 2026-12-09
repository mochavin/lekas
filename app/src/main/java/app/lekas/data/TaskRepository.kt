package app.lekas.data

import app.lekas.R
import app.lekas.domain.Format
import app.lekas.domain.Strings
import app.lekas.domain.nextActiveOccurrence
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Cakupan perubahan/penghapusan untuk tugas berulang ala Google Calendar. */
enum class RecurrenceScope { THIS_ONLY, THIS_AND_FOLLOWING }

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
    suspend fun doneList(): List<Task> = dao.done()

    private fun sanitizeDeadline(task: Task): Task = when {
        task.repeat != null || task.deadlineDate == null -> task.copy(deadlineDate = null, deadlineTime = null)
        else -> task
    }

    suspend fun add(task: Task): Task {
        val clean = sanitizeDeadline(task)
        val saved = clean.copy(id = dao.insert(clean))
        changed(listOf(saved))
        return saved
    }

    suspend fun save(
        task: Task,
        occurrenceDate: LocalDate? = null,
        scope: RecurrenceScope = RecurrenceScope.THIS_AND_FOLLOWING,
    ): Undo? {
        val clean = sanitizeDeadline(task)
        val old = dao.get(clean.id) ?: return null
        if (old.repeat == null || old.date == null) {
            dao.update(clean)
            changed(listOf(clean))
            return Undo(listOf(old), message = Strings.get(R.string.msg_saved))
        }
        val target = occurrenceDate ?: old.date
        return when (scope) {
            RecurrenceScope.THIS_ONLY -> {
                val detached = task.copy(
                    id = 0,
                    repeat = null,
                    repeatUntil = null,
                    skipDates = emptySet(),
                    fromId = old.id,
                )
                val detachedId = dao.insert(detached)
                val savedDetached = detached.copy(id = detachedId)
                removeSingleOccurrence(old, target, extraChanged = listOf(savedDetached))
                Undo(listOf(old), listOf(detachedId), Strings.get(R.string.msg_saved))
            }
            RecurrenceScope.THIS_AND_FOLLOWING -> {
                if (!target.isAfter(old.date)) {
                    val keptSkips = if (task.repeat != old.repeat) {
                        emptySet()
                    } else {
                        old.skipDates.filter { d ->
                            (task.date == null || !d.isBefore(task.date)) &&
                                (task.repeatUntil == null || !d.isAfter(task.repeatUntil))
                        }.toSet()
                    }
                    val updated = task.copy(
                        repeatUntil = if (task.repeat != null) task.repeatUntil else null,
                        skipDates = if (task.repeat != null) keptSkips else emptySet(),
                    )
                    dao.update(updated)
                    changed(listOf(updated))
                    Undo(listOf(old), message = Strings.get(R.string.msg_saved))
                } else {
                    val truncated = old.copy(
                        repeatUntil = target.minusDays(1),
                        skipDates = old.skipDates.filter { it.isBefore(target) }.toSet(),
                    )
                    dao.update(truncated)
                    val newSeries = task.copy(
                        id = 0,
                        date = task.date ?: target,
                        repeatUntil = if (task.repeat != null) task.repeatUntil else null,
                        skipDates = emptySet(),
                        fromId = null,
                    )
                    val newId = dao.insert(newSeries)
                    val savedNew = newSeries.copy(id = newId)
                    changed(listOf(truncated, savedNew))
                    Undo(listOf(old), listOf(newId), Strings.get(R.string.msg_saved))
                }
            }
        }
    }

    suspend fun complete(
        id: Long,
        occurrenceDate: LocalDate? = null,
        now: Long = System.currentTimeMillis(),
    ): Undo? {
        val t = dao.get(id) ?: return null
        if (t.done) return null
        val repeat = t.repeat
        val date = t.date
        return if (repeat != null && date != null) {
            val target = occurrenceDate ?: date
            if (target == date) {
                val nextDate = t.nextActiveOccurrence(target, mustBeAfter = today())
                if (nextDate == null) {
                    val doneTask = t.copy(
                        repeat = null,
                        repeatUntil = null,
                        skipDates = emptySet(),
                        done = true,
                        doneAt = now,
                    )
                    dao.update(doneTask)
                    changed(listOf(doneTask))
                    Undo(listOf(t), message = Strings.get(R.string.msg_done))
                } else {
                    val historyId = dao.insert(
                        t.copy(
                            id = 0,
                            date = target,
                            repeat = null,
                            repeatUntil = null,
                            skipDates = emptySet(),
                            remindMinutes = null,
                            done = true,
                            doneAt = now,
                            fromId = t.id,
                        )
                    )
                    val next = t.copy(
                        date = nextDate,
                        skipDates = t.skipDates.filter { !it.isBefore(nextDate) }.toSet(),
                    )
                    dao.update(next)
                    changed(listOf(next))
                    Undo(listOf(t), listOf(historyId), Strings.get(R.string.msg_next, Format.dateLabel(next.date, next.time, today())))
                }
            } else {
                val historyId = dao.insert(
                    t.copy(
                        id = 0,
                        date = target,
                        repeat = null,
                        repeatUntil = null,
                        skipDates = emptySet(),
                        remindMinutes = null,
                        done = true,
                        doneAt = now,
                        fromId = t.id,
                    )
                )
                val updated = t.copy(skipDates = t.skipDates + target)
                dao.update(updated)
                changed(listOf(updated))
                Undo(listOf(t), listOf(historyId), Strings.get(R.string.msg_done))
            }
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
            val restored = if (t.date != null && t.date in source.skipDates) {
                source.copy(skipDates = source.skipDates - t.date)
            } else {
                source.copy(date = t.date)
            }
            dao.update(restored)
            dao.deleteIds(listOf(t.id))
            changed(listOf(restored))
            Undo(listOf(source, t), message = Strings.get(R.string.msg_reopened))
        } else {
            val reopened = t.copy(done = false, doneAt = null, fromId = null)
            dao.update(reopened)
            changed(listOf(reopened))
            Undo(listOf(t), message = Strings.get(R.string.msg_reopened))
        }
    }

    suspend fun delete(
        id: Long,
        occurrenceDate: LocalDate? = null,
        scope: RecurrenceScope = RecurrenceScope.THIS_AND_FOLLOWING,
    ): Undo? {
        val t = dao.get(id) ?: return null
        if (t.repeat == null || t.date == null) {
            dao.deleteIds(listOf(id))
            changed(emptyList(), listOf(id))
            return Undo(listOf(t), message = Strings.get(R.string.msg_deleted))
        }
        val target = occurrenceDate ?: t.date
        return when (scope) {
            RecurrenceScope.THIS_ONLY -> {
                removeSingleOccurrence(t, target)
                Undo(listOf(t), message = Strings.get(R.string.msg_deleted))
            }
            RecurrenceScope.THIS_AND_FOLLOWING -> {
                if (!target.isAfter(t.date)) {
                    dao.deleteIds(listOf(id))
                    changed(emptyList(), listOf(id))
                } else {
                    val truncated = t.copy(
                        repeatUntil = target.minusDays(1),
                        skipDates = t.skipDates.filter { it.isBefore(target) }.toSet(),
                    )
                    dao.update(truncated)
                    changed(listOf(truncated))
                }
                Undo(listOf(t), message = Strings.get(R.string.msg_deleted))
            }
        }
    }

    suspend fun moveTo(id: Long, date: LocalDate, occurrenceDate: LocalDate? = null): Undo? {
        val t = dao.get(id) ?: return null
        val dateStr = Format.dateLabel(date, null, today())
        val pastDeadline = t.repeat == null && t.deadlineDate != null && date.isAfter(t.deadlineDate)
        val msg = Strings.get(if (pastDeadline) R.string.msg_moved_past_deadline else R.string.msg_moved, dateStr)
        if (t.repeat != null && t.date != null) {
            val target = occurrenceDate ?: t.date
            if (target == date) return null
            val detached = t.copy(id = 0, date = date, repeat = null, repeatUntil = null, skipDates = emptySet(), fromId = t.id)
            val detachedId = dao.insert(detached)
            val savedDetached = detached.copy(id = detachedId)
            removeSingleOccurrence(t, target, extraChanged = listOf(savedDetached))
            return Undo(listOf(t), listOf(detachedId), msg)
        }
        val moved = t.copy(date = date)
        dao.update(moved)
        changed(listOf(moved))
        return Undo(listOf(t), message = msg)
    }

    private suspend fun removeSingleOccurrence(t: Task, target: LocalDate, extraChanged: List<Task> = emptyList()) {
        if (target == t.date) {
            val next = t.nextActiveOccurrence(target)
            if (next == null) {
                dao.deleteIds(listOf(t.id))
                changed(extraChanged, listOf(t.id))
            } else {
                val updated = t.copy(date = next, skipDates = t.skipDates.filter { !it.isBefore(next) }.toSet())
                dao.update(updated)
                changed(listOf(updated) + extraChanged)
            }
        } else {
            val updated = t.copy(skipDates = t.skipDates + target)
            dao.update(updated)
            changed(listOf(updated) + extraChanged)
        }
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
