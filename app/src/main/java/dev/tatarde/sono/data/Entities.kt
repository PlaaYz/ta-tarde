package dev.tatarde.sono.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "classify_events")
data class ClassifyEventEntity(
    @PrimaryKey val ts: Long,
    val confidence: Int,
    val motion: Int,
    val light: Int,
)

/** [date] is the night's end date, yyyy-MM-dd. [source] is a [dev.tatarde.sono.domain.NightSource] name. */
@Entity(tableName = "nights")
data class NightEntity(
    @PrimaryKey val date: String,
    val start: Long,
    val end: Long,
    val source: String,
)

@Entity(tableName = "checkins")
data class CheckinEntity(
    @PrimaryKey val date: String,
    val rating: Int,
    val caffeine: Boolean,
    val alcohol: Boolean,
    val screen: Boolean,
    val exercise: Boolean,
    val nap: Boolean,
    val note: String,
)
