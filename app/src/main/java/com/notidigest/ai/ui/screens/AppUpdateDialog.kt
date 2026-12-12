package com.notidigest.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notidigest.ai.BuildConfig
import com.notidigest.ai.data.update.AppUpdateInfo
import com.notidigest.ai.data.update.UpdateDownloadState
import com.notidigest.ai.data.update.formatFileSize
import com.notidigest.ai.ui.theme.LocalExtendedColors
import com.notidigest.ai.ui.theme.NotiSurfaceCard

@Composable
fun AppUpdateBanner(
    update: AppUpdateInfo,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val bannerBg = MaterialTheme.colorScheme.primaryContainer
        .copy(alpha = if (ext.isDark) 0.72f else 0.78f)
        .compositeOver(ext.cardBackground)

    NotiSurfaceCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        onClick = onClick,
        containerColorOverride = bannerBg,
        borderColorOverride = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
        showAccentBarIfNormal = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Có bản cập nhật mới v${update.versionName}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Chạm để tự tải & cập nhật từ GitHub (${update.formattedSize()})",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.bodyTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Ẩn thông báo cập nhật",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AppUpdateDialog(
    update: AppUpdateInfo,
    downloadState: UpdateDownloadState,
    onStartDownloadAndInstall: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val isDownloading = downloadState is UpdateDownloadState.Downloading

    AlertDialog(
        onDismissRequest = {
            if (!isDownloading) onDismiss()
        },
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Cập nhật NotiDigest AI v${update.versionName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Phiên bản: v${BuildConfig.VERSION_NAME} → v${update.versionName} · ${update.formattedSize()}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                if (update.releaseNotes.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Có gì mới:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = update.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.bodyTextColor
                        )
                    }
                }

                when (downloadState) {
                    is UpdateDownloadState.Idle -> {
                        Text(
                            text = "App sẽ tự tải file APK chính chủ từ GitHub Releases và mở trình cập nhật đè (giữ nguyên toàn bộ dữ liệu, API Key và quyền).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    is UpdateDownloadState.Downloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (downloadState.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { downloadState.percent / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Đang tải ${downloadState.percent}% (${formatFileSize(downloadState.downloadedBytes)} / ${formatFileSize(downloadState.totalBytes)})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = "Đang tải (${formatFileSize(downloadState.downloadedBytes)})...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    is UpdateDownloadState.NeedsInstallPermission -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ext.warningContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Đã tải xong APK! Hãy bật quyền \"Cho phép cài đặt từ nguồn này\" cho NotiDigest AI (chỉ cần bật 1 lần). Quay lại app sẽ tự mở cài đặt ngay.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.warningColor,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    is UpdateDownloadState.ReadyToInstall -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ext.successContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✓ Đã tải xong ${update.apkName}. Chạm \"Cài đặt ngay\" để cập nhật đè.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.successColor,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    is UpdateDownloadState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = downloadState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                is UpdateDownloadState.Downloading -> {
                    TextButton(onClick = onCancelDownload) {
                        Text("Hủy tải")
                    }
                }

                is UpdateDownloadState.NeedsInstallPermission -> {
                    Button(onClick = onOpenInstallPermission) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bật quyền cài đặt")
                    }
                }

                is UpdateDownloadState.ReadyToInstall -> {
                    Button(onClick = onInstallReadyApk) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cài đặt ngay")
                    }
                }

                is UpdateDownloadState.Idle,
                is UpdateDownloadState.Error -> {
                    Button(onClick = onStartDownloadAndInstall) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (downloadState is UpdateDownloadState.Error) {
                                "Thử tải lại"
                            } else {
                                "Tải & Cập nhật"
                            }
                        )
                    }
                }
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text("Để sau")
                }
            }
        }
    )
}
