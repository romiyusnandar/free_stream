package com.freestream.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.freestream.app.data.repository.AnimeRepository
import com.freestream.app.ui.screens.detail.AnimeDetailScreen
import com.freestream.app.ui.screens.detail.AnimeDetailViewModel
import com.freestream.app.ui.screens.explore.ExploreScreen
import com.freestream.app.ui.screens.explore.ExploreViewModel
import com.freestream.app.ui.screens.home.HomeScreen
import com.freestream.app.ui.screens.home.HomeViewModel
import com.freestream.app.ui.screens.library.LibraryScreen
import com.freestream.app.ui.screens.library.LibraryViewModel
import com.freestream.app.ui.screens.player.PlayerScreen
import com.freestream.app.ui.screens.player.PlayerViewModel
import com.freestream.app.ui.theme.FreeStreamTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as FreeStreamApp).repository
        setContent {
            FreeStreamTheme {
                FreeStreamRoot(repository = repository)
            }
        }
    }
}

private enum class TopLevelTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Beranda", Icons.Rounded.PlayCircle),
    EXPLORE("explore", "Jelajah", Icons.Rounded.Explore),
    LIBRARY("library", "Pustaka", Icons.Rounded.Bookmark)
}

@Composable
private fun FreeStreamRoot(repository: AnimeRepository) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopLevelTab.entries.any { it.route == currentRoute }

    fun navigateToDetail(slug: String) {
        navController.navigate("detail/${Uri.encode(slug)}")
    }

    fun navigateToPlayer(slug: String, episodeId: String) {
        navController.navigate("player/${Uri.encode(slug)}/${Uri.encode(episodeId)}")
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = TopLevelTab.HOME.route,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(TopLevelTab.HOME.route) {
                val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(repository))
                HomeScreen(
                    viewModel = vm,
                    onAnimeClick = ::navigateToDetail,
                    onResumeEpisodeClick = ::navigateToPlayer,
                    onExploreClick = { navigateToTab(TopLevelTab.EXPLORE.route) }
                )
            }

            composable(TopLevelTab.EXPLORE.route) {
                val vm: ExploreViewModel = viewModel(factory = ExploreViewModel.Factory(repository))
                ExploreScreen(
                    viewModel = vm,
                    onAnimeClick = ::navigateToDetail
                )
            }

            composable(TopLevelTab.LIBRARY.route) {
                val vm: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory(repository))
                LibraryScreen(
                    viewModel = vm,
                    onAnimeClick = ::navigateToDetail,
                    onResumeEpisodeClick = ::navigateToPlayer
                )
            }

            composable(
                route = "detail/{slug}",
                arguments = listOf(navArgument("slug") { type = NavType.StringType })
            ) { entry ->
                val slug = entry.arguments?.getString("slug").orEmpty()
                val vm: AnimeDetailViewModel = viewModel(
                    key = "detail_$slug",
                    factory = AnimeDetailViewModel.Factory(slug, repository)
                )
                AnimeDetailScreen(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onAnimeClick = ::navigateToDetail,
                    onEpisodeClick = ::navigateToPlayer
                )
            }

            composable(
                route = "player/{slug}/{episodeId}",
                arguments = listOf(
                    navArgument("slug") { type = NavType.StringType },
                    navArgument("episodeId") { type = NavType.StringType }
                )
            ) { entry ->
                val slug = entry.arguments?.getString("slug").orEmpty()
                val episodeId = entry.arguments?.getString("episodeId").orEmpty()
                val vm: PlayerViewModel = viewModel(
                    key = "player_${slug}_$episodeId",
                    factory = PlayerViewModel.Factory(slug, episodeId, repository)
                )
                PlayerScreen(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() }
                )
            }
        }

        // Apple-style floating translucent pill tab bar
        if (showBottomBar) {
            AppleFloatingTabBar(
                currentRoute = currentRoute,
                onTabSelected = { tab -> navigateToTab(tab.route) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            )
        }
    }
}

@Composable
private fun AppleFloatingTabBar(
    currentRoute: String?,
    onTabSelected: (TopLevelTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(100),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopLevelTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                val tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(100))
                        .clickable { onTabSelected(tab) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(23.dp)
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint
                    )
                }
            }
        }
    }
}
