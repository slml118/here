package com.wzbx.cinetrack

import android.app.Application
import com.wzbx.cinetrack.data.WatchRepository
import com.wzbx.cinetrack.data.local.CineTrackDatabase
import com.wzbx.cinetrack.work.ReminderScheduler

/**
 * 进程级容器：数据库、仓库只创建一次，顺便把提醒任务排上。
 */
class CineTrackApplication : Application() {

    val repository: WatchRepository by lazy {
        WatchRepository(CineTrackDatabase.get(this).watchDao())
    }

    override fun onCreate() {
        super.onCreate()
        // 幂等：重复调用只会更新已有的周期任务，不会叠加。
        ReminderScheduler.schedule(this)
    }
}
