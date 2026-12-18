package com.wzbx.cinetrack.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wzbx.cinetrack.ui.components.ScreenHeader
import com.wzbx.cinetrack.ui.components.StateContainer
import com.wzbx.cinetrack.ui.components.UiState
import com.wzbx.cinetrack.ui.recommend.RecommendViewModel
import com.wzbx.cinetrack.ui.recommend.RecommendationUi

/**
 * 推荐页：从看单里挑出最值得看的 3 部，并告诉用户为什么推荐它。
 */
@Composable
fun RecommendScreen(
    onMovieClick: (Long) -> Unit,
    onGoDiscover: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecommendViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        ScreenHeader(
            title = "推荐",
            subtitle = "从看单里挑出最值得看的 3 部"
        )

        StateContainer(
            state = state,
            modifier = Modifier.weight(1f),
            emptyText = "看单里还没有可推荐的影片（看单为空或全部看过），先去发现页加几部。"
        ) { list ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(list, key = { it.item.entry.id }) { rec ->
                    RecommendationCard(
                        rec = rec,
                        onClick = { onMovieClick(rec.item.movie.id) }
                    )
                }
            }
        }

        if (state is UiState.Empty) {
            Button(
                onClick = onGoDiscover,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Text("去发现页看看")
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    rec: RecommendationUi,
    onClick: () -> Unit
) {
    val movie = rec.item.movie

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = movie.title,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "${movie.releaseDate?.take(4) ?: "待定"} · ${movie.genres} · ★ %.1f".format(movie.voteAverage),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))
            Text(
                text = "推荐理由：" + rec.score.reasons.joinToString(" · ").ifBlank { "综合评分较高" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "匹配度 %.0f%%".format(rec.score.total * 100),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
