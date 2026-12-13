package com.notidigest.ai.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.notidigest.ai.data.ai.StructuredDailyDigest
import com.notidigest.ai.domain.DateRangeSelection
import com.notidigest.ai.domain.HighlightPriority
import com.notidigest.ai.service.NotificationParser
import com.notidigest.ai.ui.theme.LocalExtendedColors
import com.notidigest.ai.ui.theme.NotiSurfaceCard
import com.notidigest.ai.ui.viewmodel.MainUiState

@Composable
fun DigestScreen(
    uiState: MainUiState,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onSelectDateRange: (DateRangeSelection) -> Unit,
    onGenerateDigest: () -> Unit,
    onOpenFeedTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onOpenScheduleSettings: () -> Unit,
    onSeedDemo: () -> Unit,
    onRateSample: (FeedbackTargetSample) -> Unit
) {
    val latestSummary = uiState.latestSummary
    val parsedSummary = uiState.parsedSummary
    val schedule = uiState.scheduleConfig
    val scheduleActive = schedule.isEnabled && schedule.activeSlots().isNotEmpty()

    val newSinceLastDigest = if (latestSummary != null) {
        (uiState.allNotificationsForDate.size - latestSummary.notificationCount).coerceAtLeast(0)
    } else {
        0
    }

    val ext = LocalExtendedColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(ext.listItemSpacing + 2.dp)
    ) {
        // Header + pill trạng thái lịch tự động + thanh chọn ngày 3 nút gọn đẹp
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tóm tắt AI",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = uiState.selectedDateRange.formatDisplayVietnamese(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (scheduleActive) {
                            ext.successContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenScheduleSettings)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = "Lịch tự động",
                                modifier = Modifier.size(15.dp),
                                tint = if (scheduleActive) ext.successColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (scheduleActive) schedule.activeSlotsLabel() else "Hẹn giờ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (scheduleActive) ext.successColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                DateRangeSelectorBar(
                    selectedRange = uiState.selectedDateRange,
                    onSelectRange = onSelectDateRange
                )
            }
        }

        // Thống kê nhanh
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "Tổng thông báo",
                    value = uiState.allNotificationsForDate.size.toString(),
                    accent = MaterialTheme.colorScheme.primary
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "Mục Highlight",
                    value = uiState.highlightNotifications.size.toString(),
                    accent = Color(0xFFEF4444)
                )
            }
        }

        // Nút Tóm tắt AI / Cảnh báo chưa cấu hình AI
        item {
            if (!uiState.aiConfig.isReady()) {
                NotiSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColorOverride = MaterialTheme.colorScheme.secondaryContainer
                        .copy(alpha = if (ext.isDark) 0.55f else 0.5f)
                        .compositeOver(ext.cardBackground),
                    showAccentBarIfNormal = false
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Chưa cấu hình nguồn AI",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Hãy chọn Google Gemini, Groq (có gói free), OpenAI, OpenRouter hoặc Ollama Local trong Tab Cài đặt để bật tóm tắt thông minh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.bodyTextColor
                        )
                        Button(
                            onClick = onOpenSettingsTab,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mở Cài đặt AI ngay")
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onGenerateDigest,
                        enabled = !uiState.isSummarizing && uiState.allNotificationsForDate.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        if (uiState.isSummarizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Đang tổng hợp bản tin AI...", fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (latestSummary == null) {
                                    "Tóm tắt AI ngay"
                                } else {
                                    "Cập nhật bản tin AI"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                            if (newSinceLastDigest > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFEF4444)
                                ) {
                                    Text(
                                        text = "+$newSinceLastDigest mới",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Nguồn AI: ${uiState.aiConfig.displayLabel()}" +
                            if (uiState.maskOtpEnabled) " · Đang che mã OTP" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Lỗi tóm tắt nếu có
        uiState.summaryError?.let { errorMsg ->
            item {
                NotiSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColorOverride = MaterialTheme.colorScheme.errorContainer,
                    borderColorOverride = MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                    showAccentBarIfNormal = false
                ) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Nếu chưa có thông báo nào trong ngày
        if (uiState.allNotificationsForDate.isEmpty()) {
            item {
                NotiSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    showAccentBarIfNormal = false
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Chưa có thông báo nào trong ngày này",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Bạn có thể tạo 10 thông báo mẫu tiếng Việt để thử ngay tính năng Tóm tắt AI và Hỏi AI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.bodyTextColor
                        )
                        OutlinedButton(
                            onClick = onSeedDemo,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Science,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tạo 10 thông báo mẫu tiếng Việt")
                        }
                    }
                }
            }
        }

        // Bản tin AI có cấu trúc (4 phần)
        if (latestSummary != null && parsedSummary != null) {
            item {
                StructuredDigestCards(
                    digest = parsedSummary,
                    providerUsed = latestSummary.providerUsed,
                    createdAt = latestSummary.createdAt,
                    notificationCount = latestSummary.notificationCount,
                    resolvePackageName = { appName -> resolvePackageNameFromUiState(appName, uiState) },
                    onRateSample = onRateSample
                )
            }
        }

        // Danh sách Highlight Offline tức thì (0đ)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Highlight Offline (${uiState.highlightNotifications.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (uiState.allNotificationsForDate.isNotEmpty()) {
                    OutlinedButton(onClick = onOpenFeedTab) {
                        Text("Xem tất cả")
                    }
                }
            }
        }

        if (uiState.highlightNotifications.isEmpty()) {
            item {
                NotiSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    showAccentBarIfNormal = false
                ) {
                    Text(
                        text = "Chưa có mục nào khớp luật Highlight trong ngày này.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = uiState.highlightNotifications,
                key = { "highlight_${it.id}" }
            ) { item ->
                NotificationItemCard(
                    item = item,
                    loadAppIcon = loadAppIcon,
                    onClick = onOpenFeedTab,
                    onLongClick = {
                        onRateSample(
                            FeedbackTargetSample(
                                packageName = item.packageName,
                                appName = item.appName,
                                senderOrTitle = item.senderOrTitle,
                                content = item.content,
                                sourceTab = "digest",
                                sourceLabel = "Highlight Offline",
                                currentPriorityLevel = item.importanceLevel
                            )
                        )
                    }
                )
            }
        }
    }
}

private fun resolvePackageNameFromUiState(appName: String, uiState: MainUiState): String {
    val clean = appName.trim()
    if (clean.isEmpty()) return ""
    uiState.allNotificationsForDate.firstOrNull {
        it.appName.equals(clean, ignoreCase = true)
    }?.let { return it.packageName }
    uiState.installedApps.firstOrNull {
        it.appName.equals(clean, ignoreCase = true)
    }?.let { return it.packageName }
    uiState.installedApps.firstOrNull {
        it.appName.contains(clean, ignoreCase = true) || clean.contains(it.appName, ignoreCase = true)
    }?.let { return it.packageName }
    return ""
}

private fun parseActionSource(source: String): Pair<String, String> {
    val parts = source.split("·", "-", "|", limit = 2).map { it.trim() }.filter { it.isNotEmpty() }
    return when (parts.size) {
        0 -> "" to ""
        1 -> parts[0] to ""
        else -> parts[0] to parts[1]
    }
}

private fun urgencyToPriorityLevel(urgency: String): Int = when {
    urgency.contains("Rất cao", ignoreCase = true) || urgency.contains("Gấp", ignoreCase = true) ->
        HighlightPriority.VERY_HIGH.level
    urgency.contains("Cao", ignoreCase = true) -> HighlightPriority.HIGH.level
    urgency.contains("Trung bình", ignoreCase = true) -> HighlightPriority.MEDIUM.level
    urgency.contains("Thấp", ignoreCase = true) -> HighlightPriority.LOW.level
    else -> HighlightPriority.HIGH.level
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StructuredDigestCards(
    digest: StructuredDailyDigest,
    providerUsed: String,
    createdAt: Long,
    notificationCount: Int,
    resolvePackageName: (String) -> String,
    onRateSample: (FeedbackTargetSample) -> Unit
) {
    val ext = LocalExtendedColors.current
    val haptic = LocalHapticFeedback.current
    val aiBannerBg = MaterialTheme.colorScheme.primaryContainer
        .copy(alpha = if (ext.isDark) 0.56f else 0.48f)
        .compositeOver(ext.cardBackground)

    Column(verticalArrangement = Arrangement.spacedBy(ext.listItemSpacing + 1.dp)) {
        // Tổng quan + metadata
        NotiSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            containerColorOverride = aiBannerBg,
            borderColorOverride = MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.58f else 0.35f),
            showAccentBarIfNormal = false
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = ext.cardPaddingHorizontal + 2.dp,
                    vertical = ext.cardPaddingVertical + 2.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Bản tin tổng hợp AI",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${NotificationParser.formatTimeShort(createdAt)} · $notificationCount tin",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (digest.overview.isNotBlank()) {
                    Text(
                        text = digest.overview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "Tạo bởi: $providerUsed · Nhấn giữ từng mục bên dưới để đánh giá & dạy AI tạo luật",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. Nổi bật & Công việc
        if (digest.highlights.isNotEmpty()) {
            NotiSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                accentBarColor = Color(0xFFEF4444)
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = ext.cardPaddingHorizontal + 2.dp,
                        vertical = ext.cardPaddingVertical + 2.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Nổi bật & Công việc cần xử lý",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    digest.highlights.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.65f))
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onRateSample(
                                            FeedbackTargetSample(
                                                packageName = resolvePackageName(item.appName),
                                                appName = item.appName,
                                                senderOrTitle = item.sender,
                                                content = item.summary,
                                                sourceTab = "digest",
                                                sourceLabel = "Tóm tắt AI",
                                                currentPriorityLevel = urgencyToPriorityLevel(item.urgency)
                                            )
                                        )
                                    }
                                )
                                .padding(vertical = 3.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = listOf(item.time, item.appName, item.sender)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (item.urgency.isNotBlank()) {
                                    val isHigh = item.urgency.contains("Cao", ignoreCase = true) ||
                                        item.urgency.contains("Gấp", ignoreCase = true)
                                    val badgeAccent = if (isHigh) Color(0xFFEF4444) else ext.warningColor
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(badgeAccent.copy(alpha = if (ext.isDark) 0.24f else 0.14f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = item.urgency,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = item.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.bodyTextColor
                            )
                        }
                    }
                }
            }
        }

        // 2. Việc cần làm / Cần phản hồi
        if (digest.actionItems.isNotEmpty()) {
            NotiSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                accentBarColor = ext.successColor
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = ext.cardPaddingHorizontal + 2.dp,
                        vertical = ext.cardPaddingVertical + 2.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ext.successColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Việc cần làm / Cần phản hồi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    digest.actionItems.forEachIndexed { index, action ->
                        if (index > 0) {
                            HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.45f))
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val (appPart, senderPart) = parseActionSource(action.source)
                                        onRateSample(
                                            FeedbackTargetSample(
                                                packageName = resolvePackageName(appPart),
                                                appName = appPart,
                                                senderOrTitle = senderPart.ifBlank { action.source },
                                                content = action.task,
                                                sourceTab = "digest",
                                                sourceLabel = "Việc cần làm AI",
                                                currentPriorityLevel = HighlightPriority.HIGH.level
                                            )
                                        )
                                    }
                                )
                                .padding(vertical = 3.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "• ${action.task}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val meta = listOf(action.deadlineOrTime, action.source)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = "   $meta",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Tóm tắt theo App
        if (digest.appGroups.isNotEmpty()) {
            NotiSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                accentBarColor = MaterialTheme.colorScheme.secondary
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = ext.cardPaddingHorizontal + 2.dp,
                        vertical = ext.cardPaddingVertical + 2.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tóm tắt theo từng Ứng dụng",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    digest.appGroups.forEachIndexed { idx, group ->
                        if (idx > 0) {
                            HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.65f))
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onRateSample(
                                            FeedbackTargetSample(
                                                packageName = resolvePackageName(group.appName),
                                                appName = group.appName,
                                                senderOrTitle = group.appName,
                                                content = group.summary,
                                                sourceTab = "digest",
                                                sourceLabel = "Tóm tắt theo App",
                                                currentPriorityLevel = HighlightPriority.MEDIUM.level
                                            )
                                        )
                                    }
                                )
                                .padding(vertical = 3.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (group.count > 0) {
                                    "${group.appName} (${group.count} tin)"
                                } else {
                                    group.appName
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = group.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.bodyTextColor
                            )
                        }
                    }
                }
            }
        }

        // 4. Điểm tin theo khung giờ
        if (digest.timeline.isNotEmpty()) {
            NotiSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                accentBarColor = MaterialTheme.colorScheme.primary
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = ext.cardPaddingHorizontal + 2.dp,
                        vertical = ext.cardPaddingVertical + 2.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Điểm tin theo khung giờ",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    digest.timeline.forEach { block ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = block.period,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = block.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.bodyTextColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    accent: Color
) {
    NotiSurfaceCard(
        modifier = modifier,
        accentBarColor = accent
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
