package com.notidigest.ai.ui.screens

import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notidigest.ai.data.apps.InstalledAppInfo
import com.notidigest.ai.data.db.HighlightRuleEntity
import com.notidigest.ai.domain.HighlightEngine
import com.notidigest.ai.domain.HighlightPriority
import com.notidigest.ai.ui.theme.LocalExtendedColors
import com.notidigest.ai.ui.theme.NotiSurfaceCard
import com.notidigest.ai.ui.theme.parseColorHex
import java.util.Locale

private data class NamedColorOption(val hex: String, val label: String)

private val RULE_COLOR_OPTIONS = listOf(
    NamedColorOption("#EF4444", "Đỏ"),
    NamedColorOption("#F43F5E", "Đỏ hồng"),
    NamedColorOption("#F97316", "Cam đậm"),
    NamedColorOption("#F59E0B", "Hổ phách"),
    NamedColorOption("#EAB308", "Vàng"),
    NamedColorOption("#84CC16", "Xanh chanh"),
    NamedColorOption("#10B981", "Xanh lá"),
    NamedColorOption("#14B8A6", "Ngọc lam"),
    NamedColorOption("#06B6D4", "Xanh lơ"),
    NamedColorOption("#0EA5E9", "Xanh dương"),
    NamedColorOption("#3B82F6", "Xanh lam"),
    NamedColorOption("#6366F1", "Chàm"),
    NamedColorOption("#8B5CF6", "Tím"),
    NamedColorOption("#EC4899", "Hồng")
)

private val QUICK_NAME_SUGGESTIONS = listOf(
    "Khách hàng VIP",
    "Tài chính",
    "Gia đình",
    "Dự án"
)

private enum class RuleEditorSubPage(val title: String) {
    MAIN("Chỉnh sửa luật"),
    COLOR("Màu thẻ nổi bật"),
    PRIORITY("Mức độ ưu tiên"),
    APPS("Ứng dụng áp dụng"),
    VIPS("Người gửi / Nhóm VIP"),
    KEYWORDS("Từ khóa kích hoạt")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RuleEditorScreen(
    editingRule: HighlightRuleEntity?,
    installedApps: List<InstalledAppInfo>,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    parseRuleItems: (String) -> List<String>,
    onBack: () -> Unit,
    onSave: (
        existingId: Long,
        name: String,
        colorHex: String,
        priority: Int,
        targetPackages: List<String>,
        vipSenders: List<String>,
        keywords: List<String>,
        isEnabled: Boolean
    ) -> Unit,
    onDelete: ((HighlightRuleEntity) -> Unit)?
) {
    val viLocale = remember { Locale.forLanguageTag("vi-VN") }

    var subPage by remember { mutableStateOf(RuleEditorSubPage.MAIN) }
    var name by remember(editingRule) { mutableStateOf(editingRule?.name.orEmpty()) }
    var colorHex by remember(editingRule) { mutableStateOf(editingRule?.colorHex ?: RULE_COLOR_OPTIONS.first().hex) }
    var priority by remember(editingRule) {
        mutableIntStateOf(editingRule?.priority ?: HighlightPriority.VERY_HIGH.level)
    }
    var selectedPackages by remember(editingRule) {
        mutableStateOf(
            if (editingRule != null) parseRuleItems(editingRule.targetPackagesJson).toSet()
            else emptySet()
        )
    }
    var vipSenders by remember(editingRule) {
        mutableStateOf(
            if (editingRule != null) parseRuleItems(editingRule.vipSendersJson)
            else emptyList()
        )
    }
    var keywords by remember(editingRule) {
        mutableStateOf(
            if (editingRule != null) parseRuleItems(editingRule.keywordsJson)
            else emptyList()
        )
    }

    var vipInput by remember { mutableStateOf("") }
    var keywordInput by remember { mutableStateOf("") }
    var appSearchQuery by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun appendTokens(existing: List<String>, rawInput: String): List<String> {
        val incoming = HighlightEngine.parseUserTokens(rawInput)
        if (incoming.isEmpty()) return existing
        val seen = existing.map { it.lowercase(viLocale) }.toMutableSet()
        val updated = existing.toMutableList()
        for (token in incoming) {
            if (seen.add(token.lowercase(viLocale))) {
                updated.add(token)
            }
        }
        return updated
    }

    fun navigateBackFromSubPage() {
        when (subPage) {
            RuleEditorSubPage.VIPS -> {
                vipSenders = appendTokens(vipSenders, vipInput)
                vipInput = ""
                subPage = RuleEditorSubPage.MAIN
            }
            RuleEditorSubPage.KEYWORDS -> {
                keywords = appendTokens(keywords, keywordInput)
                keywordInput = ""
                subPage = RuleEditorSubPage.MAIN
            }
            RuleEditorSubPage.MAIN -> onBack()
            else -> subPage = RuleEditorSubPage.MAIN
        }
    }

    BackHandler {
        navigateBackFromSubPage()
    }

    val appNameLookup = remember(installedApps) {
        installedApps.associate { it.packageName to it.appName }
    }

    val currentColorLabel = remember(colorHex) {
        RULE_COLOR_OPTIONS.firstOrNull { it.hex.equals(colorHex, ignoreCase = true) }?.label ?: "Tự chọn"
    }
    val currentPriority = remember(priority) { HighlightPriority.fromLevel(priority) }

    val accentColor = parseColorHex(colorHex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Thanh tiêu đề cố định
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = ::navigateBackFromSubPage) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Quay lại"
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (subPage == RuleEditorSubPage.MAIN) {
                        if (editingRule == null) "Tạo luật Highlight mới" else "Chỉnh sửa luật Highlight"
                    } else {
                        subPage.title
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (subPage == RuleEditorSubPage.MAIN && editingRule != null && onDelete != null) {
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa luật",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (subPage) {
            RuleEditorSubPage.MAIN -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Ô nhập Tên nhóm luật
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            validationError = null
                        },
                        label = { Text("Tên nhóm luật") },
                        placeholder = { Text("VD: Công việc, Khách hàng VIP, Gia đình...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (editingRule == null && name.isBlank()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QUICK_NAME_SUGGESTIONS.forEach { suggestion ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        name = suggestion
                                        validationError = null
                                    },
                                    label = { Text(suggestion) }
                                )
                            }
                        }
                    }

                    // 5 dòng Menu gọn gàng giống Tab Cài đặt
                    RuleEditorMenuRow(
                        icon = Icons.Rounded.Palette,
                        iconTint = accentColor,
                        title = "Màu thẻ nổi bật",
                        subtitle = "$currentColorLabel ($colorHex)",
                        trailingDotColor = accentColor,
                        onClick = { subPage = RuleEditorSubPage.COLOR }
                    )

                    RuleEditorMenuRow(
                        icon = Icons.Rounded.PriorityHigh,
                        iconTint = parseColorHex(currentPriority.badgeColorHex),
                        title = "Mức độ ưu tiên",
                        subtitle = "${currentPriority.label} · Mức ${currentPriority.level}/5",
                        onClick = { subPage = RuleEditorSubPage.PRIORITY }
                    )

                    val appsSubtitle = if (selectedPackages.isEmpty()) {
                        "Đang áp dụng cho mọi ứng dụng"
                    } else {
                        val names = selectedPackages.map { pkg ->
                            appNameLookup[pkg] ?: pkg.substringAfterLast('.')
                        }
                        "Đã chọn ${selectedPackages.size} app: ${names.take(3).joinToString(", ")}" +
                            if (names.size > 3) "..." else ""
                    }
                    RuleEditorMenuRow(
                        icon = Icons.Rounded.Apps,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Ứng dụng áp dụng",
                        subtitle = appsSubtitle,
                        onClick = { subPage = RuleEditorSubPage.APPS }
                    )

                    val vipsSubtitle = if (vipSenders.isEmpty()) {
                        "Chưa thiết lập người gửi VIP"
                    } else {
                        "${vipSenders.size} mục: ${vipSenders.take(3).joinToString(", ")}" +
                            if (vipSenders.size > 3) "..." else ""
                    }
                    RuleEditorMenuRow(
                        icon = Icons.Rounded.Person,
                        iconTint = Color(0xFF10B981),
                        title = "Người gửi / Nhóm VIP",
                        subtitle = vipsSubtitle,
                        onClick = { subPage = RuleEditorSubPage.VIPS }
                    )

                    val keywordsSubtitle = if (keywords.isEmpty()) {
                        "Chưa thiết lập từ khóa kích hoạt"
                    } else {
                        "${keywords.size} từ khóa: ${keywords.take(4).joinToString(", ")}" +
                            if (keywords.size > 4) "..." else ""
                    }
                    RuleEditorMenuRow(
                        icon = Icons.Rounded.Key,
                        iconTint = Color(0xFF6366F1),
                        title = "Từ khóa kích hoạt",
                        subtitle = keywordsSubtitle,
                        onClick = { subPage = RuleEditorSubPage.KEYWORDS }
                    )

                    validationError?.let { errorText ->
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Thanh nút Lưu ghim cố định ở đáy (không bị kéo trôi)
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val finalVips = appendTokens(vipSenders, vipInput)
                        val finalKeywords = appendTokens(keywords, keywordInput)
                        when {
                            name.trim().isEmpty() -> {
                                validationError = "Vui lòng nhập tên nhóm luật."
                            }
                            selectedPackages.isEmpty() && finalVips.isEmpty() && finalKeywords.isEmpty() -> {
                                validationError = "Hãy chọn ít nhất 1 Ứng dụng, 1 Người gửi VIP hoặc 1 Từ khóa."
                            }
                            else -> {
                                onSave(
                                    editingRule?.id ?: 0L,
                                    name.trim(),
                                    colorHex,
                                    priority,
                                    selectedPackages.toList(),
                                    finalVips,
                                    finalKeywords,
                                    editingRule?.isEnabled ?: true
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Lưu & Quét lại thông báo", fontWeight = FontWeight.SemiBold)
                }
            }

            RuleEditorSubPage.COLOR -> {
                CustomColorPickerSubPage(
                    modifier = Modifier.weight(1f),
                    rulePreviewName = name.trim().ifEmpty { "Công việc" },
                    initialHex = colorHex,
                    onConfirmColor = { chosenHex ->
                        colorHex = chosenHex
                        subPage = RuleEditorSubPage.MAIN
                    }
                )
            }

            RuleEditorSubPage.PRIORITY -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Chọn mức độ ưu tiên (5 mức). Khi thông báo khớp nhiều luật cùng lúc, luật có mức cao hơn sẽ được ưu tiên hiển thị.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HighlightPriority.entries.forEach { level ->
                        PriorityOptionCard(
                            priorityLevel = level,
                            selected = currentPriority == level,
                            onClick = {
                                priority = level.level
                                subPage = RuleEditorSubPage.MAIN
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            RuleEditorSubPage.APPS -> {
                val filteredApps = remember(installedApps, appSearchQuery) {
                    val q = appSearchQuery.trim().lowercase(viLocale)
                    if (q.isEmpty()) installedApps
                    else installedApps.filter {
                        it.appName.lowercase(viLocale).contains(q) ||
                            it.packageName.lowercase(Locale.ROOT).contains(q)
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedPackages.isEmpty()) {
                                "Mọi ứng dụng (${installedApps.size} app trên máy)"
                            } else {
                                "Đã chọn ${selectedPackages.size}/${installedApps.size} app trên máy"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (selectedPackages.isNotEmpty()) {
                            TextButton(onClick = { selectedPackages = emptySet() }) {
                                Text("Mọi ứng dụng")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = appSearchQuery,
                        onValueChange = { appSearchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("Tìm ứng dụng đã cài trên điện thoại...") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (appSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { appSearchQuery = "" }) {
                                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Xóa")
                                }
                            }
                        }
                    )

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = filteredApps,
                            key = { it.packageName }
                        ) { app ->
                            val checked = app.packageName in selectedPackages
                            SelectableAppRow(
                                app = app,
                                checked = checked,
                                loadAppIcon = loadAppIcon,
                                onToggle = {
                                    selectedPackages = if (checked) {
                                        selectedPackages - app.packageName
                                    } else {
                                        selectedPackages + app.packageName
                                    }
                                    validationError = null
                                }
                            )
                        }
                    }

                    Button(
                        onClick = { subPage = RuleEditorSubPage.MAIN },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Xong (${if (selectedPackages.isEmpty()) "Mọi app" else "${selectedPackages.size} app"})")
                    }
                }
            }

            RuleEditorSubPage.VIPS -> {
                TokenSubPageContent(
                    modifier = Modifier.weight(1f),
                    description = "Nhập tên người gửi hoặc tên nhóm chat (cách nhau bằng dấu phẩy rồi bấm +). VD: Sếp Minh, Mẹ, Nhóm Dự Án.",
                    placeholder = "VD: Sếp Minh, Chị Lan, Mẹ",
                    inputValue = vipInput,
                    onInputChange = { vipInput = it },
                    tokens = vipSenders,
                    accentColor = accentColor,
                    onAdd = {
                        vipSenders = appendTokens(vipSenders, vipInput)
                        vipInput = ""
                        validationError = null
                    },
                    onRemove = { vipSenders = vipSenders - it },
                    onDone = ::navigateBackFromSubPage
                )
            }

            RuleEditorSubPage.KEYWORDS -> {
                TokenSubPageContent(
                    modifier = Modifier.weight(1f),
                    description = "Nhập từ khóa kích hoạt không phân biệt hoa thường (cách nhau bằng dấu phẩy rồi bấm +). VD: deadline, họp, gấp, báo giá.",
                    placeholder = "VD: deadline, họp, báo giá",
                    inputValue = keywordInput,
                    onInputChange = { keywordInput = it },
                    tokens = keywords,
                    accentColor = accentColor,
                    onAdd = {
                        keywords = appendTokens(keywords, keywordInput)
                        keywordInput = ""
                        validationError = null
                    },
                    onRemove = { keywords = keywords - it },
                    onDone = ::navigateBackFromSubPage
                )
            }
        }
    }

    if (showDeleteConfirm && editingRule != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Xóa luật Highlight?") },
            text = {
                Text("Bạn có chắc muốn xóa luật \"${editingRule.name}\"? Toàn bộ thông báo trong máy sẽ được quét lại ngay sau khi xóa.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(editingRule)
                    }
                ) {
                    Text("Xóa", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun RuleEditorMenuRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    trailingDotColor: Color? = null,
    onClick: () -> Unit
) {
    NotiSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 78.dp),
        onClick = onClick,
        accentBarColor = iconTint
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 78.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (trailingDotColor != null) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(trailingDotColor)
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
private fun PriorityOptionCard(
    priorityLevel: HighlightPriority,
    selected: Boolean,
    onClick: () -> Unit
) {
    val badgeColor = parseColorHex(priorityLevel.badgeColorHex)
    val ext = LocalExtendedColors.current

    NotiSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        highlightColor = if (selected) badgeColor else null,
        accentBarColor = badgeColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = priorityLevel.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = if (ext.isDark) 0.24f else 0.14f)
                    ) {
                        Text(
                            text = "Mức ${priorityLevel.level}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = priorityLevel.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomColorPickerSubPage(
    modifier: Modifier = Modifier,
    rulePreviewName: String,
    initialHex: String,
    onConfirmColor: (String) -> Unit
) {
    val ext = LocalExtendedColors.current
    val initialHsv = remember(initialHex) {
        val hsv = FloatArray(3)
        val parsed = parseColorHex(initialHex)
        AndroidColor.colorToHSV(parsed.toArgb(), hsv)
        hsv
    }

    var hue by remember(initialHex) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(initialHex) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(initialHex) { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember(initialHex) { mutableStateOf(initialHex.uppercase(Locale.ROOT)) }
    var hexError by remember { mutableStateOf<String?>(null) }

    val currentColorInt = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value))
    val currentColor = Color(currentColorInt)
    val currentHex = String.format(Locale.ROOT, "#%06X", 0xFFFFFF and currentColorInt)

    fun syncFromHex(rawHex: String) {
        val normalized = rawHex.trim().uppercase(Locale.ROOT)
        hexInput = normalized
        val candidate = if (normalized.startsWith("#")) normalized else "#$normalized"
        if (Regex("^#[0-9A-F]{6}$").matches(candidate)) {
            val hsv = FloatArray(3)
            AndroidColor.colorToHSV(AndroidColor.parseColor(candidate), hsv)
            hue = hsv[0]
            saturation = hsv[1]
            value = hsv[2]
            hexError = null
        } else if (normalized.isNotEmpty()) {
            hexError = "Nhập đủ 6 ký tự mã màu Hex (VD: #FF5722)"
        }
    }

    fun applyHsv(newHue: Float, newSat: Float, newVal: Float) {
        hue = newHue.coerceIn(0f, 360f)
        saturation = newSat.coerceIn(0f, 1f)
        value = newVal.coerceIn(0f, 1f)
        val argb = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value))
        hexInput = String.format(Locale.ROOT, "#%06X", 0xFFFFFF and argb)
        hexError = null
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Thẻ xem trước trực tiếp
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Xem trước trên thẻ thông báo",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                NotiSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlightColor = currentColor
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "09:30 · Zalo",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(currentColor.copy(alpha = if (ext.isDark) 0.24f else 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = rulePreviewName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = currentColor
                                )
                            }
                        }
                        Text(
                            text = "Nhóm dự án · Màu đang chọn: $currentHex",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Thông báo khớp luật này sẽ hiển thị nổi bật với viền, thanh nhấn trái và nhãn màu bạn chọn.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.bodyTextColor
                        )
                    }
                }
            }

            // 2. Bảng 14 màu gợi ý nhanh
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Màu gợi ý nhanh",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RULE_COLOR_OPTIONS.forEach { opt ->
                        val swatchColor = parseColorHex(opt.hex)
                        val isSelected = currentHex.equals(opt.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        ext.cardBorder
                                    },
                                    shape = CircleShape
                                )
                                .clickable { syncFromHex(opt.hex) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = opt.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Bảng pha màu tự chọn (2D Saturation × Value + Thanh cầu vồng Hue)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Bảng pha màu tự chọn (chạm hoặc kéo)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                val pureHueColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, ext.cardBorder, RoundedCornerShape(14.dp))
                        .pointerInput(hue) {
                            detectTapGestures { offset ->
                                val s = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val v = (1f - offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                applyHsv(hue, s, v)
                            }
                        }
                        .pointerInput(hue) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val s = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val v = (1f - change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                applyHsv(hue, s, v)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.White, pureHueColor)
                            )
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black)
                            )
                        )
                        val cx = saturation * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.5f),
                            radius = 12.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 10.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                        drawCircle(
                            color = currentColor,
                            radius = 8.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                    }
                }

                // Thanh cầu vồng chọn tông màu (Hue 0..360)
                val hueRainbow = remember {
                    listOf(
                        Color(0xFFFF0000),
                        Color(0xFFFFFF00),
                        Color(0xFF00FF00),
                        Color(0xFF00FFFF),
                        Color(0xFF0000FF),
                        Color(0xFFFF00FF),
                        Color(0xFFFF0000)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, ext.cardBorder, RoundedCornerShape(16.dp))
                        .pointerInput(saturation, value) {
                            detectTapGestures { offset ->
                                val h = (offset.x / size.width.toFloat()).coerceIn(0f, 1f) * 360f
                                applyHsv(h, saturation, value)
                            }
                        }
                        .pointerInput(saturation, value) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val h = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f) * 360f
                                applyHsv(h, saturation, value)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(brush = Brush.horizontalGradient(colors = hueRainbow))
                        val hx = (hue / 360f).coerceIn(0f, 1f) * size.width
                        val cy = size.height / 2f
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.45f),
                            radius = 12.dp.toPx(),
                            center = Offset(hx, cy),
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 10.dp.toPx(),
                            center = Offset(hx, cy),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }
                }

                // Ô nhập mã màu Hex chính xác
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(currentColor)
                            .border(1.5.dp, ext.cardBorder, RoundedCornerShape(12.dp))
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = ::syncFromHex,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Mã màu Hex") },
                        placeholder = { Text("#EF4444") },
                        isError = hexError != null,
                        supportingText = hexError?.let { err -> { Text(err) } }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        HorizontalDivider()
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = { onConfirmColor(currentHex) },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Áp dụng màu $currentHex", fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TokenSubPageContent(
    modifier: Modifier = Modifier,
    description: String,
    placeholder: String,
    inputValue: String,
    onInputChange: (String) -> Unit,
    tokens: List<String>,
    accentColor: Color,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputValue,
                onValueChange = onInputChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text(placeholder) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() })
            )
            OutlinedButton(
                onClick = onAdd,
                enabled = inputValue.isNotBlank()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Thêm",
                    tint = if (inputValue.isNotBlank()) accentColor else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Thêm")
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            if (tokens.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Chưa có mục nào. Hãy nhập ở ô phía trên rồi bấm Thêm.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tokens.forEach { token ->
                        InputChip(
                            selected = false,
                            onClick = { onRemove(token) },
                            label = { Text(token) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Xóa",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }
        }

        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Xong (${tokens.size} mục)")
        }
    }
}

@Composable
fun SelectableAppRow(
    app: InstalledAppInfo,
    checked: Boolean,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (checked) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() }
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Avatar icon thật của ứng dụng đặt ở cuối hàng
            AppAvatarBadge(
                packageName = app.packageName,
                appName = app.appName,
                loadAppIcon = loadAppIcon
            )
        }
    }
}

@Composable
fun AppAvatarBadge(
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
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = appName.take(1).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
