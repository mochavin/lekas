package app.lekas.data

import app.lekas.domain.Format
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

private class FakeTaskDao : TaskDao {
    private var nextId = 1L
    private val store = MutableStateFlow<Map<Long, Task>>(emptyMap())

    override fun observeOpen(): Flow<List<Task>> = store.map { m -> m.values.filter { !it.done } }
    override fun observeDone(): Flow<List<Task>> = store.map { m -> m.values.filter { it.done }.sortedByDescending { it.doneAt ?: 0 } }
    override suspend fun open(): List<Task> = store.value.values.filter { !it.done }
    override suspend fun done(): List<Task> = store.value.values.filter { it.done }.sortedByDescending { it.doneAt ?: 0 }
    override suspend fun get(id: Long): Task? = store.value[id]
    override suspend fun insert(task: Task): Long {
        val id = if (task.id == 0L) nextId++ else task.id
        store.value = store.value + (id to task.copy(id = id))
        return id
    }
    override suspend fun update(task: Task) { store.value = store.value + (task.id to task) }
    override suspend fun updateAll(tasks: List<Task>) { store.value = store.value + tasks.associateBy { it.id } }
    override suspend fun upsertAll(tasks: List<Task>) { store.value = store.value + tasks.associateBy { it.id } }
    override suspend fun deleteIds(ids: List<Long>) { store.value = store.value - ids.toSet() }
    override suspend fun clearDone() { store.value = store.value.filterValues { !it.done } }
    override suspend fun pruneDone(before: Long) { store.value = store.value.filterValues { !it.done || (it.doneAt ?: Long.MAX_VALUE) >= before } }

    fun all(): List<Task> = store.value.values.toList()
}

class TaskRepositoryTest {
    private val tue1 = LocalDate.of(2026, 12, 1)
    private val tue2 = LocalDate.of(2026, 12, 8)
    private val tue3 = LocalDate.of(2026, 12, 15)

    @Test fun deleteThisOnlyOnPrimaryAdvancesToNextAndUndoRestores() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(Task(title = "Sync", date = tue1, repeat = Repeat.Weekly(DayOfWeek.TUESDAY)))

        val undo = repo.delete(added.id, tue1, RecurrenceScope.THIS_ONLY)
        assertEquals(tue2, repo.get(added.id)?.date)

        repo.undo(undo!!)
        assertEquals(tue1, repo.get(added.id)?.date)
    }

    @Test fun deleteThisOnlyOnFutureAddsSkipDate() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(Task(title = "Sync", date = tue1, repeat = Repeat.Weekly(DayOfWeek.TUESDAY)))

        repo.delete(added.id, tue2, RecurrenceScope.THIS_ONLY)
        val after = repo.get(added.id)!!
        assertEquals(tue1, after.date)
        assertEquals(setOf(tue2), after.skipDates)
    }

    @Test fun deleteThisAndFollowingOnFutureTruncatesSeries() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(Task(title = "Sync", date = tue1, repeat = Repeat.Weekly(DayOfWeek.TUESDAY)))

        val undo = repo.delete(added.id, tue2, RecurrenceScope.THIS_AND_FOLLOWING)
        val after = repo.get(added.id)!!
        assertEquals(tue1, after.date)
        assertEquals(tue2.minusDays(1), after.repeatUntil)

        repo.undo(undo!!)
        assertNull(repo.get(added.id)!!.repeatUntil)
    }

    @Test fun deleteThisAndFollowingOnPrimaryDeletesSeries() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(Task(title = "Sync", date = tue1, repeat = Repeat.Weekly(DayOfWeek.TUESDAY)))

        repo.delete(added.id, tue1, RecurrenceScope.THIS_AND_FOLLOWING)
        assertNull(repo.get(added.id))
    }

    @Test fun editThisOnlyDetachesSingleOccurrence() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(Task(title = "Sync", date = tue1, repeat = Repeat.Weekly(DayOfWeek.TUESDAY)))

        val undo = repo.save(added.copy(title = "Special sync", date = tue2), tue2, RecurrenceScope.THIS_ONLY)
        val open = repo.openList()
        assertEquals(2, open.size)
        val original = open.first { it.id == added.id }
        val detached = open.first { it.id != added.id }
        assertEquals(setOf(tue2), original.skipDates)
        assertEquals("Special sync", detached.title)
        assertNull(detached.repeat)

        repo.undo(undo!!)
        assertEquals(1, repo.openList().size)
        assertTrue(repo.get(added.id)!!.skipDates.isEmpty())
    }

    @Test fun editThisAndFollowingOnFutureSplitsSeries() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(Task(title = "Sync", date = tue1, repeat = Repeat.Weekly(DayOfWeek.TUESDAY)))

        val undo = repo.save(
            added.copy(title = "New Sync", date = tue2, repeat = Repeat.Weekly(DayOfWeek.WEDNESDAY)),
            tue2,
            RecurrenceScope.THIS_AND_FOLLOWING,
        )
        val open = repo.openList()
        assertEquals(2, open.size)
        val original = open.first { it.id == added.id }
        val split = open.first { it.id != added.id }
        assertEquals(tue2.minusDays(1), original.repeatUntil)
        assertEquals("New Sync", split.title)
        assertEquals(Repeat.Weekly(DayOfWeek.WEDNESDAY), split.repeat)

        repo.undo(undo!!)
        assertEquals(1, repo.openList().size)
        assertNull(repo.get(added.id)!!.repeatUntil)
    }

    @Test fun completeFutureOccurrenceAddsSkipAndReopenRestores() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(Task(title = "Sync", date = tue1, repeat = Repeat.Weekly(DayOfWeek.TUESDAY)))

        repo.complete(added.id, tue2)
        val original = repo.get(added.id)!!
        assertEquals(tue1, original.date)
        assertEquals(setOf(tue2), original.skipDates)
        val history = dao.all().first { it.done }
        assertEquals(tue2, history.date)

        repo.reopen(history.id)
        assertTrue(repo.get(added.id)!!.skipDates.isEmpty())
        assertNull(dao.get(history.id))
    }

    @Test fun completeLastOccurrenceBeforeUntilFinishesSeries() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(
            Task(title = "Sync", date = tue1, repeat = Repeat.Weekly(DayOfWeek.TUESDAY), repeatUntil = tue1)
        )

        val undo = repo.complete(added.id, tue1)
        val after = repo.get(added.id)!!
        assertTrue(after.done)
        assertNull(after.repeat)

        repo.undo(undo!!)
        val restored = repo.get(added.id)!!
        assertTrue(!restored.done)
        assertNotNull(restored.repeat)
    }

    @Test fun completeSkipsAlreadySkippedFutureDate() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(
            Task(title = "Sync", date = tue1, repeat = Repeat.Weekly(DayOfWeek.TUESDAY), skipDates = setOf(tue2))
        )

        repo.complete(added.id, tue1)
        assertEquals(tue3, repo.get(added.id)!!.date)
    }

    @Test fun descriptionPersistedOnEditCompleteAndUndo() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(Task(title = "Buy milk", description = "Oat milk, 2 cartons", date = tue1))
        assertEquals("Oat milk, 2 cartons", repo.get(added.id)?.description)

        val undo = repo.save(added.copy(description = "Almond milk"))
        assertEquals("Almond milk", repo.get(added.id)?.description)

        repo.undo(undo!!)
        assertEquals("Oat milk, 2 cartons", repo.get(added.id)?.description)
    }

    @Test fun descriptionPreservedAcrossRecurringCompletion() = runBlocking {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao) { tue1 }
        val added = repo.add(
            Task(title = "Sync", description = "Check metrics\nShare blockers", date = tue1, repeat = Repeat.Weekly(DayOfWeek.TUESDAY))
        )

        repo.complete(added.id, tue1)
        val next = repo.get(added.id)!!
        val history = dao.all().first { it.done }
        assertEquals("Check metrics\nShare blockers", next.description)
        assertEquals("Check metrics\nShare blockers", history.description)
        assertEquals("Check metrics Share blockers", Format.descriptionPreview(next.description))
    }
}
