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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import com.freestream.app.data.local.AppPreferences
import com.freestream.app.data.local.AppThemeMode
import com.freestream.app.data.local.TitleLanguage
import com.freestream.app.ui.components.IosSegmentedControl
import com.freestream.app.ui.components.IosSwitch
import com.freestream.app.ui.components.SettingsCardPosition
import com.freestream.app.ui.components.SettingsCardSurface
import com.freestream.app.ui.components.SettingsSectionGroup
import com.freestream.app.ui.theme.LocalIsDarkTheme
import com.freestream.app.updater.UpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    appVersion: String,
    isAutoUpdateEnabled: Boolean,
    updateStatus: String,
    availableUpdate: UpdateManager.UpdateInfo?,
    onAutoUpdateToggled: (Boolean) -> Unit,
    onCheckUpdateManual: () -> Unit,
    onShowUpdateDialog: () -> Unit,
    onAboutClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val themeMode by AppPreferences.themeModeState
    val dynamicColorEnabled by AppPreferences.dynamicColorEnabledState
    val titleLanguage by AppPreferences.titleLanguageState
    val isPipEnabled by AppPreferences.pipEnabledState
    val isAutoNextEnabled by AppPreferences.autoNextEnabledState
    val warnCellularData by AppPreferences.warnCellularDataState

    var cacheSizeBytes by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        cacheSizeBytes = withContext(Dispatchers.IO) { computeTotalCacheBytes(context) }
    }

    val isCheckingUpdate = updateStatus == UpdateManager.STATUS_CHECKING
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val pageBackground = if (isDark) colorScheme.background else colorScheme.surfaceContainer
    val collapsedBarColor = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLowest
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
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
                        text = "Pengaturan",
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

        // Tampilan
        SettingsSectionGroup(title = "Tampilan") {
            if (supportsDynamicColor) {
                SettingsCardSurface(
                    position = SettingsCardPosition.TOP,
                    onClick = { AppPreferences.setDynamicColorEnabled(context, !dynamicColorEnabled) }
                ) {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Palette,
                        title = "Warna dinamis",
                        subtitle = "Sesuaikan dengan wallpaper sistem",
                        checked = dynamicColorEnabled,
                        onCheckedChange = { AppPreferences.setDynamicColorEnabled(context, it) }
                    )
                }
            }

            SettingsCardSurface(
                position = if (supportsDynamicColor) SettingsCardPosition.MIDDLE else SettingsCardPosition.TOP,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SettingsLeadingIcon(icon = Icons.Rounded.DarkMode)
                    Text(
                        text = "Tema",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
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
                    },
                    onCardSurface = true
                )
            }

            SettingsCardSurface(
                position = SettingsCardPosition.BOTTOM,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SettingsLeadingIcon(icon = Icons.Rounded.Translate)
                    Text(
                        text = "Bahasa judul",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                IosSegmentedControl(
                    options = listOf("Jepang", "Inggris"),
                    selectedIndex = if (titleLanguage == TitleLanguage.JAPANESE) 0 else 1,
                    onOptionSelected = { index ->
                        val next = if (index == 0) TitleLanguage.JAPANESE else TitleLanguage.ENGLISH
                        AppPreferences.setTitleLanguage(context, next)
                    },
                    onCardSurface = true
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Pemutar
        SettingsSectionGroup(title = "Pemutar") {
            SettingsCardSurface(
                position = SettingsCardPosition.TOP,
                onClick = { AppPreferences.setPipEnabled(context, !isPipEnabled) }
            ) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    title = "Picture-in-Picture",
                    subtitle = "Lanjutkan di jendela kecil saat keluar",
                    checked = isPipEnabled,
                    onCheckedChange = { AppPreferences.setPipEnabled(context, it) }
                )
            }

            SettingsCardSurface(
                position = SettingsCardPosition.MIDDLE,
                onClick = { AppPreferences.setAutoNextEnabled(context, !isAutoNextEnabled) }
            ) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.SkipNext,
                    title = "Putar otomatis",
                    subtitle = "Lanjut otomatis ke episode berikutnya",
                    checked = isAutoNextEnabled,
                    onCheckedChange = { AppPreferences.setAutoNextEnabled(context, it) }
                )
            }

            SettingsCardSurface(
                position = SettingsCardPosition.BOTTOM,
                onClick = { AppPreferences.setWarnCellularData(context, !warnCellularData) }
            ) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.SignalCellularAlt,
                    title = "Peringatan data seluler",
                    subtitle = "Tanyakan sebelum streaming memakai kuota seluler",
                    checked = warnCellularData,
                    onCheckedChange = { AppPreferences.setWarnCellularData(context, it) }
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Penyimpanan
        SettingsSectionGroup(title = "Penyimpanan") {
            SettingsCardSurface(
                position = SettingsCardPosition.SINGLE,
                onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { clearAllAppCache(context) }
                        cacheSizeBytes = withContext(Dispatchers.IO) { computeTotalCacheBytes(context) }
                        Toast.makeText(context, "Cache berhasil dibersihkan", Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingsLeadingIcon(icon = Icons.Rounded.CleaningServices)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hapus cache",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "Terpakai ${formatBytes(cacheSizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Pembaruan
        SettingsSectionGroup(title = "Pembaruan") {
            SettingsCardSurface(
                position = SettingsCardPosition.TOP,
                onClick = { onAutoUpdateToggled(!isAutoUpdateEnabled) }
            ) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "Pembaruan otomatis",
                    subtitle = if (isAutoUpdateEnabled) {
                        updateStatusLabel(updateStatus)
                    } else {
                        "Nonaktif"
                    },
                    checked = isAutoUpdateEnabled,
                    onCheckedChange = onAutoUpdateToggled
                )
            }

            SettingsCardSurface(
                position = SettingsCardPosition.BOTTOM,
                enabled = !isCheckingUpdate,
                onClick = onCheckUpdateManual
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingsLeadingIcon(
                        icon = Icons.Rounded.Refresh,
                        tint = colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = if (isCheckingUpdate) {
                            "Memeriksa pembaruan..."
                        } else {
                            "Cek pembaruan sekarang"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !isAutoUpdateEnabled && availableUpdate != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            if (availableUpdate != null) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    SettingsCardSurface(position = SettingsCardPosition.SINGLE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsLeadingIcon(
                                icon = Icons.Rounded.SystemUpdate,
                                tint = colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = "Versi v${availableUpdate.newVersion} tersedia",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                shape = CircleShape,
                                color = colorScheme.primary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onShowUpdateDialog)
                            ) {
                                Text(
                                    text = "Perbarui",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Tentang
        SettingsSectionGroup(title = "Tentang") {
            SettingsCardSurface(
                position = SettingsCardPosition.SINGLE,
                onClick = onAboutClick
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingsLeadingIcon(icon = Icons.Rounded.Info)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Versi aplikasi",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "v$appVersion • Info pengembang & changelog",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(110.dp))
        }
    }
}

@Composable
private fun SettingsLeadingIcon(
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(22.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsLeadingIcon(icon = icon)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        IosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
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
    runCatching {
        val loader = SingletonImageLoader.get(context)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
    }
    runCatching {
        getCoilDiskCacheDir(context)?.listFiles()?.forEach { it.deleteRecursively() }
    }

    runCatching { WebStorage.getInstance().deleteAllData() }
    runCatching { CookieManager.getInstance().removeAllCookies(null) }
    getWebViewCleanableDirs(context).forEach { dir ->
        runCatching { dir.deleteRecursively() }
    }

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
    UpdateManager.STATUS_WAITING_PERMISSION -> "Menunggu izin instalasi"
    UpdateManager.STATUS_ERROR -> "Gagal memeriksa pembaruan"
    else -> "Aktif • Siap memeriksa rilis baru"
}
