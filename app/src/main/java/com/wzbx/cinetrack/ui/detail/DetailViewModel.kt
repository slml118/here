package com.wzbx.cinetrack.ui.detail

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wzbx.cinetrack.CineTrackApplication
import com.wzbx.cinetrack.data.MovieRepository
import com.wzbx.cinetrack.data.local.MovieEntity
import com.wzbx.cinetrack.ui.components.UiState
import com.wzbx.cinetrack.ui.discover.toFriendlyMessage
import com.wzbx.cinetrack.ui.model.MovieDetailUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DetailViewModel(application: Application) : AndroidViewModel(application) {

    private val movieRepository = MovieRepository()
    private val watchRepository = (application as CineTrackApplication).repository

    private val _state = MutableStateFlow<UiState<MovieDetailUi>>(UiState.Loading)
    val state: StateFlow<UiState<MovieDetailUi>> = _state.asStateFlow()

    private val _inWatchlist = MutableStateFlow(false)
    val inWatchlist: StateFlow<Boolean> = _inWatchlist.asStateFlow()

    private val _rating = MutableStateFlow<Double?>(null)
    val rating: StateFlow<Double?> = _rating.asStateFlow()

    private val _note = MutableStateFlow("")
    val note: StateFlow<String> = _note.asStateFlow()

    private var loadedId: Long = -1

    fun load(movieId: Long) {
        if (loadedId == movieId && _state.value is UiState.Success) return
        loadedId = movieId
        viewModelScope.launch {
            _state.value = UiState.Loading
            runCatching { movieRepository.detail(movieId) }
                .onSuccess { detail ->
                    _state.value = UiState.Success(detail)
                    _inWatchlist.value = watchRepository.isInWatchlist(detail.id)
                    val entry = watchRepository.findEntry(detail.id)
                    _rating.value = entry?.rating
                    _note.value = entry?.note ?: ""
                }
                .onFailure { error ->
                    _state.value = UiState.Error(error.toFriendlyMessage())
                }
        }
    }

    fun addToWatchlist() {
        val detail = (_state.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            watchRepository.addToWatchlist(detail.toEntity())
            _inWatchlist.value = true
            val entry = watchRepository.findEntry(detail.id)
            _rating.value = entry?.rating
            _note.value = entry?.note ?: ""
        }
    }

    /** 点星星立即保存评分。 */
    fun setRating(value: Double) {
        if (loadedId <= 0) return
        _rating.value = value
        viewModelScope.launch {
            watchRepository.updateRatingAndNote(loadedId, value, _note.value)
        }
    }

    fun setNote(value: String) {
        _note.value = value
    }

    /** 点「保存备注」时把当前评分和备注一起写库。 */
    fun saveNote() {
        if (loadedId <= 0) return
        viewModelScope.launch {
            watchRepository.updateRatingAndNote(loadedId, _rating.value, _note.value)
        }
    }

    /** 详情模型 → 数据库实体。类型用逗号拼起来，与阶段 B 的表结构保持一致。 */
    private fun MovieDetailUi.toEntity() = MovieEntity(
        id = id,
        title = title,
        overview = overview,
        releaseDate = releaseDate,
        runtimeMinutes = runtimeMinutes,
        genres = genres.replace(" / ", ","),
        voteAverage = rating,
        posterPath = posterUrl
    )
}
