package com.freestream.app.ui.screens.library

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
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.freestream.app.ui.components.IosAlertDialog
import com.freestream.app.ui.components.IosGroupedSection
import com.freestream.app.ui.components.IosInsetDivider
import com.freestream.app.ui.components.IosSegmentedControl
import com.freestream.app.ui.theme.AppleGold
import com.freestream.app.ui.theme.AppleRed

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onAnimeClick: (String) -> Unit,
    onResumeEpisodeClick: (animeSlug: String, episodeId: String) -> Unit
) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    // 0 = Riwayat (first), 1 = Favorit
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // iOS Large Title Header (AdSkip StatsTabContent style — fixed consistent spacing)
        Text(
            text = "Pustaka",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Riwayat tontonan dan anime favorit tersimpan lokal di perangkatmu.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(18.dp))

        IosSegmentedControl(
            options = listOf("Riwayat (${history.size})", "Favorit (${favorites.size})"),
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
                        IosGroupedSection(header = "Terakhir Ditonton") {
                            history.forEachIndexed { index, item ->
                                if (index > 0) {
                                    IosInsetDivider(startPadding = 82.dp)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onResumeEpisodeClick(item.animeSlug, item.episodeId)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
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

                        // AdSkip-style destructive reset button at bottom
                        IosGroupedSection {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showClearHistoryDialog = true }
                                    .padding(vertical = 14.dp),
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
            } else {
                // Favorit Tab
                if (favorites.isEmpty()) {
                    EmptyLibraryCard(
                        icon = Icons.Rounded.BookmarkBorder,
                        title = "Belum Ada Favorit",
                        subtitle = "Simpan anime favoritmu dari halaman detail agar mudah diakses kapan saja."
                    )
                } else {
                    IosGroupedSection(header = "Anime Tersimpan") {
                        favorites.forEachIndexed { index, fav ->
                            if (index > 0) {
                                IosInsetDivider(startPadding = 82.dp)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAnimeClick(fav.slug) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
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

        Spacer(modifier = Modifier.height(104.dp))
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
}

@Composable
private fun EmptyLibraryCard(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    IosGroupedSection {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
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
