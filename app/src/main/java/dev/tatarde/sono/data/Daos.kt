package dev.tatarde.sono.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClassifyDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(events: List<ClassifyEventEntity>)

    @Query("SELECT * FROM classify_events WHERE ts >= :from AND ts < :to ORDER BY ts")
    suspend fun between(from: Long, to: Long): List<ClassifyEventEntity>

    @Query("SELECT * FROM classify_events WHERE ts >= :from AND ts < :to ORDER BY ts")
    fun observeBetween(from: Long, to: Long): Flow<List<ClassifyEventEntity>>

    @Query("DELETE FROM classify_events WHERE ts < :before")
    suspend fun deleteBefore(before: Long)

    @Query("DELETE FROM classify_events")
    suspend fun clear()
}

@Dao
interface NightDao {
    @Query("SELECT * FROM nights WHERE date = :date")
    suspend fun get(date: String): NightEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(night: NightEntity)

    @Query("SELECT * FROM nights ORDER BY date DESC")
    fun observeAll(): Flow<List<NightEntity>>

    @Query("DELETE FROM nights")
    suspend fun clear()
}

@Dao
interface CheckinDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(checkin: CheckinEntity)

    @Query("SELECT * FROM checkins WHERE date = :date")
    suspend fun get(date: String): CheckinEntity?

    @Query("SELECT * FROM checkins")
    fun observeAll(): Flow<List<CheckinEntity>>

    @Query("DELETE FROM checkins")
    suspend fun clear()
}
