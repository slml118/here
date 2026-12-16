package com.wzbx.cinetrack.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wzbx.cinetrack.data.SettingsRepository
import com.wzbx.cinetrack.data.local.WatchItem
import com.wzbx.cinetrack.data.local.WatchStatus
import com.wzbx.cinetrack.notify.NotificationHelper
import com.wzbx.cinetrack.ui.components.ScreenHeader
import com.wzbx.cinetrack.ui.components.StateContainer
import com.wzbx.cinetrack.ui.components.UiState
import com.wzbx.cinetrack.ui.watchlist.WatchlistViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 我的看单：读数据库，支持推进状态和移除。
 *
 * 通知权限被拒绝时顶部会出现一条提示，并在列表项上直接标出「N 天后上映」——
 * 没有通知也能看到提醒，功能不残缺。
 */
@Composable
fun WatchlistScreen(
    onGoDiscover: () -> Unit,
    onMovieClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WatchlistViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reminderDays by viewModel.reminderDays.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        ScreenHeader(
            title = "我的看单",
            subtitle = "想看 / 在看 / 看过"
        )

        NotificationBanner()

        ReminderWindowRow(days = reminderDays, onSelect = viewModel::setReminderDays)

        FilterRow(selected = filter, onSelect = viewModel::setFilter)

        StateContainer(
            state = state,
            modifier = Modifier.weight(1f),
            emptyText = if (filter == null) {
                "看单还是空的。去发现页挑一部，加入后这里会立刻出现。"
            } else {
                "「${filter?.label}」分组下还没有影片"
            }
        ) { items ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(items, key = { it.entry.id }) { item ->
                    WatchlistRow(
                        item = item,
                        windowDays = reminderDays,
                        onClick = { onMovieClick(item.movie.id) },
                        onAdvance = { viewModel.advanceStatus(item) },
                        onRemove = { viewModel.remove(item.movie.id) }
                    )
                }
            }
        }

        if (state is UiState.Empty) {
            Button(
                onClick = {
                    if (filter == null) onGoDiscover() else viewModel.setFilter(null)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Text(if (filter == null) "去发现页看看" else "查看全部")
            }
        }
    }
}

@Composable
private fun NotificationBanner() {
    val context = LocalContext.current
    var canPost by remember { mutableStateOf(NotificationHelper.canPost(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { canPost = NotificationHelper.canPost(context) }

    // 从系统设置页返回后重新检查一次，避免状态停留在旧值。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canPost = NotificationHelper.canPost(context)
    }

    if (canPost) return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "通知未开启",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "上映提醒目前只显示在应用内。开启通知后，影片快上映时会收到提醒。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = {
                    val needsRuntimePermission =
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED

                    if (needsRuntimePermission) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        // 系统总开关被关掉，只能跳设置页。
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    }
                }
            ) {
                Text("开启通知")
            }
        }
    }
}

@Composable
private fun FilterRow(selected: WatchStatus?, onSelect: (WatchStatus?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("全部") }
        )
        WatchStatus.entries.forEach { status ->
            FilterChip(
                selected = selected == status,
                onClick = { onSelect(status) },
                label = { Text(status.label) }
            )
        }
    }
}

@Composable
private fun ReminderWindowRow(days: Int, onSelect: (Int) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "上映提醒",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = { showDialog = true }) {
            Text("提前 $days 天 ▾")
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("提前几天提醒上映") },
            text = {
                Column {
                    SettingsRepository.ALLOWED_DAYS.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showDialog = false
                                    onSelect(option)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = option == days,
                                onClick = {
                                    showDialog = false
                                    onSelect(option)
                                }
                            )
                            Text("提前 $option 天")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun WatchlistRow(
    item: WatchItem,
    windowDays: Int,
    onClick: () -> Unit,
    onAdvance: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.movie.title,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${item.entry.status.label} · ${item.movie.genres}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val myRating = item.entry.rating
                if (myRating != null) {
                    Text(
                        text = "我的评分：★ %.1f".format(myRating),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                val daysUntil = remember(item.movie.releaseDate) {
                    item.movie.releaseDate?.let { date ->
                        runCatching {
                            ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(date)).toInt()
                        }.getOrNull()
                    }
                }
                if (daysUntil != null && daysUntil in 0..windowDays) {
                    Text(
                        text = if (daysUntil == 0) "今天上映" else "$daysUntil 天后上映",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            TextButton(onClick = onAdvance) {
                Text(nextActionLabel(item.entry.status))
            }
            TextButton(onClick = onRemove) {
                Text("移除")
            }
        }
    }
}

/** 按钮文案跟着状态走，比一个「切换状态」更清楚下一步会发生什么。 */
private fun nextActionLabel(status: WatchStatus): String = when (status) {
    WatchStatus.WANT -> "开始看"
    WatchStatus.WATCHING -> "看完了"
    WatchStatus.WATCHED -> "重看"
}
