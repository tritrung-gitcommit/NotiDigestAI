package com.notidigest.ai.ui.theme

enum class UiThemePreset(
    val displayName: String,
    val shortName: String,
    val description: String,
    val badge: String?,
    val previewDarkSwatches: List<Long>,
    val previewLightSwatches: List<Long>
) {
    MATERIAL_EXPRESSIVE(
        displayName = "Material 3 Expressive",
        shortName = "M3 Expressive",
        description = "Chuẩn Google mới nhất · Tách thẻ sắc nét, bo góc biểu cảm",
        badge = "Google mới nhất",
        previewDarkSwatches = listOf(0xFF0A0F1A, 0xFF172236, 0xFF5CA8FF),
        previewLightSwatches = listOf(0xFFEAEFF7, 0xFFFFFFFF, 0xFF1A73E8)
    ),
    MATERIAL_YOU(
        displayName = "Material You (Động)",
        shortName = "Material You",
        description = "Đồng bộ bảng màu theo hình nền Android 12+ · Tự tăng tách nền",
        badge = "Android 12+",
        previewDarkSwatches = listOf(0xFF0D1117, 0xFF1A222D, 0xFF60A5FA),
        previewLightSwatches = listOf(0xFFECEFF6, 0xFFFFFFFF, 0xFF2563EB)
    ),
    AMOLED_BLACK(
        displayName = "AMOLED Đen Tuyền",
        shortName = "AMOLED",
        description = "Nền đen thuần tiết kiệm pin · Thẻ xám than viền sáng rõ",
        badge = "Tương phản cao",
        previewDarkSwatches = listOf(0xFF000000, 0xFF151A22, 0xFF38BDF8),
        previewLightSwatches = listOf(0xFFECEFF3, 0xFFFFFFFF, 0xFF0284C7)
    ),
    GEMINI_AURA(
        displayName = "Gemini Aura",
        shortName = "Gemini AI",
        description = "Tông tím – xanh phong cách Google Gemini hiện đại",
        badge = "Phong cách AI",
        previewDarkSwatches = listOf(0xFF0C0A18, 0xFF1B1733, 0xFFA78BFA),
        previewLightSwatches = listOf(0xFFEDE8F8, 0xFFFFFFFF, 0xFF6D28D9)
    ),
    EMERALD_FOCUS(
        displayName = "Emerald Focus",
        shortName = "Emerald",
        description = "Xanh ngọc lục bảo êm mắt, đọc tin công việc cả ngày",
        badge = "Êm mắt",
        previewDarkSwatches = listOf(0xFF081210, 0xFF132621, 0xFF34D399),
        previewLightSwatches = listOf(0xFFECF5F1, 0xFFFFFFFF, 0xFF059669)
    ),
    WARM_EDITORIAL(
        displayName = "Warm Editorial",
        shortName = "Giấy ấm",
        description = "Phong cách đọc tin Google News · Giảm ánh sáng xanh",
        badge = "Đọc tin",
        previewDarkSwatches = listOf(0xFF12100E, 0xFF221E1A, 0xFFF59E0B),
        previewLightSwatches = listOf(0xFFF4EFE6, 0xFFFFFDF9, 0xFFB45309)
    );

    companion object {
        fun fromNameOrDefault(name: String?): UiThemePreset =
            entries.firstOrNull { it.name == name } ?: MATERIAL_EXPRESSIVE
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("Hệ thống"),
    DARK("Tối"),
    LIGHT("Sáng");

    companion object {
        fun fromNameOrDefault(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class CardStyle(
    val label: String,
    val description: String
) {
    OUTLINED("Viền sắc nét", "Nền thẻ sáng hơn + viền rõ, tách bạch từng tin"),
    ELEVATED("Nổi khối 3D", "Nâng sáng 1 bậc + đổ bóng nhẹ kiểu Google Discover"),
    ACCENT_BAR("Thanh nhấn trái", "Mọi thẻ đều có vạch màu dọc bên trái dễ quét nhanh"),
    TONAL("Tonal tối giản", "Bề mặt tonal êm mắt, bo góc rộng kiểu Material You");

    companion object {
        fun fromNameOrDefault(name: String?): CardStyle =
            entries.firstOrNull { it.name == name } ?: OUTLINED
    }
}

enum class ContrastLevel(
    val label: String,
    val description: String
) {
    STANDARD("Tiêu chuẩn", "Cân bằng dịu mắt, tách nền rõ ràng"),
    HIGH("Tương phản cao", "Viền đậm hơn & chữ nội dung sáng sắc nét");

    companion object {
        fun fromNameOrDefault(name: String?): ContrastLevel =
            entries.firstOrNull { it.name == name } ?: STANDARD
    }
}

enum class LayoutDensity(
    val label: String,
    val description: String
) {
    COMFORTABLE("Thoáng", "Đệm rộng rãi, dễ đọc tin dài"),
    COMPACT("Gọn", "Hiển thị nhiều thông báo hơn trên một màn hình");

    companion object {
        fun fromNameOrDefault(name: String?): LayoutDensity =
            entries.firstOrNull { it.name == name } ?: COMFORTABLE
    }
}

data class UiThemeConfig(
    val preset: UiThemePreset = UiThemePreset.MATERIAL_EXPRESSIVE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val cardStyle: CardStyle = CardStyle.OUTLINED,
    val contrastLevel: ContrastLevel = ContrastLevel.STANDARD,
    val layoutDensity: LayoutDensity = LayoutDensity.COMFORTABLE
) {
    fun summaryBadge(): String = "${preset.shortName} · ${themeMode.label}"

    fun summarySubtitle(): String =
        "${preset.displayName} · Thẻ ${cardStyle.label} · ${contrastLevel.label}"

    companion object {
        val DEFAULT = UiThemeConfig()

        fun fromStored(
            presetName: String?,
            modeName: String?,
            cardStyleName: String?,
            contrastName: String?,
            densityName: String?
        ): UiThemeConfig = UiThemeConfig(
            preset = UiThemePreset.fromNameOrDefault(presetName),
            themeMode = ThemeMode.fromNameOrDefault(modeName),
            cardStyle = CardStyle.fromNameOrDefault(cardStyleName),
            contrastLevel = ContrastLevel.fromNameOrDefault(contrastName),
            layoutDensity = LayoutDensity.fromNameOrDefault(densityName)
        )
    }
}

data class ThemePaletteSpec(
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val secondary: Long,
    val onSecondary: Long,
    val secondaryContainer: Long,
    val onSecondaryContainer: Long,
    val background: Long,
    val onBackground: Long,
    val surface: Long,
    val onSurface: Long,
    val surfaceVariant: Long,
    val onSurfaceVariant: Long,
    val cardBackground: Long,
    val cardElevatedBackground: Long,
    val cardBorder: Long,
    val cardBorderHighContrast: Long,
    val bodyText: Long,
    val navBarBackground: Long,
    val outline: Long,
    val error: Long,
    val errorContainer: Long,
    val onErrorContainer: Long,
    val success: Long,
    val successContainer: Long,
    val warning: Long,
    val warningContainer: Long
)

object ThemePalettes {

    fun specFor(preset: UiThemePreset, darkTheme: Boolean): ThemePaletteSpec = when (preset) {
        UiThemePreset.MATERIAL_EXPRESSIVE -> if (darkTheme) ExpressiveDark else ExpressiveLight
        UiThemePreset.MATERIAL_YOU -> if (darkTheme) MaterialYouFallbackDark else MaterialYouFallbackLight
        UiThemePreset.AMOLED_BLACK -> if (darkTheme) AmoledDark else AmoledLight
        UiThemePreset.GEMINI_AURA -> if (darkTheme) GeminiDark else GeminiLight
        UiThemePreset.EMERALD_FOCUS -> if (darkTheme) EmeraldDark else EmeraldLight
        UiThemePreset.WARM_EDITORIAL -> if (darkTheme) WarmDark else WarmLight
    }

    private val ExpressiveDark = ThemePaletteSpec(
        primary = 0xFF5CA8FF,
        onPrimary = 0xFF042244,
        primaryContainer = 0xFF153862,
        onPrimaryContainer = 0xFFD9ECFF,
        secondary = 0xFF9FA8FF,
        onSecondary = 0xFF161D57,
        secondaryContainer = 0xFF283173,
        onSecondaryContainer = 0xFFE3E7FF,
        background = 0xFF0A0F1A,
        onBackground = 0xFFF3F6FC,
        surface = 0xFF172236,
        onSurface = 0xFFF3F6FC,
        surfaceVariant = 0xFF23324D,
        onSurfaceVariant = 0xFFB0C0D9,
        cardBackground = 0xFF172236,
        cardElevatedBackground = 0xFF1F2E48,
        cardBorder = 0xFF334768,
        cardBorderHighContrast = 0xFF5A78A8,
        bodyText = 0xFFDCE6F5,
        navBarBackground = 0xFF111A2B,
        outline = 0xFF475E82,
        error = 0xFFF87171,
        errorContainer = 0xFF4A181F,
        onErrorContainer = 0xFFFECACA,
        success = 0xFF34D399,
        successContainer = 0xFF0D3D2E,
        warning = 0xFFFBBF24,
        warningContainer = 0xFF452E07
    )

    private val ExpressiveLight = ThemePaletteSpec(
        primary = 0xFF1A73E8,
        onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFD8E8FF,
        onPrimaryContainer = 0xFF082E63,
        secondary = 0xFF5B5CE6,
        onSecondary = 0xFFFFFFFF,
        secondaryContainer = 0xFFE3E4FF,
        onSecondaryContainer = 0xFF1E1E6B,
        background = 0xFFEAEFF7,
        onBackground = 0xFF0F172A,
        surface = 0xFFFFFFFF,
        onSurface = 0xFF0F172A,
        surfaceVariant = 0xFFE2E9F4,
        onSurfaceVariant = 0xFF46556B,
        cardBackground = 0xFFFFFFFF,
        cardElevatedBackground = 0xFFFFFFFF,
        cardBorder = 0xFFCFD9E8,
        cardBorderHighContrast = 0xFF7B93B8,
        bodyText = 0xFF1E293B,
        navBarBackground = 0xFFFFFFFF,
        outline = 0xFF9FB0C8,
        error = 0xFFDC2626,
        errorContainer = 0xFFFEE2E2,
        onErrorContainer = 0xFF7F1D1D,
        success = 0xFF047857,
        successContainer = 0xFFD1FAE5,
        warning = 0xFFB45309,
        warningContainer = 0xFFFEF3C7
    )

    private val MaterialYouFallbackDark = ThemePaletteSpec(
        primary = 0xFF60A5FA,
        onPrimary = 0xFF06254A,
        primaryContainer = 0xFF193C66,
        onPrimaryContainer = 0xFFDBEAFE,
        secondary = 0xFF93C5FD,
        onSecondary = 0xFF0D284D,
        secondaryContainer = 0xFF234066,
        onSecondaryContainer = 0xFFE0F2FE,
        background = 0xFF0D1117,
        onBackground = 0xFFF0F4FA,
        surface = 0xFF1A222D,
        onSurface = 0xFFF0F4FA,
        surfaceVariant = 0xFF263140,
        onSurfaceVariant = 0xFFB0BDCE,
        cardBackground = 0xFF1A222D,
        cardElevatedBackground = 0xFF232E3D,
        cardBorder = 0xFF39485C,
        cardBorderHighContrast = 0xFF627A99,
        bodyText = 0xFFDDE5F0,
        navBarBackground = 0xFF141B24,
        outline = 0xFF4B5E75,
        error = 0xFFF87171,
        errorContainer = 0xFF4A181F,
        onErrorContainer = 0xFFFECACA,
        success = 0xFF34D399,
        successContainer = 0xFF0D3D2E,
        warning = 0xFFFBBF24,
        warningContainer = 0xFF452E07
    )

    private val MaterialYouFallbackLight = ThemePaletteSpec(
        primary = 0xFF2563EB,
        onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFDBEAFE,
        onPrimaryContainer = 0xFF1E3A8A,
        secondary = 0xFF0EA5E9,
        onSecondary = 0xFFFFFFFF,
        secondaryContainer = 0xFFE0F2FE,
        onSecondaryContainer = 0xFF0C4A6E,
        background = 0xFFECEFF6,
        onBackground = 0xFF0F172A,
        surface = 0xFFFFFFFF,
        onSurface = 0xFF0F172A,
        surfaceVariant = 0xFFE4EAF3,
        onSurfaceVariant = 0xFF475569,
        cardBackground = 0xFFFFFFFF,
        cardElevatedBackground = 0xFFFFFFFF,
        cardBorder = 0xFFD2DAE6,
        cardBorderHighContrast = 0xFF8395B0,
        bodyText = 0xFF1E293B,
        navBarBackground = 0xFFFFFFFF,
        outline = 0xFFA3B2C7,
        error = 0xFFDC2626,
        errorContainer = 0xFFFEE2E2,
        onErrorContainer = 0xFF7F1D1D,
        success = 0xFF047857,
        successContainer = 0xFFD1FAE5,
        warning = 0xFFB45309,
        warningContainer = 0xFFFEF3C7
    )

    private val AmoledDark = ThemePaletteSpec(
        primary = 0xFF38BDF8,
        onPrimary = 0xFF022638,
        primaryContainer = 0xFF0C3B54,
        onPrimaryContainer = 0xFFE0F4FF,
        secondary = 0xFFA5B4FC,
        onSecondary = 0xFF14184D,
        secondaryContainer = 0xFF252A6E,
        onSecondaryContainer = 0xFFE8ECFF,
        background = 0xFF000000,
        onBackground = 0xFFFFFFFF,
        surface = 0xFF151A22,
        onSurface = 0xFFFFFFFF,
        surfaceVariant = 0xFF212936,
        onSurfaceVariant = 0xFFB8C4D4,
        cardBackground = 0xFF151A22,
        cardElevatedBackground = 0xFF1F2733,
        cardBorder = 0xFF3A4556,
        cardBorderHighContrast = 0xFF6B7F9E,
        bodyText = 0xFFE8EFF8,
        navBarBackground = 0xFF0B0E14,
        outline = 0xFF4E5D73,
        error = 0xFFF87171,
        errorContainer = 0xFF4F141B,
        onErrorContainer = 0xFFFECACA,
        success = 0xFF4ADE80,
        successContainer = 0xFF0B3B20,
        warning = 0xFFFACC15,
        warningContainer = 0xFF473504
    )

    private val AmoledLight = ThemePaletteSpec(
        primary = 0xFF0284C7,
        onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFDCF2FE,
        onPrimaryContainer = 0xFF08334A,
        secondary = 0xFF4F46E5,
        onSecondary = 0xFFFFFFFF,
        secondaryContainer = 0xFFE0E7FF,
        onSecondaryContainer = 0xFF1E1B4B,
        background = 0xFFECEFF3,
        onBackground = 0xFF090D16,
        surface = 0xFFFFFFFF,
        onSurface = 0xFF090D16,
        surfaceVariant = 0xFFE4E8EF,
        onSurfaceVariant = 0xFF3F4B5C,
        cardBackground = 0xFFFFFFFF,
        cardElevatedBackground = 0xFFFFFFFF,
        cardBorder = 0xFFCBD5E1,
        cardBorderHighContrast = 0xFF64748B,
        bodyText = 0xFF182230,
        navBarBackground = 0xFFFFFFFF,
        outline = 0xFF94A3B8,
        error = 0xFFDC2626,
        errorContainer = 0xFFFEE2E2,
        onErrorContainer = 0xFF7F1D1D,
        success = 0xFF047857,
        successContainer = 0xFFD1FAE5,
        warning = 0xFFB45309,
        warningContainer = 0xFFFEF3C7
    )

    private val GeminiDark = ThemePaletteSpec(
        primary = 0xFFA78BFA,
        onPrimary = 0xFF1F0F4D,
        primaryContainer = 0xFF322368,
        onPrimaryContainer = 0xFFEDE9FE,
        secondary = 0xFF38BDF8,
        onSecondary = 0xFF042B40,
        secondaryContainer = 0xFF103F5C,
        onSecondaryContainer = 0xFFE0F2FE,
        background = 0xFF0C0A18,
        onBackground = 0xFFF5F3FF,
        surface = 0xFF1B1733,
        onSurface = 0xFFF5F3FF,
        surfaceVariant = 0xFF29234D,
        onSurfaceVariant = 0xFFC0B8E0,
        cardBackground = 0xFF1B1733,
        cardElevatedBackground = 0xFF252046,
        cardBorder = 0xFF43397A,
        cardBorderHighContrast = 0xFF7364C2,
        bodyText = 0xFFE4DFFA,
        navBarBackground = 0xFF141126,
        outline = 0xFF564B94,
        error = 0xFFFB7185,
        errorContainer = 0xFF4C1425,
        onErrorContainer = 0xFFFFE4E6,
        success = 0xFF34D399,
        successContainer = 0xFF0E3B2F,
        warning = 0xFFFBBF24,
        warningContainer = 0xFF473008
    )

    private val GeminiLight = ThemePaletteSpec(
        primary = 0xFF6D28D9,
        onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFEDE9FE,
        onPrimaryContainer = 0xFF2E1065,
        secondary = 0xFF0284C7,
        onSecondary = 0xFFFFFFFF,
        secondaryContainer = 0xFFE0F2FE,
        onSecondaryContainer = 0xFF082F49,
        background = 0xFFEDE8F8,
        onBackground = 0xFF16112B,
        surface = 0xFFFFFFFF,
        onSurface = 0xFF16112B,
        surfaceVariant = 0xFFE7E2F6,
        onSurfaceVariant = 0xFF524970,
        cardBackground = 0xFFFFFFFF,
        cardElevatedBackground = 0xFFFFFFFF,
        cardBorder = 0xFFD7D0EE,
        cardBorderHighContrast = 0xFF8C7CC4,
        bodyText = 0xFF261F42,
        navBarBackground = 0xFFFFFFFF,
        outline = 0xFFAFA5D1,
        error = 0xFFE11D48,
        errorContainer = 0xFFFFE4E6,
        onErrorContainer = 0xFF881337,
        success = 0xFF047857,
        successContainer = 0xFFD1FAE5,
        warning = 0xFFB45309,
        warningContainer = 0xFFFEF3C7
    )

    private val EmeraldDark = ThemePaletteSpec(
        primary = 0xFF34D399,
        onPrimary = 0xFF032C1E,
        primaryContainer = 0xFF0E4735,
        onPrimaryContainer = 0xFFD1FAE5,
        secondary = 0xFF5EEAD4,
        onSecondary = 0xFF042F2E,
        secondaryContainer = 0xFF134E4A,
        onSecondaryContainer = 0xFFCCFBF1,
        background = 0xFF081210,
        onBackground = 0xFFECFDF5,
        surface = 0xFF132621,
        onSurface = 0xFFECFDF5,
        surfaceVariant = 0xFF1E3831,
        onSurfaceVariant = 0xFFA3C9BC,
        cardBackground = 0xFF132621,
        cardElevatedBackground = 0xFF1C362F,
        cardBorder = 0xFF2E5449,
        cardBorderHighContrast = 0xFF528F7D,
        bodyText = 0xFFD4EFE5,
        navBarBackground = 0xFF0E1D19,
        outline = 0xFF3F6B5E,
        error = 0xFFF87171,
        errorContainer = 0xFF4A181F,
        onErrorContainer = 0xFFFECACA,
        success = 0xFF4ADE80,
        successContainer = 0xFF0C3D22,
        warning = 0xFFFBBF24,
        warningContainer = 0xFF452E07
    )

    private val EmeraldLight = ThemePaletteSpec(
        primary = 0xFF059669,
        onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFD1FAE5,
        onPrimaryContainer = 0xFF064E3B,
        secondary = 0xFF0D9488,
        onSecondary = 0xFFFFFFFF,
        secondaryContainer = 0xFFCCFBF1,
        onSecondaryContainer = 0xFF134E4A,
        background = 0xFFECF5F1,
        onBackground = 0xFF0B1F19,
        surface = 0xFFFFFFFF,
        onSurface = 0xFF0B1F19,
        surfaceVariant = 0xFFDFEEE8,
        onSurfaceVariant = 0xFF3F6156,
        cardBackground = 0xFFFFFFFF,
        cardElevatedBackground = 0xFFFFFFFF,
        cardBorder = 0xFFC7DFD5,
        cardBorderHighContrast = 0xFF6FA892,
        bodyText = 0xFF18332A,
        navBarBackground = 0xFFFFFFFF,
        outline = 0xFF9ABBA9,
        error = 0xFFDC2626,
        errorContainer = 0xFFFEE2E2,
        onErrorContainer = 0xFF7F1D1D,
        success = 0xFF047857,
        successContainer = 0xFFD1FAE5,
        warning = 0xFFB45309,
        warningContainer = 0xFFFEF3C7
    )

    private val WarmDark = ThemePaletteSpec(
        primary = 0xFFF59E0B,
        onPrimary = 0xFF2E1A00,
        primaryContainer = 0xFF4F3206,
        onPrimaryContainer = 0xFFFEF3C7,
        secondary = 0xFFFB923C,
        onSecondary = 0xFF331502,
        secondaryContainer = 0xFF572909,
        onSecondaryContainer = 0xFFFFEDD5,
        background = 0xFF12100E,
        onBackground = 0xFFFAF6F0,
        surface = 0xFF221E1A,
        onSurface = 0xFFFAF6F0,
        surfaceVariant = 0xFF302B25,
        onSurfaceVariant = 0xFFC9BEB1,
        cardBackground = 0xFF221E1A,
        cardElevatedBackground = 0xFF2E2923,
        cardBorder = 0xFF4A4138,
        cardBorderHighContrast = 0xFF827261,
        bodyText = 0xFFEAE2D7,
        navBarBackground = 0xFF1A1714,
        outline = 0xFF61564A,
        error = 0xFFF87171,
        errorContainer = 0xFF4D1A1A,
        onErrorContainer = 0xFFFECACA,
        success = 0xFF4ADE80,
        successContainer = 0xFF143B22,
        warning = 0xFFFBBF24,
        warningContainer = 0xFF4A3107
    )

    private val WarmLight = ThemePaletteSpec(
        primary = 0xFFB45309,
        onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFFEF3C7,
        onPrimaryContainer = 0xFF451A03,
        secondary = 0xFFC2410C,
        onSecondary = 0xFFFFFFFF,
        secondaryContainer = 0xFFFFEDD5,
        onSecondaryContainer = 0xFF431407,
        background = 0xFFF2ECE2,
        onBackground = 0xFF1C1814,
        surface = 0xFFFFFDF9,
        onSurface = 0xFF1C1814,
        surfaceVariant = 0xFFEBE2D5,
        onSurfaceVariant = 0xFF5C5247,
        cardBackground = 0xFFFFFDF9,
        cardElevatedBackground = 0xFFFFFDF9,
        cardBorder = 0xFFDDD2C2,
        cardBorderHighContrast = 0xFF9C886C,
        bodyText = 0xFF2B251F,
        navBarBackground = 0xFFFFFDF9,
        outline = 0xFFB5A692,
        error = 0xFFDC2626,
        errorContainer = 0xFFFEE2E2,
        onErrorContainer = 0xFF7F1D1D,
        success = 0xFF047857,
        successContainer = 0xFFD1FAE5,
        warning = 0xFFB45309,
        warningContainer = 0xFFFEF3C7
    )
}
