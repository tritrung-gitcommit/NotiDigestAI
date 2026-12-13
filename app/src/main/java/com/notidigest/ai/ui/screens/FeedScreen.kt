package com.notidigest.ai.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notidigest.ai.data.ai.AppAiSummary
import com.notidigest.ai.data.db.DailySummaryEntity
import com.notidigest.ai.data.db.NotificationEntity
import com.notidigest.ai.domain.DateRangeSelection
import com.notidigest.ai.domain.NotificationGrouper
import com.notidigest.ai.domain.NotificationMinuteGroup
import com.notidigest.ai.service.NotificationParser
import com.notidigest.ai.ui.theme.LocalExtendedColors
import com.notidigest.ai.ui.theme.NotiSurfaceCard
import com.notidigest.ai.ui.theme.parseColorHex
import com.notidigest.ai.ui.viewmodel.FeedFilter
import com.notidigest.ai.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    uiState: MainUiState,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onSelectDateRange: (DateRangeSelection) -> Unit,
    onSelectFilter: (FeedFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefreshAppSummary: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onSeedDemo: () -> Unit,
    onRateSample: (FeedbackTargetSample) -> Unit
) {
    var selectedGroup by remember { mutableStateOf<NotificationMinuteGroup?>(null) }
    val selectedAppFilter = uiState.selectedFilter as? FeedFilter.ByApp
    val groupedNotifications = remember(uiState.filteredNotifications) {
        NotificationGrouper.groupBySameMinute(uiState.filteredNotifications)
    }

    fun groupToFeedbackSample(group: NotificationMinuteGroup): FeedbackTargetSample {
        val item = group.latestItem
        return FeedbackTargetSample(
            packageName = item.packageName,
            appName = item.appName,
            senderOrTitle = item.senderOrTitle,
            content = group.combinedLines.joinToString("\n"),
            sourceTab = "feed",
            sourceLabel = "Thông báo",
            currentPriorityLevel = group.highestImportanceLevel
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text(
                    text = "Dòng thông báo",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${uiState.selectedDateRange.formatDisplayVietnamese()} · ${uiState.allNotificationsForDate.size} thông báo · ${uiState.highlightNotifications.size} Highlight",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DateRangeSelectorBar(
                selectedRange = uiState.selectedDateRange,
                onSelectRange = onSelectDateRange
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = { Text("Tìm theo người gửi, nội dung, từ khóa...") },
            leadingIcon = {
                Icon(imageVector = Icons.Rounded.Search, contentDescription = "Tìm kiếm")
            },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Xóa tìm kiếm")
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Bộ lọc động: luôn giữ Tất cả & Highlight, sau đó tự nhận diện mọi App đang có thông báo
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "filter_all") {
                FilterChip(
                    selected = uiState.selectedFilter == FeedFilter.All,
                    onClick = { onSelectFilter(FeedFilter.All) },
                    label = { Text("Tất cả (${uiState.allNotificationsForDate.size})") }
                )
            }

            item(key = "filter_highlight") {
                FilterChip(
                    selected = uiState.selectedFilter == FeedFilter.Highlight,
                    onClick = { onSelectFilter(FeedFilter.Highlight) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = Color(0xFFEF4444)
                        )
                    },
                    label = { Text("Highlight (${uiState.highlightNotifications.size})") }
                )
            }

            items(
                items = uiState.availableAppFilters,
                key = { "app_filter_${it.packageName}" }
            ) { appSummary ->
                val isSelected = selectedAppFilter?.packageName == appSummary.packageName
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        onSelectFilter(
                            FeedFilter.ByApp(
                                packageName = appSummary.packageName,
                                appName = appSummary.appName
                            )
                        )
                    },
                    leadingIcon = {
                        SmallAppChipAvatar(
                            packageName = appSummary.packageName,
                            appName = appSummary.appName,
                            loadAppIcon = loadAppIcon
                        )
                    },
                    label = { Text("${appSummary.appName} (${appSummary.count})") }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (uiState.filteredNotifications.isEmpty()) {
            EmptyFeedState(
                hasAnyForDate = uiState.allNotificationsForDate.isNotEmpty(),
                onSeedDemo = onSeedDemo
            )
        } else {
            val extColors = LocalExtendedColors.current
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(extColors.listItemSpacing)
            ) {
                if (selectedAppFilter != null) {
                    item(key = "app_ai_summary_${selectedAppFilter.packageName}") {
                        AppAiSummaryCard(
                            appName = selectedAppFilter.appName,
                            currentAppCount = uiState.allNotificationsForDate.count {
                                it.packageName == selectedAppFilter.packageName
                            },
                            aiReady = uiState.aiConfig.isReady(),
                            isLoading = uiState.isSummarizingApp,
                            errorMessage = uiState.appSummaryError,
                            summaryEntity = uiState.selectedAppSummaryEntity,
                            parsedSummary = uiState.parsedAppSummary,
                            onRefresh = onRefreshAppSummary,
                            onOpenAiSettings = onOpenAiSettings
                        )
                    }
                }

                items(
                    items = groupedNotifications,
                    key = { it.groupKey }
                ) { group ->
                    NotificationGroupCard(
                        group = group,
                        loadAppIcon = loadAppIcon,
                        onClick = { selectedGroup = group },
                        onLongClick = { onRateSample(groupToFeedbackSample(group)) }
                    )
                }
            }
        }
    }

    selectedGroup?.let { detailGroup ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedGroup = null },
            sheetState = sheetState
        ) {
            NotificationGroupDetailSheet(
                group = detailGroup,
                onRateAndTeachAi = {
                    val sample = groupToFeedbackSample(detailGroup)
                    selectedGroup = null
                    onRateSample(sample)
                }
            )
        }
    }
}

@Composable
private fun SmallAppChipAvatar(
    packageName: String,
    appName: String,
    loadAppIcon: suspend (String) -> ImageBitmap?
) {
    var iconBitmap by remember(packageName) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(packageName) {
        iconBitmap = loadAppIcon(packageName)
    }

    val bitmap = iconBitmap
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = appName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun AppAiSummaryCard(
    appName: String,
    currentAppCount: Int,
    aiReady: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    summaryEntity: DailySummaryEntity?,
    parsedSummary: AppAiSummary?,
    onRefresh: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    var expanded by remember(appName) { mutableStateOf(true) }
    val ext = LocalExtendedColors.current
    val aiContainerColor = MaterialTheme.colorScheme.primaryContainer
        .copy(alpha = if (ext.isDark) 0.52f else 0.42f)
        .compositeOver(ext.cardBackground)

    NotiSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        containerColorOverride = aiContainerColor,
        borderColorOverride = MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.55f else 0.35f),
        showAccentBarIfNormal = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ext.cardPaddingHorizontal, vertical = ext.cardPaddingVertical),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Tóm tắt AI · $appName",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (aiReady) {
                        IconButton(
                            onClick = onRefresh,
                            enabled = !isLoading,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Làm mới tóm tắt",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = if (expanded) "Thu gọn" else "Mở rộng",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (expanded) {
                when {
                    !aiReady -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cấu hình API Key AI để tự động tóm tắt thông báo của $appName.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onOpenAiSettings) {
                                Text("Cài đặt AI")
                            }
                        }
                    }

                    isLoading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "AI đang tóm tắt $currentAppCount thông báo của $appName...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    errorMessage != null -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            TextButton(onClick = onRefresh) {
                                Text("Thử tóm tắt lại")
                            }
                        }
                    }

                    parsedSummary != null && summaryEntity != null -> {
                        if (parsedSummary.overview.isNotBlank()) {
                            Text(
                                text = parsedSummary.overview,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (parsedSummary.keyPoints.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                parsedSummary.keyPoints.forEach { point ->
                                    Text(
                                        text = "• $point",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (parsedSummary.actionItems.isNotEmpty()) {
                            HorizontalDivider(
                                color = ext.cardBorder.copy(alpha = 0.6f)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Cần lưu ý / phản hồi:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.successColor
                                )
                                parsedSummary.actionItems.forEach { action ->
                                    Text(
                                        text = "✓ $action",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.successColor
                                    )
                                }
                            }
                        }

                        val newCount = (currentAppCount - summaryEntity.notificationCount).coerceAtLeast(0)
                        val meta = buildString {
                            append(summaryEntity.providerUsed)
                            append(" · ")
                            append(NotificationParser.formatTimeShort(summaryEntity.createdAt))
                            append(" · ")
                            append("${summaryEntity.notificationCount} tin")
                            if (newCount > 0) append(" (+$newCount mới)")
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationGroupCard(
    group: NotificationMinuteGroup,
    loadAppIcon: (suspend (String) -> ImageBitmap?)? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val ext = LocalExtendedColors.current
    val item = group.latestItem
    val isHighlighted = group.highestImportanceLevel > 0
    val accentColor = parseColorHex(group.matchedRuleColorHex)
    val maxPreviewLines = 6
    val previewLines = group.combinedLines.take(maxPreviewLines)
    val hiddenLinesCount = (group.combinedLines.size - maxPreviewLines).coerceAtLeast(0)

    NotiSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        onLongClick = onLongClick,
        highlightColor = if (isHighlighted) accentColor else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = ext.cardPaddingHorizontal,
                    vertical = ext.cardPaddingVertical
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (loadAppIcon != null) {
                        SmallAppChipAvatar(
                            packageName = item.packageName,
                            appName = item.appName,
                            loadAppIcon = loadAppIcon
                        )
                    }
                    Text(
                        text = NotificationParser.formatTimeShort(item.timestamp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = item.appName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (group.items.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${group.items.size} tin",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    if (group.isDemoData) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "Mẫu",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                group.matchedRuleName?.let { ruleName ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor.copy(alpha = if (ext.isDark) 0.24f else 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = ruleName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
            }

            Text(
                text = item.senderOrTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                previewLines.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.bodyTextColor,
                        maxLines = if (previewLines.size == 1) 3 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hiddenLinesCount > 0) {
                    Text(
                        text = "+$hiddenLinesCount dòng nữa · Chạm xem đầy đủ",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun NotificationItemCard(
    item: NotificationEntity,
    loadAppIcon: (suspend (String) -> ImageBitmap?)? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val ext = LocalExtendedColors.current
    val isHighlighted = item.importanceLevel > 0
    val accentColor = parseColorHex(item.matchedRuleColorHex)

    NotiSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        onLongClick = onLongClick,
        highlightColor = if (isHighlighted) accentColor else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = ext.cardPaddingHorizontal,
                    vertical = ext.cardPaddingVertical
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (loadAppIcon != null) {
                        SmallAppChipAvatar(
                            packageName = item.packageName,
                            appName = item.appName,
                            loadAppIcon = loadAppIcon
                        )
                    }
                    Text(
                        text = NotificationParser.formatTimeShort(item.timestamp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = item.appName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (item.isDemoData) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "Mẫu",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                item.matchedRuleName?.let { ruleName ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor.copy(alpha = if (ext.isDark) 0.24f else 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = ruleName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
            }

            Text(
                text = item.senderOrTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = item.content,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.bodyTextColor,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NotificationGroupDetailSheet(
    group: NotificationMinuteGroup,
    onRateAndTeachAi: () -> Unit
) {
    val item = group.latestItem
    val ext = LocalExtendedColors.current
    val accentColor = parseColorHex(group.matchedRuleColorHex)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (group.items.size > 1) {
                    "${item.appName} · ${NotificationParser.formatTimeShort(item.timestamp)} · ${group.items.size} tin"
                } else {
                    "${item.appName} · ${NotificationParser.formatTimeExact(item.timestamp)}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            group.matchedRuleName?.let { ruleName ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Highlight: $ruleName",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }
        }

        Text(
            text = item.senderOrTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.6f))

        if (group.items.size == 1) {
            Text(
                text = NotificationParser.stripRedundantTitlePrefix(item.content, item.senderOrTitle),
                style = MaterialTheme.typography.bodyLarge
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                group.items.forEachIndexed { idx, entry ->
                    if (idx > 0) {
                        HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.35f))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = NotificationParser.formatTimeExact(entry.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = NotificationParser.stripRedundantTitlePrefix(entry.content, entry.senderOrTitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Ngày: ${item.dateKey} · Gói ứng dụng: ${item.packageName}" +
                if (group.isDemoData) " · Dữ liệu mẫu" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FilledTonalButton(
            onClick = onRateAndTeachAi,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Đánh giá mức độ & Dạy AI tạo luật")
        }
    }
}

@Composable
private fun EmptyFeedState(
    hasAnyForDate: Boolean,
    onSeedDemo: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Notifications,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.outline
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (hasAnyForDate) {
                "Không có thông báo nào khớp bộ lọc hiện tại"
            } else {
                "Chưa có thông báo nào trong khoảng ngày này"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (hasAnyForDate) {
                "Hãy thử đổi bộ lọc hoặc xóa từ khóa tìm kiếm."
            } else {
                "Bật quyền đọc thông báo để ghi nhận tin nhắn thật, hoặc tạo nhanh 10 thông báo mẫu tiếng Việt để kiểm thử ngay."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!hasAnyForDate) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onSeedDemo) {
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
