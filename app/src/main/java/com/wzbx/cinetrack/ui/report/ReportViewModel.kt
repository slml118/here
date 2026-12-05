package com.wzbx.cinetrack.ui.report

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wzbx.cinetrack.CineTrackApplication
import com.wzbx.cinetrack.algorithm.AnnualRecord
import com.wzbx.cinetrack.algorithm.AnnualReport
import com.wzbx.cinetrack.algorithm.AnnualReportGenerator
import com.wzbx.cinetrack.data.local.WatchItem
import com.wzbx.cinetrack.ui.components.UiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 年度报告：把「看过」的看单记录喂给算法模块，算完直接交给界面。
 *
 * 统计口径：以标记为「看过」的时间（watch_entries.updatedAt）落入哪一年为准，
 * 而不是影片上映年份——用户关心的是「我今年看了什么」。
 */
class ReportViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as CineTrackApplication).repository
    private val year = LocalDate.now().year

    val state: StateFlow<UiState<AnnualReport>> = repository.observeWatched()
        .map { items ->
            val report = AnnualReportGenerator.generate(year, items.map { it.toAnnualRecord() })
            if (report.watchedCount == 0) UiState.Empty else UiState.Success(report)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    private fun WatchItem.toAnnualRecord(): AnnualRecord = AnnualRecord(
        title = movie.title,
        genres = movie.genres
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet(),
        rating = entry.rating,
        watchedEpochDay = Instant.ofEpochMilli(entry.updatedAt)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toEpochDay(),
        runtimeMinutes = movie.runtimeMinutes
    )
}
