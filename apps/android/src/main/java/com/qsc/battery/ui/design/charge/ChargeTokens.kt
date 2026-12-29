package com.qsc.battery.ui.design.charge

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.Colors

/**
 * 业务层使用的语义色，分别由 MD3 ColorScheme 与 miuix Colors 映射而来，
 * 使自定义图表与封装组件在两种界面风格下都拥有清晰的底色与卡片对比层次。
 */
@Immutable
data class ChargeColors(
    /** 页面底色（拉开与卡片的明度差） */
    val background: Color,
    /** 分段列表行与标准卡片底色 */
    val surface: Color,
    /** 浮层、次级强调容器 */
    val surfaceHigh: Color,
    /** 轨道、骨架等高对比容器 */
    val surfaceStrong: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val warn: Color,
    val success: Color,
    val stroke: Color,
    val outline: Color,
    val scrimTop: Color,
)

@Immutable
data class ChargeTypography(
    val display: TextStyle,
    val largeTitle: TextStyle,
    val title: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val mono: TextStyle,
)

@Immutable
data class ChargeDimens(
    val pageHorizontal: Dp = 16.dp,
    val sectionGap: Dp = 16.dp,
    val topBarTitleTop: Dp = 10.dp,
    val topBarContentGap: Dp = 2.dp,
    val pageContentTop: Dp = 8.dp,
    val bottomBarContentGap: Dp = 20.dp,
    val radiusXl: Dp = 28.dp,
    val radiusLg: Dp = 20.dp,
    val radiusMd: Dp = 12.dp,
    val radiusSm: Dp = 8.dp,
    val primaryButton: Dp = 48.dp,
    val secondaryButton: Dp = 40.dp,
    val heroSize: Dp = 220.dp,
    val heroStroke: Dp = 11.dp,
)

/**
 * MD3 配色角色 → 业务语义色。
 * 浅色页面用 surface，卡片用 surfaceContainer，拉开页面和卡片的明度差。
 * 深色页面仍用 surfaceContainerLowest。
 */
fun chargeColorsFromScheme(scheme: ColorScheme, dark: Boolean, amoled: Boolean): ChargeColors {
    val background = when {
        dark && amoled -> Color.Black
        !dark -> scheme.surface
        else -> scheme.surfaceContainerLowest
    }
    val surface = when {
        dark && amoled -> scheme.surfaceContainerLow
        else -> scheme.surfaceContainer
    }
    val surfaceHigh = when {
        dark && amoled -> scheme.surfaceContainer
        else -> scheme.surfaceContainerHigh
    }
    val surfaceStrong = when {
        dark && amoled -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerHighest
    }
    return ChargeColors(
        background = background,
        surface = surface,
        surfaceHigh = surfaceHigh,
        surfaceStrong = surfaceStrong,
        ink = scheme.onSurface,
        muted = scheme.onSurfaceVariant,
        accent = scheme.primary,
        onAccent = scheme.onPrimary,
        accentContainer = scheme.primaryContainer,
        onAccentContainer = scheme.onPrimaryContainer,
        secondaryContainer = scheme.secondaryContainer,
        onSecondaryContainer = scheme.onSecondaryContainer,
        danger = scheme.error,
        dangerContainer = scheme.errorContainer,
        onDangerContainer = scheme.onErrorContainer,
        warn = if (dark) Color(0xFFFFB95C) else Color(0xFF8F5300),
        success = if (dark) Color(0xFF7DD99E) else Color(0xFF1B6D3F),
        stroke = scheme.outlineVariant,
        outline = scheme.outline,
        scrimTop = background,
    )
}

/** HyperOS（miuix）配色方案 → 业务语义色。 */
fun chargeColorsFromMiuix(miuix: Colors, dark: Boolean, amoled: Boolean): ChargeColors {
    val background = if (dark && amoled) Color.Black else miuix.background
    return ChargeColors(
        background = background,
        surface = miuix.surfaceContainer,
        surfaceHigh = miuix.surfaceContainerHigh,
        surfaceStrong = miuix.surfaceContainerHighest,
        ink = miuix.onSurface,
        muted = miuix.onSurfaceVariantSummary,
        accent = miuix.primary,
        onAccent = miuix.onPrimary,
        accentContainer = miuix.primaryContainer,
        onAccentContainer = miuix.onPrimaryContainer,
        secondaryContainer = miuix.secondaryContainer,
        onSecondaryContainer = miuix.onSecondaryContainer,
        danger = miuix.error,
        dangerContainer = miuix.errorContainer,
        onDangerContainer = miuix.onErrorContainer,
        warn = if (dark) Color(0xFFFFB95C) else Color(0xFF8F5300),
        success = if (dark) Color(0xFF7DD99E) else Color(0xFF1B6D3F),
        stroke = miuix.dividerLine,
        outline = miuix.outline,
        scrimTop = background,
    )
}

private val BaseTypography = Typography()

fun chargeTypography(base: Typography = BaseTypography) = ChargeTypography(
    display = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    ),
    largeTitle = base.headlineMedium.copy(fontWeight = FontWeight.Medium),
    title = base.titleLarge.copy(fontWeight = FontWeight.Medium),
    headline = base.titleMedium.copy(fontFeatureSettings = "tnum"),
    body = base.bodyLarge,
    label = base.labelLarge.copy(fontFeatureSettings = "tnum"),
    caption = base.bodySmall,
    mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

val LocalChargeColors = staticCompositionLocalOf {
    chargeColorsFromScheme(lightColorScheme(), dark = false, amoled = false)
}
val LocalChargeTypography = staticCompositionLocalOf { chargeTypography() }
val LocalChargeDimens = staticCompositionLocalOf { ChargeDimens() }

object ChargeTheme {
    val colors: ChargeColors
        @Composable get() = LocalChargeColors.current
    val typography: ChargeTypography
        @Composable get() = LocalChargeTypography.current
    val dimens: ChargeDimens
        @Composable get() = LocalChargeDimens.current
}
