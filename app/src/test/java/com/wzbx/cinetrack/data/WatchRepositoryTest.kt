package com.wzbx.cinetrack.data

import com.wzbx.cinetrack.data.local.MovieEntity
import com.wzbx.cinetrack.data.local.ReminderLogEntity
import com.wzbx.cinetrack.data.local.SearchHistoryEntity
import com.wzbx.cinetrack.data.local.WatchDao
import com.wzbx.cinetrack.data.local.WatchEntryEntity
import com.wzbx.cinetrack.data.local.WatchItem
import com.wzbx.cinetrack.data.local.WatchStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 看单仓库层单元测试。
 *
 * 用内存里的 FakeWatchDao 代替 Room，只测仓库的业务规则（状态流转、
 * 重复加入、评分备注、搜索历史等），不启动 Android 也不碰数据库。
 */
class WatchRepositoryTest {

    private lateinit var dao: FakeWatchDao
    private lateinit var repository: WatchRepository

    @Before
    fun setUp() {
        dao = FakeWatchDao()
        repository = WatchRepository(dao)
    }

    private fun movie(id: Long) = MovieEntity(id = id, title = "Movie $id")

    @Test
    fun `首次加入看单状态为想看`() = runBlocking {
        repository.addToWatchlist(movie(1))

        val entry = repository.findEntry(1)
        assertNotNull(entry)
        assertEquals(WatchStatus.WANT, entry!!.status)
        assertTrue(dao.movies.containsKey(1L))
    }

    @Test
    fun `重复加入不会产生重复记录且保留原状态`() = runBlocking {
        repository.addToWatchlist(movie(1))
        val id = repository.findEntry(1)!!.id
        repository.advanceStatus(id, WatchStatus.WANT)

        repository.addToWatchlist(movie(1))

        val items = repository.observeWatchlist().first()
        assertEquals(1, items.size)
        assertEquals(WatchStatus.WATCHING, items[0].entry.status)
    }

    @Test
    fun `状态按想看在看看过循环`() = runBlocking {
        repository.addToWatchlist(movie(1))
        val id = repository.findEntry(1)!!.id

        repository.advanceStatus(id, WatchStatus.WANT)
        assertEquals(WatchStatus.WATCHING, repository.findEntry(1)!!.status)

        repository.advanceStatus(id, WatchStatus.WATCHING)
        assertEquals(WatchStatus.WATCHED, repository.findEntry(1)!!.status)

        repository.advanceStatus(id, WatchStatus.WATCHED)
        assertEquals(WatchStatus.WANT, repository.findEntry(1)!!.status)
    }

    @Test
    fun `从看单进入详情返回后标记为看过`() = runBlocking {
        repository.addToWatchlist(movie(1))

        repository.markWatchedIfInList(1)

        assertEquals(WatchStatus.WATCHED, repository.findEntry(1)!!.status)
    }

    @Test
    fun `不在看单里的影片不会被标记为看过`() = runBlocking {
        repository.markWatchedIfInList(99)

        assertTrue(dao.entries.isEmpty())
    }

    @Test
    fun `已经是看过的影片不会被重复改写更新时间`() = runBlocking {
        dao.upsertMovies(listOf(movie(1)))
        dao.upsertEntry(
            WatchEntryEntity(
                id = 1,
                movieId = 1,
                status = WatchStatus.WATCHED,
                addedAt = 100,
                updatedAt = 200
            )
        )

        repository.markWatchedIfInList(1)

        assertEquals(200L, repository.findEntry(1)!!.updatedAt)
    }

    @Test
    fun `保存评分和备注写回看单`() = runBlocking {
        repository.addToWatchlist(movie(1))

        repository.updateRatingAndNote(1, 4.5, "很好看")

        val entry = repository.findEntry(1)!!
        assertEquals(4.5, entry.rating!!, 0.001)
        assertEquals("很好看", entry.note)
    }

    @Test
    fun `不在看单里的影片不会被写入评分`() = runBlocking {
        repository.updateRatingAndNote(99, 5.0, "不在看单")

        assertNull(repository.findEntry(99))
        assertTrue(dao.entries.isEmpty())
    }

    @Test
    fun `observeWatched 只返回看过的影片`() = runBlocking {
        repository.addToWatchlist(movie(1))
        repository.addToWatchlist(movie(2))
        repository.addToWatchlist(movie(3))
        repository.markWatchedIfInList(2)

        val watched = repository.observeWatched().first()

        assertEquals(1, watched.size)
        assertEquals(2L, watched[0].movie.id)
    }

    @Test
    fun `搜索历史去除首尾空格并去重`() = runBlocking {
        repository.saveSearchHistory("  Dune ")
        repository.saveSearchHistory("Dune")
        repository.saveSearchHistory("沙丘")

        val history = repository.observeSearchHistory().first()

        assertEquals(2, history.size)
        assertEquals(setOf("Dune", "沙丘"), history.map { it.keyword }.toSet())
    }

    @Test
    fun `空白关键词不会写入搜索历史`() = runBlocking {
        repository.saveSearchHistory("   ")

        assertTrue(repository.observeSearchHistory().first().isEmpty())
    }

    @Test
    fun `清空搜索历史后不再返回任何记录`() = runBlocking {
        repository.saveSearchHistory("Dune")
        repository.clearSearchHistory()

        assertTrue(repository.observeSearchHistory().first().isEmpty())
    }
}

/**
 * 内存版 WatchDao。
 *
 * 只实现仓库层用到的行为；真正 SQL 查询（LIMIT 10、日期比较等）由 Room
 * 在真机上执行，这里只验证仓库对 DAO 的调用顺序和返回值处理。
 */
private class FakeWatchDao : WatchDao {

    val movies = mutableMapOf<Long, MovieEntity>()
    val entries = mutableListOf<WatchEntryEntity>()
    val history = mutableMapOf<String, SearchHistoryEntity>()
    private val entryFlow = MutableStateFlow<List<WatchEntryEntity>>(emptyList())
    private var nextId = 1L

    override suspend fun upsertMovies(movies: List<MovieEntity>) {
        movies.forEach { this.movies[it.id] = it }
    }

    override suspend fun upsertEntry(entry: WatchEntryEntity): Long {
        val id = if (entry.id == 0L) nextId++ else entry.id
        val saved = entry.copy(id = id)
        entries.removeAll { it.id == saved.id || it.movieId == saved.movieId }
        entries.add(saved)
        entryFlow.value = entries.toList()
        return id
    }

    override suspend fun findEntry(movieId: Long): WatchEntryEntity? =
        entries.firstOrNull { it.movieId == movieId }

    override fun observeWatchlistMovieIds(): Flow<List<Long>> =
        entryFlow.map { list -> list.map { it.movieId } }

    override fun observeWatchlist(): Flow<List<WatchItem>> =
        entryFlow.map { list ->
            list.map { entry -> WatchItem(entry, movies.getValue(entry.movieId)) }
        }

    override suspend fun updateStatus(id: Long, status: WatchStatus, now: Long) {
        val index = entries.indexOfFirst { it.id == id }
        if (index >= 0) {
            entries[index] = entries[index].copy(status = status, updatedAt = now)
            entryFlow.value = entries.toList()
        }
    }

    override suspend fun updateRatingAndNote(movieId: Long, rating: Double?, note: String, now: Long) {
        val index = entries.indexOfFirst { it.movieId == movieId }
        if (index >= 0) {
            entries[index] = entries[index].copy(rating = rating, note = note, updatedAt = now)
            entryFlow.value = entries.toList()
        }
    }

    override suspend fun removeByMovieId(movieId: Long) {
        entries.removeAll { it.movieId == movieId }
        entryFlow.value = entries.toList()
    }

    override suspend fun findUpcoming(fromDay: String, toDay: String): List<MovieEntity> = emptyList()

    override suspend fun reminderCount(movieId: Long, day: String): Int = 0

    override suspend fun insertReminderLog(log: ReminderLogEntity) = Unit

    override suspend fun upsertSearchHistory(item: SearchHistoryEntity) {
        history[item.keyword] = item
    }

    override fun observeSearchHistory(): Flow<List<SearchHistoryEntity>> =
        flowOf(history.values.sortedByDescending { it.searchedAt }.take(10))

    override suspend fun clearSearchHistory() {
        history.clear()
    }
}
