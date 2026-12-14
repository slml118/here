package com.wzbx.cinetrack

import android.app.Application
import com.wzbx.cinetrack.data.SettingsRepository
import com.wzbx.cinetrack.data.WatchRepository
import com.wzbx.cinetrack.data.local.CineTrackDatabase
import com.wzbx.cinetrack.work.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * 进程级容器：数据库、仓库只创建一次，顺便把提醒任务排上。
 */
class CineTrackApplication : Application() {

    val repository: WatchRepository by lazy {
        WatchRepository(CineTrackDatabase.get(this).watchDao())
    }

    val settings: SettingsRepository by lazy { SettingsRepository(this) }

    /**
     * 进程级协程作用域：用在「页面关闭后还得把写库做完」的场景，
     * 不能挂 viewModelScope——详情页返回时 ViewModel 已经被清理，协程会立刻取消。
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // 幂等：重复调用只会更新已有的周期任务，不会叠加。
        ReminderScheduler.schedule(this)
    }
}
