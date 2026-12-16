package com.wzbx.cinetrack.companion.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** 小组件要展示的「下一部待映影片」。 */
data class UpcomingMovie(
    /** TMDB 影片 id；来自内置示例或数据异常时为 null。 */
    val movieId: Long?,
    val title: String,
    val releaseDate: LocalDate?,
    /** true 表示数据来自主 App，false 表示用的是内置示例。 */
    val fromMainApp: Boolean
)

/**
 * 看单数据读取。
 *
 * 优先读主 App 暴露的 ContentProvider；读不到（没装主 App、看单为空、权限异常）
 * 就回落到内置示例，保证小组件永远有内容、不会白屏。
 */
object WatchlistClient {

    private const val WATCHLIST_URI = "content://com.wzbx.cinetrack.provider/watchlist"

    suspend fun load(context: Context): UpcomingMovie = withContext(Dispatchers.IO) {
        readFromMainApp(context) ?: fallback()
    }

    /** 给界面用：Activity 里直接调用，内部切到后台线程。 */
    fun loadBlocking(context: Context): UpcomingMovie = runBlocking { load(context) }

    private fun readFromMainApp(context: Context): UpcomingMovie? = try {
        context.contentResolver.query(Uri.parse(WATCHLIST_URI), null, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndex("movie_id")
            val titleIndex = cursor.getColumnIndex("title")
            val dateIndex = cursor.getColumnIndex("release_date")
            if (titleIndex < 0) return null

            val today = LocalDate.now()
            val all = mutableListOf<UpcomingMovie>()
            while (cursor.moveToNext()) {
                val movieId = if (idIndex >= 0) cursor.getLong(idIndex) else null
                val title = cursor.getString(titleIndex) ?: continue
                val date = if (dateIndex >= 0) parseDate(cursor.getString(dateIndex)) else null
                all += UpcomingMovie(movieId, title, date, fromMainApp = true)
            }

            // 优先取「今天及以后」里最近的一部；都在过去就退回最早加入的那部。
            val upcoming = all.filter { item ->
                item.releaseDate != null && !item.releaseDate.isBefore(today)
            }
            upcoming.minByOrNull { item -> item.releaseDate!! } ?: all.firstOrNull()
        }
    } catch (error: Throwable) {
        // 主 App 没装、被卸载、Provider 崩溃都走这里，交给 fallback 兜底。
        null
    }

    private fun parseDate(value: String?): LocalDate? =
        value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun fallback() = UpcomingMovie(
        movieId = null,
        title = "沙丘：第三部",
        releaseDate = LocalDate.now().plusDays(12),
        fromMainApp = false
    )
}
