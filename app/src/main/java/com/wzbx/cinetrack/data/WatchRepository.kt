package com.wzbx.cinetrack.data

import com.wzbx.cinetrack.data.local.MovieEntity
import com.wzbx.cinetrack.data.local.SearchHistoryEntity
import com.wzbx.cinetrack.data.local.WatchDao
import com.wzbx.cinetrack.data.local.WatchEntryEntity
import com.wzbx.cinetrack.data.local.WatchItem
import com.wzbx.cinetrack.data.local.WatchStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 看单仓库：界面只跟它打交道，不直接碰 DAO 和 Room。
 */
class WatchRepository(private val dao: WatchDao) {

    fun observeWatchlist(): Flow<List<WatchItem>> = dao.observeWatchlist()

    /** 只看「看过」的记录，年度报告的数据源。 */
    fun observeWatched(): Flow<List<WatchItem>> =
        dao.observeWatchlist().map { items ->
            items.filter { it.entry.status == WatchStatus.WATCHED }
        }

    fun observeWatchlistMovieIds(): Flow<List<Long>> = dao.observeWatchlistMovieIds()

    suspend fun isInWatchlist(movieId: Long): Boolean = dao.findEntry(movieId) != null

    suspend fun findEntry(movieId: Long): WatchEntryEntity? = dao.findEntry(movieId)

    /** 给看单里的影片打分和写备注；不在看单里就不处理。 */
    suspend fun updateRatingAndNote(movieId: Long, rating: Double?, note: String) {
        if (dao.findEntry(movieId) == null) return
        dao.updateRatingAndNote(movieId, rating, note, System.currentTimeMillis())
    }

    /**
     * 加入看单。
     *
     * 先 upsert 影片行，再写看单——因为 watch_entries 有外键指向 movies，
     * 顺序反了会直接触发外键约束失败。
     */
    suspend fun addToWatchlist(movie: MovieEntity) {
        dao.upsertMovies(listOf(movie))

        val now = System.currentTimeMillis()
        val existing = dao.findEntry(movie.id)
        val entry = existing?.copy(updatedAt = now)
            ?: WatchEntryEntity(
                movieId = movie.id,
                status = WatchStatus.WANT,
                addedAt = now,
                updatedAt = now
            )
        dao.upsertEntry(entry)
    }

    suspend fun removeFromWatchlist(movieId: Long) {
        dao.removeByMovieId(movieId)
    }

    /** 搜索历史：同一关键词只保留一条，最新的排前面，最多 10 条。 */
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>> = dao.observeSearchHistory()

    suspend fun saveSearchHistory(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        dao.upsertSearchHistory(
            SearchHistoryEntity(keyword = trimmed, searchedAt = System.currentTimeMillis())
        )
    }

    suspend fun clearSearchHistory() = dao.clearSearchHistory()

    /** 状态按 想看 → 在看 → 看过 → 想看 循环，按钮点一下就推进一格。 */
    suspend fun advanceStatus(id: Long, current: WatchStatus) {
        val next = when (current) {
            WatchStatus.WANT -> WatchStatus.WATCHING
            WatchStatus.WATCHING -> WatchStatus.WATCHED
            WatchStatus.WATCHED -> WatchStatus.WANT
        }
        dao.updateStatus(id, next, System.currentTimeMillis())
    }

    /**
     * 从看单点进详情、看完返回后调用：把状态直接改成「看过」。
     *
     * 不在看单里就不动；已经是「看过」就不重复写，避免覆盖更新时间。
     */
    suspend fun markWatchedIfInList(movieId: Long) {
        val entry = dao.findEntry(movieId) ?: return
        if (entry.status == WatchStatus.WATCHED) return
        dao.updateStatus(entry.id, WatchStatus.WATCHED, System.currentTimeMillis())
    }
}
