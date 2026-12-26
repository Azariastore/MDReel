package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.repository.GitHubReleaseInfo
import com.example.ui.util.formatFileSize
import java.io.File

sealed interface UpdateDialogState {
    data object Hidden : UpdateDialogState
    data class Available(val release: GitHubReleaseInfo) : UpdateDialogState
    data class Downloading(
        val release: GitHubReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateDialogState
    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val apkFile: File,
        val needsInstallPermission: Boolean
    ) : UpdateDialogState
    data class Error(
        val release: GitHubReleaseInfo,
        val message: String
    ) : UpdateDialogState
}

@Composable
fun GitHubUpdateDialog(
    currentVersion: String,
    state: UpdateDialogState,
    onStartDownload: (GitHubReleaseInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: (File) -> Unit,
    onOpenInstallPermission: () -> Unit,
    onOpenInBrowser: (GitHubReleaseInfo) -> Unit,
    onSkipVersion: (GitHubReleaseInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val release = when (state) {
        UpdateDialogState.Hidden -> return
        is UpdateDialogState.Available -> state.release
        is UpdateDialogState.Downloading -> state.release
        is UpdateDialogState.ReadyToInstall -> state.release
        is UpdateDialogState.Error -> state.release
    }

    val isDownloading = state is UpdateDialogState.Downloading

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(26.dp),
        icon = {
            Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Pembaruan Tersedia",
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "v$currentVersion → ${release.tagName}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = release.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (release.releaseNotes.isNotBlank() && !isDownloading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .border(
                                width = 0.5.dp,
                                color = MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                when (state) {
                    is UpdateDialogState.Available -> {
                        if (release.apkDownloadUrl != null) {
                            val sizeText = if (release.apkSizeBytes > 0L) {
                                "Ukuran APK: ${formatFileSize(release.apkSizeBytes)}"
                            } else {
                                "Siap diunduh langsung di aplikasi."
                            }
                            Text(
                                text = sizeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "File APK belum ditemukan pada rilis ini. Buka halaman GitHub untuk melihat detailnya.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is UpdateDialogState.Downloading -> {
                        val fraction = if (state.totalBytes > 0L) {
                            (state.downloadedBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else null
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (fraction != null) {
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(50)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(50)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (state.totalBytes > 0L) {
                                        "${formatFileSize(state.downloadedBytes)} / ${formatFileSize(state.totalBytes)}"
                                    } else {
                                        formatFileSize(state.downloadedBytes)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (fraction != null) "${(fraction * 100).toInt()}%" else "Mengunduh...",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    is UpdateDialogState.ReadyToInstall -> {
                        Text(
                            text = if (state.needsInstallPermission) {
                                "Unduhan selesai. Izinkan instalasi aplikasi dari sumber ini lalu lanjutkan pemasangan."
                            } else {
                                "Unduhan selesai. Tekan \"Pasang Sekarang\" untuk membuka installer Android."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    is UpdateDialogState.Error -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = { onOpenInBrowser(release) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Buka di Browser")
                            }
                        }
                    }

                    UpdateDialogState.Hidden -> Unit
                }

                if (state is UpdateDialogState.Available) {
                    TextButton(
                        onClick = { onSkipVersion(release) },
                        modifier = Modifier
                            .align(Alignment.Start)
                            .testTag("update_skip_button")
                    ) {
                        Text("Lewati versi ini")
                    }
                }
            }
        },
        confirmButton = {
            when (state) {
                is UpdateDialogState.Available -> {
                    Button(
                        onClick = {
                            if (release.apkDownloadUrl != null) {
                                onStartDownload(release)
                            } else {
                                onOpenInBrowser(release)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("update_confirm_button")
                    ) {
                        Text(if (release.apkDownloadUrl != null) "Update" else "Buka GitHub")
                    }
                }

                is UpdateDialogState.Downloading -> {
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.testTag("update_cancel_download_button")
                    ) {
                        Text("Batal")
                    }
                }

                is UpdateDialogState.ReadyToInstall -> {
                    Button(
                        onClick = {
                            if (state.needsInstallPermission) {
                                onOpenInstallPermission()
                            } else {
                                onInstallApk(state.apkFile)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("update_install_button")
                    ) {
                        Text(if (state.needsInstallPermission) "Izinkan Instalasi" else "Pasang Sekarang")
                    }
                }

                is UpdateDialogState.Error -> {
                    Button(
                        onClick = { onStartDownload(release) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("update_retry_button")
                    ) {
                        Text("Coba Lagi")
                    }
                }

                UpdateDialogState.Hidden -> Unit
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("update_later_button")
                ) {
                    Text("Nanti")
                }
            }
        }
    )
}
