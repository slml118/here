package com.wzbx.cinetrack.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wzbx.cinetrack.MainActivity
import com.wzbx.cinetrack.R
import com.wzbx.cinetrack.data.local.MovieEntity

/**
 * 通知的创建与发送。
 *
 * 权限判断集中在这里，Worker 和界面共用同一个 [canPost]，
 * 避免出现「Worker 以为有权限、系统其实已经关掉」的不一致。
 */
object NotificationHelper {

    const val CHANNEL_ID = "release_reminder"
    const val EXTRA_MOVIE_ID = "extra_movie_id"
    private const val CHANNEL_NAME = "上映提醒"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "看单中的影片快上映时提醒你"
            }
        )
    }

    /** Android 13 起需要运行时权限，低版本看系统总开关。 */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    fun showReleaseReminder(context: Context, movie: MovieEntity, daysUntil: Int) {
        if (!canPost(context)) return
        ensureChannel(context)

        val title = when (daysUntil) {
            0 -> "《${movie.title}》今天上映"
            1 -> "《${movie.title}》明天上映"
            else -> "《${movie.title}》${daysUntil} 天后上映"
        }

        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_MOVIE_ID, movie.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            movie.id.toInt(),
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText("点开看看详情")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        // 用影片 id 当通知 id：同一部片只会更新，不会堆一列。
        NotificationManagerCompat.from(context).notify(movie.id.toInt(), notification)
    }
}
