package com.notidigest.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.notidigest.ai.data.ai.ChatScope
import com.notidigest.ai.data.ai.PromptBuilder
import com.notidigest.ai.data.ai.ProposedRuleAction
import com.notidigest.ai.data.db.ChatMessageEntity
import com.notidigest.ai.data.db.HighlightRuleEntity
import com.notidigest.ai.domain.HighlightPriority
import com.notidigest.ai.service.NotificationParser
import com.notidigest.ai.ui.theme.LocalExtendedColors
import com.notidigest.ai.ui.theme.NotiSurfaceCard
import com.notidigest.ai.ui.theme.parseColorHex
import com.notidigest.ai.ui.viewmodel.MainUiState

private val CHAT_QUICK_PROMPTS = listOf(
    "Hôm nay có việc gấp hoặc deadline nào không?",
    "Ai đang chờ tôi trả lời?",
    "Từ giờ tin từ Mẹ trên Zalo luôn đánh dấu Gia đình màu xanh lá",
    "Đừng đọc thông báo của Shopee nữa"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    uiState: MainUiState,
    onSelectScope: (ChatScope) -> Unit,
    onSendMessage: (String) -> Unit,
    onApplyProposal: (Long, ProposedRuleAction) -> Unit,
    onUndoProposal: (Long, ProposedRuleAction) -> Unit,
    onClearHistory: () -> Unit,
    onOpenSettingsTab: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val appNameLookup = remember(uiState.installedApps) {
        uiState.installedApps.associate { it.packageName to it.appName }
    }

    LaunchedEffect(uiState.chatMessages.size, uiState.isSendingChat) {
        if (uiState.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.chatMessages.size - 1)
        }
    }

    fun submitInput() {
        val trimmed = inputText.trim()
        if (trimmed.isNotEmpty() && !uiState.isSendingChat) {
            onSendMessage(trimmed)
            inputText = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Header + nút xóa lịch sử
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hỏi đáp AI",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (uiState.aiConfig.isReady()) {
                        "${uiState.aiConfig.displayLabel()} · Ngày ${uiState.selectedDateKey}"
                    } else {
                        "Chưa cấu hình AI · Mở Cài đặt để nhập API Key"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (uiState.chatMessages.isNotEmpty()) {
                IconButton(onClick = onClearHistory) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa lịch sử chat"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Chọn phạm vi ngữ cảnh
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChatScope.entries.forEach { scope ->
                FilterChip(
                    selected = uiState.chatScope == scope,
                    onClick = { onSelectScope(scope) },
                    label = { Text(scope.label) }
                )
            }
        }

        if (!uiState.aiConfig.isReady()) {
            Spacer(modifier = Modifier.height(8.dp))
            NotiSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                showAccentBarIfNormal = false
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cần cấu hình AI để bắt đầu trò chuyện.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = onOpenSettingsTab) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cài đặt")
                    }
                }
            }
        }

        uiState.chatError?.let { errorMsg ->
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Danh sách tin nhắn hoặc gợi ý nhanh
        if (uiState.chatMessages.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Hỏi bất kỳ điều gì về thông báo của bạn",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Bạn cũng có thể ra lệnh bằng tiếng Việt tự nhiên để AI đề xuất tạo luật Highlight 1 chạm hoặc chặn thông báo rác.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CHAT_QUICK_PROMPTS.forEach { suggestion ->
                        SuggestionChip(
                            onClick = {
                                if (uiState.aiConfig.isReady()) {
                                    onSendMessage(suggestion)
                                } else {
                                    inputText = suggestion
                                }
                            },
                            label = { Text(suggestion, style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = uiState.chatMessages,
                    key = { it.id }
                ) { msg ->
                    ChatMessageItem(
                        message = msg,
                        appNameLookup = appNameLookup,
                        existingRules = uiState.highlightRules,
                        onApplyProposal = onApplyProposal,
                        onUndoProposal = onUndoProposal
                    )
                }

                if (uiState.isSendingChat) {
                    item(key = "typing_indicator") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "AI đang đọc thông báo và trả lời...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Thanh nhập tin nhắn
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("Hỏi AI hoặc tạo luật Highlight...") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submitInput() })
            )
            IconButton(
                onClick = ::submitInput,
                enabled = inputText.isNotBlank() && !uiState.isSendingChat
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Gửi",
                    tint = if (inputText.isNotBlank() && !uiState.isSendingChat) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                )
            }
        }
    }
}

@Composable
private fun ChatMessageItem(
    message: ChatMessageEntity,
    appNameLookup: Map<String, String>,
    existingRules: List<HighlightRuleEntity>,
    onApplyProposal: (Long, ProposedRuleAction) -> Unit,
    onUndoProposal: (Long, ProposedRuleAction) -> Unit
) {
    val isUser = message.role == "user"
    val proposal = remember(message.proposedRuleJson) {
        PromptBuilder.parseProposedRule(message.proposedRuleJson)
    }

    val ext = LocalExtendedColors.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                ext.cardBackground
            },
            border = if (isUser) {
                null
            } else {
                BorderStroke(ext.cardBorderWidth, ext.cardBorder)
            },
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = message.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Text(
                    text = NotificationParser.formatTimeShort(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!isUser && proposal != null) {
            RuleProposalCard(
                messageId = message.id,
                proposal = proposal,
                isApplied = message.isRuleApplied,
                appNameLookup = appNameLookup,
                existingRules = existingRules,
                onApply = { onApplyProposal(message.id, proposal) },
                onUndo = { onUndoProposal(message.id, proposal) }
            )
        }
    }
}

@Composable
private fun RuleProposalCard(
    messageId: Long,
    proposal: ProposedRuleAction,
    isApplied: Boolean,
    appNameLookup: Map<String, String>,
    existingRules: List<HighlightRuleEntity>,
    onApply: () -> Unit,
    onUndo: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val isExclude = proposal.actionType.equals(ProposedRuleAction.ACTION_EXCLUDE_APP, ignoreCase = true)
    val priority = HighlightPriority.fromLevel(proposal.priority)
    val resolvedName = proposal.name.trim().ifEmpty { priority.personalRuleName() }
    val isPersonalBucket = !isExclude && HighlightPriority.isPersonalRuleName(resolvedName)
    val willMergeExisting = !isExclude && existingRules.any { it.name.equals(resolvedName, ignoreCase = true) }
    val accentColor = when {
        isExclude -> Color(0xFF64748B)
        isPersonalBucket -> parseColorHex(priority.badgeColorHex)
        else -> parseColorHex(proposal.colorHex)
    }
    val appNames = proposal.targetPackages.map { pkg ->
        appNameLookup[pkg] ?: NotificationParser.resolveKnownAppName(pkg) ?: pkg.substringAfterLast('.')
    }

    NotiSurfaceCard(
        modifier = Modifier.fillMaxWidth(0.95f),
        highlightColor = accentColor
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = if (isExclude) {
                        "Đề xuất bỏ qua ứng dụng"
                    } else {
                        resolvedName
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (!isExclude) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accentColor.copy(alpha = if (ext.isDark) 0.24f else 0.14f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = priority.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
            }

            if (!isExclude && (willMergeExisting || isPersonalBucket)) {
                Text(
                    text = if (willMergeExisting) {
                        "Tự gộp thêm vào luật \"$resolvedName\" đã có"
                    } else {
                        "Lưu vào Bộ Luật Cá Nhân theo mức ưu tiên"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (proposal.summaryText.isNotBlank()) {
                Text(
                    text = proposal.summaryText,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (appNames.isNotEmpty()) {
                Text(
                    text = "Ứng dụng: ${appNames.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isExclude && proposal.vipSenders.isNotEmpty()) {
                Text(
                    text = "Người gửi VIP: ${proposal.vipSenders.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isExclude && proposal.keywords.isNotEmpty()) {
                Text(
                    text = "Từ khóa: ${proposal.keywords.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isApplied) {
                    Button(
                        onClick = onApply,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isExclude) "Áp dụng bỏ qua" else "Áp dụng luật")
                    }
                } else {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ext.successColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Đã áp dụng (#$messageId)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ext.successColor
                        )
                    }
                    OutlinedButton(onClick = onUndo) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hoàn tác")
                    }
                }
            }
        }
    }
}
