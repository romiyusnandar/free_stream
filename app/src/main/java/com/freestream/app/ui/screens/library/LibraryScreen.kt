package com.freestream.app.ui.screens.library

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.freestream.app.data.download.EpisodeDownloadManager
import com.freestream.app.data.local.DownloadedEpisodeEntity
import com.freestream.app.ui.components.IosAlertDialog
import com.freestream.app.ui.components.IosSegmentedControl
import com.freestream.app.ui.components.SettingsCardPosition
import com.freestream.app.ui.components.SettingsCardSurface
import com.freestream.app.ui.components.SettingsSectionGroup
import com.freestream.app.ui.theme.AppleGold
import com.freestream.app.ui.theme.AppleRed
import com.freestream.app.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onAnimeClick: (String) -> Unit,
    onResumeEpisodeClick: (animeSlug: String, episodeId: String) -> Unit
) {
    val context = LocalContext.current
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    // 0 = Riwayat, 1 = Unduhan, 2 = Favorit
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var deleteDownloadTarget by remember { mutableStateOf<DownloadedEpisodeEntity?>(null) }
    var isDownloadSelectionMode by remember { mutableStateOf(false) }
    var selectedDownloadIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingBulkDeleteItems by remember { mutableStateOf<List<DownloadedEpisodeEntity>?>(null) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        viewModel.importLocalVideos(context, uris) { imported ->
            val msg = if (imported > 0) {
                "$imported video berhasil diimpor ke Unduhan"
            } else {
                "Video yang dipilih sudah ada di daftar Unduhan"
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun openVideoImporter() {
        videoPickerLauncher.launch(arrayOf("video/*"))
    }

    LaunchedEffect(selectedTab, downloads.size) {
        if (selectedTab != 1 || downloads.isEmpty()) {
            isDownloadSelectionMode = false
            selectedDownloadIds = emptySet()
        } else {
            val validIds = downloads.map { it.episodeId }.toSet()
            selectedDownloadIds = selectedDownloadIds.intersect(validIds)
        }
    }

    val hasActiveDownloads = downloads.any {
        it.status == EpisodeDownloadManager.STATUS_DOWNLOADING ||
            it.status == EpisodeDownloadManager.STATUS_QUEUED
    }
    LaunchedEffect(hasActiveDownloads, selectedTab) {
        viewModel.syncDownloads(context)
        while (hasActiveDownloads) {
            delay(1_500L)
            viewModel.syncDownloads(context)
        }
    }

    val isDark = LocalIsDarkTheme.current
    val colorScheme = MaterialTheme.colorScheme
    val pageBackground = if (isDark) {
        colorScheme.background
    } else {
        colorScheme.surfaceContainer
    }
    val collapsedBarColor = if (isDark) {
        colorScheme.surfaceContainerHigh
    } else {
        colorScheme.surfaceContainerLowest
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = {
                    val collapsedFraction = scrollBehavior.state.collapsedFraction
                    Text(
                        text = "Pustaka",
                        style = if (collapsedFraction > 0.5f) {
                            MaterialTheme.typography.titleLarge
                        } else {
                            MaterialTheme.typography.displaySmall
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = pageBackground,
                    scrolledContainerColor = collapsedBarColor,
                    titleContentColor = colorScheme.onBackground
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Riwayat tontonan, unduhan offline, dan anime favorit tersimpan lokal di perangkatmu.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

        IosSegmentedControl(
            options = listOf("Riwayat", "Unduhan", "Favorit"),
            selectedIndex = selectedTab,
            onOptionSelected = { selectedTab = it }
        )

        Spacer(modifier = Modifier.height(16.dp))

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                val spec = tween<IntOffset>(durationMillis = 240, easing = FastOutSlowInEasing)
                val fadeSpec = tween<Float>(durationMillis = 200, easing = FastOutSlowInEasing)
                (slideInHorizontally(animationSpec = spec) { (it * 0.12f * direction).toInt() } +
                    fadeIn(animationSpec = fadeSpec)) togetherWith
                    (slideOutHorizontally(animationSpec = spec) { (-it * 0.12f * direction).toInt() } +
                        fadeOut(animationSpec = fadeSpec))
            },
            label = "librarySubTab"
        ) { tab ->
            if (tab == 0) {
                // Riwayat Tab
                if (history.isEmpty()) {
                    EmptyLibraryCard(
                        icon = Icons.Rounded.History,
                        title = "Belum Ada Riwayat",
                        subtitle = "Episode yang kamu tonton akan otomatis tersimpan di sini."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        SettingsSectionGroup(title = "Terakhir Ditonton") {
                            val lastIdx = history.lastIndex
                            history.forEachIndexed { index, item ->
                                val position = when {
                                    lastIdx == 0 -> SettingsCardPosition.SINGLE
                                    index == 0 -> SettingsCardPosition.TOP
                                    index == lastIdx -> SettingsCardPosition.BOTTOM
                                    else -> SettingsCardPosition.MIDDLE
                                }
                                SettingsCardSurface(
                                    position = position,
                                    onClick = {
                                        onResumeEpisodeClick(item.animeSlug, item.episodeId)
                                    },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        AsyncImage(
                                            model = item.animePoster,
                                            contentDescription = item.animeTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(54.dp)
                                                .height(74.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "EPISODE ${item.formattedEpisodeNumber}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = item.animeTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = item.formattedProgressTime ?: item.episodeTitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.progressFraction > 0f) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(3.dp)
                                                        .clip(RoundedCornerShape(100))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(item.progressFraction)
                                                            .height(3.dp)
                                                            .clip(RoundedCornerShape(100))
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                onResumeEpisodeClick(item.animeSlug, item.episodeId)
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Lanjutkan",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { viewModel.removeHistoryItem(item.animeSlug) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Hapus riwayat",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Destructive reset button
                        SettingsCardSurface(
                            position = SettingsCardPosition.SINGLE,
                            onClick = { showClearHistoryDialog = true },
                            contentPadding = PaddingValues(vertical = 14.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Hapus Semua Riwayat",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = AppleRed,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else if (tab == 1) {
                // Unduhan Tab — dipisah per card anime
                if (downloads.isEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EmptyLibraryCard(
                            icon = Icons.Rounded.DownloadDone,
                            title = "Belum Ada Unduhan",
                            subtitle = "Unduh episode dari halaman detail anime untuk ditonton offline. File video tersimpan di Downloads/FreeStream."
                        )
                        Surface(
                            onClick = { openVideoImporter() },
                            shape = RoundedCornerShape(100),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = "Impor Video",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Impor Video dari Penyimpanan",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                } else {
                    val groupedDownloads = remember(downloads) {
                        downloads
                            .groupBy { it.animeSlug }
                            .values
                            .sortedByDescending { group -> group.maxOfOrNull { it.downloadedAt } ?: 0L }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        // Action bar: Pilih / Hapus Semua atau Multi-Select actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isDownloadSelectionMode) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = {
                                            isDownloadSelectionMode = true
                                            selectedDownloadIds = emptySet()
                                        },
                                        shape = RoundedCornerShape(100),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Checklist,
                                                contentDescription = "Pilih unduhan",
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Pilih",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = { openVideoImporter() },
                                        shape = RoundedCornerShape(100),
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FolderOpen,
                                                contentDescription = "Impor video",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Impor",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = { pendingBulkDeleteItems = downloads },
                                    shape = RoundedCornerShape(100),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Hapus semua",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Hapus Semua",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = {
                                            isDownloadSelectionMode = false
                                            selectedDownloadIds = emptySet()
                                        },
                                        shape = RoundedCornerShape(100),
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                                    ) {
                                        Text(
                                            text = "Batal",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }

                                    val allSelected = selectedDownloadIds.size == downloads.size
                                    Surface(
                                        onClick = {
                                            selectedDownloadIds = if (allSelected) {
                                                emptySet()
                                            } else {
                                                downloads.map { it.episodeId }.toSet()
                                            }
                                        },
                                        shape = RoundedCornerShape(100),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = if (allSelected) "Kosongkan" else "Pilih Semua",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        if (selectedDownloadIds.isNotEmpty()) {
                                            pendingBulkDeleteItems = downloads.filter { it.episodeId in selectedDownloadIds }
                                        }
                                    },
                                    enabled = selectedDownloadIds.isNotEmpty(),
                                    shape = RoundedCornerShape(100),
                                    color = if (selectedDownloadIds.isNotEmpty()) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    }
                                ) {
                                    Text(
                                        text = "Hapus (${selectedDownloadIds.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selectedDownloadIds.isNotEmpty()) {
                                            MaterialTheme.colorScheme.onError
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        groupedDownloads.forEach { animeGroup ->
                            val first = animeGroup.first()
                            val sortedEps = animeGroup.sortedBy { it.episodeNumber }
                            val totalGroupBytes = sortedEps.sumOf { it.totalBytes.coerceAtLeast(it.downloadedBytes) }
                            val failedEps = sortedEps.filter { it.status == EpisodeDownloadManager.STATUS_FAILED }
                            val groupIds = sortedEps.map { it.episodeId }.toSet()
                            val allGroupSelected = groupIds.isNotEmpty() && groupIds.all { it in selectedDownloadIds }

                            SettingsSectionGroup {
                                // Anime Group Header as TOP segmented card
                                SettingsCardSurface(
                                    position = if (sortedEps.isEmpty()) SettingsCardPosition.SINGLE else SettingsCardPosition.TOP,
                                    onClick = {
                                        if (isDownloadSelectionMode) {
                                            selectedDownloadIds = if (allGroupSelected) {
                                                selectedDownloadIds - groupIds
                                            } else {
                                                selectedDownloadIds + groupIds
                                            }
                                        } else {
                                            onAnimeClick(first.animeSlug)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        if (isDownloadSelectionMode) {
                                            Checkbox(
                                                checked = allGroupSelected,
                                                onCheckedChange = { checked ->
                                                    selectedDownloadIds = if (checked) {
                                                        selectedDownloadIds + groupIds
                                                    } else {
                                                        selectedDownloadIds - groupIds
                                                    }
                                                }
                                            )
                                        }
                                        AsyncImage(
                                            model = first.animePoster,
                                            contentDescription = first.animeTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(46.dp)
                                                .height(62.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = first.animeTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            val meta = buildString {
                                                append("${sortedEps.size} episode")
                                                if (totalGroupBytes > 0L) {
                                                    append(" • ${formatDownloadSize(totalGroupBytes)}")
                                                }
                                            }
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!isDownloadSelectionMode && failedEps.isNotEmpty()) {
                                            Surface(
                                                onClick = {
                                                    Toast.makeText(
                                                        context,
                                                        "Mengulang ${failedEps.size} episode gagal...",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                    viewModel.retryFailedDownloads(context, failedEps) { msg ->
                                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                shape = RoundedCornerShape(100),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Refresh,
                                                        contentDescription = "Ulangi gagal",
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = "Ulangi",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Episode rows as MIDDLE/BOTTOM segmented cards
                                val lastEpIdx = sortedEps.lastIndex
                                sortedEps.forEachIndexed { epIdx, item ->
                                    val epPosition = if (epIdx == lastEpIdx) {
                                        SettingsCardPosition.BOTTOM
                                    } else {
                                        SettingsCardPosition.MIDDLE
                                    }
                                    val isCompleted = item.status == EpisodeDownloadManager.STATUS_COMPLETED
                                    val isDownloading = item.status == EpisodeDownloadManager.STATUS_DOWNLOADING
                                    val isQueued = item.status == EpisodeDownloadManager.STATUS_QUEUED
                                    val isFailed = item.status == EpisodeDownloadManager.STATUS_FAILED
                                    val isChecked = item.episodeId in selectedDownloadIds

                                    SettingsCardSurface(
                                        position = epPosition,
                                        enabled = isDownloadSelectionMode || isCompleted,
                                        onClick = {
                                            if (isDownloadSelectionMode) {
                                                selectedDownloadIds = if (isChecked) {
                                                    selectedDownloadIds - item.episodeId
                                                } else {
                                                    selectedDownloadIds + item.episodeId
                                                }
                                            } else {
                                                onResumeEpisodeClick(item.animeSlug, item.episodeId)
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                        if (isDownloadSelectionMode) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { checked ->
                                                    selectedDownloadIds = if (checked) {
                                                        selectedDownloadIds + item.episodeId
                                                    } else {
                                                        selectedDownloadIds - item.episodeId
                                                    }
                                                }
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Episode ${item.formattedEpisodeNumber}",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        text = item.quality,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            val statusText = when {
                                                isQueued -> "Menunggu antrian..."
                                                isDownloading && item.totalBytes > 0L -> {
                                                    val pct = (item.progressFraction * 100).toInt()
                                                    "Mengunduh $pct% • ${formatDownloadSize(item.downloadedBytes)} / ${formatDownloadSize(item.totalBytes)}"
                                                }
                                                isDownloading -> "Mengunduh..."
                                                isCompleted && item.totalBytes > 0L -> "Terunduh • ${formatDownloadSize(item.totalBytes)}"
                                                isCompleted -> "Siap ditonton offline"
                                                else -> item.errorMessage.ifBlank { "Unduhan gagal • ketuk ulangi" }
                                            }
                                            Text(
                                                text = statusText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isFailed) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isDownloading && item.totalBytes > 0L) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(3.dp)
                                                        .clip(RoundedCornerShape(100))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(item.progressFraction)
                                                            .height(3.dp)
                                                            .clip(RoundedCornerShape(100))
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                }
                                            }
                                        }

                                        if (!isDownloadSelectionMode) {
                                            if (isCompleted) {
                                                IconButton(
                                                    onClick = { onResumeEpisodeClick(item.animeSlug, item.episodeId) },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PlayArrow,
                                                        contentDescription = "Putar offline",
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { EpisodeDownloadManager.openInExternalPlayer(context, item) },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                        contentDescription = "Buka di player device",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            } else if (isFailed) {
                                                IconButton(
                                                    onClick = {
                                                        Toast.makeText(
                                                            context,
                                                            "Mengulang Episode ${item.formattedEpisodeNumber}...",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                        viewModel.retryDownload(context, item) { msg ->
                                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Refresh,
                                                        contentDescription = "Ulangi unduhan",
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }

                                                IconButton(
                                                    onClick = { deleteDownloadTarget = item },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Hapus unduhan",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = "File .mp4 tersimpan di folder Downloads/FreeStream pada perangkatmu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            } else {
                // Favorit Tab
                if (favorites.isEmpty()) {
                    EmptyLibraryCard(
                        icon = Icons.Rounded.BookmarkBorder,
                        title = "Belum Ada Favorit",
                        subtitle = "Simpan anime favoritmu dari halaman detail agar mudah diakses kapan saja."
                    )
                } else {
                    SettingsSectionGroup(title = "Anime Tersimpan") {
                        val lastFavIdx = favorites.lastIndex
                        favorites.forEachIndexed { index, fav ->
                            val position = when {
                                lastFavIdx == 0 -> SettingsCardPosition.SINGLE
                                index == 0 -> SettingsCardPosition.TOP
                                index == lastFavIdx -> SettingsCardPosition.BOTTOM
                                else -> SettingsCardPosition.MIDDLE
                            }
                            SettingsCardSurface(
                                position = position,
                                onClick = { onAnimeClick(fav.slug) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    AsyncImage(
                                        model = fav.poster,
                                        contentDescription = fav.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(54.dp)
                                            .height(74.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = fav.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (fav.rating.isNotBlank() && fav.rating != "N/A") {
                                                Icon(
                                                    imageVector = Icons.Rounded.Star,
                                                    contentDescription = null,
                                                    tint = AppleGold,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = fav.rating,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Text(
                                                text = "${fav.type} • ${fav.status}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { viewModel.removeFavorite(fav.slug) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Hapus favorit",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(104.dp))
        }
    }

    if (showClearHistoryDialog) {
        IosAlertDialog(
            title = "Hapus Semua Riwayat?",
            message = "Semua riwayat tontonan lokal di perangkat ini akan dihapus permanen.",
            confirmText = "Hapus",
            dismissText = "Batal",
            isDestructiveConfirm = true,
            onConfirm = {
                showClearHistoryDialog = false
                viewModel.clearAllHistory()
            },
            onDismiss = { showClearHistoryDialog = false }
        )
    }

    val targetDlDelete = deleteDownloadTarget
    if (targetDlDelete != null) {
        IosAlertDialog(
            title = "Hapus Unduhan?",
            message = "File ${targetDlDelete.fileName} akan dihapus dari perangkat.",
            confirmText = "Hapus",
            dismissText = "Batal",
            isDestructiveConfirm = true,
            onConfirm = {
                deleteDownloadTarget = null
                viewModel.deleteDownload(context, targetDlDelete)
                Toast.makeText(context, "Unduhan dihapus", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { deleteDownloadTarget = null }
        )
    }

    val bulkTargets = pendingBulkDeleteItems
    if (bulkTargets != null && bulkTargets.isNotEmpty()) {
        val isAll = bulkTargets.size == downloads.size
        IosAlertDialog(
            title = if (isAll) "Hapus Semua Unduhan?" else "Hapus ${bulkTargets.size} Unduhan?",
            message = "${bulkTargets.size} file video yang dipilih akan dihapus permanen dari perangkat.",
            confirmText = "Hapus",
            dismissText = "Batal",
            isDestructiveConfirm = true,
            onConfirm = {
                pendingBulkDeleteItems = null
                isDownloadSelectionMode = false
                selectedDownloadIds = emptySet()
                viewModel.deleteDownloads(context, bulkTargets)
                Toast.makeText(context, "${bulkTargets.size} unduhan dihapus", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { pendingBulkDeleteItems = null }
        )
    }
}

private fun formatDownloadSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

@Composable
private fun EmptyLibraryCard(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    SettingsCardSurface(
        position = SettingsCardPosition.SINGLE,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 36.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
