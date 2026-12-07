package dev.tatarde.sono.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ClassifyEventEntity::class, NightEntity::class, CheckinEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class SonoDb : RoomDatabase() {
    abstract fun classify(): ClassifyDao
    abstract fun nights(): NightDao
    abstract fun checkins(): CheckinDao

    companion object {
        @Volatile private var instance: SonoDb? = null

        fun get(ctx: Context): SonoDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, SonoDb::class.java, "sono.db")
                .build().also { instance = it }
        }
    }
}
