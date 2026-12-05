package com.wzbx.cinetrack

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wzbx.cinetrack.notify.NotificationHelper
import com.wzbx.cinetrack.ui.navigation.CineTrackApp
import com.wzbx.cinetrack.ui.theme.CineTrackTheme
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 全 App 唯一的 Activity。
 *
 * 除了承载 Compose，它还负责一件事：接收通知点击带来的影片 id，
 * 转成一次导航请求交给 CineTrackApp 处理。
 */
class MainActivity : ComponentActivity() {

    private val pendingMovieId = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingMovieId.value = intent.extractMovieId()

        setContent {
            val pending by pendingMovieId.collectAsStateWithLifecycle()
            CineTrackTheme {
                CineTrackApp(
                    pendingMovieId = pending,
                    onPendingMovieConsumed = { pendingMovieId.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingMovieId.value = intent.extractMovieId()
    }

    private fun Intent?.extractMovieId(): Long? =
        this?.getLongExtra(NotificationHelper.EXTRA_MOVIE_ID, -1L)?.takeIf { it > 0 }
}
