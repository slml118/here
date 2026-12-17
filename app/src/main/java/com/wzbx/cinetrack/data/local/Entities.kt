package com.wzbx.cinetrack.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** 看单状态。 */
enum class WatchStatus(val label: String) {
    WANT("想看"),
    WATCHING("在看"),
    WATCHED("看过")
}

/**
 * 影片表。
 *
 * 主键直接用 TMDB 的 id，重复加入同一部片不会产生两条记录。
 */
@Entity(tableName = "movies")
data class MovieEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val overview: String = "",
    /** 上映日期，yyyy-MM-dd；未知时为空。 */
    val releaseDate: String? = null,
    val runtimeMinutes: Int = 0,
    /** 类型用逗号分隔，阶段 C 再决定要不要拆成关联表。 */
    val genres: String = "",
    val voteAverage: Double = 0.0,
    val posterPath: String? = null
)

/**
 * 看单表。
 *
 * 一部影片在看单里只允许有一条记录（movieId 唯一），
 * 状态变化是更新而不是再插一条。
 */
@Entity(
    tableName = "watch_entries",
    foreignKeys = [
        ForeignKey(
            entity = MovieEntity::class,
            parentColumns = ["id"],
            childColumns = ["movieId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["movieId"], unique = true), Index("status")]
)
data class WatchEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val movieId: Long,
    val status: WatchStatus,
    val rating: Double? = null,
    val note: String = "",
    val addedAt: Long,
    val updatedAt: Long
)

/**
 * 提醒发送记录。
 *
 * 作用只有一个：同一部片同一天只提醒一次。
 * Worker 是「至少执行一次」的，没有这张表，改个系统时间或重试就会重复弹通知。
 */
@Entity(
    tableName = "reminder_log",
    indices = [Index(value = ["movieId", "notifiedOn"], unique = true)]
)
data class ReminderLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val movieId: Long,
    /** 发送日期，yyyy-MM-dd。 */
    val notifiedOn: String,
    val createdAt: Long
)

/**
 * 搜索历史。
 *
 * 关键词直接做主键：重复搜索同一个词只更新时间、不会出现两条。
 */
@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val keyword: String,
    val searchedAt: Long
)

/** 看单条目 + 影片信息，界面直接消费这个对象。 */
data class WatchItem(
    @Embedded val entry: WatchEntryEntity,
    @Relation(parentColumn = "movieId", entityColumn = "id")
    val movie: MovieEntity
)
