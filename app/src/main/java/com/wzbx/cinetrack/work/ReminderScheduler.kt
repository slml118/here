package com.wzbx.cinetrack.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.wzbx.cinetrack.notify.NotificationHelper
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * 提醒任务调度。
 *
 * 每天 20:00 跑一次；另外 App 启动时补跑一次，
 * 这样用户新装了 App 或者昨天没开机，也不会漏掉当天的提醒。
 */
object ReminderScheduler {

    private const val UNIQUE_DAILY = "release_reminder_daily"
    private const val UNIQUE_CATCH_UP = "release_reminder_catch_up"
    private const val REMIND_HOUR = 20

    fun schedule(context: Context) {
        NotificationHelper.ensureChannel(context)

        val manager = WorkManager.getInstance(context)

        val daily = PeriodicWorkRequestBuilder<ReleaseReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(millisUntilNextRemindTime(), TimeUnit.MILLISECONDS)
            .build()
        manager.enqueueUniquePeriodicWork(
            UNIQUE_DAILY,
            ExistingPeriodicWorkPolicy.UPDATE,
            daily
        )

        val catchUp = OneTimeWorkRequestBuilder<ReleaseReminderWorker>().build()
        manager.enqueueUniqueWork(UNIQUE_CATCH_UP, ExistingWorkPolicy.KEEP, catchUp)
    }

    /**
     * 用户改了提醒天数后立刻重跑一次，不用等到第二天 20:00。
     * 同一天已经提醒过的影片由 reminder_log 挡住，不会重复通知。
     */
    fun triggerCheck(context: Context) {
        NotificationHelper.ensureChannel(context)
        val request = OneTimeWorkRequestBuilder<ReleaseReminderWorker>().build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_CATCH_UP, ExistingWorkPolicy.REPLACE, request)
    }

    /** 距离下一个 20:00 还有多少毫秒。 */
    private fun millisUntilNextRemindTime(): Long {
        val now = LocalDateTime.now()
        var target = now.withHour(REMIND_HOUR).withMinute(0).withSecond(0).withNano(0)
        if (!target.isAfter(now)) target = target.plusDays(1)
        return Duration.between(now, target).toMillis()
    }
}
