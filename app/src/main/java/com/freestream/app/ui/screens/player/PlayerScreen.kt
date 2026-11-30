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
    "yandex.ru/metrika",
    "googletagmanager.com",
    "betteradsystem",
    "topcreativeformat",
    "effectivegatecpm",
    "realsrv.com",
    "exdynsrv.com",
    "a-ads.com",
    "adskeeper"
)

private const val AD_OVERLAY_CLEANER_JS = """
(function() {
  try {
    // Prevent popunder/new-tab ad hijacking on video play clicks
    window.open = function() { return null; };

    function cleanOverlays() {
      var nodes = document.querySelectorAll('div, a, section, aside, iframe');
      var vw = window.innerWidth || 1;
      var vh = window.innerHeight || 1;
      for (var i = 0; i < nodes.length; i++) {
        var el = nodes[i];
        if (!el || el.tagName === 'VIDEO') continue;
        if (el.querySelector && el.querySelector('video, .jwplayer, .plyr, .vjs-tech')) continue;

        var style = window.getComputedStyle(el);
        var pos = style.position;
        var z = parseInt(style.zIndex, 10) || 0;
        var rect = el.getBoundingClientRect();

        // Remove known ad overlays: high z-index full-screen transparent clickjackers or external ad links
        var isFullCover = rect.width >= vw * 0.7 && rect.height >= vh * 0.7;
        var isTransparent = parseFloat(style.opacity || '1') < 0.15 || style.backgroundColor === 'rgba(0, 0, 0, 0)' || style.backgroundColor === 'transparent';
        if ((pos === 'fixed' || pos === 'absolute') && z >= 999 && isFullCover && isTransparent) {
          el.style.setProperty('display', 'none', 'important');
          el.style.setProperty('pointer-events', 'none', 'important');
        }

        // Hide ad anchor overlays
        if (el.tagName === 'A' && el.target === '_blank' && (pos === 'fixed' || pos === 'absolute')) {
          el.style.setProperty('display', 'none', 'important');
          el.style.setProperty('pointer-events', 'none', 'important');
        }
      }
    }

    cleanOverlays();
    setInterval(cleanOverlays, 1200);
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

    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var loadProgress by remember { mutableIntStateOf(0) }

    fun exitFullscreen() {
        customViewCallback?.onCustomViewHidden()
        customView = null
        customViewCallback = null
        activity?.let { act ->
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
                show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exitFullscreen()
        }
    }

    BackHandler(enabled = customView != null) {
        exitFullscreen()
    }

    if (customView != null) {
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
                    customView?.let { view ->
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
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Minimal Apple-style Top Bar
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
                    Text(
                        text = "Episode ${ep.formattedNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (uiState.selectedStream != null) {
                IconButton(onClick = { reloadNonce++ }) {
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
                val streamUrl = uiState.selectedStream?.url
                val currentEp = uiState.currentEpisode

                // 16:9 Embed Video WebView Container
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (!streamUrl.isNullOrBlank()) {
                        EmbedVideoWebView(
                            url = streamUrl,
                            reloadNonce = reloadNonce,
                            onProgressChanged = { loadProgress = it },
                            onEnterFullscreen = { view, callback ->
                                customView = view
                                customViewCallback = callback
                                activity?.let { act ->
                                    act.requestedOrientation =
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    WindowCompat.getInsetsController(
                                        act.window,
                                        act.window.decorView
                                    ).apply {
                                        systemBarsBehavior =
                                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                        hide(WindowInsetsCompat.Type.systemBars())
                                    }
                                }
                            },
                            onExitFullscreen = { exitFullscreen() }
                        )

                        if (loadProgress in 1..99) {
                            LinearProgressIndicator(
                                progress = { loadProgress / 100f },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .height(2.5.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.Transparent
                            )
                        }
                    } else {
                        Text(
                            text = "Stream tidak tersedia untuk episode ini",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }

                // Controls, Server/Quality Picker, and Episode Switcher
                LazyColumn(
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
                                        text = "Jika satu server lambat atau gagal memuat, coba pindah server lain.",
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
                setBackgroundColor(android.graphics.Color.BLACK)
                setLayerType(View.LAYER_TYPE_HARDWARE, null)

                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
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

                        // Block external popup/ad redirects leaving the embed domain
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
                        view?.evaluateJavascript(AD_OVERLAY_CLEANER_JS, null)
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
