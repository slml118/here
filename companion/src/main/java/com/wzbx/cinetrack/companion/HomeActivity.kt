package com.wzbx.cinetrack.companion

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.wzbx.cinetrack.companion.data.UpcomingMovie
import com.wzbx.cinetrack.companion.data.WatchlistClient
import com.wzbx.cinetrack.companion.widget.WidgetRenderer
import com.wzbx.cinetrack.companion.widget.WidgetScheduler
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 伴生模块的启动页。
 *
 * 桌面上只有小组件是不够的——小组件没有图标、不能「打开」，
 * 所以必须有一个能独立启动、能说明数据来源的页面。
 */
class HomeActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        WidgetScheduler.schedule(this)

        findViewById<Button>(R.id.btnRefresh).setOnClickListener {
            render()
            WidgetRenderer.refresh(this)
        }
        findViewById<Button>(R.id.btnOpenMain).setOnClickListener { openMainApp() }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        // 查询 ContentProvider 是阻塞操作，放到后台线程，回调切回主线程。
        Thread {
            val movie = WatchlistClient.loadBlocking(this)
            runOnUiThread { bind(movie) }
        }.start()
    }

    private fun bind(movie: UpcomingMovie) {
        val days = movie.releaseDate?.let { ChronoUnit.DAYS.between(LocalDate.now(), it).toInt() }

        findViewById<TextView>(R.id.tvMovie).text = movie.title
        findViewById<TextView>(R.id.tvCountdown).text = when {
            days == null -> "上映日期待定"
            days <= 0 -> "今天上映"
            else -> "还有 $days 天上映 · ${movie.releaseDate}"
        }
        findViewById<TextView>(R.id.tvSource).text = if (movie.fromMainApp) {
            "数据来源：影迹主 App 的看单"
        } else {
            "数据来源：内置示例（未检测到主 App，或看单为空）"
        }
    }

    private fun openMainApp() {
        val intent = packageManager.getLaunchIntentForPackage("com.wzbx.cinetrack")
        if (intent != null) {
            startActivity(intent)
        } else {
            Toast.makeText(this, "没有安装影迹主 App", Toast.LENGTH_SHORT).show()
        }
    }
}
