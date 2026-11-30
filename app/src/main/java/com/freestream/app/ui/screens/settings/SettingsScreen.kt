package com.freestream.app.ui.screens.settings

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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.freestream.app.ui.components.IosGroupedSection
import com.freestream.app.ui.components.IosIconBadge
import com.freestream.app.ui.components.IosInsetDivider
import com.freestream.app.ui.components.IosSwitch
import com.freestream.app.updater.UpdateManager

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
    val isCheckingUpdate = updateStatus == UpdateManager.STATUS_CHECKING
    val indigoColor = Color(0xFF5856D6)
    val tealColor = Color(0xFF32ADE6)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // iOS Large Title Header
        Text(
            text = "Pengaturan",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Pembaruan Aplikasi Section (AdSkip style)
        IosGroupedSection(
            header = "Pembaruan Aplikasi",
            footer = "Jika pembaruan otomatis aktif, FreeStream akan memeriksa rilis terbaru dari GitHub saat aplikasi dibuka."
        ) {
            // Auto Update Switch Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosIconBadge(
                    icon = Icons.Rounded.SystemUpdate,
                    backgroundColor = indigoColor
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

            // Manual Check Update Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isCheckingUpdate, onClick = onCheckUpdateManual)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosIconBadge(
                    icon = Icons.Rounded.Refresh,
                    backgroundColor = MaterialTheme.colorScheme.primary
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
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Tentang Aplikasi Section
        IosGroupedSection(
            header = "Tentang Aplikasi"
        ) {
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
                        backgroundColor = tealColor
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

private fun updateStatusLabel(status: String): String = when (status) {
    UpdateManager.STATUS_DISABLED -> "Nonaktif"
    UpdateManager.STATUS_CHECKING -> "Memeriksa pembaruan..."
    UpdateManager.STATUS_DOWNLOADING -> "Mengunduh pembaruan..."
    UpdateManager.STATUS_READY -> "Siap dipasang"
    UpdateManager.STATUS_WAITING_PERMISSION -> "Menunggu izin instalasi aplikasi"
    UpdateManager.STATUS_ERROR -> "Gagal memeriksa pembaruan"
    else -> "Aktif • Siap memeriksa rilis baru"
}
