package app.lekas.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE done = 0")
    fun observeOpen(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE done = 1 ORDER BY doneAt DESC")
    fun observeDone(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE done = 0")
    suspend fun open(): List<Task>

    @Query("SELECT * FROM tasks WHERE done = 1 ORDER BY doneAt DESC")
    suspend fun done(): List<Task>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): Task?

    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Update
    suspend fun updateAll(tasks: List<Task>)

    @Upsert
    suspend fun upsertAll(tasks: List<Task>)

    @Query("DELETE FROM tasks WHERE id IN (:ids)")
    suspend fun deleteIds(ids: List<Long>)

    @Query("DELETE FROM tasks WHERE done = 1")
    suspend fun clearDone()

    @Query("DELETE FROM tasks WHERE done = 1 AND doneAt < :before")
    suspend fun pruneDone(before: Long)
}
