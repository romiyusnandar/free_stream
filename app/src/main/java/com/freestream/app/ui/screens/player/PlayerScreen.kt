package com.freestream.app.ui.screens.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.freestream.app.R
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ContentDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.FileDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.freestream.app.data.local.AppPreferences
import com.freestream.app.data.remote.EpisodeSummary
import com.freestream.app.data.remote.ResolvedPlayback
import com.freestream.app.data.remote.StreamSource
import com.freestream.app.ui.components.ErrorStateCard
import com.freestream.app.ui.components.ExpressiveLoadingIndicator
import com.freestream.app.ui.components.ExpressivePressSurface
import com.freestream.app.ui.components.IosAlertDialog
import com.freestream.app.ui.components.SettingsCardPosition
import com.freestream.app.ui.components.SettingsCardSurface
import com.freestream.app.ui.components.SettingsSectionGroup
import com.freestream.app.ui.components.ShimmerBox
import com.freestream.app.ui.theme.AppleGold
import com.freestream.app.ui.theme.ExpressiveMotion
import com.freestream.app.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream

private const val CHROME_MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private val SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

private val BLOCKED_AD_HOST_KEYWORDS = listOf(
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "adservice.google",
    "popads.net",
    "popcash.net",
    "propellerads.com",
    "adsterra",
    "exoclick",
    "juicyads",
    "tsyndicate",
    "onclickperformance",
    "acscdn.com",
    "highperformanceformat",
    "profitablegate",
    "profitablecpmrate",
    "effectivecpmnetwork.com",
    "humeraldurezza.com",
    "bvtpk.com",
    "clarity.ms",
    "ad-maven",
    "admaven",
    "trafficjunky",
    "hilltopads",
    "monetag",
    "clickadu",
    "galaksion",
    "bidgear",
    "mgid.com",
    "outbrain.com",
    "taboola.com",
    "histats.com",
    "mc.yandex.ru",
    "googletagmanager.com",
    "betteradsystem",
    "topcreativeformat",
    "effectivegatecpm",
    "realsrv.com",
    "exdynsrv.com",
    "a-ads.com",
    "adskeeper"
)

private const val BLOCK_POPUP_JS = """
(function() {
  try {
    window.open = function() { return null; };
  } catch (e) {}
})();
"""

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    isMiniPlayer: Boolean,
    hasBottomTabBar: Boolean,
    isInPipMode: Boolean,
    onPipEligibleChanged: (Boolean) -> Unit,
    onRequestEnterPip: () -> Unit,
    onCurrentEpisodeChanged: (String) -> Unit,
    onMinimizeClick: () -> Unit,
    onExpandClick: () -> Unit,
    onCloseClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val completedDownloadIds by viewModel.completedDownloadIds.collectAsStateWithLifecycle()
    val isPipEnabled by AppPreferences.pipEnabledState
    val isAutoNextEnabled by AppPreferences.autoNextEnabledState
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    var webCustomView by remember { mutableStateOf<View?>(null) }
    var webCustomViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var isNativeFullscreen by remember { mutableStateOf(false) }

    var showServerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    var reloadNonce by remember { mutableIntStateOf(0) }
    var webLoadProgress by remember { mutableIntStateOf(0) }

    val resolved = uiState.resolvedPlayback
    val nativeVideo = resolved as? ResolvedPlayback.NativeVideo
    val webEmbed = resolved as? ResolvedPlayback.WebEmbed
    val isNativeVideoActive = nativeVideo != null
    val isPlaybackActive = resolved != null

    // Hoisted WebView instance (for Mega / WebEmbed) so minimizing/expanding/PiP NEVER stops or reloads playback
    val hostedWebView: WebView? = remember(webEmbed?.embedUrl, reloadNonce) {
        if (webEmbed == null) {
            null
        } else {
            createConfiguredWebView(
                context = context,
                url = webEmbed.embedUrl,
                onProgressChanged = { webLoadProgress = it },
                onSniffedHlsStream = { m3u8Url, referer ->
                    viewModel.upgradeToNativeHls(m3u8Url, referer)
                },
                onEnterFullscreen = { view, callback ->
                    if (isMiniPlayer) onExpandClick()
                    webCustomView = view
                    webCustomViewCallback = callback
                    activity?.let { act ->
                        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
                            systemBarsBehavior =
                                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            hide(WindowInsetsCompat.Type.systemBars())
                        }
                    }
                },
                onExitFullscreen = {
                    webCustomViewCallback?.onCustomViewHidden()
                    webCustomView = null
                    webCustomViewCallback = null
                    activity?.let { act ->
                        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
                            show(WindowInsetsCompat.Type.systemBars())
                        }
                    }
                }
            )
        }
    }

    DisposableEffect(hostedWebView, lifecycleOwner) {
        if (hostedWebView == null) {
            onDispose { }
        } else {
            val webLifecycleObserver = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> hostedWebView.onPause()
                    Lifecycle.Event.ON_START -> hostedWebView.onResume()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(webLifecycleObserver)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(webLifecycleObserver)
                (hostedWebView.parent as? ViewGroup)?.removeView(hostedWebView)
                hostedWebView.stopLoading()
                hostedWebView.loadUrl("about:blank")
                hostedWebView.destroy()
            }
        }
    }

    // Hoisted ExoPlayer instance so minimizing/expanding NEVER reloads or interrupts playback
    var isExoBuffering by remember { mutableStateOf(true) }
    var isExoPlaying by remember { mutableStateOf(true) }
    val latestAutoNext by rememberUpdatedState(isAutoNextEnabled)

    val exoPlayer: ExoPlayer? = remember(nativeVideo?.videoUrl) {
        if (nativeVideo == null) {
            null
        } else {
            val isLocalStorageUri = nativeVideo.videoUrl.startsWith("content://") ||
                nativeVideo.videoUrl.startsWith("file://")
            val dataSourceFactory: DataSource.Factory = if (isLocalStorageUri) {
                // Strictly local-only DataSource: zero HTTP/network access possible
                DataSource.Factory {
                    if (nativeVideo.videoUrl.startsWith("content://")) {
                        ContentDataSource(context)
                    } else {
                        FileDataSource()
                    }
                }
            } else {
                val httpDataSourceFactory = DefaultHttpDataSource.Factory()
                    .setUserAgent(CHROME_MOBILE_UA)
                    .setAllowCrossProtocolRedirects(true)
                    .apply {
                        if (!nativeVideo.referer.isNullOrBlank()) {
                            setDefaultRequestProperties(mapOf("Referer" to nativeVideo.referer))
                        }
                    }
                DefaultDataSource.Factory(context, httpDataSourceFactory)
            }
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .build()
                .apply {
                    setMediaItem(MediaItem.fromUri(nativeVideo.videoUrl))
                    if (uiState.resumePositionMs > 0L) {
                        seekTo(uiState.resumePositionMs)
                    }
                    setPlaybackSpeed(uiState.playbackSpeed)
                    playWhenReady = true
                    prepare()
                }
        }
    }

    LaunchedEffect(uiState.playbackSpeed, exoPlayer) {
        exoPlayer?.setPlaybackSpeed(uiState.playbackSpeed)
    }

    // Pause active online playback immediately if Wi-Fi drops and switches to cellular mid-stream
    LaunchedEffect(uiState.isPausedForCellularMidPlayback, exoPlayer, hostedWebView) {
        if (uiState.isPausedForCellularMidPlayback) {
            exoPlayer?.pause()
            hostedWebView?.onPause()
        }
    }

    // Re-check cellular status whenever user expands mini-player back to full screen
    LaunchedEffect(isMiniPlayer) {
        if (!isMiniPlayer) {
            viewModel.checkCellularMidPlayback()
        }
    }

    // Keep MainActivity's saved episode ID in sync whenever the user switches episodes
    // (Next button, Auto-Next in PiP, or episode list) so Activity recreation never
    // reloads an older initial episode and overwrites watch history.
    LaunchedEffect(uiState.currentEpisode?.id) {
        val currentEpId = uiState.currentEpisode?.id ?: return@LaunchedEffect
        onCurrentEpisodeChanged(currentEpId)
    }

    val boundEpisodeId = remember(exoPlayer) { uiState.currentEpisode?.id }

    LaunchedEffect(exoPlayer) {
        if (exoPlayer == null) return@LaunchedEffect
        isExoBuffering = true
        while (true) {
            delay(5_000L)
            val dur = exoPlayer.duration
            val pos = exoPlayer.currentPosition
            if (dur > 0L && pos >= 0L) {
                viewModel.savePlaybackProgress(pos, dur, boundEpisodeId)
            }
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        if (exoPlayer == null) {
            onDispose { }
        } else {
            val lifecycleObserver = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    val dur = exoPlayer.duration
                    val pos = exoPlayer.currentPosition
                    if (dur > 0L && pos >= 0L) {
                        viewModel.savePlaybackProgress(pos, dur, boundEpisodeId)
                    }
                    exoPlayer.pause()
                }
            }
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    isExoBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_ENDED) {
                        val dur = exoPlayer.duration
                        if (dur > 0L) {
                            viewModel.savePlaybackProgress(dur, dur, boundEpisodeId)
                        }
                        if (latestAutoNext) {
                            viewModel.playNextEpisodeIfAvailable()
                        }
                    }
                }

                override fun onIsPlayingChanged(playing: Boolean) {
                    isExoPlaying = playing
                    if (!playing) {
                        val dur = exoPlayer.duration
                        val pos = exoPlayer.currentPosition
                        if (dur > 0L && pos >= 0L) {
                            viewModel.savePlaybackProgress(pos, dur, boundEpisodeId)
                        }
                    }
                }
            }
            exoPlayer.addListener(listener)

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                val dur = exoPlayer.duration
                val pos = exoPlayer.currentPosition
                if (dur > 0L && pos >= 0L) {
                    viewModel.savePlaybackProgress(pos, dur, boundEpisodeId)
                }
                exoPlayer.removeListener(listener)
                exoPlayer.release()
            }
        }
    }

    LaunchedEffect(isPlaybackActive, isPipEnabled) {
        onPipEligibleChanged(isPlaybackActive && isPipEnabled)
    }

    DisposableEffect(Unit) {
        onDispose {
            onPipEligibleChanged(false)
            webCustomViewCallback?.onCustomViewHidden()
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
                    show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    fun setSystemFullscreen(enabled: Boolean) {
        activity?.let { act ->
            act.requestedOrientation = if (enabled) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
                if (enabled) {
                    systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    fun exitWebFullscreen() {
        webCustomViewCallback?.onCustomViewHidden()
        webCustomView = null
        webCustomViewCallback = null
        setSystemFullscreen(false)
    }

    fun toggleNativeFullscreen(fullscreen: Boolean) {
        isNativeFullscreen = fullscreen
        setSystemFullscreen(fullscreen)
    }

    // Pressing system Back exits fullscreen first, then minimizes full player into mini-player.
    // Conditionally composed so expanding from mini-player or entering web fullscreen always re-registers on top.
    val isWebFullscreen = webCustomView != null
    if ((!isMiniPlayer && !isInPipMode) || isWebFullscreen) {
        BackHandler {
            when {
                webCustomView != null -> exitWebFullscreen()
                isNativeFullscreen -> toggleNativeFullscreen(false)
                else -> onMinimizeClick()
            }
        }
    }

    val sortedEpisodes = remember(uiState.allEpisodes, uiState.ascendingOrder) {
        if (uiState.ascendingOrder) {
            uiState.allEpisodes.sortedBy { it.episodeNumber }
        } else {
            uiState.allEpisodes.sortedByDescending { it.episodeNumber }
        }
    }

    // Smooth YouTube-style single-container morph: 0f = Full Watch Screen, 1f = Floating Mini Player
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val collapseAnim = remember { Animatable(if (isMiniPlayer) 1f else 0f) }

    LaunchedEffect(isMiniPlayer, isInPipMode) {
        val target = if (isMiniPlayer && !isInPipMode) 1f else 0f
        collapseAnim.animateTo(
            targetValue = target,
            animationSpec = ExpressiveMotion.defaultSpatial()
        )
    }

    val progress = if (isInPipMode || isWebFullscreen) 0f else collapseAnim.value.coerceIn(0f, 1f)
    val isFullyMinimized = progress >= 0.99f && isMiniPlayer && !isInPipMode && !isWebFullscreen
    val expandedVideoOnly = isNativeFullscreen || isWebFullscreen || isInPipMode

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val fullWidth = maxWidth
        val fullHeight = maxHeight
        val statusBarTop = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
        val navBarBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }

        val fullVideoHeight = (fullWidth * (9f / 16f)).coerceAtMost(fullHeight * 0.62f)
        val miniBarHeight = 74.dp
        val miniBarBottomMargin = (if (hasBottomTabBar) 86.dp else 16.dp) + navBarBottom
        val miniBarTop = (fullHeight - miniBarBottomMargin - miniBarHeight).coerceAtLeast(statusBarTop)

        val miniVideoX = 24.dp // 16dp outer margin + 8dp inner card padding
        val miniVideoY = miniBarTop + 8.dp
        val miniVideoW = 104.dp
        val miniVideoH = 58.dp

        val dragRangePx = with(density) { (miniVideoY - statusBarTop).toPx().coerceAtLeast(320f) }

        val dismissOffsetAnim = remember { Animatable(0f) }
        val dismissAlphaAnim = remember { Animatable(1f) }
        var isDismissing by remember { mutableStateOf(false) }

        fun animateCloseMiniPlayer() {
            if (isDismissing) return
            isDismissing = true
            scope.launch {
                launch {
                    dismissOffsetAnim.animateTo(
                        targetValue = 240f,
                        animationSpec = tween(durationMillis = 210, easing = FastOutLinearInEasing)
                    )
                }
                dismissAlphaAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 190)
                )
                onCloseClick()
            }
        }

        val currentDismissOffset = dismissOffsetAnim.value
        val dragDismissFade = if (currentDismissOffset > 0f) {
            (1f - (currentDismissOffset / 240f) * 0.75f).coerceIn(0.15f, 1f)
        } else {
            1f
        }
        val combinedDismissAlpha = (dismissAlphaAnim.value * dragDismissFade).coerceIn(0f, 1f)
        val combinedDismissScale = (1f - (1f - combinedDismissAlpha) * 0.06f).coerceIn(0.92f, 1f)

        val currentVideoX = if (expandedVideoOnly) 0.dp else lerp(0.dp, miniVideoX, progress)
        val currentVideoY = if (expandedVideoOnly) 0.dp else lerp(statusBarTop, miniVideoY, progress)
        val currentVideoW = if (expandedVideoOnly) fullWidth else lerp(fullWidth, miniVideoW, progress)
        val currentVideoH = if (expandedVideoOnly) fullHeight else lerp(fullVideoHeight, miniVideoH, progress)
        val currentVideoCorner = if (expandedVideoOnly) 0.dp else lerp(0.dp, 12.dp, progress)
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

        // LAYER 1: Full Watch Screen background + details list (fades out cleanly while collapsing)
        if (!isFullyMinimized && !expandedVideoOnly) {
            val detailsAlpha = (1f - progress * 1.65f).coerceIn(0f, 1f)
            val bgAlpha = (1f - progress * 1.15f).coerceIn(0f, 1f)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = bgAlpha }
                    .background(pageBackground)
            ) {
                // Status bar + reserved space for the morphing video above
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(statusBarTop)
                        .background(
                            if (isDark) Color.Black
                            else pageBackground
                        )
                )
                Spacer(modifier = Modifier.height(fullVideoHeight))

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = detailsAlpha
                            translationY = progress * 120f
                        }
                ) {
                    when {
                        uiState.isLoading -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ShimmerBox(modifier = Modifier.width(84.dp).height(24.dp), cornerRadius = 100.dp)
                                    ShimmerBox(modifier = Modifier.width(104.dp).height(24.dp), cornerRadius = 100.dp)
                                }
                                ShimmerBox(modifier = Modifier.fillMaxWidth(0.78f).height(24.dp), cornerRadius = 8.dp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    repeat(4) {
                                        ShimmerBox(modifier = Modifier.width(78.dp).height(34.dp), cornerRadius = 100.dp)
                                    }
                                }
                                ShimmerBox(modifier = Modifier.fillMaxWidth().height(72.dp), cornerRadius = 14.dp)
                                ShimmerBox(modifier = Modifier.fillMaxWidth().height(72.dp), cornerRadius = 14.dp)
                            }
                        }

                        uiState.error != null -> {
                            ErrorStateCard(
                                message = uiState.error ?: "Gagal memuat player",
                                onRetry = {
                                    uiState.currentEpisode?.id?.let { viewModel.loadEpisode(it) }
                                },
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }

                        else -> {
                            val currentEp = uiState.currentEpisode
                            val anime = uiState.anime
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 16.dp,
                                    bottom = 36.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                            if (uiState.reportMessage != null) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = uiState.reportMessage ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }

                            if (currentEp != null && anime != null) {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "EPISODE ${currentEp.formattedNumber}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }

                                            uiState.selectedStream?.let { stream ->
                                                val isLocal = uiState.isPlayingFromLocalStorage
                                                Surface(
                                                    onClick = { showServerSheet = true },
                                                    shape = CircleShape,
                                                    color = if (isLocal) {
                                                        MaterialTheme.colorScheme.tertiaryContainer
                                                    } else {
                                                        surfaceCardColor
                                                    }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        if (isLocal) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.OfflinePin,
                                                                contentDescription = "Offline Lokal",
                                                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = if (isLocal) {
                                                                "OFFLINE • ${stream.quality} (Lokal)"
                                                            } else {
                                                                "${stream.serverName.uppercase()} • ${stream.quality}"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (isLocal) {
                                                                MaterialTheme.colorScheme.onTertiaryContainer
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurface
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            if (anime.rating.isNotBlank() && anime.rating != "N/A") {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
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
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }

                                        Text(
                                            text = anime.displayTitle,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        if (currentEp.title.isNotBlank()) {
                                            Text(
                                                text = currentEp.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Apple-style Horizontal Action Pill Bar
                                item {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        item {
                                            AppleActionPill(
                                                icon = Icons.Rounded.Tune,
                                                label = "Server",
                                                onClick = { showServerSheet = true }
                                            )
                                        }
                                        if (isNativeVideoActive) {
                                            item {
                                                val speedLabel = if (uiState.playbackSpeed == 1.0f) {
                                                    "1x"
                                                } else {
                                                    "${uiState.playbackSpeed}x"
                                                }
                                                AppleActionPill(
                                                    icon = Icons.Rounded.Speed,
                                                    label = speedLabel,
                                                    isHighlighted = uiState.playbackSpeed != 1.0f,
                                                    onClick = { showSpeedSheet = true }
                                                )
                                            }
                                        }
                                        if (isPlaybackActive && isPipEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            item {
                                                AppleActionPill(
                                                    icon = Icons.Rounded.PictureInPictureAlt,
                                                    label = "PiP",
                                                    onClick = onRequestEnterPip
                                                )
                                            }
                                        }
                                        item {
                                            AppleActionPill(
                                                icon = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                label = if (isFavorite) "Tersimpan" else "Favorit",
                                                isHighlighted = isFavorite,
                                                onClick = { viewModel.toggleFavorite() }
                                            )
                                        }
                                        item {
                                            AppleActionPill(
                                                icon = Icons.Rounded.Refresh,
                                                label = "Muat Ulang",
                                                onClick = {
                                                    reloadNonce++
                                                    viewModel.reloadCurrentStream()
                                                }
                                            )
                                        }
                                        if (!uiState.isPlayingFromLocalStorage) {
                                            item {
                                                AppleActionPill(
                                                    icon = Icons.Rounded.OpenInBrowser,
                                                    label = "Browser",
                                                    onClick = {
                                                        uiState.selectedStream?.url?.let { url ->
                                                            runCatching {
                                                                context.startActivity(
                                                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                                )
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                            item {
                                                AppleActionPill(
                                                    icon = Icons.Rounded.Flag,
                                                    label = "Laporkan",
                                                    onClick = { showReportDialog = true }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Prev / Next Episode Navigation Pills
                                item {
                                    val currentIdx = uiState.allEpisodes.indexOfFirst { it.id == currentEp.id }
                                    val prevEp = uiState.allEpisodes.getOrNull(currentIdx - 1)
                                    val nextEp = uiState.allEpisodes.getOrNull(currentIdx + 1)

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ExpressivePressSurface(
                                            onClick = { prevEp?.let { viewModel.selectEpisode(it) } },
                                            enabled = prevEp != null,
                                            modifier = Modifier.weight(1f),
                                            containerColor = surfaceCardColor,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            normalRadius = 24.dp,
                                            pressedRadius = 11.dp
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 11.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                                                    contentDescription = null,
                                                    tint = if (prevEp != null) MaterialTheme.colorScheme.onSurface
                                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                    modifier = Modifier.size(19.dp)
                                                )
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text(
                                                    text = "Sebelumnya",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (prevEp != null) MaterialTheme.colorScheme.onSurface
                                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                )
                                            }
                                        }

                                        ExpressivePressSurface(
                                            onClick = { nextEp?.let { viewModel.selectEpisode(it) } },
                                            enabled = nextEp != null,
                                            modifier = Modifier.weight(1f),
                                            containerColor = if (nextEp != null) MaterialTheme.colorScheme.primary
                                            else surfaceCardColor,
                                            contentColor = if (nextEp != null) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            normalRadius = 24.dp,
                                            pressedRadius = 11.dp
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 11.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (nextEp != null) "Lanjut Ep. ${nextEp.formattedNumber}" else "Terakhir",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (nextEp != null) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                )
                                                if (nextEp != null) {
                                                    Spacer(modifier = Modifier.width(2.dp))
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Grouped Episode List with 16:9 Thumbnails
                            if (sortedEpisodes.isNotEmpty()) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Episode (${sortedEpisodes.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Surface(
                                            onClick = { viewModel.toggleSortOrder() },
                                            shape = CircleShape,
                                            color = surfaceCardColor
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SwapVert,
                                                    contentDescription = "Urutkan",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(15.dp)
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

                                item {
                                    SettingsSectionGroup {
                                        val lastIdx = sortedEpisodes.lastIndex
                                        sortedEpisodes.forEachIndexed { index, ep ->
                                            val position = when {
                                                lastIdx == 0 -> SettingsCardPosition.SINGLE
                                                index == 0 -> SettingsCardPosition.TOP
                                                index == lastIdx -> SettingsCardPosition.BOTTOM
                                                else -> SettingsCardPosition.MIDDLE
                                            }
                                            val isPlaying = currentEp?.id == ep.id
                                            val isDownloaded = ep.id in completedDownloadIds
                                            SettingsCardSurface(
                                                position = position,
                                                onClick = { viewModel.selectEpisode(ep) },
                                                contentPadding = PaddingValues(0.dp)
                                            ) {
                                                CinemaEpisodeRow(
                                                    episode = ep,
                                                    fallbackPoster = anime?.poster.orEmpty(),
                                                    isPlaying = isPlaying,
                                                    isDownloaded = isDownloaded
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // LAYER 2: Floating Mini Player glass shell (fades in smoothly behind/beside the morphing video!)
        if (progress > 0.35f && !expandedVideoOnly) {
            val miniAlpha = ((progress - 0.35f) / 0.65f).coerceIn(0f, 1f) * combinedDismissAlpha

            InAppMiniPlayerShell(
                animeTitle = uiState.anime?.displayTitle ?: "Memuat...",
                episodeLabel = uiState.currentEpisode?.let { "Episode ${it.formattedNumber}" } ?: "",
                hasNativeControls = exoPlayer != null,
                isPlaying = isExoPlaying,
                onTogglePlayPause = {
                    exoPlayer?.let { p ->
                        if (p.isPlaying) p.pause() else p.play()
                    }
                },
                onExpandClick = {
                    if (!isDismissing) onExpandClick()
                },
                onCloseClick = { animateCloseMiniPlayer() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = miniBarTop)
                    .padding(horizontal = 16.dp)
                    .height(miniBarHeight)
                    .graphicsLayer {
                        alpha = miniAlpha
                        translationY = currentDismissOffset
                        scaleX = combinedDismissScale
                        scaleY = combinedDismissScale
                    }
                    .pointerInput(isDismissing) {
                        if (isDismissing) return@pointerInput
                        var lastDelta = 0f
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                lastDelta = dragAmount
                                val next = (dismissOffsetAnim.value + dragAmount).coerceIn(-120f, 220f)
                                scope.launch { dismissOffsetAnim.snapTo(next) }
                            },
                            onDragEnd = {
                                when {
                                    dismissOffsetAnim.value < -44f || lastDelta < -18f -> {
                                        scope.launch { dismissOffsetAnim.snapTo(0f) }
                                        onExpandClick()
                                    }
                                    dismissOffsetAnim.value > 68f || lastDelta > 14f -> {
                                        animateCloseMiniPlayer()
                                    }
                                    else -> {
                                        scope.launch {
                                            dismissOffsetAnim.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = 0.8f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dismissOffsetAnim.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.8f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        )
                    }
            )
        }

        // LAYER 3: SINGLE PERSISTENT MORPHING VIDEO CONTAINER (ZERO surface swap, ZERO black blink!)
        val videoDragModifier = if (!expandedVideoOnly) {
            Modifier.pointerInput(dragRangePx, isMiniPlayer, isDismissing) {
                if (isDismissing) return@pointerInput
                var lastDelta = 0f
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        lastDelta = dragAmount
                        if (isMiniPlayer && collapseAnim.value >= 0.99f && (dragAmount > 0f || dismissOffsetAnim.value > 0f)) {
                            val nextDismiss = (dismissOffsetAnim.value + dragAmount).coerceIn(0f, 220f)
                            scope.launch { dismissOffsetAnim.snapTo(nextDismiss) }
                        } else {
                            val next = (collapseAnim.value + dragAmount / dragRangePx).coerceIn(0f, 1f)
                            scope.launch { collapseAnim.snapTo(next) }
                        }
                    },
                    onDragEnd = {
                        if (isMiniPlayer && dismissOffsetAnim.value > 0f) {
                            if (dismissOffsetAnim.value > 68f || lastDelta > 14f) {
                                animateCloseMiniPlayer()
                            } else {
                                scope.launch {
                                    dismissOffsetAnim.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                            return@detectVerticalDragGestures
                        }

                        val shouldMinimize = if (isMiniPlayer) {
                            collapseAnim.value > 0.78f && lastDelta > -16f
                        } else {
                            collapseAnim.value > 0.22f || lastDelta > 16f
                        }
                        if (shouldMinimize) {
                            onMinimizeClick()
                            scope.launch {
                                collapseAnim.animateTo(
                                    1f,
                                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                        } else {
                            onExpandClick()
                            scope.launch {
                                collapseAnim.animateTo(
                                    0f,
                                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        if (dismissOffsetAnim.value > 0f) {
                            scope.launch {
                                dismissOffsetAnim.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                        } else {
                            val target = if (isMiniPlayer) 1f else 0f
                            scope.launch {
                                collapseAnim.animateTo(
                                    target,
                                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                        }
                    }
                )
            }
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .zIndex(2f)
                .offset {
                    IntOffset(
                        x = with(density) { currentVideoX.roundToPx() },
                        y = with(density) { currentVideoY.roundToPx() }
                    )
                }
                .graphicsLayer {
                    if (isFullyMinimized || isDismissing) {
                        translationY = currentDismissOffset
                        alpha = combinedDismissAlpha
                        scaleX = combinedDismissScale
                        scaleY = combinedDismissScale
                    }
                }
                .width(currentVideoW)
                .height(currentVideoH)
                .clip(RoundedCornerShape(currentVideoCorner))
                .background(Color.Black)
                .then(videoDragModifier)
                .then(
                    if (isFullyMinimized && !isDismissing) Modifier.clickable(onClick = onExpandClick) else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                uiState.isLoading || uiState.isResolvingStream -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpressiveLoadingIndicator(
                            size = if (progress > 0.5f) 26.dp else 46.dp,
                            color = Color.White,
                            containerColor = Color.White.copy(alpha = 0.16f)
                        )
                        if (!isInPipMode && progress < 0.2f) {
                            Text(
                                text = "Menyiapkan video...",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                resolved is ResolvedPlayback.NativeVideo && exoPlayer != null -> {
                    NativeExoPlayerView(
                        exoPlayer = exoPlayer,
                        isBuffering = isExoBuffering,
                        isFullscreen = isNativeFullscreen,
                        showControls = !isInPipMode && progress < 0.15f,
                        onToggleFullscreen = { toggleNativeFullscreen(!isNativeFullscreen) }
                    )
                }

                resolved is ResolvedPlayback.WebEmbed && hostedWebView != null -> {
                    HostedWebViewContainer(
                        webView = hostedWebView,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (webLoadProgress in 1..99 && !isInPipMode && progress < 0.2f) {
                        LinearProgressIndicator(
                            progress = { webLoadProgress / 100f },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(2.5.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.Transparent
                        )
                    }
                }

                uiState.pendingCellularStream != null -> {
                    if (progress < 0.3f) {
                        Text(
                            text = "Menunggu konfirmasi data seluler...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                else -> {
                    if (progress < 0.3f) {
                        Text(
                            text = "Stream tidak tersedia untuk episode ini",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            if (!expandedVideoOnly && progress < 0.25f) {
                FloatingBackPill(
                    onClick = if (uiState.isLoading || uiState.error != null) onCloseClick else onMinimizeClick,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .graphicsLayer { alpha = (1f - progress * 4f).coerceIn(0f, 1f) }
                )
            }
        }

        // WebView Fullscreen overlay kept ABOVE LAYER 3 (zIndex 10f > 2f) so the black player container never blocks it
        if (webCustomView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(10f)
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        container.removeAllViews()
                        webCustomView?.let { view ->
                            (view.parent as? ViewGroup)?.removeView(view)
                            container.addView(
                                view,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    // Android Material 3 Expressive Server & Quality Bottom Sheet
    val sheetIsDark = LocalIsDarkTheme.current
    val sheetBgColor = if (sheetIsDark) {
        MaterialTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val streams = uiState.currentEpisode?.streams.orEmpty()
    if (showServerSheet && streams.isNotEmpty() && !isInPipMode) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showServerSheet = false },
            sheetState = sheetState,
            containerColor = sheetBgColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Pilih Server & Kualitas",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                SettingsSectionGroup {
                    val lastIdx = streams.lastIndex
                    streams.forEachIndexed { index, stream ->
                        val position = when {
                            lastIdx == 0 -> SettingsCardPosition.SINGLE
                            index == 0 -> SettingsCardPosition.TOP
                            index == lastIdx -> SettingsCardPosition.BOTTOM
                            else -> SettingsCardPosition.MIDDLE
                        }
                        val isSelected = uiState.selectedStream?.url == stream.url
                        SettingsCardSurface(
                            position = position,
                            onClick = {
                                showServerSheet = false
                                viewModel.selectStream(stream)
                            },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            ServerSheetRow(
                                stream = stream,
                                isSelected = isSelected
                            )
                        }
                    }
                }
            }
        }
    }

    // Android Material 3 Expressive Playback Speed Bottom Sheet
    if (showSpeedSheet && !isInPipMode) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSpeedSheet = false },
            sheetState = sheetState,
            containerColor = sheetBgColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Kecepatan Putar",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                SettingsSectionGroup {
                    val lastIdx = SPEED_OPTIONS.lastIndex
                    SPEED_OPTIONS.forEachIndexed { index, speed ->
                        val position = when {
                            lastIdx == 0 -> SettingsCardPosition.SINGLE
                            index == 0 -> SettingsCardPosition.TOP
                            index == lastIdx -> SettingsCardPosition.BOTTOM
                            else -> SettingsCardPosition.MIDDLE
                        }
                        val selected = uiState.playbackSpeed == speed
                        SettingsCardSurface(
                            position = position,
                            onClick = {
                                showSpeedSheet = false
                                viewModel.setPlaybackSpeed(speed)
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (speed == 1.0f) "Normal (1.0x)" else "${speed}x",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Dipilih",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val showCellularDialog = (uiState.pendingCellularStream != null || uiState.isPausedForCellularMidPlayback) && !isInPipMode
    if (showCellularDialog) {
        val wasMidPlayback = uiState.isPausedForCellularMidPlayback
        IosAlertDialog(
            title = if (wasMidPlayback) "Wi-Fi Terputus • Data Seluler" else "Menggunakan Data Seluler",
            message = if (wasMidPlayback) {
                "Koneksi Wi-Fi terputus dan perangkat beralih ke data seluler. Tetap lanjutkan streaming menggunakan kuota?"
            } else {
                "Kamu sedang tidak terhubung ke Wi-Fi. Tetap lanjutkan streaming video menggunakan kuota data seluler?"
            },
            confirmText = "Lanjutkan",
            dismissText = "Batal",
            onConfirm = {
                viewModel.confirmCellularPlayback()
                if (wasMidPlayback) {
                    exoPlayer?.play()
                    hostedWebView?.onResume()
                }
            },
            onDismiss = {
                viewModel.dismissCellularWarning()
                onCloseClick()
            }
        )
    }

    if (showReportDialog && !isInPipMode) {
        val epLabel = uiState.currentEpisode?.formattedNumber ?: "-"
        val serverLabel = uiState.selectedStream?.let { "${it.serverName.uppercase()} (${it.quality})" } ?: "server ini"
        IosAlertDialog(
            title = "Laporkan Episode $epLabel?",
            message = "Kirim laporan bahwa video tidak dapat diputar pada $serverLabel?",
            confirmText = "Laporkan",
            dismissText = "Batal",
            onConfirm = {
                showReportDialog = false
                viewModel.reportCurrentStream()
            },
            onDismiss = { showReportDialog = false }
        )
    }
}

@Composable
private fun FloatingBackPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(36.dp),
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.55f),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Perkecil player",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun InAppMiniPlayerShell(
    animeTitle: String,
    episodeLabel: String,
    hasNativeControls: Boolean,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onExpandClick: () -> Unit,
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val miniCardColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    Surface(
        onClick = onExpandClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = miniCardColor,
        tonalElevation = 2.dp,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Reserved slot where the single morphing video container lands seamlessly!
            Spacer(modifier = Modifier.width(104.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = animeTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (episodeLabel.isNotBlank()) {
                    Text(
                        text = episodeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (hasNativeControls) {
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Jeda" else "Putar",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            IconButton(
                onClick = onCloseClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup player",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AppleActionPill(
    icon: ImageVector,
    label: String,
    isHighlighted: Boolean = false,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val normalBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isHighlighted) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            normalBg
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isHighlighted) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isHighlighted) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun CinemaEpisodeRow(
    episode: EpisodeSummary,
    fallbackPoster: String,
    isPlaying: Boolean,
    isDownloaded: Boolean = false
) {
    var useFallback by remember(episode.thumbnail, fallbackPoster) {
        mutableStateOf(episode.thumbnail.isBlank())
    }
    var imageFailed by remember(episode.thumbnail, fallbackPoster) {
        mutableStateOf(false)
    }
    val thumbModel = if (useFallback) fallbackPoster else episode.thumbnail

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isPlaying) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else Color.Transparent
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .width(102.dp)
                .height(58.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (!imageFailed && thumbModel.isNotBlank()) {
                AsyncImage(
                    model = thumbModel,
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (isPlaying) 0.42f else 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            if (isPlaying) MaterialTheme.colorScheme.primary
                            else Color.Black.copy(alpha = 0.55f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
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
                    color = if (isPlaying) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
                )
                if (isPlaying) {
                    Text(
                        text = "• Diputar",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (isDownloaded) {
                    Text(
                        text = "• Lokal",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
private fun ServerSheetRow(
    stream: StreamSource,
    isSelected: Boolean
) {
    val isLocal = stream.url.startsWith("content://") || stream.url.startsWith("file://")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isLocal) {
                Icon(
                    imageVector = Icons.Rounded.OfflinePin,
                    contentDescription = "Offline",
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = if (isLocal) "OFFLINE (LOKAL)" else stream.serverName.uppercase(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = stream.quality,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Dipilih",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun NativeExoPlayerView(
    exoPlayer: ExoPlayer,
    isBuffering: Boolean,
    isFullscreen: Boolean,
    showControls: Boolean,
    onToggleFullscreen: () -> Unit
) {
    val orientation = LocalConfiguration.current.orientation
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    // Re-bind TextureView surface after orientation / fullscreen layout transitions
    // to prevent the black-screen-with-audio bug on Android devices.
    LaunchedEffect(isFullscreen, orientation, exoPlayer, playerViewRef) {
        val pv = playerViewRef ?: return@LaunchedEffect
        delay(80L)
        val tv = pv.videoSurfaceView as? TextureView
        if (tv != null && tv.isAvailable) {
            exoPlayer.setVideoTextureView(tv)
        } else {
            pv.player = null
            pv.player = exoPlayer
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                    player = exoPlayer
                    useController = showControls
                    keepScreenOn = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    playerViewRef = this
                }
            },
            update = { view ->
                playerViewRef = view
                if (view.player != exoPlayer) {
                    view.player = exoPlayer
                }
                view.useController = showControls
                if (!showControls) {
                    view.hideController()
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(if (showControls) 36.dp else 20.dp)
            )
        }

        if (showControls) {
            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = if (isFullscreen) {
                        Icons.Rounded.FullscreenExit
                    } else {
                        Icons.Rounded.Fullscreen
                    },
                    contentDescription = if (isFullscreen) "Keluar layar penuh" else "Layar penuh",
                    tint = Color.White
                )
            }
        }
    }
}

private fun isBlockedAdRequest(url: String): Boolean {
    val lower = url.lowercase()
    return BLOCKED_AD_HOST_KEYWORDS.any { keyword -> lower.contains(keyword) }
}

private fun extractBaseDomain(host: String): String {
    val parts = host.lowercase().split(".")
    return if (parts.size >= 2) parts.takeLast(2).joinToString(".") else host.lowercase()
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: android.content.Context,
    url: String,
    onProgressChanged: (Int) -> Unit,
    onSniffedHlsStream: (m3u8Url: String, referer: String?) -> Unit,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit
): WebView {
    var allowedBase = extractBaseDomain(Uri.parse(url).host.orEmpty())
    var hasFinishedInitialLoad = false
    var hasSniffedHls = false
    val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setBackgroundColor(android.graphics.Color.BLACK)

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(this, true)

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            userAgentString = CHROME_MOBILE_UA
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            allowContentAccess = true
        }

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString().orEmpty()
                if (reqUrl.isNotBlank() && isBlockedAdRequest(reqUrl)) {
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                // Sniff direct HLS (.m3u8) playlist to seamlessly upgrade to ad-free native ExoPlayer
                if (!hasSniffedHls &&
                    reqUrl.startsWith("http") &&
                    reqUrl.lowercase().contains(".m3u8") &&
                    !isBlockedAdRequest(reqUrl)
                ) {
                    hasSniffedHls = true
                    val referer = request?.requestHeaders?.get("Referer")
                        ?: request?.requestHeaders?.get("referer")
                        ?: if (allowedBase.isNotBlank()) "https://$allowedBase/" else null
                    mainHandler.post {
                        onSniffedHlsStream(reqUrl, referer)
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val reqUrl = request?.url?.toString().orEmpty()
                if (isBlockedAdRequest(reqUrl)) return true

                val targetHost = request?.url?.host.orEmpty()
                val targetBase = extractBaseDomain(targetHost)

                // Allow initial server-side mirror redirect (e.g. odvidhide.com -> vidhigh-play.com)
                if (request?.isForMainFrame == true &&
                    !hasFinishedInitialLoad &&
                    request.isRedirect &&
                    targetBase.isNotBlank()
                ) {
                    allowedBase = targetBase
                    return false
                }

                if (request?.isForMainFrame == true &&
                    allowedBase.isNotBlank() &&
                    targetBase.isNotBlank() &&
                    targetBase != allowedBase
                ) {
                    return true
                }
                return false
            }

            override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                super.onPageFinished(view, finishedUrl)
                hasFinishedInitialLoad = true
                view?.evaluateJavascript(BLOCK_POPUP_JS, null)
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgressChanged(newProgress)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    onEnterFullscreen(view, callback)
                }
            }

            override fun onHideCustomView() {
                onExitFullscreen()
            }
        }

        val headers = mapOf(
            "Referer" to "https://${Uri.parse(url).host.orEmpty()}/"
        )
        loadUrl(url, headers)
    }
}

@Composable
private fun HostedWebViewContainer(
    webView: WebView,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { container ->
            if (webView.parent !== container) {
                (webView.parent as? ViewGroup)?.removeView(webView)
                container.removeAllViews()
                container.addView(
                    webView,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        },
        onRelease = { container ->
            container.removeAllViews()
        },
        modifier = modifier
    )
}
