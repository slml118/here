package com.wzbx.cinetrack

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wzbx.cinetrack.notify.NotificationHelper
import com.wzbx.cinetrack.ui.components.WatermarkOverlay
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
                Box(modifier = Modifier.fillMaxSize()) {
                    CineTrackApp(
                        pendingMovieId = pending,
                        onPendingMovieConsumed = { pendingMovieId.value = null }
                    )
                    WatermarkOverlay(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 12.dp, bottom = 88.dp)
                    )
                }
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
