package com.wzbx.cinetrack.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wzbx.cinetrack.R

/**
 * 全局水印：学号 + 姓名。
 *
 * 盖在所有页面的最上层，录屏时始终可见；
 * 没有点击事件，不会挡住下面页面的操作。
 */
@Composable
fun WatermarkOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = stringResource(R.string.watermark),
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 10.sp
        )
    }
}
