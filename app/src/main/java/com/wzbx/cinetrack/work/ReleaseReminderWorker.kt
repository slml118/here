package com.wzbx.cinetrack.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.wzbx.cinetrack.CineTrackApplication
import com.wzbx.cinetrack.data.local.CineTrackDatabase
import com.wzbx.cinetrack.data.local.ReminderLogEntity
import com.wzbx.cinetrack.notify.NotificationHelper
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 每日检查看单里即将上映的影片并提醒。
 *
 * 幂等性靠 reminder_log 保证：同一部片同一天只发一次。
 * WorkManager 的重试、开机重排、系统改时间都可能让 doWork 再跑一遍，
 * 没有这层记录就会重复弹通知。
 */
class ReleaseReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val dao = CineTrackDatabase.get(applicationContext).watchDao()
        val today = LocalDate.now()

        // 提前天数由用户在设置里选择（3 / 7 / 30），默认 3 天。
        val windowDays = (applicationContext as CineTrackApplication)
            .settings.reminderDays.first().toLong()

        val upcoming = runCatching {
            dao.findUpcoming(
                fromDay = today.toString(),
                toDay = today.plusDays(windowDays).toString()
            )
        }.getOrElse { return Result.retry() }

        if (upcoming.isEmpty()) return Result.success()

        // 没有通知权限就不发，交给应用内的提醒标签兜底。
        if (!NotificationHelper.canPost(applicationContext)) return Result.success()

        upcoming.forEach { movie ->
            val releaseDate = movie.releaseDate ?: return@forEach
            val day = today.toString()
            if (dao.reminderCount(movie.id, day) > 0) return@forEach

            val daysUntil = ChronoUnit.DAYS
                .between(today, LocalDate.parse(releaseDate))
                .toInt()
                .coerceAtLeast(0)

            NotificationHelper.showReleaseReminder(applicationContext, movie, daysUntil)
            dao.insertReminderLog(
                ReminderLogEntity(
                    movieId = movie.id,
                    notifiedOn = day,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
        return Result.success()
    }
}
