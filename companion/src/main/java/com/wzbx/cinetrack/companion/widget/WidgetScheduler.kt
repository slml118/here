package com.wzbx.cinetrack.companion.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * 小组件定时刷新。
 *
 * updatePeriodMillis 最小 30 分钟且在很多机型上不生效，
 * 所以真正靠 WorkManager 每 6 小时刷一次，跨天再由 DateChangeReceiver 补一次。
 */
object WidgetScheduler {

    private const val WORK_NAME = "widget_refresh"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}

class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        WidgetRenderer.refresh(applicationContext)
        return Result.success()
    }
}
