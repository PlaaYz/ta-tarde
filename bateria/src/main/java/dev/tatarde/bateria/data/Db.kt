package dev.tatarde.bateria.data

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
import dev.tatarde.bateria.domain.Interval
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "intervals")
data class IntervalEntity(
    @PrimaryKey val start: Long,
    val end: Long,
    val levelStart: Int,
    val levelEnd: Int,
    val charging: Boolean,
    val screenOnMs: Long,
) {
    fun toDomain() = Interval(start, end, levelStart, levelEnd, charging, screenOnMs)
}

@Entity(tableName = "app_use", primaryKeys = ["intervalStart", "pkg"])
data class AppUseEntity(
    val intervalStart: Long,
    val pkg: String,
    val fgMs: Long,
    val bgMs: Long,
    val bgOffMs: Long,
)

data class AppTotal(val pkg: String, val fgMs: Long, val bgMs: Long, val bgOffMs: Long)

@Dao
interface BatteryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(i: IntervalEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertApps(a: List<AppUseEntity>)

    @Query("SELECT * FROM intervals WHERE `end` > :from ORDER BY start")
    fun observeSince(from: Long): Flow<List<IntervalEntity>>

    @Query(
        "SELECT pkg, SUM(fgMs) AS fgMs, SUM(bgMs) AS bgMs, SUM(bgOffMs) AS bgOffMs FROM app_use " +
            "WHERE intervalStart >= :from AND intervalStart < :to GROUP BY pkg ORDER BY SUM(fgMs) + SUM(bgMs) DESC",
    )
    fun observeApps(from: Long, to: Long): Flow<List<AppTotal>>

    @Query("DELETE FROM intervals WHERE start < :before") suspend fun pruneIntervals(before: Long)
    @Query("DELETE FROM app_use WHERE intervalStart < :before") suspend fun pruneApps(before: Long)
}

@Database(entities = [IntervalEntity::class, AppUseEntity::class], version = 1, exportSchema = false)
abstract class BatteryDb : RoomDatabase() {
    abstract fun dao(): BatteryDao

    companion object {
        @Volatile private var instance: BatteryDb? = null
        fun get(ctx: Context): BatteryDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, BatteryDb::class.java, "bateria.db").build()
                .also { instance = it }
        }
    }
}
