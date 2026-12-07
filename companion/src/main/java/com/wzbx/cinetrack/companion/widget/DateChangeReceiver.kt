package com.wzbx.cinetrack.companion.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 开机、改日期、改时间都重新算一次倒计时。
 *
 * 跨天时「还有 3 天」必须变成「还有 2 天」，
 * 只靠 6 小时一次的周期任务，零点前后会不准。
 */
class DateChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        WidgetRenderer.refresh(context)
        WidgetScheduler.schedule(context)
    }
}
