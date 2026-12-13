package com.notidigest.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notidigest.ai.domain.HighlightPriority
import com.notidigest.ai.ui.theme.LocalExtendedColors
import com.notidigest.ai.ui.theme.NotiSurfaceCard
import com.notidigest.ai.ui.theme.parseColorHex

data class FeedbackTargetSample(
    val packageName: String,
    val appName: String,
    val senderOrTitle: String,
    val content: String,
    val sourceTab: String, // "feed" | "digest"
    val sourceLabel: String, // "Thông báo" | "Tóm tắt AI" | "Highlight Offline"
    val currentPriorityLevel: Int = 0
)

private data class FeedbackLevelOption(
    val level: Int,
    val title: String,
    val subtitle: String,
    val colorHex: String
)

private val FEEDBACK_LEVEL_OPTIONS = listOf(
    FeedbackLevelOption(
        level = HighlightPriority.VERY_HIGH.level,
        title = "Rất cao",
        subtitle = "Khẩn cấp · Xử lý ngay",
        colorHex = HighlightPriority.VERY_HIGH.badgeColorHex
    ),
    FeedbackLevelOption(
        level = HighlightPriority.HIGH.level,
        title = "Cao",
        subtitle = "Quan trọng · Ưu tiên sớm",
        colorHex = HighlightPriority.HIGH.badgeColorHex
    ),
    FeedbackLevelOption(
        level = HighlightPriority.MEDIUM.level,
        title = "Trung bình",
        subtitle = "Đáng chú ý trong ngày",
        colorHex = HighlightPriority.MEDIUM.badgeColorHex
    ),
    FeedbackLevelOption(
        level = HighlightPriority.LOW.level,
        title = "Thấp",
        subtitle = "Theo dõi khi rảnh",
        colorHex = HighlightPriority.LOW.badgeColorHex
    ),
    FeedbackLevelOption(
        level = HighlightPriority.VERY_LOW.level,
        title = "Rất thấp",
        subtitle = "Phân loại tham khảo",
        colorHex = HighlightPriority.VERY_LOW.badgeColorHex
    ),
    FeedbackLevelOption(
        level = HighlightPriority.IGNORE_LEVEL,
        title = "Không quan trọng",
        subtitle = "Hạ ưu tiên / Bỏ qua",
        colorHex = "#475569"
    )
)

private val QUICK_FEEDBACK_COMMENTS = listOf(
    "Luôn ưu tiên người gửi / nhóm này",
    "Tạo luật theo từ khóa chính trong tin",
    "Chỉ áp dụng trên ứng dụng này",
    "Bỏ qua loại tin nhiễu / khuyến mãi này"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FeedbackTrainingSheet(
    sample: FeedbackTargetSample,
    aiReady: Boolean,
    onDismiss: () -> Unit,
    onSubmitToAiChat: (ratedLevel: Int, comment: String) -> Unit,
    onSaveFeedbackOnly: (ratedLevel: Int, comment: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialLevel = if (sample.currentPriorityLevel in HighlightPriority.MIN_LEVEL..HighlightPriority.MAX_LEVEL) {
        sample.currentPriorityLevel
    } else {
        HighlightPriority.HIGH.level
    }

    var selectedLevel by remember(sample) { mutableIntStateOf(initialLevel) }
    var comment by remember(sample) { mutableStateOf("") }
    val ext = LocalExtendedColors.current

    val targetHintText = if (selectedLevel <= HighlightPriority.IGNORE_LEVEL) {
        "AI sẽ ghi nhớ để hạ ưu tiên / không đưa mẫu tin kiểu này vào mục Nổi bật."
    } else {
        val targetBucket = HighlightPriority.fromLevel(selectedLevel).personalRuleName()
        "Mặc định tự gom vào luật: \"$targetBucket\" (trừ khi bạn ghi tên nhóm riêng trong comment)."
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Đánh giá & Dạy AI học",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Chọn mức quan trọng và ghi chú để AI học & lưu luật cá nhân",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Mẫu tin đã chọn
            NotiSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                showAccentBarIfNormal = false
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = listOf(sample.appName, sample.senderOrTitle)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                                .ifBlank { "Mẫu tin đã chọn" },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = sample.sourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (sample.content.isNotBlank()) {
                        Text(
                            text = sample.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.bodyTextColor,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Chọn mức độ quan trọng (6 mức)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Mức độ quan trọng",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                FEEDBACK_LEVEL_OPTIONS.chunked(2).forEach { rowOptions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowOptions.forEach { option ->
                            val isSelected = selectedLevel == option.level
                            val accent = parseColorHex(option.colorHex)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    accent.copy(alpha = if (ext.isDark) 0.24f else 0.14f)
                                } else {
                                    ext.cardBackground
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.75.dp else 1.dp,
                                    color = if (isSelected) accent else ext.cardBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedLevel = option.level }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = option.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = option.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = targetHintText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Ô nhập comment cá nhân + chip gợi ý nhanh
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ghi chú / Yêu cầu cho AI (tùy chọn)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    placeholder = {
                        Text(
                            text = "VD: Tin từ nhóm này báo lỗi kỹ thuật luôn đánh dấu Rất cao...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    QUICK_FEEDBACK_COMMENTS.forEach { quick ->
                        SuggestionChip(
                            onClick = {
                                comment = if (comment.isBlank()) {
                                    quick
                                } else if (comment.contains(quick, ignoreCase = true)) {
                                    comment
                                } else {
                                    "${comment.trim()}. $quick"
                                }
                            },
                            label = {
                                Text(
                                    text = quick,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }

            // Nút hành động
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onSubmitToAiChat(selectedLevel, comment.trim()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (aiReady) {
                            "Đẩy vào Hỏi AI & Tạo luật"
                        } else {
                            "Lưu đánh giá & Mở Hỏi AI"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = { onSaveFeedbackOnly(selectedLevel, comment.trim()) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Chỉ lưu để AI học (không mở Chat)")
                }
            }
        }
    }
}
