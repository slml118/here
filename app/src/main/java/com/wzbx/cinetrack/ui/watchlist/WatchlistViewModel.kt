package com.wzbx.cinetrack.ui.watchlist

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wzbx.cinetrack.CineTrackApplication
import com.wzbx.cinetrack.data.SettingsRepository
import com.wzbx.cinetrack.data.local.WatchItem
import com.wzbx.cinetrack.data.local.WatchStatus
import com.wzbx.cinetrack.ui.components.UiState
import com.wzbx.cinetrack.work.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WatchlistViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as CineTrackApplication).repository
    private val settings = (application as CineTrackApplication).settings

    /** 当前筛选的状态；null 表示「全部」。 */
    private val _filter = MutableStateFlow<WatchStatus?>(null)
    val filter: StateFlow<WatchStatus?> = _filter.asStateFlow()

    val state: StateFlow<UiState<List<WatchItem>>> =
        combine(repository.observeWatchlist(), _filter) { items, status ->
            val filtered = if (status == null) items else items.filter { it.entry.status == status }
            if (filtered.isEmpty()) UiState.Empty else UiState.Success(filtered)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    fun setFilter(status: WatchStatus?) {
        _filter.value = status
    }

    /** 提醒提前天数，设置页和 Worker 读的是同一个 DataStore。 */
    val reminderDays: StateFlow<Int> = settings.reminderDays
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsRepository.DEFAULT_REMINDER_DAYS
        )

    fun setReminderDays(days: Int) {
        viewModelScope.launch {
            settings.setReminderDays(days)
            // 改完立刻跑一次，让新天数当场生效。
            ReminderScheduler.triggerCheck(getApplication())
        }
    }

    fun advanceStatus(item: WatchItem) {
        viewModelScope.launch {
            repository.advanceStatus(item.entry.id, item.entry.status)
        }
    }

    fun remove(movieId: Long) {
        viewModelScope.launch { repository.removeFromWatchlist(movieId) }
    }
}
