package com.wzbx.cinetrack.companion.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.wzbx.cinetrack.companion.HomeActivity
import com.wzbx.cinetrack.companion.R
import com.wzbx.cinetrack.companion.data.UpcomingMovie
import com.wzbx.cinetrack.companion.data.WatchlistClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 小组件渲染。
 *
 * RemoteViews 不能放 Compose，也不能在组件里发网络请求，
 * 所以流程是：后台读数据 → 拼 RemoteViews → updateAppWidget。
 */
object WidgetRenderer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refresh(context: Context) {
        scope.launch {
            val movie = WatchlistClient.load(context)
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, CountdownWidgetProvider::class.java)

            manager.getAppWidgetIds(component).forEach { widgetId ->
                manager.updateAppWidget(widgetId, buildViews(context, movie))
            }
        }
    }

    private fun buildViews(context: Context, movie: UpcomingMovie): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_countdown)
        val days = movie.releaseDate?.let { ChronoUnit.DAYS.between(LocalDate.now(), it).toInt() }

        views.setTextViewText(R.id.widgetTitle, movie.title)
        views.setTextViewText(
            R.id.widgetCountdown,
            when {
                days == null -> "日期待定"
                days <= 0 -> "今天上映"
                else -> "还有 $days 天"
            }
        )
        views.setTextViewText(R.id.widgetDate, movie.releaseDate?.toString() ?: "—")
        views.setTextViewText(
            R.id.widgetSource,
            if (movie.fromMainApp) "来自影迹看单" else "内置示例"
        )
        views.setOnClickPendingIntent(R.id.widgetRoot, clickIntent(context, movie))
        return views
    }

    /**
     * 点小组件：有主 App 且知道影片 id 就打开主 App 的详情页，
     * 否则打开伴生模块自己的页面（没装主 App 也不能点完没反应）。
     */
    private fun clickIntent(context: Context, movie: UpcomingMovie): PendingIntent {
        val intent = if (movie.fromMainApp && movie.movieId != null) {
            Intent().apply {
                setClassName(MAIN_PACKAGE, MAIN_ACTIVITY)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_MOVIE_ID, movie.movieId)
            }
        } else {
            Intent(context, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        return PendingIntent.getActivity(
            context,
            (movie.movieId ?: 0L).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private const val MAIN_PACKAGE = "com.wzbx.cinetrack"
    private const val MAIN_ACTIVITY = "com.wzbx.cinetrack.MainActivity"
    private const val EXTRA_MOVIE_ID = "extra_movie_id"
}
