package com.freestream.app.ui.screens.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.freestream.app.data.remote.ResolvedPlayback
import com.freestream.app.ui.components.ErrorStateCard
import java.io.ByteArrayInputStream

private const val CHROME_MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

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

@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity

    // Fullscreen state for WebView custom view
    var webCustomView by remember { mutableStateOf<View?>(null) }
    var webCustomViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Fullscreen state for Native ExoPlayer
    var isNativeFullscreen by remember { mutableStateOf(false) }

    var reloadNonce by remember { mutableIntStateOf(0) }
    var webLoadProgress by remember { mutableIntStateOf(0) }

    fun setSystemFullscreen(enabled: Boolean) {
        activity?.let { act ->
            act.requestedOrientation = if (enabled) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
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

    DisposableEffect(Unit) {
        onDispose {
            webCustomViewCallback?.onCustomViewHidden()
            setSystemFullscreen(false)
        }
    }

    BackHandler(enabled = webCustomView != null || isNativeFullscreen) {
        if (webCustomView != null) {
            exitWebFullscreen()
        } else if (isNativeFullscreen) {
            toggleNativeFullscreen(false)
        }
    }

    val resolved = uiState.resolvedPlayback

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isNativeFullscreen) Color.Black else MaterialTheme.colorScheme.background)
                .then(if (isNativeFullscreen) Modifier else Modifier.statusBarsPadding())
        ) {
        // Minimal Apple-style Top Bar (hidden in native fullscreen)
        if (!isNativeFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.anime?.displayTitle ?: "Memuat...",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    uiState.currentEpisode?.let { ep ->
                        val modeLabel = when (resolved) {
                            is ResolvedPlayback.NativeVideo -> " • Native Player"
                            is ResolvedPlayback.WebEmbed -> " • Web Player"
                            null -> ""
                        }
                        Text(
                            text = "Episode ${ep.formattedNumber}$modeLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (uiState.selectedStream != null) {
                    IconButton(
                        onClick = {
                            reloadNonce++
                            viewModel.reloadCurrentStream()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang player",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            uiState.selectedStream?.url?.let { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = "Buka di browser",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.reportCurrentStream() }) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = "Laporkan link rusak",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            }

            uiState.error != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ErrorStateCard(
                        message = uiState.error ?: "Gagal memuat player",
                        onRetry = {
                            uiState.currentEpisode?.id?.let { viewModel.loadEpisode(it) }
                        }
                    )
                }
            }

            else -> {
                val currentEp = uiState.currentEpisode

                // 16:9 Hybrid Video Container (expands seamlessly to fullscreen without recreating ExoPlayer)
                Box(
                    modifier = if (isNativeFullscreen) {
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color.Black)
                    },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        uiState.isResolvingStream -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(32.dp))
                                Text(
                                    text = "Menyiapkan video...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }

                        resolved is ResolvedPlayback.NativeVideo -> {
                            NativeExoPlayerView(
                                videoUrl = resolved.videoUrl,
                                referer = resolved.referer,
                                isFullscreen = isNativeFullscreen,
                                onToggleFullscreen = { toggleNativeFullscreen(!isNativeFullscreen) }
                            )
                        }

                        resolved is ResolvedPlayback.WebEmbed -> {
                            EmbedVideoWebView(
                                url = resolved.embedUrl,
                                reloadNonce = reloadNonce,
                                onProgressChanged = { webLoadProgress = it },
                                onEnterFullscreen = { view, callback ->
                                    webCustomView = view
                                    webCustomViewCallback = callback
                                    setSystemFullscreen(true)
                                },
                                onExitFullscreen = { exitWebFullscreen() }
                            )

                            if (webLoadProgress in 1..99) {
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

                        else -> {
                            Text(
                                text = "Stream tidak tersedia untuk episode ini",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                // Controls, Server/Quality Picker, and Episode Switcher (hidden in native fullscreen)
                if (!isNativeFullscreen) LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(20.dp),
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
                                        .padding(12.dp)
                                )
                            }
                        }
                    }

                    // Episode Title + Prev/Next Buttons
                    if (currentEp != null) {
                        item {
                            val currentIdx = uiState.allEpisodes.indexOfFirst { it.id == currentEp.id }
                            val prevEp = uiState.allEpisodes.getOrNull(currentIdx - 1)
                            val nextEp = uiState.allEpisodes.getOrNull(currentIdx + 1)

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = currentEp.title.ifBlank { "Episode ${currentEp.formattedNumber}" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        onClick = { prevEp?.let { viewModel.selectEpisode(it) } },
                                        enabled = prevEp != null,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 10.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                                                contentDescription = null,
                                                tint = if (prevEp != null) MaterialTheme.colorScheme.onSurface
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            )
                                            Text(
                                                text = "Sebelumnya",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (prevEp != null) MaterialTheme.colorScheme.onSurface
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = { nextEp?.let { viewModel.selectEpisode(it) } },
                                        enabled = nextEp != null,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (nextEp != null) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surface,
                                        border = if (nextEp != null) null
                                        else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 10.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Selanjutnya",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (nextEp != null) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                                                contentDescription = null,
                                                tint = if (nextEp != null) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Server & Quality Selector
                        if (currentEp.streams.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Server & Kualitas",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Server FILEDON & VIDHIDE diputar langsung di Native Player (tanpa iklan).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(currentEp.streams) { stream ->
                                            val isSelected = uiState.selectedStream?.url == stream.url
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = { viewModel.selectStream(stream) },
                                                label = {
                                                    Text(
                                                        text = "${stream.serverName.uppercase()} • ${stream.quality}",
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                },
                                                shape = RoundedCornerShape(100),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // All Episodes Quick Switcher
                    if (uiState.allEpisodes.isNotEmpty()) {
                        item {
                            Text(
                                text = "Daftar Episode (${uiState.allEpisodes.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        items(uiState.allEpisodes.reversed(), key = { it.id }) { ep ->
                            val isPlaying = currentEp?.id == ep.id
                            Surface(
                                onClick = { viewModel.selectEpisode(ep) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isPlaying) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (isPlaying) 1.dp else 0.5.dp,
                                    color = if (isPlaying) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Episode ${ep.formattedNumber}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isPlaying) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = ep.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                        if (isPlaying) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Sedang diputar",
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
        }

        // WebView Fullscreen overlay kept ABOVE the live WebView so Compose never destroys WebView on fullscreen
        if (webCustomView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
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
}

@OptIn(UnstableApi::class)
@Composable
private fun NativeExoPlayerView(
    videoUrl: String,
    referer: String?,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit
) {
    val context = LocalContext.current
    var isBuffering by remember { mutableStateOf(true) }

    val exoPlayer = remember(videoUrl) {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(CHROME_MOBILE_UA)
            .setAllowCrossProtocolRedirects(true)
            .apply {
                if (!referer.isNullOrBlank()) {
                    setDefaultRequestProperties(mapOf("Referer" to referer))
                }
            }

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(videoUrl))
                playWhenReady = true
                prepare()
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(videoUrl) {
        isBuffering = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    keepScreenOn = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player != exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp)
            )
        }

        // Clean Apple-style fullscreen toggle button (top-right)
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

private fun isBlockedAdRequest(url: String): Boolean {
    val lower = url.lowercase()
    return BLOCKED_AD_HOST_KEYWORDS.any { keyword -> lower.contains(keyword) }
}

private fun extractBaseDomain(host: String): String {
    val parts = host.lowercase().split(".")
    return if (parts.size >= 2) parts.takeLast(2).joinToString(".") else host.lowercase()
}

private class AllowedHostHolder(var baseDomain: String)

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbedVideoWebView(
    url: String,
    reloadNonce: Int,
    onProgressChanged: (Int) -> Unit,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit
) {
    val hostHolder = remember { AllowedHostHolder(extractBaseDomain(Uri.parse(url).host.orEmpty())) }
    var lastLoadedKey by remember { mutableStateOf("") }

    AndroidView(
        factory = { context ->
            WebView(context).apply {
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
                        val allowedBase = hostHolder.baseDomain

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
            }
        },
        update = { webView ->
            val key = "$url#$reloadNonce"
            if (lastLoadedKey != key) {
                lastLoadedKey = key
                hostHolder.baseDomain = extractBaseDomain(Uri.parse(url).host.orEmpty())
                val headers = mapOf(
                    "Referer" to "https://${Uri.parse(url).host.orEmpty()}/"
                )
                webView.loadUrl(url, headers)
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        },
        modifier = Modifier.fillMaxSize()
    )
}
