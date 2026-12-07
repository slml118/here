package com.wzbx.cinetrack.companion.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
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
        return views
    }
}
