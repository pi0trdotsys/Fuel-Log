package app.tankowanie.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries ORDER BY timeMs DESC, id DESC")
    fun all(): Flow<List<Entry>>

    @Upsert
    suspend fun save(entry: Entry): Long

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun delete(id: Long)
}

/** Jedna baza dla telefonu i Android Auto. Oba ekrany obserwują [EntryDao.all]. */
@Database(entities = [Entry::class], version = 2, autoMigrations = [AutoMigration(from = 1, to = 2)])
abstract class Journal : RoomDatabase() {
    abstract fun entries(): EntryDao

    companion object {
        @Volatile private var instance: Journal? = null

        fun dao(context: Context): EntryDao = (instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, Journal::class.java, "dziennik.db",
            ).build().also { instance = it }
        }).entries()
    }
}
