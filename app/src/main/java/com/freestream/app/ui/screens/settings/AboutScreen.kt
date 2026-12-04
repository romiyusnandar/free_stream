package com.freestream.app.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.freestream.app.ui.components.SettingsCardPosition
import com.freestream.app.ui.components.SettingsCardSurface
import com.freestream.app.ui.components.SettingsSectionGroup
import com.freestream.app.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private data class ReleaseChangelog(
    val versionTag: String,
    val notes: String,
    val isFromRemote: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    appVersion: String,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val pageBackground = if (isDark) colorScheme.background else colorScheme.surfaceContainer
    val collapsedBarColor = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLowest
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var changelog by remember { mutableStateOf<ReleaseChangelog?>(null) }
    var isLoadingChangelog by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        isLoadingChangelog = true
        val remote = withContext(Dispatchers.IO) { fetchLatestChangelog() }
        changelog = remote ?: ReleaseChangelog(
            versionTag = "v$appVersion",
            notes = FALLBACK_CHANGELOG,
            isFromRemote = false
        )
        isLoadingChangelog = false
    }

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
                        text = "Tentang Aplikasi",
                        style = if (collapsedFraction > 0.5f) {
                            MaterialTheme.typography.titleLarge
                        } else {
                            MaterialTheme.typography.displaySmall
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali",
                            tint = colorScheme.onSurface
                        )
                    }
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
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // App Identity Hero
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "FreeStream",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = CircleShape,
                    color = colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "v$appVersion",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Aplikasi streaming anime gratis",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Informasi Aplikasi & Developer
            SettingsSectionGroup(title = "Informasi") {
                SettingsCardSurface(
                    position = SettingsCardPosition.TOP,
                    onClick = { openUrl(context, "https://github.com/romiyusnandar") }
                ) {
                    AboutInfoRow(
                        icon = Icons.Rounded.Person,
                        title = "Pengembang",
                        value = "Romi Yusnandar (@romiyusnandar)",
                        trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew
                    )
                }

                SettingsCardSurface(
                    position = SettingsCardPosition.MIDDLE,
                    onClick = {
                        copyToClipboard(
                            context = context,
                            label = "Versi Aplikasi",
                            text = "FreeStream v$appVersion",
                            toastMessage = "Info versi disalin"
                        )
                    }
                ) {
                    AboutInfoRow(
                        icon = Icons.Rounded.Tag,
                        title = "Versi aplikasi",
                        value = "v$appVersion",
                        trailingIcon = Icons.Rounded.ContentCopy
                    )
                }

                SettingsCardSurface(
                    position = SettingsCardPosition.MIDDLE,
                    onClick = {
                        copyToClipboard(
                            context = context,
                            label = "Nama Package",
                            text = context.packageName,
                            toastMessage = "Nama package disalin"
                        )
                    }
                ) {
                    AboutInfoRow(
                        icon = Icons.Rounded.Inventory2,
                        title = "Nama package",
                        value = context.packageName,
                        trailingIcon = Icons.Rounded.ContentCopy
                    )
                }

                SettingsCardSurface(
                    position = SettingsCardPosition.BOTTOM,
                    onClick = { openUrl(context, "https://github.com/romiyusnandar/free_stream") }
                ) {
                    AboutInfoRow(
                        icon = Icons.Rounded.Code,
                        title = "Repositori GitHub",
                        value = "romiyusnandar/free_stream",
                        trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Changelog Terbaru
            SettingsSectionGroup(title = "Changelog terbaru") {
                SettingsCardSurface(position = SettingsCardPosition.SINGLE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NewReleases,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = changelog?.versionTag ?: "v$appVersion",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface
                            )
                        }

                        if (isLoadingChangelog) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colorScheme.primary
                            )
                        } else if (changelog?.isFromRemote == true) {
                            Text(
                                text = "GitHub Release",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = changelog?.notes ?: FALLBACK_CHANGELOG,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun AboutInfoRow(
    icon: ImageVector,
    title: String,
    value: String,
    trailingIcon: ImageVector? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun copyToClipboard(
    context: Context,
    label: String,
    text: String,
    toastMessage: String
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Tidak dapat membuka tautan", Toast.LENGTH_SHORT).show()
    }
}

private fun fetchLatestChangelog(): ReleaseChangelog? {
    return runCatching {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        val request = Request.Builder()
            .url("https://api.github.com/repos/romiyusnandar/free_stream/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "FreeStream-Android")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null

            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            val rawNotes = json.optString("body", "").trim()
            if (tag.isEmpty() || rawNotes.isEmpty()) return null

            val cleanedNotes = rawNotes
                .lines()
                .filterNot { it.trim().startsWith("**Build Type:**") }
                .joinToString("\n")
                .replace("### Changelog:", "")
                .trim()
                .ifEmpty { rawNotes }

            ReleaseChangelog(
                versionTag = tag,
                notes = cleanedNotes,
                isFromRemote = true
            )
        }
    }.getOrNull()
}

private const val FALLBACK_CHANGELOG = """• Dukungan warna dinamis Material You mengikuti wallpaper sistem (Android 12+)
• Ikon aplikasi dinamis (Themed Icons) untuk launcher AOSP (Android 13+)
• Tampilan Pengaturan & komponen baru bergaya Android Settings minimalis
• Haptic feedback saat men-tap tab, switch, dan pilihan segmen
• Halaman Tentang Aplikasi baru dengan info pengembang & changelog"""
