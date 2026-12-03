package com.freestream.app.ui.screens.settings

import android.content.Context
import android.os.Build
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import com.freestream.app.data.local.AppPreferences
import com.freestream.app.data.local.AppThemeMode
import com.freestream.app.data.local.TitleLanguage
import com.freestream.app.ui.components.IosGroupedSection
import com.freestream.app.ui.components.IosIconBadge
import com.freestream.app.ui.components.IosInsetDivider
import com.freestream.app.ui.components.IosSegmentedControl
import com.freestream.app.ui.components.IosSwitch
import com.freestream.app.updater.UpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun SettingsScreen(
    appVersion: String,
    isAutoUpdateEnabled: Boolean,
    updateStatus: String,
    availableUpdate: UpdateManager.UpdateInfo?,
    onAutoUpdateToggled: (Boolean) -> Unit,
    onCheckUpdateManual: () -> Unit,
    onShowUpdateDialog: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val themeMode by AppPreferences.themeModeState
    val dynamicColorEnabled by AppPreferences.dynamicColorEnabledState
    val titleLanguage by AppPreferences.titleLanguageState
    val isPipEnabled by AppPreferences.pipEnabledState
    val isAutoNextEnabled by AppPreferences.autoNextEnabledState

    var cacheSizeBytes by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        cacheSizeBytes = withContext(Dispatchers.IO) { computeTotalCacheBytes(context) }
    }

    val isCheckingUpdate = updateStatus == UpdateManager.STATUS_CHECKING
    val colorScheme = MaterialTheme.colorScheme
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = "Pengaturan",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Tampilan & Preferensi Section
        IosGroupedSection(header = "Tampilan & Preferensi") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Tema Aplikasi",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IosSegmentedControl(
                    options = listOf("Sistem", "Terang", "Gelap"),
                    selectedIndex = when (themeMode) {
                        AppThemeMode.SYSTEM -> 0
                        AppThemeMode.LIGHT -> 1
                        AppThemeMode.DARK -> 2
                    },
                    onOptionSelected = { index ->
                        val next = when (index) {
                            1 -> AppThemeMode.LIGHT
                            2 -> AppThemeMode.DARK
                            else -> AppThemeMode.SYSTEM
                        }
                        AppPreferences.setThemeMode(context, next)
                    }
                )
            }

            if (supportsDynamicColor) {
                IosInsetDivider(startPadding = 16.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IosIconBadge(
                        icon = Icons.Rounded.Palette,
                        backgroundColor = colorScheme.primaryContainer,
                        iconTint = colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Warna Dinamis (Material You)",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ikuti palet warna wallpaper & tema sistem",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    IosSwitch(
                        checked = dynamicColorEnabled,
                        onCheckedChange = { AppPreferences.setDynamicColorEnabled(context, it) }
                    )
                }
            }

            IosInsetDivider(startPadding = 16.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Bahasa Judul Anime",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IosSegmentedControl(
                    options = listOf("Jepang", "Inggris"),
                    selectedIndex = if (titleLanguage == TitleLanguage.JAPANESE) 0 else 1,
                    onOptionSelected = { index ->
                        val next = if (index == 0) TitleLanguage.JAPANESE else TitleLanguage.ENGLISH
                        AppPreferences.setTitleLanguage(context, next)
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Pemutar Video Section
        IosGroupedSection(
            header = "Pemutar Video",
            footer = "Picture-in-Picture dan Putar Otomatis aktif saat menggunakan Native Player."
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosIconBadge(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    backgroundColor = colorScheme.secondaryContainer,
                    iconTint = colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Picture-in-Picture (PiP)",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Nonton di jendela kecil saat keluar aplikasi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                IosSwitch(
                    checked = isPipEnabled,
                    onCheckedChange = { AppPreferences.setPipEnabled(context, it) }
                )
            }

            IosInsetDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosIconBadge(
                    icon = Icons.Rounded.SkipNext,
                    backgroundColor = colorScheme.primaryContainer,
                    iconTint = colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Putar Otomatis Episode",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Lanjut otomatis ke episode berikutnya",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                IosSwitch(
                    checked = isAutoNextEnabled,
                    onCheckedChange = { AppPreferences.setAutoNextEnabled(context, it) }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Penyimpanan Section
        IosGroupedSection(
            header = "Penyimpanan",
            footer = "Membersihkan cache poster, data sementara WebView/MEGA, dan sisa file APK update. Favorit & riwayat tontonan tetap aman."
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        scope.launch {
                            withContext(Dispatchers.IO) { clearAllAppCache(context) }
                            cacheSizeBytes = withContext(Dispatchers.IO) { computeTotalCacheBytes(context) }
                            Toast.makeText(context, "Cache berhasil dibersihkan", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosIconBadge(
                    icon = Icons.Rounded.CleaningServices,
                    backgroundColor = colorScheme.tertiaryContainer,
                    iconTint = colorScheme.onTertiaryContainer
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hapus Cache",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Terpakai ${formatBytes(cacheSizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Pembaruan Aplikasi Section (AdSkip style)
        IosGroupedSection(
            header = "Pembaruan Aplikasi",
            footer = "Jika pembaruan otomatis aktif, FreeStream akan memeriksa rilis terbaru dari GitHub saat aplikasi dibuka."
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosIconBadge(
                    icon = Icons.Rounded.SystemUpdate,
                    backgroundColor = colorScheme.secondaryContainer,
                    iconTint = colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pembaruan Otomatis",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isAutoUpdateEnabled) {
                            updateStatusLabel(updateStatus)
                        } else {
                            "Nonaktif"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                IosSwitch(
                    checked = isAutoUpdateEnabled,
                    onCheckedChange = onAutoUpdateToggled
                )
            }

            IosInsetDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isCheckingUpdate, onClick = onCheckUpdateManual)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosIconBadge(
                    icon = Icons.Rounded.Refresh,
                    backgroundColor = colorScheme.primaryContainer,
                    iconTint = colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (isCheckingUpdate) {
                        "Memeriksa pembaruan..."
                    } else {
                        "Cek Pembaruan Sekarang"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (isCheckingUpdate) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }
        }

        // Manual Update Banner (only when Auto Update is OFF & newer version is found)
        AnimatedVisibility(
            visible = !isAutoUpdateEnabled && availableUpdate != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            if (availableUpdate != null) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))
                    IosGroupedSection {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IosIconBadge(
                                icon = Icons.Rounded.Refresh,
                                backgroundColor = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Pembaruan v${availableUpdate.newVersion} tersedia",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onShowUpdateDialog)
                            ) {
                                Text(
                                    text = "Perbarui",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Tentang Aplikasi Section
        IosGroupedSection(header = "Tentang Aplikasi") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IosIconBadge(
                        icon = Icons.Rounded.Info,
                        backgroundColor = colorScheme.tertiaryContainer,
                        iconTint = colorScheme.onTertiaryContainer
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Versi Aplikasi",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "v$appVersion",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(110.dp))
    }
}

private fun getCoilDiskCacheDir(context: Context): File? {
    val diskCache = runCatching { SingletonImageLoader.get(context).diskCache }.getOrNull()
    return diskCache?.directory?.toFile()
        ?: File(context.cacheDir, "coil3_disk_cache").takeIf { it.exists() }
}

private fun getWebViewCleanableDirs(context: Context): List<File> {
    val dataDir = context.dataDir
    val webViewDefault = File(dataDir, "app_webview/Default")
    return listOf(
        File(context.cacheDir, "WebView"),
        File(webViewDefault, "Cache"),
        File(webViewDefault, "Code Cache"),
        File(webViewDefault, "GPUCache"),
        File(webViewDefault, "IndexedDB"),
        File(webViewDefault, "File System"),
        File(webViewDefault, "Service Worker"),
        File(webViewDefault, "Local Storage")
    ).filter { it.exists() }
}

private fun computeTotalCacheBytes(context: Context): Long {
    val coilBytes = runCatching { SingletonImageLoader.get(context).diskCache?.size }.getOrNull()
        ?.coerceAtLeast(0L)
        ?: getCoilDiskCacheDir(context)?.let { dirSize(it) }
        ?: 0L

    val webViewBytes = getWebViewCleanableDirs(context).sumOf { dirSize(it) }

    val apkBytes = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        ?.listFiles()
        ?.filter { it.isFile && it.name.lowercase(Locale.US).endsWith(".apk") }
        ?.sumOf { it.length() }
        ?: 0L

    return coilBytes + webViewBytes + apkBytes
}

private fun clearAllAppCache(context: Context) {
    // 1. Clear Coil image cache
    runCatching {
        val loader = SingletonImageLoader.get(context)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
    }
    runCatching {
        getCoilDiskCacheDir(context)?.listFiles()?.forEach { it.deleteRecursively() }
    }

    // 2. Clear WebView / MEGA temporary video & IndexedDB storage
    runCatching { WebStorage.getInstance().deleteAllData() }
    runCatching { CookieManager.getInstance().removeAllCookies(null) }
    getWebViewCleanableDirs(context).forEach { dir ->
        runCatching { dir.deleteRecursively() }
    }

    // 3. Clean up any leftover downloaded update APKs
    UpdateManager.cleanupOldUpdateApks(context)
}

private fun dirSize(file: File): Long {
    if (!file.exists()) return 0L
    if (file.isFile) return file.length()
    return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}

private fun updateStatusLabel(status: String): String = when (status) {
    UpdateManager.STATUS_DISABLED -> "Nonaktif"
    UpdateManager.STATUS_CHECKING -> "Memeriksa pembaruan..."
    UpdateManager.STATUS_DOWNLOADING -> "Mengunduh pembaruan..."
    UpdateManager.STATUS_READY -> "Siap dipasang"
    UpdateManager.STATUS_WAITING_PERMISSION -> "Menunggu izin instalasi aplikasi"
    UpdateManager.STATUS_ERROR -> "Gagal memeriksa pembaruan"
    else -> "Aktif • Siap memeriksa rilis baru"
}
