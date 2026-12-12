package com.notidigest.ai.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class ExtendedThemeColors(
    val isDark: Boolean,
    val cardBackground: Color,
    val cardElevatedBackground: Color,
    val cardBorder: Color,
    val cardBorderWidth: Dp,
    val cardCornerRadius: Dp,
    val cardPaddingHorizontal: Dp,
    val cardPaddingVertical: Dp,
    val listItemSpacing: Dp,
    val bodyTextColor: Color,
    val navBarBackground: Color,
    val successColor: Color,
    val successContainer: Color,
    val warningColor: Color,
    val warningContainer: Color,
    val highlightBackgroundAlpha: Float
)

val LocalUiThemeConfig = staticCompositionLocalOf { UiThemeConfig.DEFAULT }

val LocalExtendedColors = staticCompositionLocalOf {
    buildExtendedColors(
        spec = ThemePalettes.specFor(UiThemePreset.MATERIAL_EXPRESSIVE, darkTheme = true),
        config = UiThemeConfig.DEFAULT,
        darkTheme = true
    )
}

@Composable
fun NotiDigestTheme(
    themeConfig: UiThemeConfig = UiThemeConfig.DEFAULT,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeConfig.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val context = LocalContext.current
    val fallbackSpec = ThemePalettes.specFor(themeConfig.preset, darkTheme)

    val (colorScheme, extendedColors) = if (
        themeConfig.preset == UiThemePreset.MATERIAL_YOU &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        buildDynamicMaterialYouTheme(
            context = context,
            darkTheme = darkTheme,
            config = themeConfig,
            fallbackSpec = fallbackSpec
        )
    } else {
        val scheme = buildColorSchemeFromSpec(fallbackSpec, darkTheme)
        val ext = buildExtendedColors(fallbackSpec, themeConfig, darkTheme)
        scheme to ext
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = context.findActivity()?.window
            if (window != null) {
                runCatching {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalUiThemeConfig provides themeConfig,
        LocalExtendedColors provides extendedColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}

private fun buildColorSchemeFromSpec(spec: ThemePaletteSpec, darkTheme: Boolean): ColorScheme {
    return if (darkTheme) {
        darkColorScheme(
            primary = Color(spec.primary),
            onPrimary = Color(spec.onPrimary),
            primaryContainer = Color(spec.primaryContainer),
            onPrimaryContainer = Color(spec.onPrimaryContainer),
            secondary = Color(spec.secondary),
            onSecondary = Color(spec.onSecondary),
            secondaryContainer = Color(spec.secondaryContainer),
            onSecondaryContainer = Color(spec.onSecondaryContainer),
            background = Color(spec.background),
            onBackground = Color(spec.onBackground),
            surface = Color(spec.surface),
            onSurface = Color(spec.onSurface),
            surfaceVariant = Color(spec.surfaceVariant),
            onSurfaceVariant = Color(spec.onSurfaceVariant),
            surfaceContainerLowest = Color(spec.background),
            surfaceContainerLow = Color(spec.navBarBackground),
            surfaceContainer = Color(spec.cardBackground),
            surfaceContainerHigh = Color(spec.cardElevatedBackground),
            surfaceContainerHighest = Color(spec.surfaceVariant),
            outline = Color(spec.outline),
            outlineVariant = Color(spec.cardBorder),
            error = Color(spec.error),
            errorContainer = Color(spec.errorContainer),
            onErrorContainer = Color(spec.onErrorContainer)
        )
    } else {
        lightColorScheme(
            primary = Color(spec.primary),
            onPrimary = Color(spec.onPrimary),
            primaryContainer = Color(spec.primaryContainer),
            onPrimaryContainer = Color(spec.onPrimaryContainer),
            secondary = Color(spec.secondary),
            onSecondary = Color(spec.onSecondary),
            secondaryContainer = Color(spec.secondaryContainer),
            onSecondaryContainer = Color(spec.onSecondaryContainer),
            background = Color(spec.background),
            onBackground = Color(spec.onBackground),
            surface = Color(spec.surface),
            onSurface = Color(spec.onSurface),
            surfaceVariant = Color(spec.surfaceVariant),
            onSurfaceVariant = Color(spec.onSurfaceVariant),
            surfaceContainerLowest = Color(spec.cardBackground),
            surfaceContainerLow = Color(spec.background),
            surfaceContainer = Color(spec.cardBackground),
            surfaceContainerHigh = Color(spec.cardElevatedBackground),
            surfaceContainerHighest = Color(spec.surfaceVariant),
            outline = Color(spec.outline),
            outlineVariant = Color(spec.cardBorder),
            error = Color(spec.error),
            errorContainer = Color(spec.errorContainer),
            onErrorContainer = Color(spec.onErrorContainer)
        )
    }
}

private fun buildDynamicMaterialYouTheme(
    context: Context,
    darkTheme: Boolean,
    config: UiThemeConfig,
    fallbackSpec: ThemePaletteSpec
): Pair<ColorScheme, ExtendedThemeColors> {
    val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        buildColorSchemeFromSpec(fallbackSpec, darkTheme)
    }

    // Nâng bậc phân tầng bề mặt để thẻ Material You luôn tách rõ khỏi nền
    val pageBackground = if (darkTheme) {
        lerp(raw.background, Color.Black, 0.25f)
    } else {
        lerp(raw.surfaceContainerLow, raw.primary, 0.03f)
    }

    val cardBg = if (darkTheme) {
        lerp(raw.surfaceContainerHigh, raw.primary, 0.05f)
    } else {
        Color.White
    }

    val cardElevatedBg = if (darkTheme) {
        lerp(raw.surfaceContainerHighest, raw.primary, 0.08f)
    } else {
        Color.White
    }

    val borderBase = if (darkTheme) {
        lerp(raw.outlineVariant, raw.onSurface, 0.14f)
    } else {
        lerp(raw.outlineVariant, raw.primary, 0.08f)
    }
    val borderHighContrast = if (darkTheme) {
        lerp(raw.outline, raw.onSurface, 0.25f)
    } else {
        raw.outline
    }

    val enhancedScheme = raw.copy(
        background = pageBackground,
        surface = cardBg,
        surfaceContainer = cardBg,
        surfaceContainerHigh = cardElevatedBg,
        outlineVariant = borderBase
    )

    val isHighContrast = config.contrastLevel == ContrastLevel.HIGH
    val isCompact = config.layoutDensity == LayoutDensity.COMPACT
    val cornerRadius = when {
        config.cardStyle == CardStyle.TONAL -> if (isCompact) 16.dp else 20.dp
        else -> if (isCompact) 14.dp else 18.dp
    }

    val ext = ExtendedThemeColors(
        isDark = darkTheme,
        cardBackground = cardBg,
        cardElevatedBackground = cardElevatedBg,
        cardBorder = if (isHighContrast) borderHighContrast else borderBase,
        cardBorderWidth = if (isHighContrast) 1.5.dp else 1.dp,
        cardCornerRadius = cornerRadius,
        cardPaddingHorizontal = if (isCompact) 11.dp else 14.dp,
        cardPaddingVertical = if (isCompact) 9.dp else 12.dp,
        listItemSpacing = if (isCompact) 7.dp else 11.dp,
        bodyTextColor = if (isHighContrast) {
            enhancedScheme.onSurface
        } else {
            lerp(enhancedScheme.onSurface, enhancedScheme.onSurfaceVariant, 0.25f)
        },
        navBarBackground = if (darkTheme) raw.surfaceContainerLow else Color.White,
        successColor = Color(fallbackSpec.success),
        successContainer = Color(fallbackSpec.successContainer),
        warningColor = Color(fallbackSpec.warning),
        warningContainer = Color(fallbackSpec.warningContainer),
        highlightBackgroundAlpha = when {
            darkTheme && isHighContrast -> 0.22f
            darkTheme -> 0.16f
            isHighContrast -> 0.14f
            else -> 0.10f
        }
    )

    return enhancedScheme to ext
}

private fun buildExtendedColors(
    spec: ThemePaletteSpec,
    config: UiThemeConfig,
    darkTheme: Boolean
): ExtendedThemeColors {
    val isHighContrast = config.contrastLevel == ContrastLevel.HIGH
    val isCompact = config.layoutDensity == LayoutDensity.COMPACT
    val cornerRadius = when {
        config.cardStyle == CardStyle.TONAL -> if (isCompact) 16.dp else 20.dp
        else -> if (isCompact) 14.dp else 18.dp
    }

    return ExtendedThemeColors(
        isDark = darkTheme,
        cardBackground = Color(spec.cardBackground),
        cardElevatedBackground = Color(spec.cardElevatedBackground),
        cardBorder = Color(if (isHighContrast) spec.cardBorderHighContrast else spec.cardBorder),
        cardBorderWidth = if (isHighContrast) 1.5.dp else 1.dp,
        cardCornerRadius = cornerRadius,
        cardPaddingHorizontal = if (isCompact) 11.dp else 14.dp,
        cardPaddingVertical = if (isCompact) 9.dp else 12.dp,
        listItemSpacing = if (isCompact) 7.dp else 11.dp,
        bodyTextColor = Color(if (isHighContrast) spec.onSurface else spec.bodyText),
        navBarBackground = Color(spec.navBarBackground),
        successColor = Color(spec.success),
        successContainer = Color(spec.successContainer),
        warningColor = Color(spec.warning),
        warningContainer = Color(spec.warningContainer),
        highlightBackgroundAlpha = when {
            darkTheme && isHighContrast -> 0.22f
            darkTheme -> 0.16f
            isHighContrast -> 0.14f
            else -> 0.10f
        }
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun parseColorHex(hex: String?, fallback: Color = Color(0xFFEF4444)): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching { Color(AndroidColor.parseColor(hex.trim())) }.getOrDefault(fallback)
}
