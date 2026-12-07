package com.wzbx.cinetrack.companion.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle

/**
 * 桌面小组件入口。
 *
 * 只负责接收系统回调，真正的渲染交给 [WidgetRenderer]，
 * 避免在 onUpdate 里做数据库/Provider 查询。
 */
class CountdownWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetRenderer.refresh(context)
        WidgetScheduler.schedule(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        WidgetRenderer.refresh(context)
    }

    override fun onEnabled(context: Context) {
        WidgetScheduler.schedule(context)
        WidgetRenderer.refresh(context)
    }
}
