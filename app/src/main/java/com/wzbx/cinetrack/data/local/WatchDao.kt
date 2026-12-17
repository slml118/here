package com.wzbx.cinetrack.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMovies(movies: List<MovieEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: WatchEntryEntity): Long

    @Query("SELECT * FROM watch_entries WHERE movieId = :movieId LIMIT 1")
    suspend fun findEntry(movieId: Long): WatchEntryEntity?

    @Query("SELECT movieId FROM watch_entries")
    fun observeWatchlistMovieIds(): Flow<List<Long>>

    @Transaction
    @Query("SELECT * FROM watch_entries ORDER BY updatedAt DESC")
    fun observeWatchlist(): Flow<List<WatchItem>>

    @Query("UPDATE watch_entries SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun updateStatus(id: Long, status: WatchStatus, now: Long)

    @Query("UPDATE watch_entries SET rating = :rating, note = :note, updatedAt = :now WHERE movieId = :movieId")
    suspend fun updateRatingAndNote(movieId: Long, rating: Double?, note: String, now: Long)

    @Query("DELETE FROM watch_entries WHERE movieId = :movieId")
    suspend fun removeByMovieId(movieId: Long)

    /**
     * 找出看单里「还没看过、且在上映窗口内」的影片。
     *
     * 日期存的是 yyyy-MM-dd 字符串，交给 SQLite 的 date() 函数比较，
     * 比在 Kotlin 里自己解析更省事，也能用上索引。
     */
    @Query(
        """
        SELECT m.* FROM movies m
        INNER JOIN watch_entries w ON w.movieId = m.id
        WHERE w.status != 'WATCHED'
          AND m.releaseDate IS NOT NULL
          AND date(m.releaseDate) BETWEEN date(:fromDay) AND date(:toDay)
        ORDER BY date(m.releaseDate) ASC
        """
    )
    suspend fun findUpcoming(fromDay: String, toDay: String): List<MovieEntity>

    @Query("SELECT COUNT(*) FROM reminder_log WHERE movieId = :movieId AND notifiedOn = :day")
    suspend fun reminderCount(movieId: Long, day: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReminderLog(log: ReminderLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistory(item: SearchHistoryEntity)

    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 10")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}
