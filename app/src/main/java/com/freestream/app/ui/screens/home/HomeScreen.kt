package com.freestream.app.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.freestream.app.data.remote.AnimeListItem
import com.freestream.app.ui.components.AnimePosterCard
import com.freestream.app.ui.components.ContinueWatchingCard
import com.freestream.app.ui.components.ErrorStateCard
import com.freestream.app.ui.components.ExpressivePressSurface
import com.freestream.app.ui.components.ProgressiveBlurImage
import com.freestream.app.ui.components.SectionHeader
import com.freestream.app.ui.components.ShimmerBox
import com.freestream.app.ui.theme.AppleGold
import com.freestream.app.ui.theme.LocalIsDarkTheme
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onAnimeClick: (String) -> Unit,
    onResumeEpisodeClick: (animeSlug: String, episodeId: String) -> Unit,
    onExploreClick: () -> Unit,
    onLibraryClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    var expandToday by rememberSaveable { mutableStateOf(false) }
    var expandOngoing by rememberSaveable { mutableStateOf(false) }
    val initialMaxItems = 12 // 4 rows x 3 columns

    val isDark = LocalIsDarkTheme.current
    val pageBackground = if (isDark) {
        MaterialTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    PullToRefreshBox(
        isRefreshing = uiState.isLoading && uiState.featuredAnime.isNotEmpty(),
        onRefresh = { viewModel.loadHomeData() },
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        when {
            uiState.isLoading && uiState.featuredAnime.isEmpty() -> {
                HomeLoadingSkeleton()
            }

            uiState.error != null && uiState.featuredAnime.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ErrorStateCard(
                        message = uiState.error ?: "Gagal memuat data",
                        onRetry = { viewModel.loadHomeData() }
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Apple TV+ style large header
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 20.dp)
                                .padding(top = 12.dp)
                        ) {
                            Text(
                                text = "FreeStream",
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Nonton anime gratis",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Featured Spotlight Carousel
                    if (uiState.featuredAnime.isNotEmpty()) {
                        item {
                            FeaturedSpotlightPager(
                                items = uiState.featuredAnime,
                                onAnimeClick = onAnimeClick
                            )
                        }
                    }

                    // Local Continue Watching (max 10 most recent)
                    if (watchHistory.isNotEmpty()) {
                        item {
                            val recentHistory = watchHistory.take(10)
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SectionHeader(
                                    title = "Lanjutkan Menonton",
                                    subtitle = "Tersimpan lokal di perangkatmu",
                                    onSeeAllClick = if (watchHistory.size > 10) onLibraryClick else null
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(recentHistory, key = { it.animeSlug }) { history ->
                                        ContinueWatchingCard(
                                            item = history,
                                            onClick = {
                                                onResumeEpisodeClick(
                                                    history.animeSlug,
                                                    history.episodeId
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Tayang Hari Ini (3-column vertical grid, max 4 rows initially)
                    if (uiState.todayAnime.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Tayang Hari Ini",
                                subtitle = if (uiState.todayDay.isNotBlank()) "Jadwal ${uiState.todayDay}" else null,
                                actionLabel = "Lihat Jadwal",
                                onSeeAllClick = onExploreClick
                            )
                        }
                        val visibleToday = if (expandToday) uiState.todayAnime else uiState.todayAnime.take(initialMaxItems)
                        val todayRows = visibleToday.chunked(3)
                        items(todayRows.size, key = { "today_row_$it" }) { rowIdx ->
                            AnimeThreeColumnRow(
                                rowItems = todayRows[rowIdx],
                                onAnimeClick = onAnimeClick
                            )
                        }
                        if (uiState.todayAnime.size > initialMaxItems) {
                            item(key = "today_expand_btn") {
                                ExpandGridPillButton(
                                    expanded = expandToday,
                                    remainingCount = uiState.todayAnime.size - initialMaxItems,
                                    onClick = { expandToday = !expandToday }
                                )
                            }
                        }
                    }

                    // Sedang Tayang (Ongoing — 3-column vertical grid, max 4 rows initially so Top Anime is right below!)
                    if (uiState.ongoingAnime.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Sedang Tayang",
                                subtitle = "Episode terbaru minggu ini",
                                actionLabel = "Lihat Semua",
                                onSeeAllClick = onExploreClick
                            )
                        }
                        val visibleOngoing = if (expandOngoing) uiState.ongoingAnime else uiState.ongoingAnime.take(initialMaxItems)
                        val ongoingRows = visibleOngoing.chunked(3)
                        items(ongoingRows.size, key = { "ongoing_row_$it" }) { rowIdx ->
                            AnimeThreeColumnRow(
                                rowItems = ongoingRows[rowIdx],
                                onAnimeClick = onAnimeClick
                            )
                        }
                        if (uiState.ongoingAnime.size > initialMaxItems) {
                            item(key = "ongoing_expand_btn") {
                                ExpandGridPillButton(
                                    expanded = expandOngoing,
                                    remainingCount = uiState.ongoingAnime.size - initialMaxItems,
                                    onClick = { expandOngoing = !expandOngoing }
                                )
                            }
                        }
                    }

                    // Top Anime (3-column vertical grid)
                    if (uiState.topAnime.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Top Anime",
                                subtitle = "Anime dengan rating tertinggi",
                                actionLabel = "Lihat Semua",
                                onSeeAllClick = onExploreClick
                            )
                        }
                        val topRows = uiState.topAnime.chunked(3)
                        items(topRows.size, key = { "top_row_$it" }) { rowIdx ->
                            AnimeThreeColumnRow(
                                rowItems = topRows[rowIdx],
                                onAnimeClick = onAnimeClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandGridPillButton(
    expanded: Boolean,
    remainingCount: Int,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val pillBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        ExpressivePressSurface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            containerColor = pillBg,
            contentColor = MaterialTheme.colorScheme.primary,
            normalRadius = 24.dp,
            pressedRadius = 12.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (expanded) "Tampilkan Lebih Sedikit" else "Lihat Lainnya (+$remainingCount anime)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AnimeThreeColumnRow(
    rowItems: List<AnimeListItem>,
    onAnimeClick: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rowItems.forEach { anime ->
            AnimePosterCard(
                anime = anime,
                onClick = { onAnimeClick(anime.slug) },
                width = null,
                modifier = Modifier.weight(1f)
            )
        }
        repeat((3 - rowItems.size).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun FeaturedSpotlightPager(
    items: List<AnimeListItem>,
    onAnimeClick: (String) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 12.dp
        ) { page ->
            val anime = items[page]
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                .coerceIn(-1f, 1f)
            val absOffset = abs(pageOffset)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp)
                    .graphicsLayer {
                        val scaleYVal = 1f - (0.065f * absOffset)
                        val scaleXVal = 1f - (0.03f * absOffset)
                        scaleX = scaleXVal
                        scaleY = scaleYVal
                        alpha = 1f - (0.22f * absOffset)
                    }
                    .clickable { onAnimeClick(anime.slug) },
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ProgressiveBlurImage(
                        model = anime.poster,
                        contentDescription = anime.displayTitle,
                        modifier = Modifier.fillMaxSize(),
                        imageModifier = Modifier.graphicsLayer {
                            scaleX = 1.12f
                            scaleY = 1.12f
                            translationX = pageOffset * 84f
                        },
                        blurStartFraction = 0.42f,
                        blurRadius = 20.dp
                    )

                    // Subtle dark scrim over progressive blur for crisp text readability
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.48f to Color.Black.copy(alpha = 0.10f),
                                        0.78f to Color.Black.copy(alpha = 0.58f),
                                        1.0f to Color.Black.copy(alpha = 0.84f)
                                    )
                                )
                            )
                    )

                    // Top Spotlight pill
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                            .clip(RoundedCornerShape(100))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "UNGGULAN #${page + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        if (anime.rating.isNotBlank() && anime.rating != "N/A") {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = AppleGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = anime.rating,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Bottom title & CTA
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = listOfNotNull(
                                anime.type.takeIf { it.isNotBlank() },
                                anime.status.takeIf { it.isNotBlank() },
                                anime.totalEpisodes.takeIf { it.isNotBlank() && it != "N/A" }?.let { "$it Episode" }
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )

                        Text(
                            text = anime.displayTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        ExpressivePressSurface(
                            onClick = { onAnimeClick(anime.slug) },
                            containerColor = Color.White,
                            contentColor = Color.Black,
                            normalRadius = 24.dp,
                            pressedRadius = 11.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Tonton Sekarang",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }

        // Minimalist Apple page indicator dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(items.size) { index ->
                val isSelected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(6.dp)
                        .width(if (isSelected) 18.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                )
            }
        }
    }
}

@Composable
private fun HomeLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        ShimmerBox(modifier = Modifier.width(200.dp).height(34.dp), cornerRadius = 10.dp)
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(390.dp), cornerRadius = 26.dp)
        ShimmerBox(modifier = Modifier.width(150.dp).height(24.dp), cornerRadius = 8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                ShimmerBox(modifier = Modifier.width(120.dp).height(180.dp), cornerRadius = 16.dp)
            }
        }
    }
}
