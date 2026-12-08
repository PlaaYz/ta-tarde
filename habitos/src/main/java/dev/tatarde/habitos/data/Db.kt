package dev.tatarde.habitos.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** [dev.tatarde.habitos.domain.HabitType] name */
    val type: String,
    /** yyyy-MM-dd; a QUIT habit counts clean days from here */
    val start: String,
    val archived: Boolean = false,
)

/** BUILD: a day it was done. QUIT: a day he slipped. */
@Entity(tableName = "marks", primaryKeys = ["habitId", "date"])
data class MarkEntity(val habitId: Long, val date: String)

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE archived = 0 ORDER BY id")
    fun observeActive(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE archived = 0 AND type = 'BUILD'")
    suspend fun activeBuild(): List<HabitEntity>

    @Insert suspend fun insert(h: HabitEntity): Long
    @Update suspend fun update(h: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM marks WHERE habitId = :id") suspend fun deleteMarks(id: Long)

    @Query("SELECT * FROM marks") fun observeMarks(): Flow<List<MarkEntity>>
    @Query("SELECT COUNT(*) FROM marks WHERE habitId = :id AND date = :date") suspend fun hasMark(id: Long, date: String): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun mark(m: MarkEntity)
    @Query("DELETE FROM marks WHERE habitId = :id AND date = :date") suspend fun unmark(id: Long, date: String)
}

@Database(entities = [HabitEntity::class, MarkEntity::class], version = 1, exportSchema = false)
abstract class HabitDb : RoomDatabase() {
    abstract fun dao(): HabitDao

    companion object {
        @Volatile private var instance: HabitDb? = null
        fun get(ctx: Context): HabitDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, HabitDb::class.java, "habitos.db").build()
                .also { instance = it }
        }
    }
}
