package com.notidigest.ai.ui.screens

import android.app.TimePickerDialog
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notidigest.ai.BuildConfig
import com.notidigest.ai.data.ai.AiConfig
import com.notidigest.ai.data.ai.AiProviderType
import com.notidigest.ai.data.ai.AllAiProfiles
import com.notidigest.ai.data.db.HighlightRuleEntity
import com.notidigest.ai.data.db.UserFeedbackEntity
import com.notidigest.ai.data.prefs.SettingsStore
import com.notidigest.ai.domain.HighlightPriority
import com.notidigest.ai.service.NotificationListenerRebinder
import com.notidigest.ai.ui.theme.LayoutDensity
import com.notidigest.ai.ui.theme.LocalExtendedColors
import com.notidigest.ai.ui.theme.LocalUiThemeConfig
import com.notidigest.ai.ui.theme.NotiSurfaceCard
import com.notidigest.ai.ui.theme.UiThemeConfig
import com.notidigest.ai.ui.theme.parseColorHex
import com.notidigest.ai.ui.viewmodel.AiTestResult
import com.notidigest.ai.ui.viewmodel.MainUiState
import com.notidigest.ai.worker.ScheduleConfig

enum class SettingsSection(val title: String) {
    MENU("Cài đặt"),
    APPEARANCE("Giao diện & Chủ đề UI/UX"),
    PERMISSIONS("Quyền hệ thống"),
    AI_CONFIG("Cấu hình Đa Nguồn AI"),
    SCHEDULE("Lịch tự động tóm tắt"),
    HIGHLIGHT_RULES("Luật Highlight Offline"),
    RULE_EDITOR("Chỉnh sửa luật Highlight"),
    PRIVACY("Riêng tư & App bỏ qua"),
    EXCLUDED_APPS("Danh sách ứng dụng bỏ qua"),
    DEMO_TOOLS("Công cụ kiểm thử"),
    APP_UPDATE("Cập nhật ứng dụng")
}

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    currentSection: SettingsSection,
    onSelectSection: (SettingsSection) -> Unit,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    parseRuleItems: (String) -> List<String>,
    onOpenAppInfo: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onForceRebindListener: () -> Unit,
    onOpenXiaomiAutostart: () -> Unit,
    onReopenOnboarding: () -> Unit,
    onSeedDemo: () -> Unit,
    onClearDemo: () -> Unit,
    onToggleMaskOtp: (Boolean) -> Unit,
    onUpdateUiThemeConfig: (UiThemeConfig) -> Unit,
    onCheckForAppUpdate: () -> Unit,
    onToggleAutoCheckUpdate: (Boolean) -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onSaveRule: (
        existingId: Long,
        name: String,
        colorHex: String,
        priority: Int,
        targetPackages: List<String>,
        vipSenders: List<String>,
        keywords: List<String>,
        isEnabled: Boolean
    ) -> Unit,
    onToggleRule: (HighlightRuleEntity, Boolean) -> Unit,
    onDeleteRule: (HighlightRuleEntity) -> Unit,
    onReEvaluateAll: () -> Unit,
    onUpdateExcludedPackages: (Set<String>) -> Unit,
    onSaveAiConfig: (AiConfig) -> Unit,
    onTestAiConnection: (AiConfig) -> Unit,
    onFetchAvailableModels: (AiConfig) -> Unit,
    onSaveScheduleConfig: (ScheduleConfig) -> Unit,
    onTriggerScheduledDigestNow: () -> Unit,
    onDeleteUserFeedback: (Long) -> Unit,
    onClearUserFeedbacks: () -> Unit
) {
    var editingRule by remember { mutableStateOf<HighlightRuleEntity?>(null) }

    val handleSectionBack = currentSection != SettingsSection.MENU &&
        currentSection != SettingsSection.RULE_EDITOR &&
        currentSection != SettingsSection.EXCLUDED_APPS

    BackHandler(enabled = handleSectionBack) {
        onSelectSection(SettingsSection.MENU)
    }

    val appNameLookup = remember(uiState.installedApps) {
        uiState.installedApps.associate { it.packageName to it.appName }
    }
    val excludedCount = (uiState.excludedPackages - SettingsStore.REQUIRED_EXCLUDED_PACKAGES).size

    when (currentSection) {
        SettingsSection.MENU -> {
            SettingsMenuHub(
                uiState = uiState,
                excludedCount = excludedCount,
                onSelectSection = onSelectSection
            )
        }

        SettingsSection.RULE_EDITOR -> {
            RuleEditorScreen(
                editingRule = editingRule,
                installedApps = uiState.installedApps,
                loadAppIcon = loadAppIcon,
                parseRuleItems = parseRuleItems,
                onBack = { onSelectSection(SettingsSection.HIGHLIGHT_RULES) },
                onSave = { id, name, colorHex, priority, targetPackages, vipSenders, keywords, isEnabled ->
                    onSaveRule(id, name, colorHex, priority, targetPackages, vipSenders, keywords, isEnabled)
                    onSelectSection(SettingsSection.HIGHLIGHT_RULES)
                },
                onDelete = if (editingRule != null) {
                    { rule ->
                        onDeleteRule(rule)
                        onSelectSection(SettingsSection.HIGHLIGHT_RULES)
                    }
                } else null
            )
        }

        SettingsSection.EXCLUDED_APPS -> {
            ExcludedAppsScreen(
                installedApps = uiState.installedApps,
                initialExcludedPackages = uiState.excludedPackages,
                loadAppIcon = loadAppIcon,
                onBack = { onSelectSection(SettingsSection.PRIVACY) },
                onSave = { updated ->
                    onUpdateExcludedPackages(updated)
                    onSelectSection(SettingsSection.PRIVACY)
                }
            )
        }

        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Thanh tiêu đề trang con có nút Quay lại
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onSelectSection(SettingsSection.MENU) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại Cài đặt"
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = currentSection.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                when (currentSection) {
                    SettingsSection.APPEARANCE -> {
                        AppearanceSettingsContent(
                            themeConfig = uiState.uiThemeConfig,
                            onUpdateThemeConfig = onUpdateUiThemeConfig
                        )
                    }

                    SettingsSection.PERMISSIONS -> {
                        PermissionsDetailContent(
                            uiState = uiState,
                            onOpenAppInfo = onOpenAppInfo,
                            onOpenNotificationAccess = onOpenNotificationAccess,
                            onRequestPostNotifications = onRequestPostNotifications,
                            onOpenBatterySettings = onOpenBatterySettings,
                            onForceRebindListener = onForceRebindListener,
                            onOpenXiaomiAutostart = onOpenXiaomiAutostart,
                            onReopenOnboarding = onReopenOnboarding
                        )
                    }

                    SettingsSection.AI_CONFIG -> {
                        AiProviderConfigContent(
                            allProfiles = uiState.allAiProfiles,
                            fetchedModelsByProvider = uiState.fetchedModelsByProvider,
                            isFetchingModels = uiState.isFetchingModels,
                            fetchModelsError = uiState.fetchModelsError,
                            isTesting = uiState.isTestingAi,
                            testResult = uiState.aiTestResult,
                            onSave = onSaveAiConfig,
                            onTest = onTestAiConnection,
                            onFetchModels = onFetchAvailableModels
                        )
                    }

                    SettingsSection.SCHEDULE -> {
                        ScheduleDetailContent(
                            scheduleConfig = uiState.scheduleConfig,
                            aiReady = uiState.aiConfig.isReady(),
                            postNotificationsGranted = uiState.permissionStatus.postNotificationsGranted,
                            onUpdateSchedule = onSaveScheduleConfig,
                            onTriggerNow = onTriggerScheduledDigestNow,
                            onOpenAiConfig = { onSelectSection(SettingsSection.AI_CONFIG) },
                            onRequestPostNotifications = onRequestPostNotifications
                        )
                    }

                    SettingsSection.HIGHLIGHT_RULES -> {
                        HighlightRulesDetailContent(
                            uiState = uiState,
                            appNameLookup = appNameLookup,
                            parseRuleItems = parseRuleItems,
                            onAddNew = {
                                editingRule = null
                                onSelectSection(SettingsSection.RULE_EDITOR)
                            },
                            onEditRule = { rule ->
                                editingRule = rule
                                onSelectSection(SettingsSection.RULE_EDITOR)
                            },
                            onToggleRule = onToggleRule,
                            onReEvaluateAll = onReEvaluateAll,
                            onDeleteUserFeedback = onDeleteUserFeedback,
                            onClearUserFeedbacks = onClearUserFeedbacks
                        )
                    }

                    SettingsSection.PRIVACY -> {
                        PrivacyDetailContent(
                            maskOtpEnabled = uiState.maskOtpEnabled,
                            excludedCount = excludedCount,
                            onToggleMaskOtp = onToggleMaskOtp,
                            onOpenExcludedApps = { onSelectSection(SettingsSection.EXCLUDED_APPS) }
                        )
                    }

                    SettingsSection.DEMO_TOOLS -> {
                        DemoToolsDetailContent(
                            demoCount = uiState.demoCount,
                            onSeedDemo = onSeedDemo,
                            onClearDemo = onClearDemo
                        )
                    }

                    SettingsSection.APP_UPDATE -> {
                        AppUpdateSettingsContent(
                            uiState = uiState,
                            onCheckForUpdate = onCheckForAppUpdate,
                            onToggleAutoCheck = onToggleAutoCheckUpdate,
                            onOpenUpdateDialog = onOpenUpdateDialog
                        )
                    }

                    else -> Unit
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsMenuHub(
    uiState: MainUiState,
    excludedCount: Int,
    onSelectSection: (SettingsSection) -> Unit
) {
    val perms = uiState.permissionStatus
    val grantedCount = listOf(
        perms.notificationAccessGranted,
        perms.postNotificationsGranted,
        perms.ignoringBatteryOptimizations
    ).count { it }
    val listenerDisconnected = perms.notificationAccessGranted && !uiState.isListenerServiceConnected
    val enabledRulesCount = uiState.highlightRules.count { it.isEnabled }
    val aiReady = uiState.aiConfig.isReady()
    val attention = uiState.settingsAttention(includeDisconnectedListener = true)
    val attentionSummaryText = attention.summaryLine(uiState.availableUpdate?.versionName)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Cài đặt",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (attentionSummaryText != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                    )
                    Text(
                        text = attentionSummaryText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFEF4444),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        SettingsMenuRow(
            icon = Icons.Rounded.Palette,
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Giao diện & Chủ đề",
            badgeText = uiState.uiThemeConfig.summaryBadge(),
            badgeColor = MaterialTheme.colorScheme.primary,
            onClick = { onSelectSection(SettingsSection.APPEARANCE) }
        )

        val permissionsAllGood = grantedCount == 3 && !listenerDisconnected
        SettingsMenuRow(
            icon = Icons.Rounded.Security,
            iconTint = if (permissionsAllGood) Color(0xFF10B981) else Color(0xFFEF4444),
            title = "Quyền hệ thống",
            badgeText = if (grantedCount == 3 && listenerDisconnected) "Mất kết nối" else "$grantedCount/3",
            badgeColor = if (permissionsAllGood) Color(0xFF10B981) else Color(0xFFEF4444),
            showAttentionDot = attention.needsPermissionAttention,
            onClick = { onSelectSection(SettingsSection.PERMISSIONS) }
        )

        SettingsMenuRow(
            icon = Icons.Rounded.AutoAwesome,
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Nguồn AI & API Key",
            badgeText = if (aiReady) uiState.aiConfig.providerType.shortName else "Chưa cài",
            badgeColor = if (aiReady) Color(0xFF10B981) else Color(0xFFF59E0B),
            showAttentionDot = attention.needsAiConfigAttention,
            onClick = { onSelectSection(SettingsSection.AI_CONFIG) }
        )

        val schedule = uiState.scheduleConfig
        val scheduleOn = schedule.isEnabled && schedule.activeSlots().isNotEmpty()

        SettingsMenuRow(
            icon = Icons.Rounded.Alarm,
            iconTint = if (scheduleOn) Color(0xFF10B981) else Color(0xFF64748B),
            title = "Lịch tự động tóm tắt",
            badgeText = if (scheduleOn) schedule.activeSlotsLabel() else "Đang tắt",
            badgeColor = if (scheduleOn) Color(0xFF10B981) else Color(0xFF64748B),
            onClick = { onSelectSection(SettingsSection.SCHEDULE) }
        )

        SettingsMenuRow(
            icon = Icons.Rounded.LocalFireDepartment,
            iconTint = Color(0xFFEF4444),
            title = "Luật Highlight",
            badgeText = "$enabledRulesCount/${uiState.highlightRules.size} luật",
            badgeColor = Color(0xFFEF4444),
            onClick = { onSelectSection(SettingsSection.HIGHLIGHT_RULES) }
        )

        SettingsMenuRow(
            icon = Icons.Rounded.Block,
            iconTint = Color(0xFF6366F1),
            title = "Riêng tư & App bỏ qua",
            badgeText = if (excludedCount > 0) {
                "${if (uiState.maskOtpEnabled) "OTP ẩn" else "OTP mở"} · $excludedCount"
            } else {
                if (uiState.maskOtpEnabled) "OTP ẩn" else "OTP mở"
            },
            badgeColor = Color(0xFF6366F1),
            onClick = { onSelectSection(SettingsSection.PRIVACY) }
        )

        SettingsMenuRow(
            icon = Icons.Rounded.Science,
            iconTint = Color(0xFF0EA5E9),
            title = "Dữ liệu mẫu",
            badgeText = if (uiState.demoCount > 0) "${uiState.demoCount} mẫu" else "Trống",
            badgeColor = Color(0xFF0EA5E9),
            onClick = { onSelectSection(SettingsSection.DEMO_TOOLS) }
        )

        val updateInfo = uiState.availableUpdate
        SettingsMenuRow(
            icon = Icons.Rounded.SystemUpdate,
            iconTint = if (updateInfo != null) Color(0xFFEF4444) else Color(0xFF10B981),
            title = "Cập nhật ứng dụng",
            badgeText = if (updateInfo != null) "Mới v${updateInfo.versionName}" else "v${BuildConfig.VERSION_NAME}",
            badgeColor = if (updateInfo != null) Color(0xFFEF4444) else Color(0xFF10B981),
            showAttentionDot = attention.hasAppUpdate,
            onClick = { onSelectSection(SettingsSection.APP_UPDATE) }
        )
    }
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    badgeText: String,
    badgeColor: Color,
    showAttentionDot: Boolean = false,
    onClick: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val isCompact = LocalUiThemeConfig.current.layoutDensity == LayoutDensity.COMPACT
    val minRowHeight = if (isCompact) 56.dp else 62.dp

    NotiSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minRowHeight),
        onClick = onClick,
        accentBarColor = iconTint
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minRowHeight)
                .padding(horizontal = ext.cardPaddingHorizontal, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(40.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconTint.copy(alpha = if (ext.isDark) 0.22f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (showAttentionDot) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .border(1.5.dp, ext.cardBackground, CircleShape)
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = badgeColor.copy(alpha = if (ext.isDark) 0.22f else 0.14f)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionsDetailContent(
    uiState: MainUiState,
    onOpenAppInfo: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onForceRebindListener: () -> Unit,
    onOpenXiaomiAutostart: () -> Unit,
    onReopenOnboarding: () -> Unit
) {
    val perms = uiState.permissionStatus
    val listenerAlive = uiState.isListenerServiceConnected
    val isXiaomi = remember { NotificationListenerRebinder.isXiaomiDevice() }
    val ext = LocalExtendedColors.current

    NotiSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        showAccentBarIfNormal = false
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (listenerAlive) ext.successContainer else ext.warningContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = when {
                            listenerAlive -> "✓ Dịch vụ đọc thông báo đang kết nối và lắng nghe trực tiếp mọi app (trừ app bỏ qua)."
                            perms.notificationAccessGranted -> "Đã cấp quyền đọc thông báo nhưng hệ thống đang tạm ngắt dịch vụ (thường gặp trên Xiaomi/HyperOS sau khi cập nhật bản mới)."
                            else -> "Chưa cấp quyền đọc thông báo — hãy làm theo Hướng dẫn 3 bước bên dưới."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (listenerAlive) ext.successColor else ext.warningColor
                    )

                    if (!listenerAlive && perms.notificationAccessGranted) {
                        FilledTonalButton(
                            onClick = onForceRebindListener,
                            enabled = !uiState.isRebindingListener,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (uiState.isRebindingListener) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Đang kích hoạt lại dịch vụ...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Kích hoạt lại dịch vụ ngay")
                            }
                        }
                    }
                }
            }

            PermissionRow(
                title = "Quyền đọc thông báo",
                subtitle = "Bắt thông báo Zalo, Telegram, Messenger, Gmail...",
                granted = perms.notificationAccessGranted,
                actionLabel = "Cài đặt",
                onAction = onOpenNotificationAccess
            )

            HorizontalDivider()

            PermissionRow(
                title = "Quyền gửi thông báo (Android 13+)",
                subtitle = "Đẩy thông báo bản tin tóm tắt theo lịch hẹn",
                granted = perms.postNotificationsGranted,
                actionLabel = "Cấp quyền",
                onAction = onRequestPostNotifications
            )

            HorizontalDivider()

            PermissionRow(
                title = "Chạy nền không bị tối ưu pin",
                subtitle = "Giữ dịch vụ đọc thông báo ổn định khi tắt màn hình",
                granted = perms.ignoringBatteryOptimizations,
                actionLabel = "Mở pin",
                onAction = onOpenBatterySettings
            )

            if (isXiaomi) {
                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Tự khởi chạy (Xiaomi / HyperOS)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Bật Tự khởi chạy nền để HyperOS không chặn dịch vụ sau khi cập nhật hoặc khởi động lại máy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(onClick = onOpenXiaomiAutostart) {
                        Text("Mở")
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onReopenOnboarding,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Mở Hướng dẫn cấp quyền 3 bước")
            }

            OutlinedButton(
                onClick = onOpenAppInfo,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Mở Thông tin ứng dụng (Cài đặt bị hạn chế)")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiProviderConfigContent(
    allProfiles: AllAiProfiles,
    fetchedModelsByProvider: Map<AiProviderType, List<String>>,
    isFetchingModels: Boolean,
    fetchModelsError: String?,
    isTesting: Boolean,
    testResult: AiTestResult?,
    onSave: (AiConfig) -> Unit,
    onTest: (AiConfig) -> Unit,
    onFetchModels: (AiConfig) -> Unit
) {
    val context = LocalContext.current
    var selectedProvider by remember(allProfiles.activeProvider) {
        mutableStateOf(allProfiles.activeProvider)
    }

    val savedProfileForSelected = allProfiles.profileFor(selectedProvider)
    var apiKey by remember(selectedProvider, savedProfileForSelected.apiKey) {
        mutableStateOf(savedProfileForSelected.apiKey)
    }
    var model by remember(selectedProvider, savedProfileForSelected.model) {
        mutableStateOf(savedProfileForSelected.model)
    }
    var baseUrl by remember(selectedProvider, savedProfileForSelected.baseUrl) {
        mutableStateOf(savedProfileForSelected.baseUrl)
    }
    var showApiKey by remember(selectedProvider) { mutableStateOf(false) }
    var modelFilterQuery by remember(selectedProvider) { mutableStateOf("") }

    val liveModels = fetchedModelsByProvider[selectedProvider].orEmpty()
    val displayedModels = remember(selectedProvider, liveModels, modelFilterQuery) {
        val source = if (liveModels.isNotEmpty()) liveModels else selectedProvider.suggestedModels
        val q = modelFilterQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) source else source.filter { it.lowercase().contains(q) }
        filtered.take(18)
    }

    fun currentDraftConfig(): AiConfig = AiConfig(
        providerType = selectedProvider,
        apiKey = apiKey.trim(),
        baseUrl = baseUrl.trim().ifEmpty { selectedProvider.defaultBaseUrl },
        model = model.trim().ifEmpty { selectedProvider.defaultModel }
    )

    fun pasteApiKeyFromClipboard() {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
        if (!clipText.isNullOrEmpty()) {
            apiKey = clipText
        }
    }

    val ext = LocalExtendedColors.current

    NotiSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        showAccentBarIfNormal = false
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Mỗi hãng AI lưu API Key (mã hóa AES-256), Model và Base URL riêng biệt — khi hãng chính quá tải (503/429), app tự dự phòng sang hãng khác đã có Key.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Hiển thị rõ nguồn AI đang được kích hoạt chính toàn ứng dụng
            val activeCfg = allProfiles.activeConfig()
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (activeCfg.isReady()) ext.successContainer else ext.warningContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (activeCfg.isReady()) {
                        "✓ Đang dùng chính: ${activeCfg.displayLabel()}"
                    } else {
                        "Chưa kích hoạt nguồn AI nào — hãy nhập Key và bấm 'Lưu & Dùng' hoặc 'Test kết nối AI'."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (activeCfg.isReady()) ext.successColor else ext.warningColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Chọn hãng AI + dấu tick xanh cho hãng đã cấu hình xong
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiProviderType.entries.forEach { provider ->
                    val providerProfile = allProfiles.profileFor(provider)
                    val isConfigured = if (provider.requiresApiKey) {
                        providerProfile.apiKey.isNotBlank()
                    } else {
                        providerProfile.baseUrl.isNotBlank() && allProfiles.activeProvider == provider
                    }
                    FilterChip(
                        selected = selectedProvider == provider,
                        onClick = { selectedProvider = provider },
                        leadingIcon = if (isConfigured) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Đã có cấu hình",
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        label = { Text(provider.shortName) }
                    )
                }
            }

            // Gợi ý lấy Key / hướng dẫn Ollama LAN cho hãng đang chọn
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = selectedProvider.setupHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        selectedProvider.getKeyUrl?.let { url ->
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            ) {
                                Text("Lấy Key")
                            }
                        }
                    }

                    if (selectedProvider == AiProviderType.OLLAMA) {
                        Text(
                            text = "Hướng dẫn kết nối Ollama nhanh:\n" +
                                "1. Trên PC đặt biến môi trường OLLAMA_HOST=0.0.0.0 rồi khởi động lại Ollama.\n" +
                                "2. Cho phép cổng TCP 11434 trong Windows Firewall (cùng mạng Wi-Fi với điện thoại).\n" +
                                "3. Nhập IP LAN của PC (xem bằng lệnh ipconfig), VD: http://192.168.1.50:11434/v1 — app tự thêm /v1 nếu thiếu.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.bodyTextColor
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = baseUrl.contains("127.0.0.1"),
                                onClick = { baseUrl = "http://127.0.0.1:11434/v1" },
                                label = { Text("127.0.0.1 (Termux)", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = baseUrl.contains("192.168.1."),
                                onClick = { baseUrl = "http://192.168.1.15:11434/v1" },
                                label = { Text("LAN 192.168.1.x", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            // Ô nhập API Key riêng cho hãng đang chọn + nút Dán / Xóa / Ẩn-Hiện
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = {
                    Text(
                        if (selectedProvider.requiresApiKey) {
                            "API Key của ${selectedProvider.displayName}"
                        } else {
                            "API Key (tùy chọn cho Ollama Local)"
                        }
                    )
                },
                placeholder = { Text(selectedProvider.keyHint) },
                visualTransformation = if (showApiKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = ::pasteApiKeyFromClipboard) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Dán API Key"
                            )
                        }
                        if (apiKey.isNotEmpty()) {
                            IconButton(onClick = { apiKey = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Xóa API Key"
                                )
                            }
                        }
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showApiKey) "Ẩn API Key" else "Hiện API Key"
                            )
                        }
                    }
                }
            )

            // Nút tải danh sách Model live từ API (GET /models)
            FilledTonalButton(
                onClick = { onFetchModels(currentDraftConfig()) },
                enabled = !isFetchingModels,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isFetchingModels) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Đang tải danh sách Model từ ${selectedProvider.shortName}...")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tải danh sách Model khả dụng từ API")
                }
            }

            fetchModelsError?.let { err ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Danh sách Model (ưu tiên Live từ API nếu đã tải)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (liveModels.isNotEmpty()) {
                            "Model live từ API (${liveModels.size})"
                        } else {
                            "Model gợi ý 2026 (${selectedProvider.shortName})"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (liveModels.isNotEmpty()) ext.successColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (liveModels.size > 10) {
                    OutlinedTextField(
                        value = modelFilterQuery,
                        onValueChange = { modelFilterQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Lọc nhanh tên model (VD: flash, llama, gpt)...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    displayedModels.forEach { preset ->
                        FilterChip(
                            selected = model.trim().equals(preset, ignoreCase = true),
                            onClick = { model = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Tên Model đang chọn") },
                placeholder = { Text(selectedProvider.defaultModel) }
            )

            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Base URL") },
                placeholder = { Text(selectedProvider.defaultBaseUrl) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onSave(currentDraftConfig()) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Lưu & Dùng")
                }
                Button(
                    onClick = { onTest(currentDraftConfig()) },
                    enabled = !isTesting,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đang test...")
                    } else {
                        Text("Test kết nối AI")
                    }
                }
            }

            testResult?.let { res ->
                val bg = if (res.isSuccess) ext.successContainer else MaterialTheme.colorScheme.errorContainer
                val fg = if (res.isSuccess) ext.successColor else MaterialTheme.colorScheme.onErrorContainer
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = res.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = fg,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HighlightRulesDetailContent(
    uiState: MainUiState,
    appNameLookup: Map<String, String>,
    parseRuleItems: (String) -> List<String>,
    onAddNew: () -> Unit,
    onEditRule: (HighlightRuleEntity) -> Unit,
    onToggleRule: (HighlightRuleEntity, Boolean) -> Unit,
    onReEvaluateAll: () -> Unit,
    onDeleteUserFeedback: (Long) -> Unit,
    onClearUserFeedbacks: () -> Unit
) {
    val personalRules = uiState.highlightRules.filter { HighlightPriority.isPersonalRuleName(it.name) }
    val customRules = uiState.highlightRules.filterNot { HighlightPriority.isPersonalRuleName(it.name) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NotiSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            showAccentBarIfNormal = false
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chấm điểm tức thì trên máy (0đ) và tự quét lại toàn bộ thông báo khi thay đổi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(onClick = onAddNew) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Thêm")
                    }
                }

                if (uiState.highlightRules.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Chưa có luật Highlight nào. Bấm \"+ Thêm\" hoặc nhấn giữ bất kỳ thông báo nào để dạy AI tạo Bộ Luật Cá Nhân.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    if (personalRules.isNotEmpty()) {
                        Text(
                            text = "Bộ Luật Cá Nhân (AI tự gom theo mức ưu tiên)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        personalRules.forEach { rule ->
                            HighlightRuleSummaryItem(
                                rule = rule,
                                appNameLookup = appNameLookup,
                                parseRuleItems = parseRuleItems,
                                onEditRule = onEditRule,
                                onToggleRule = onToggleRule
                            )
                        }
                    }

                    if (customRules.isNotEmpty()) {
                        if (personalRules.isNotEmpty()) {
                            HorizontalDivider()
                            Text(
                                text = "Luật nhóm tùy chỉnh",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        customRules.forEach { rule ->
                            HighlightRuleSummaryItem(
                                rule = rule,
                                appNameLookup = appNameLookup,
                                parseRuleItems = parseRuleItems,
                                onEditRule = onEditRule,
                                onToggleRule = onToggleRule
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onReEvaluateAll,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Quét lại toàn bộ thông báo ngay")
                }
            }
        }

        // Trí nhớ đánh giá đã dạy AI
        UserFeedbackMemoryCard(
            feedbacks = uiState.userFeedbacks,
            onDelete = onDeleteUserFeedback,
            onClearAll = onClearUserFeedbacks
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HighlightRuleSummaryItem(
    rule: HighlightRuleEntity,
    appNameLookup: Map<String, String>,
    parseRuleItems: (String) -> List<String>,
    onEditRule: (HighlightRuleEntity) -> Unit,
    onToggleRule: (HighlightRuleEntity, Boolean) -> Unit
) {
    val ruleColor = parseColorHex(rule.colorHex)
    val targetPackages = parseRuleItems(rule.targetPackagesJson)
    val vips = parseRuleItems(rule.vipSendersJson)
    val keywords = parseRuleItems(rule.keywordsJson)

    val appsLabel = if (targetPackages.isEmpty()) {
        "Mọi ứng dụng"
    } else {
        targetPackages.joinToString(", ") { pkg ->
            appNameLookup[pkg] ?: pkg.substringAfterLast('.')
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (rule.isEnabled) 1f else 0.6f)
            .clickable { onEditRule(rule) }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(ruleColor)
                    )
                    Column {
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val priorityInfo = HighlightPriority.fromLevel(rule.priority)
                        Text(
                            text = "Ưu tiên: ${priorityInfo.shortLabel} · $appsLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onEditRule(rule) }) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Sửa luật",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Switch(
                        checked = rule.isEnabled,
                        onCheckedChange = { enabled -> onToggleRule(rule, enabled) }
                    )
                }
            }

            if (vips.isNotEmpty()) {
                Text(
                    text = "VIP: ${vips.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (keywords.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    keywords.forEach { kw ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ruleColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = kw,
                                style = MaterialTheme.typography.labelSmall,
                                color = ruleColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserFeedbackMemoryCard(
    feedbacks: List<UserFeedbackEntity>,
    onDelete: (Long) -> Unit,
    onClearAll: () -> Unit
) {
    val ext = LocalExtendedColors.current

    NotiSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        showAccentBarIfNormal = false
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        text = "Đánh giá đã dạy AI (${feedbacks.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (feedbacks.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("Xóa hết")
                    }
                }
            }

            if (feedbacks.isEmpty()) {
                Text(
                    text = "Chưa có đánh giá cá nhân nào. Nhấn giữ bất kỳ mẫu tin nào trong Tab Tóm tắt hoặc Tab Thông báo để dạy AI ưu tiên theo gu của bạn.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                feedbacks.take(15).forEachIndexed { idx, fb ->
                    if (idx > 0) {
                        HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.45f))
                    }
                    val badgeColor = if (fb.ratedLevel <= HighlightPriority.IGNORE_LEVEL) {
                        Color(0xFF64748B)
                    } else {
                        parseColorHex(HighlightPriority.fromLevel(fb.ratedLevel).badgeColorHex)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(badgeColor.copy(alpha = if (ext.isDark) 0.24f else 0.14f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = HighlightPriority.feedbackShortLabel(fb.ratedLevel),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor
                                    )
                                }
                                Text(
                                    text = listOf(fb.appName, fb.senderOrTitle)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (fb.sampleContent.isNotBlank()) {
                                Text(
                                    text = fb.sampleContent,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.bodyTextColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (fb.userComment.isNotBlank()) {
                                Text(
                                    text = "Ghi chú: ${fb.userComment}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDelete(fb.id) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Xóa đánh giá",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyDetailContent(
    maskOtpEnabled: Boolean,
    excludedCount: Int,
    onToggleMaskOtp: (Boolean) -> Unit,
    onOpenExcludedApps: () -> Unit
) {
    NotiSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        showAccentBarIfNormal = false
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tự động che mã OTP (4–8 chữ số)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Thay mã OTP thành [OTP_HIDDEN] trước khi gửi sang Cloud AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = maskOtpEnabled,
                    onCheckedChange = onToggleMaskOtp
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenExcludedApps)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Danh sách ứng dụng bỏ qua",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Đang bỏ qua $excludedCount ứng dụng không cần đọc thông báo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onOpenExcludedApps) {
                    Text("Chọn")
                }
            }
        }
    }
}

@Composable
private fun DemoToolsDetailContent(
    demoCount: Int,
    onSeedDemo: () -> Unit,
    onClearDemo: () -> Unit
) {
    val ext = LocalExtendedColors.current
    NotiSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        containerColorOverride = MaterialTheme.colorScheme.primaryContainer
            .copy(alpha = if (ext.isDark) 0.45f else 0.4f)
            .compositeOver(ext.cardBackground),
        showAccentBarIfNormal = false
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Tạo 10 thông báo mẫu tiếng Việt (Zalo công việc, Telegram, Messenger, Gmail, Ngân hàng có OTP, Shopee...) rải đều trong ngày hôm nay để test nhanh mọi luồng Highlight, Tóm tắt và Hỏi AI.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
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

            OutlinedButton(
                onClick = onClearDemo,
                modifier = Modifier.fillMaxWidth(),
                enabled = demoCount > 0
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (demoCount > 0) {
                        "Xóa dữ liệu mẫu ($demoCount mục)"
                    } else {
                        "Xóa dữ liệu mẫu (đang trống)"
                    }
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (granted) Color(0xFF10B981) else Color(0xFFEF4444),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(onClick = onAction) {
            Text(if (granted) "Xem" else actionLabel)
        }
    }
}

@Composable
private fun ScheduleDetailContent(
    scheduleConfig: ScheduleConfig,
    aiReady: Boolean,
    postNotificationsGranted: Boolean,
    onUpdateSchedule: (ScheduleConfig) -> Unit,
    onTriggerNow: () -> Unit,
    onOpenAiConfig: () -> Unit,
    onRequestPostNotifications: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current

    fun openTimePicker(initialHour: Int, initialMinute: Int, onPicked: (Int, Int) -> Unit) {
        TimePickerDialog(
            context,
            { _, pickedHour, pickedMinute -> onPicked(pickedHour, pickedMinute) },
            initialHour,
            initialMinute,
            true
        ).show()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!aiReady || !postNotificationsGranted) {
            NotiSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                containerColorOverride = ext.warningContainer,
                borderColorOverride = ext.warningColor.copy(alpha = 0.55f),
                showAccentBarIfNormal = false
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!aiReady) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Chưa cấu hình API Key AI để tóm tắt tự động.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onOpenAiConfig) {
                                Text("Cấu hình AI")
                            }
                        }
                    }
                    if (!postNotificationsGranted) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Chưa bật quyền gửi thông báo (Android 13+) để báo khi bản tin xong.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRequestPostNotifications) {
                                Text("Cấp quyền")
                            }
                        }
                    }
                }
            }
        }

        NotiSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            showAccentBarIfNormal = false
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bật tự động tóm tắt (WorkManager)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tự tổng hợp bản tin nền và đẩy 1 thông báo gọn khi hoàn tất.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = scheduleConfig.isEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSchedule(scheduleConfig.copy(isEnabled = enabled))
                        }
                    )
                }

                HorizontalDivider()

                val sortedSlots = scheduleConfig.slots.sortedBy { it.minuteOfDay() }
                sortedSlots.forEachIndexed { index, slot ->
                    if (index > 0) {
                        HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.5f))
                    }
                    ScheduleSlotRow(
                        label = "Mốc ${index + 1} (${slot.periodLabel()})",
                        timeText = slot.formattedTime(),
                        enabled = scheduleConfig.isEnabled && slot.enabled,
                        masterEnabled = scheduleConfig.isEnabled,
                        canDelete = sortedSlots.size > 1,
                        onToggle = { checked ->
                            onUpdateSchedule(scheduleConfig.toggleSlot(slot.id, checked))
                        },
                        onPickTime = {
                            openTimePicker(slot.hour, slot.minute) { h, m ->
                                onUpdateSchedule(scheduleConfig.updateSlotTime(slot.id, h, m))
                            }
                        },
                        onDelete = {
                            onUpdateSchedule(scheduleConfig.removeSlot(slot.id))
                        }
                    )
                }

                // Nút thêm mốc giờ mới tùy chọn (tối đa 8 mốc/ngày)
                val suggestedDefaults = listOf(8 to 30, 15 to 0, 21 to 0, 10 to 0, 17 to 0, 22 to 0)
                val nextDefault = suggestedDefaults.firstOrNull { (h, m) ->
                    sortedSlots.none { it.hour == h && it.minute == m }
                } ?: (20 to 0)

                FilledTonalButton(
                    onClick = {
                        openTimePicker(nextDefault.first, nextDefault.second) { h, m ->
                            onUpdateSchedule(
                                scheduleConfig.copy(isEnabled = true).addSlot(h, m)
                            )
                        }
                    },
                    enabled = scheduleConfig.canAddMoreSlots(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (scheduleConfig.canAddMoreSlots()) {
                            "Thêm mốc giờ khác (${sortedSlots.size}/${ScheduleConfig.MAX_SLOTS})"
                        } else {
                            "Đã đạt tối đa ${ScheduleConfig.MAX_SLOTS} mốc giờ/ngày"
                        }
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chỉ tóm tắt khi có thông báo mới",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Tiết kiệm chi phí API nếu chưa có tin mới từ lần tóm tắt trước.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = scheduleConfig.onlyIfNewNotifications,
                        onCheckedChange = { onlyNew ->
                            onUpdateSchedule(scheduleConfig.copy(onlyIfNewNotifications = onlyNew))
                        }
                    )
                }
            }
        }

        NotiSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            containerColorOverride = MaterialTheme.colorScheme.primaryContainer
                .copy(alpha = if (ext.isDark) 0.45f else 0.4f)
                .compositeOver(ext.cardBackground),
            showAccentBarIfNormal = false
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Kiểm thử lịch chạy nền ngay",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Kích hoạt WorkManager chạy tóm tắt ngay lập tức và đẩy thông báo bản tin hoàn tất mà không cần chờ tới giờ hẹn.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onTriggerNow,
                    enabled = aiReady,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chạy thử lịch tóm tắt ngay")
                }
            }
        }
    }
}

@Composable
private fun ScheduleSlotRow(
    label: String,
    timeText: String,
    enabled: Boolean,
    masterEnabled: Boolean,
    canDelete: Boolean,
    onToggle: (Boolean) -> Unit,
    onPickTime: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (masterEnabled) 1f else 0.5f),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Chạm giờ để đổi",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilledTonalButton(
                onClick = onPickTime,
                enabled = masterEnabled
            ) {
                Text(timeText, fontWeight = FontWeight.Bold)
            }
            Switch(
                checked = enabled,
                enabled = masterEnabled,
                onCheckedChange = onToggle
            )
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa mốc giờ",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AppUpdateSettingsContent(
    uiState: MainUiState,
    onCheckForUpdate: () -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onOpenUpdateDialog: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val update = uiState.availableUpdate
    val repoUrl = "https://github.com/${BuildConfig.GITHUB_REPO_OWNER}/${BuildConfig.GITHUB_REPO_NAME}/releases"

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NotiSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            showAccentBarIfNormal = false
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NotiDigest AI v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Build ${BuildConfig.VERSION_CODE} · Nguồn: GitHub Releases",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (update != null) Color(0xFFEF4444).copy(alpha = 0.16f) else ext.successContainer
                    ) {
                        Text(
                            text = if (update != null) "Có v${update.versionName}" else "Ổn định",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (update != null) Color(0xFFEF4444) else ext.successColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                HorizontalDivider(color = ext.cardBorder.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tự động kiểm tra bản mới mỗi ngày",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Báo ngay khi có bản APK mới trên GitHub và cho phép tải cập nhật 1 chạm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = uiState.autoCheckUpdateEnabled,
                        onCheckedChange = onToggleAutoCheck
                    )
                }

                Button(
                    onClick = onCheckForUpdate,
                    enabled = !uiState.isCheckingUpdate,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (uiState.isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Đang kiểm tra GitHub Releases...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kiểm tra cập nhật ngay")
                    }
                }

                uiState.updateCheckMessage?.let { msg ->
                    val isError = msg.contains("Không thể", ignoreCase = true) ||
                        msg.contains("lỗi", ignoreCase = true) ||
                        msg.contains("giới hạn", ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isError) MaterialTheme.colorScheme.errorContainer else ext.successContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else ext.successColor,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mở trang GitHub Releases")
                }
            }
        }

        if (update != null) {
            NotiSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                highlightColor = MaterialTheme.colorScheme.primary
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "🚀 Phiên bản mới v${update.versionName} sẵn sàng",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (update.releaseNotes.isNotBlank()) {
                        Text(
                            text = update.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.bodyTextColor
                        )
                    }
                    Button(
                        onClick = onOpenUpdateDialog,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tải & Cập nhật ngay (${update.formattedSize()})")
                    }
                }
            }
        }
    }
}
