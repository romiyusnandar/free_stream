package com.freestream.app.ui.screens.detail

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.freestream.app.data.download.EpisodeDownloadManager
import com.freestream.app.data.local.DownloadedEpisodeEntity
import com.freestream.app.data.remote.EpisodeSummary
import com.freestream.app.data.remote.StreamExtractor
import com.freestream.app.ui.components.AnimePosterCard
import com.freestream.app.ui.components.ErrorStateCard
import com.freestream.app.ui.components.ExpressivePressSurface
import com.freestream.app.ui.components.IosAlertDialog
import com.freestream.app.ui.components.SectionHeader
import com.freestream.app.ui.components.SettingsCardPosition
import com.freestream.app.ui.components.SettingsCardSurface
import com.freestream.app.ui.components.SettingsSectionGroup
import com.freestream.app.ui.components.ShimmerBox
import com.freestream.app.ui.theme.AppleGold
import com.freestream.app.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AnimeDetailScreen(
    viewModel: AnimeDetailViewModel,
    onBackClick: () -> Unit,
    onAnimeClick: (String) -> Unit,
    onGenreClick: (String) -> Unit,
    onEpisodeClick: (animeSlug: String, episodeId: String) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val history by viewModel.watchHistory.collectAsStateWithLifecycle()
    val watchedEpisodeIds by viewModel.watchedEpisodeIds.collectAsStateWithLifecycle()
    val downloadsByEpisodeId by viewModel.downloadsByEpisodeId.collectAsStateWithLifecycle()
    val isQueueingDownload by viewModel.isQueueingDownload.collectAsStateWithLifecycle()

    var expandSynopsis by remember { mutableStateOf(false) }
    var showBatchSheet by remember { mutableStateOf(false) }
    var qualityPickerEpisode by remember { mutableStateOf<EpisodeSummary?>(null) }
    var deleteDownloadTarget by remember { mutableStateOf<DownloadedEpisodeEntity?>(null) }
    var pendingDownloadAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var hasPromptedNotificationPermission by remember { mutableStateOf(false) }

    val downloadPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val action = pendingDownloadAction
        pendingDownloadAction = null
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            val storageGranted = result[Manifest.permission.WRITE_EXTERNAL_STORAGE] == true ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
            if (storageGranted) {
                action?.invoke()
            } else {
                Toast.makeText(
                    context,
                    "Izin penyimpanan diperlukan untuk menyimpan video ke Downloads/FreeStream",
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            // Android 13+: notification permission is optional; proceed with download either way
            action?.invoke()
        }
    }

    fun runWithDownloadPermissions(action: () -> Unit) {
        val permissionsToRequest = buildList {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !hasPromptedNotificationPermission &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                hasPromptedNotificationPermission = true
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (permissionsToRequest.isEmpty()) {
            action()
        } else {
            pendingDownloadAction = action
            downloadPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    val hasActiveDownloads = downloadsByEpisodeId.values.any {
        it.status == EpisodeDownloadManager.STATUS_DOWNLOADING ||
            it.status == EpisodeDownloadManager.STATUS_QUEUED
    }
    LaunchedEffect(hasActiveDownloads) {
        viewModel.syncDownloads(context)
        while (hasActiveDownloads) {
            delay(1_500L)
            viewModel.syncDownloads(context)
        }
    }

    val isDark = LocalIsDarkTheme.current
    val pageBackground = if (isDark) {
        MaterialTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val surfaceCardColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val collapseStartPx = with(density) { 210.dp.toPx() }
    val collapseEndPx = with(density) { 330.dp.toPx() }
    val collapseFraction by remember(collapseStartPx, collapseEndPx) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                else -> {
                    val offset = listState.firstVisibleItemScrollOffset.toFloat()
                    ((offset - collapseStartPx) / (collapseEndPx - collapseStartPx)).coerceIn(0f, 1f)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        when {
            uiState.isLoading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ShimmerBox(modifier = Modifier.fillMaxWidth().height(380.dp), cornerRadius = 0.dp)
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ShimmerBox(modifier = Modifier.width(220.dp).height(28.dp), cornerRadius = 8.dp)
                        ShimmerBox(modifier = Modifier.fillMaxWidth().height(48.dp), cornerRadius = 100.dp)
                        ShimmerBox(modifier = Modifier.fillMaxWidth().height(80.dp), cornerRadius = 16.dp)
                    }
                }
            }

            uiState.error != null && uiState.anime == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ErrorStateCard(
                        message = uiState.error ?: "Gagal memuat detail",
                        onRetry = { viewModel.loadDetail() }
                    )
                }
            }

            uiState.anime != null -> {
                val anime = uiState.anime!!
                val sortedEpisodes = remember(uiState.episodes, uiState.ascendingOrder) {
                    if (uiState.ascendingOrder) {
                        uiState.episodes.sortedBy { it.episodeNumber }
                    } else {
                        uiState.episodes.sortedByDescending { it.episodeNumber }
                    }
                }

                // Determine primary CTA episode: resume last watched, or first episode
                val primaryEpisode = remember(history, uiState.episodes) {
                    history?.let { h -> uiState.episodes.find { it.id == h.episodeId } }
                        ?: uiState.episodes.minByOrNull { it.episodeNumber }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Apple TV+ Hero Header
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                        ) {
                            AsyncImage(
                                model = anime.poster,
                                contentDescription = anime.displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Black.copy(alpha = 0.45f),
                                                0.45f to Color.Black.copy(alpha = 0.25f),
                                                0.78f to pageBackground.copy(alpha = 0.85f),
                                                1.0f to pageBackground
                                            )
                                        )
                                    )
                            )

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Metadata row
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (anime.rating.isNotBlank() && anime.rating != "N/A") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(100))
                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = AppleGold,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = anime.rating,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Text(
                                        text = listOfNotNull(
                                            anime.type.takeIf { it.isNotBlank() },
                                            anime.status.takeIf { it.isNotBlank() },
                                            anime.broadcastDay.takeIf { it.isNotBlank() && it != "Random" }
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                    )
                                }

                                Text(
                                    text = anime.displayTitle,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )

                                if (anime.studio.isNotBlank()) {
                                    Text(
                                        text = "Studio ${anime.studio}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Primary Material 3 Expressive Split Button (Watch + Batch Download) + Favorite Button
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Split Button Group (2.dp inner gap, pill outer corners, 6.dp inner corners)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        primaryEpisode?.let { ep ->
                                            onEpisodeClick(anime.slug, ep.id)
                                        }
                                    },
                                    enabled = primaryEpisode != null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize(),
                                    shape = if (sortedEpisodes.isNotEmpty()) {
                                        RoundedCornerShape(
                                            topStart = 25.dp,
                                            bottomStart = 25.dp,
                                            topEnd = 6.dp,
                                            bottomEnd = 6.dp
                                        )
                                    } else {
                                        CircleShape
                                    },
                                    color = if (primaryEpisode != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = if (primaryEpisode != null) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        val buttonText = when {
                                            primaryEpisode == null -> "Belum Ada Episode"
                                            history != null -> "Lanjut Ep. ${primaryEpisode.formattedNumber}"
                                            else -> "Tonton Ep. ${primaryEpisode.formattedNumber}"
                                        }
                                        Text(
                                            text = buttonText,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (sortedEpisodes.isNotEmpty()) {
                                    Surface(
                                        onClick = { showBatchSheet = true },
                                        modifier = Modifier
                                            .width(52.dp)
                                            .fillMaxSize(),
                                        shape = RoundedCornerShape(
                                            topStart = 6.dp,
                                            bottomStart = 6.dp,
                                            topEnd = 25.dp,
                                            bottomEnd = 25.dp
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.DownloadForOffline,
                                                contentDescription = "Unduh Batch",
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            ExpressivePressSurface(
                                onClick = { viewModel.toggleFavorite() },
                                modifier = Modifier.size(50.dp),
                                containerColor = if (isFavorite) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    surfaceCardColor
                                },
                                contentColor = if (isFavorite) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                normalRadius = 25.dp,
                                pressedRadius = 14.dp
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) {
                                            Icons.Rounded.Bookmark
                                        } else {
                                            Icons.Rounded.BookmarkBorder
                                        },
                                        contentDescription = "Favorit"
                                    )
                                }
                            }
                        }
                    }

                    // Genres
                    if (anime.genres.isNotEmpty()) {
                        item {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                anime.genres.forEach { genre ->
                                    Surface(
                                        onClick = { onGenreClick(genre) },
                                        shape = RoundedCornerShape(100),
                                        color = surfaceCardColor
                                    ) {
                                        Text(
                                            text = genre,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Synopsis
                    if (anime.synopsis.isNotBlank()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                                    .clickable { expandSynopsis = !expandSynopsis }
                            ) {
                                Text(
                                    text = anime.synopsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = if (expandSynopsis) Int.MAX_VALUE else 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (expandSynopsis) "Tutup" else "Selengkapnya",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Episodes Header
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val watchedCount = sortedEpisodes.count { it.id in watchedEpisodeIds }
                            Column {
                                Text(
                                    text = "Episode (${sortedEpisodes.size})",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                if (watchedCount > 0) {
                                    Text(
                                        text = "$watchedCount sudah ditonton",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (sortedEpisodes.isNotEmpty()) {
                                    Surface(
                                        onClick = { showBatchSheet = true },
                                        shape = RoundedCornerShape(100),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DownloadForOffline,
                                                contentDescription = "Download Batch",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Batch",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    onClick = { viewModel.toggleSortOrder() },
                                    shape = RoundedCornerShape(100),
                                    color = surfaceCardColor
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapVert,
                                            contentDescription = "Urutkan",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (uiState.ascendingOrder) "Terlama" else "Terbaru",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Episode Items (Android Material 3 Expressive segmented cards)
                    if (sortedEpisodes.isNotEmpty()) {
                        item {
                            SettingsSectionGroup(
                                modifier = Modifier.padding(horizontal = 20.dp)
                            ) {
                                val lastIdx = sortedEpisodes.lastIndex
                                sortedEpisodes.forEachIndexed { index, ep ->
                                    val position = when {
                                        lastIdx == 0 -> SettingsCardPosition.SINGLE
                                        index == 0 -> SettingsCardPosition.TOP
                                        index == lastIdx -> SettingsCardPosition.BOTTOM
                                        else -> SettingsCardPosition.MIDDLE
                                    }
                                    val isLastWatched = history?.episodeId == ep.id
                                    val isWatched = ep.id in watchedEpisodeIds || isLastWatched
                                    val downloadState = downloadsByEpisodeId[ep.id]
                                    SettingsCardSurface(
                                        position = position,
                                        onClick = { onEpisodeClick(anime.slug, ep.id) },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        EpisodeListRow(
                                            episode = ep,
                                            fallbackPoster = anime.poster,
                                            isLastWatched = isLastWatched,
                                            isWatched = isWatched,
                                            downloadState = downloadState,
                                            onDownloadClick = {
                                                when (downloadState?.status) {
                                                    EpisodeDownloadManager.STATUS_COMPLETED -> {
                                                        deleteDownloadTarget = downloadState
                                                    }
                                                    EpisodeDownloadManager.STATUS_DOWNLOADING,
                                                    EpisodeDownloadManager.STATUS_QUEUED -> {
                                                        Toast.makeText(
                                                            context,
                                                            "Episode ${ep.formattedNumber} sedang dalam antrian unduhan",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                    else -> {
                                                        val supportedQualities = ep.streams
                                                            .filter { StreamExtractor.isDownloadableServer(it) }
                                                            .map { it.quality }
                                                            .distinct()
                                                        if (supportedQualities.size > 1) {
                                                            qualityPickerEpisode = ep
                                                        } else {
                                                            runWithDownloadPermissions {
                                                                viewModel.downloadEpisode(
                                                                    context = context,
                                                                    episode = ep,
                                                                    preferredQuality = supportedQualities.firstOrNull()
                                                                ) { msg ->
                                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Related Anime
                    if (uiState.relatedAnime.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SectionHeader(title = "Terkait / Season Lain")
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(uiState.relatedAnime, key = { "rel_${it.slug}" }) { related ->
                                        AnimePosterCard(
                                            anime = related,
                                            onClick = { onAnimeClick(related.slug) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Recommendations
                    if (uiState.recommendations.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SectionHeader(title = "Rekomendasi Serupa")
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(uiState.recommendations, key = { "rec_${it.slug}" }) { rec ->
                                        AnimePosterCard(
                                            anime = rec,
                                            onClick = { onAnimeClick(rec.slug) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pinned collapsing top bar: transparent floating back on hero -> solid pinned bar with 1-line title on scroll
        val activeAnimeTitle = uiState.anime?.displayTitle.orEmpty()
        val backIconTint = lerpColor(
            Color.White,
            MaterialTheme.colorScheme.onSurface,
            collapseFraction
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(surfaceCardColor.copy(alpha = collapseFraction))
                .statusBarsPadding()
                .height(64.dp)
                .padding(horizontal = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f * (1f - collapseFraction)))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = backIconTint
                    )
                }

                if (activeAnimeTitle.isNotBlank()) {
                    Text(
                        text = activeAnimeTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                            .graphicsLayer {
                                alpha = collapseFraction
                                translationY = (1f - collapseFraction) * 18f
                            }
                    )
                }
            }
        }
    }

    // Quality picker sheet for single episode download
    val epForQuality = qualityPickerEpisode
    if (epForQuality != null) {
        val qualities = remember(epForQuality) {
            epForQuality.streams
                .filter { StreamExtractor.isDownloadableServer(it) }
                .map { it.quality }
                .distinct()
        }
        ModalBottomSheet(
            onDismissRequest = { qualityPickerEpisode = null },
            containerColor = pageBackground,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Unduh Episode ${epForQuality.formattedNumber}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Pilih resolusi video (.mp4 akan disimpan ke Downloads/FreeStream)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                SettingsSectionGroup {
                    val lastIdx = qualities.lastIndex
                    qualities.forEachIndexed { index, quality ->
                        val position = when {
                            lastIdx == 0 -> SettingsCardPosition.SINGLE
                            index == 0 -> SettingsCardPosition.TOP
                            index == lastIdx -> SettingsCardPosition.BOTTOM
                            else -> SettingsCardPosition.MIDDLE
                        }
                        SettingsCardSurface(
                            position = position,
                            onClick = {
                                qualityPickerEpisode = null
                                runWithDownloadPermissions {
                                    viewModel.downloadEpisode(
                                        context = context,
                                        episode = epForQuality,
                                        preferredQuality = quality
                                    ) { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "MP4 • $quality",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    // Batch Download Bottom Sheet
    if (showBatchSheet && uiState.episodes.isNotEmpty()) {
        val allEpisodesAsc = remember(uiState.episodes) {
            uiState.episodes.sortedBy { it.episodeNumber }
        }
        val availableQualities = remember(allEpisodesAsc) {
            val q = allEpisodesAsc
                .flatMap { it.streams }
                .filter { StreamExtractor.isDownloadableServer(it) }
                .map { it.quality }
                .distinct()
            q.ifEmpty { listOf("720p", "480p") }
        }
        var selectedQuality by remember(availableQualities) {
            mutableStateOf(
                availableQualities.firstOrNull { it.contains("720") } ?: availableQualities.first()
            )
        }
        var selectedIds by remember(allEpisodesAsc) {
            mutableStateOf(
                allEpisodesAsc
                    .filter { ep ->
                        val st = downloadsByEpisodeId[ep.id]?.status
                        st != EpisodeDownloadManager.STATUS_COMPLETED &&
                            st != EpisodeDownloadManager.STATUS_DOWNLOADING
                    }
                    .map { it.id }
                    .toSet()
            )
        }

        ModalBottomSheet(
            onDismissRequest = { if (!isQueueingDownload) showBatchSheet = false },
            containerColor = pageBackground,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Download Batch",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = {
                            selectedIds = if (selectedIds.size == allEpisodesAsc.size) {
                                emptySet()
                            } else {
                                allEpisodesAsc.map { it.id }.toSet()
                            }
                        }
                    ) {
                        Text(
                            text = if (selectedIds.size == allEpisodesAsc.size) "Batal Semua" else "Pilih Semua"
                        )
                    }
                }

                // Quality chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    items(availableQualities) { q ->
                        FilterChip(
                            selected = selectedQuality == q,
                            onClick = { selectedQuality = q },
                            label = { Text(q) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(allEpisodesAsc, key = { "batch_${it.id}" }) { ep ->
                        val dlStatus = downloadsByEpisodeId[ep.id]?.status
                        val isChecked = ep.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedIds = if (isChecked) {
                                        selectedIds - ep.id
                                    } else {
                                        selectedIds + ep.id
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) selectedIds + ep.id else selectedIds - ep.id
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Episode ${ep.formattedNumber}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (ep.title.isNotBlank()) {
                                    Text(
                                        text = ep.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (dlStatus == EpisodeDownloadManager.STATUS_COMPLETED) {
                                Text(
                                    text = "Terunduh",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else if (dlStatus == EpisodeDownloadManager.STATUS_DOWNLOADING) {
                                Text(
                                    text = "Mengunduh...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        val chosen = allEpisodesAsc.filter { it.id in selectedIds }
                        showBatchSheet = false
                        runWithDownloadPermissions {
                            Toast.makeText(
                                context,
                                "Menyiapkan ${chosen.size} episode ($selectedQuality)...",
                                Toast.LENGTH_SHORT
                            ).show()
                            viewModel.downloadBatch(
                                context = context,
                                episodes = chosen,
                                preferredQuality = selectedQuality
                            ) { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    enabled = selectedIds.isNotEmpty() && !isQueueingDownload,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Unduh ${selectedIds.size} Episode ($selectedQuality)",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Delete downloaded episode confirmation
    val targetDelete = deleteDownloadTarget
    if (targetDelete != null) {
        IosAlertDialog(
            title = "Hapus Unduhan?",
            message = "File Episode ${targetDelete.formattedEpisodeNumber} (${targetDelete.quality}) akan dihapus dari perangkat.",
            confirmText = "Hapus",
            dismissText = "Batal",
            isDestructiveConfirm = true,
            onConfirm = {
                deleteDownloadTarget = null
                viewModel.deleteDownload(context, targetDelete)
                Toast.makeText(context, "Unduhan dihapus", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { deleteDownloadTarget = null }
        )
    }
}

@Composable
private fun EpisodeListRow(
    episode: EpisodeSummary,
    fallbackPoster: String,
    isLastWatched: Boolean,
    isWatched: Boolean,
    downloadState: DownloadedEpisodeEntity?,
    onDownloadClick: () -> Unit
) {
    var useFallback by remember(episode.thumbnail, fallbackPoster) {
        mutableStateOf(episode.thumbnail.isBlank())
    }
    var imageFailed by remember(episode.thumbnail, fallbackPoster) {
        mutableStateOf(false)
    }
    val activeThumbModel = if (useFallback) fallbackPoster else episode.thumbnail

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isLastWatched) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else Color.Transparent
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(58.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        )
                    )
            ) {
                if (!imageFailed && activeThumbModel.isNotBlank()) {
                    AsyncImage(
                        model = activeThumbModel,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        onError = {
                            if (!useFallback && fallbackPoster.isNotBlank() && fallbackPoster != episode.thumbnail) {
                                useFallback = true
                            } else {
                                imageFailed = true
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (isWatched) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.22f))
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.58f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (isWatched) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Sudah ditonton",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Episode ${episode.formattedNumber}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isWatched && !isLastWatched) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (isLastWatched) {
                        Text(
                            text = "• Terakhir ditonton",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (isWatched) {
                        Text(
                            text = "• Ditonton",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = episode.title.ifBlank { "Episode ${episode.formattedNumber}" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (episode.streams.isNotEmpty()) {
                    val qualities = episode.streams.map { it.quality }.distinct().joinToString(" / ")
                    Text(
                        text = "${episode.streams.size} server • $qualities",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }

            IconButton(
                onClick = onDownloadClick,
                modifier = Modifier.size(38.dp)
            ) {
                when (downloadState?.status) {
                    EpisodeDownloadManager.STATUS_QUEUED,
                    EpisodeDownloadManager.STATUS_DOWNLOADING -> {
                        if (downloadState.totalBytes > 0L) {
                            CircularProgressIndicator(
                                progress = { downloadState.progressFraction },
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    EpisodeDownloadManager.STATUS_COMPLETED -> {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = "Terunduh",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    EpisodeDownloadManager.STATUS_FAILED -> {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Ulangi Unduhan",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Unduh Episode",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
}
