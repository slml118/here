package com.wzbx.cinetrack.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wzbx.cinetrack.ui.detail.DetailScreen
import com.wzbx.cinetrack.ui.screens.DiscoverScreen
import com.wzbx.cinetrack.ui.screens.RecommendScreen
import com.wzbx.cinetrack.ui.screens.ReportScreen
import com.wzbx.cinetrack.ui.screens.SearchScreen
import com.wzbx.cinetrack.ui.screens.WatchlistScreen

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val tabs = listOf(
    BottomTab("discover", "发现", Icons.Filled.Home),
    BottomTab("search", "搜索", Icons.Filled.Search),
    BottomTab("watchlist", "看单", Icons.Filled.Star),
    BottomTab("recommend", "推荐", Icons.Filled.ThumbUp),
    BottomTab("report", "报告", Icons.Filled.DateRange)
)

/**
 * App 骨架：底部四个 tab + 详情页。
 *
 * [pendingMovieId] 来自通知点击，非空时跳一次详情页，跳完回调清掉，
 * 避免用户手动返回后又被弹回详情。
 */
@Composable
fun CineTrackApp(
    pendingMovieId: Long? = null,
    onPendingMovieConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(pendingMovieId) {
        if (pendingMovieId != null && pendingMovieId > 0) {
            navController.navigate("detail/$pendingMovieId") {
                launchSingleTop = true
            }
            onPendingMovieConsumed()
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            if (currentRoute != tab.route) {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "discover",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("discover") {
                DiscoverScreen(onMovieClick = { movieId ->
                    navController.navigate("detail/$movieId")
                })
            }

            composable("search") {
                SearchScreen(onMovieClick = { movieId ->
                    navController.navigate("detail/$movieId")
                })
            }

            composable("watchlist") {
                WatchlistScreen(
                    onGoDiscover = { navController.navigate("discover") },
                    onMovieClick = { movieId ->
                        navController.navigate("detail/$movieId?fromWatchlist=true")
                    }
                )
            }

            composable("recommend") {
                RecommendScreen(
                    onMovieClick = { movieId -> navController.navigate("detail/$movieId") },
                    onGoDiscover = { navController.navigate("discover") }
                )
            }

            composable("report") { ReportScreen() }

            composable(
                route = "detail/{movieId}?fromWatchlist={fromWatchlist}",
                arguments = listOf(
                    navArgument("movieId") { type = NavType.LongType },
                    navArgument("fromWatchlist") {
                        type = NavType.BoolType
                        defaultValue = false
                    }
                )
            ) { entry ->
                DetailScreen(
                    movieId = entry.arguments?.getLong("movieId") ?: 0L,
                    fromWatchlist = entry.arguments?.getBoolean("fromWatchlist") ?: false,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
