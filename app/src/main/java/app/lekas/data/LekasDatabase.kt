package app.lekas.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [Task::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class LekasDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao

    companion object {
        @Volatile private var instance: LekasDatabase? = null

        fun get(context: Context): LekasDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, LekasDatabase::class.java, "lekas.db")
                .build().also { instance = it }
        }
    }
}
