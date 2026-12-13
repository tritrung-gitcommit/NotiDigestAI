package com.notidigest.ai.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

/**
 * Thẻ nền tảng thống nhất toàn ứng dụng — tự động áp dụng:
 * - Tầng màu thẻ tách biệt rõ khỏi màu nền theo 6 bộ chủ đề UI/UX.
 * - 4 kiểu thẻ (Viền sắc nét / Nổi khối 3D / Thanh nhấn trái / Tonal tối giản).
 * - Độ tương phản (Tiêu chuẩn / Tương phản cao) & bo góc theo mật độ.
 * - Hiệu ứng nổi bật riêng cho thông báo Highlight (viền màu + nền pha sáng + vạch dọc trái).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotiSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    highlightColor: Color? = null,
    accentBarColor: Color? = null,
    containerColorOverride: Color? = null,
    borderColorOverride: Color? = null,
    showAccentBarIfNormal: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val config = LocalUiThemeConfig.current
    val ext = LocalExtendedColors.current

    val baseBackground = when {
        containerColorOverride != null -> containerColorOverride
        config.cardStyle == CardStyle.ELEVATED -> ext.cardElevatedBackground
        else -> ext.cardBackground
    }

    val resolvedContainerColor = if (highlightColor != null) {
        highlightColor.copy(alpha = ext.highlightBackgroundAlpha).compositeOver(baseBackground)
    } else {
        baseBackground
    }

    val resolvedBorder: BorderStroke? = when {
        highlightColor != null -> BorderStroke(
            width = if (config.contrastLevel == ContrastLevel.HIGH) 1.75.dp else 1.25.dp,
            color = highlightColor.copy(alpha = if (ext.isDark) 0.72f else 0.58f)
        )
        borderColorOverride != null -> BorderStroke(
            width = ext.cardBorderWidth,
            color = borderColorOverride
        )
        config.cardStyle == CardStyle.OUTLINED -> BorderStroke(
            width = ext.cardBorderWidth,
            color = ext.cardBorder
        )
        config.cardStyle == CardStyle.ACCENT_BAR -> BorderStroke(
            width = ext.cardBorderWidth,
            color = ext.cardBorder.copy(alpha = 0.82f)
        )
        config.cardStyle == CardStyle.ELEVATED -> BorderStroke(
            width = if (config.contrastLevel == ContrastLevel.HIGH) 1.dp else 0.6.dp,
            color = ext.cardBorder.copy(alpha = if (ext.isDark) 0.75f else 0.65f)
        )
        config.cardStyle == CardStyle.TONAL -> if (config.contrastLevel == ContrastLevel.HIGH) {
            BorderStroke(width = 1.dp, color = ext.cardBorder)
        } else {
            null
        }
        else -> null
    }

    val resolvedElevation = when (config.cardStyle) {
        CardStyle.ELEVATED -> if (ext.isDark) 4.dp else 3.dp
        CardStyle.OUTLINED -> if (ext.isDark) 0.dp else 1.dp
        CardStyle.ACCENT_BAR -> if (ext.isDark) 1.dp else 1.5.dp
        CardStyle.TONAL -> 0.dp
    }

    val leftBarColor: Color? = when {
        highlightColor != null -> highlightColor
        showAccentBarIfNormal && config.cardStyle == CardStyle.ACCENT_BAR ->
            accentBarColor ?: MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        else -> null
    }
    val leftBarWidth = if (highlightColor != null) 5.dp else 3.5.dp

    val shape = RoundedCornerShape(ext.cardCornerRadius)
    val cardColors = CardDefaults.cardColors(containerColor = resolvedContainerColor)
    val cardElevation = CardDefaults.cardElevation(defaultElevation = resolvedElevation)

    val innerBody: @Composable ColumnScope.() -> Unit = {
        if (leftBarColor != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Box(
                    modifier = Modifier
                        .width(leftBarWidth)
                        .fillMaxHeight()
                        .background(leftBarColor)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    content = content
                )
            }
        } else {
            content()
        }
    }

    val haptic = LocalHapticFeedback.current

    if (onLongClick != null) {
        Card(
            modifier = modifier
                .clip(shape)
                .combinedClickable(
                    onClick = { onClick?.invoke() },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                ),
            shape = shape,
            colors = cardColors,
            border = resolvedBorder,
            elevation = cardElevation,
            content = innerBody
        )
    } else if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = cardColors,
            border = resolvedBorder,
            elevation = cardElevation,
            content = innerBody
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = cardColors,
            border = resolvedBorder,
            elevation = cardElevation,
            content = innerBody
        )
    }
}
