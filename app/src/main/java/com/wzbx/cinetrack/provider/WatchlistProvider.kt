package com.wzbx.cinetrack.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import androidx.sqlite.db.SimpleSQLiteQuery
import com.wzbx.cinetrack.data.local.CineTrackDatabase

/**
 * 给伴生模块用的只读看单接口。
 *
 * 两个 APK 各自有独立的私有目录，数据库不能直接共享，
 * 所以由主 App 暴露一个 ContentProvider，伴生模块通过 ContentResolver 查询。
 * 只实现 query()，其余写操作直接抛异常——数据只能由主 App 自己改。
 */
class WatchlistProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val context = context ?: return null

        val sql = """
            SELECT m.id        AS movie_id,
                   m.title     AS title,
                   m.releaseDate AS release_date,
                   m.posterPath  AS poster_path,
                   w.status    AS status
            FROM movies m
            INNER JOIN watch_entries w ON w.movieId = m.id
            ORDER BY w.updatedAt DESC
        """.trimIndent()

        return CineTrackDatabase.get(context).query(SimpleSQLiteQuery(sql))
    }

    override fun getType(uri: Uri): String = "vnd.android.cursor.dir/vnd.cinetrack.watchlist"

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("看单只能由主 App 写入")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("看单只能由主 App 写入")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("看单只能由主 App 写入")

    companion object {
        const val AUTHORITY = "com.wzbx.cinetrack.provider"
        const val URI_WATCHLIST = "content://$AUTHORITY/watchlist"
    }
}
