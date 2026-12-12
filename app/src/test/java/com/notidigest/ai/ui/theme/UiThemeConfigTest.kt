package com.notidigest.ai.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class UiThemeConfigTest {

    @Test
    fun fromStored_fallsBackSafelyToDefaultsOnNullOrInvalid() {
        val cfg = UiThemeConfig.fromStored(
            presetName = "UNKNOWN_PRESET",
            modeName = null,
            cardStyleName = "",
            contrastName = "INVALID",
            densityName = "NONE"
        )
        assertEquals(UiThemeConfig.DEFAULT, cfg)
        assertEquals(UiThemePreset.MATERIAL_EXPRESSIVE, cfg.preset)
        assertEquals(ThemeMode.SYSTEM, cfg.themeMode)
        assertEquals(CardStyle.OUTLINED, cfg.cardStyle)
        assertEquals(ContrastLevel.STANDARD, cfg.contrastLevel)
        assertEquals(LayoutDensity.COMFORTABLE, cfg.layoutDensity)
    }

    @Test
    fun fromStored_roundTripsEveryEnumValue() {
        val cfg = UiThemeConfig.fromStored(
            presetName = UiThemePreset.AMOLED_BLACK.name,
            modeName = ThemeMode.DARK.name,
            cardStyleName = CardStyle.ACCENT_BAR.name,
            contrastName = ContrastLevel.HIGH.name,
            densityName = LayoutDensity.COMPACT.name
        )
        assertEquals(UiThemePreset.AMOLED_BLACK, cfg.preset)
        assertEquals(ThemeMode.DARK, cfg.themeMode)
        assertEquals(CardStyle.ACCENT_BAR, cfg.cardStyle)
        assertEquals(ContrastLevel.HIGH, cfg.contrastLevel)
        assertEquals(LayoutDensity.COMPACT, cfg.layoutDensity)
        assertTrue(cfg.summaryBadge().contains("AMOLED"))
        assertTrue(cfg.summarySubtitle().contains("Tương phản cao"))
    }

    @Test
    fun allPalettes_haveClearCardVsBackgroundSeparationAndReadableTextContrast() {
        for (preset in UiThemePreset.entries) {
            for (dark in listOf(true, false)) {
                val spec = ThemePalettes.specFor(preset, dark)

                // 1. Thẻ phải tách biệt rõ khỏi màu nền (vượt xa lỗi cũ chỉ chênh ~6/255)
                val bgVsCardDelta = avgChannelDelta(spec.background, spec.cardBackground)
                assertTrue(
                    "Card must separate from background for $preset (dark=$dark), delta=$bgVsCardDelta",
                    bgVsCardDelta >= 12.0
                )

                // 2. Viền thẻ phải tách rõ khỏi nền thẻ, và viền High Contrast càng rõ hơn
                val borderDelta = avgChannelDelta(spec.cardBackground, spec.cardBorder)
                val hcBorderDelta = avgChannelDelta(spec.cardBackground, spec.cardBorderHighContrast)
                assertTrue(
                    "Border must stand out from card for $preset (dark=$dark), delta=$borderDelta",
                    borderDelta >= 22.0
                )
                assertTrue(
                    "High contrast border must exceed standard border for $preset (dark=$dark)",
                    hcBorderDelta > borderDelta
                )

                // 3. Chữ tiêu đề & chữ nội dung đạt chuẩn WCAG AA (>= 4.5:1) trên nền thẻ
                val titleRatio = wcagContrastRatio(spec.onSurface, spec.cardBackground)
                val bodyRatio = wcagContrastRatio(spec.bodyText, spec.cardBackground)
                assertTrue(
                    "Title contrast < 7.0 for $preset (dark=$dark): $titleRatio",
                    titleRatio >= 7.0
                )
                assertTrue(
                    "Body text contrast < 6.0 for $preset (dark=$dark): $bodyRatio",
                    bodyRatio >= 6.0
                )
            }
        }
    }

    private fun avgChannelDelta(argb1: Long, argb2: Long): Double {
        val r1 = (argb1 shr 16) and 0xFF
        val g1 = (argb1 shr 8) and 0xFF
        val b1 = argb1 and 0xFF
        val r2 = (argb2 shr 16) and 0xFF
        val g2 = (argb2 shr 8) and 0xFF
        val b2 = argb2 and 0xFF
        return (abs(r1 - r2) + abs(g1 - g2) + abs(b1 - b2)) / 3.0
    }

    private fun relativeLuminance(argb: Long): Double {
        fun linear(channel: Long): Double {
            val s = channel / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = linear((argb shr 16) and 0xFF)
        val g = linear((argb shr 8) and 0xFF)
        val b = linear(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun wcagContrastRatio(fg: Long, bg: Long): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
