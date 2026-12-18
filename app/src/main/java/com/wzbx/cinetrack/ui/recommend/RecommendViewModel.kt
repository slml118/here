package com.wzbx.cinetrack.ui.recommend

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wzbx.cinetrack.CineTrackApplication
import com.wzbx.cinetrack.algorithm.MovieFeatures
import com.wzbx.cinetrack.algorithm.RecommendationEngine
import com.wzbx.cinetrack.algorithm.ScoreBreakdown
import com.wzbx.cinetrack.algorithm.TasteProfileBuilder
import com.wzbx.cinetrack.algorithm.WatchRecord
import com.wzbx.cinetrack.data.local.MovieEntity
import com.wzbx.cinetrack.data.local.WatchItem
import com.wzbx.cinetrack.data.local.WatchStatus
import com.wzbx.cinetrack.ui.components.UiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 推荐结果：把算出来的分数和影片信息绑在一起给界面。 */
data class RecommendationUi(
    val item: WatchItem,
    val score: ScoreBreakdown
)

/**
 * 推荐页：从看单里挑 3 部「最该看」的。
 *
 * 数据流：
 * 1. 用已经「看过」的记录 + 评分构建口味画像；
 * 2. 对看单里还没看过的影片算优先级分数；
 * 3. 用 MMR 做多样性重排，避免 5 部同类型占满推荐。
 */
class RecommendViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as CineTrackApplication).repository

    val state: StateFlow<UiState<List<RecommendationUi>>> = repository.observeWatchlist()
        .map { items -> build(items) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    private fun build(items: List<WatchItem>): UiState<List<RecommendationUi>> {
        if (items.isEmpty()) return UiState.Empty

        val today = LocalDate.now().toEpochDay()

        val taste = TasteProfileBuilder.build(
            records = items
                .filter { it.entry.status == WatchStatus.WATCHED }
                .map { item ->
                    WatchRecord(
                        genres = item.movie.genreSet(),
                        rating = item.entry.rating,
                        watchedEpochDay = epochDay(item.entry.updatedAt)
                    )
                },
            todayEpochDay = today
        )

        val candidates = items.filter { it.entry.status != WatchStatus.WATCHED }
        if (candidates.isEmpty()) return UiState.Empty

        val byId = candidates.associateBy { it.movie.id }
        val scores = RecommendationEngine.recommend(
            candidates = candidates.map { it.movie.toFeatures(it, today) },
            taste = taste,
            todayEpochDay = today,
            limit = 3
        )
        val picks = scores.mapNotNull { score ->
            byId[score.movieId]?.let { item -> RecommendationUi(item, score) }
        }
        return if (picks.isEmpty()) UiState.Empty else UiState.Success(picks)
    }

    private fun MovieEntity.toFeatures(item: WatchItem, today: Long) = MovieFeatures(
        id = id,
        title = title,
        genres = genreSet(),
        releaseEpochDay = parseReleaseDate() ?: today,
        runtimeMinutes = runtimeMinutes,
        userAnticipation = item.entry.rating?.div(5.0)
            ?: (voteAverage / 10.0).coerceIn(0.0, 1.0),
        addedEpochDay = epochDay(item.entry.addedAt)
    )

    private fun MovieEntity.genreSet(): Set<String> =
        genres.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    private fun MovieEntity.parseReleaseDate(): Long? =
        releaseDate?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }

    private fun epochDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
}
