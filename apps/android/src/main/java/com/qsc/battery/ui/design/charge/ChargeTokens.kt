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

/**
 * 业务层使用的语义色，全部由 MD3 配色角色映射而来（见 [chargeColorsFromScheme]），
 * 与 MaterialTheme 组件取色保持一致。
 */
@Immutable
data class ChargeColors(
    /** 页面底色（surface） */
    val background: Color,
    /** 卡片 / 分组底色（surfaceContainer） */
    val surface: Color,
    /** 强调层卡片（surfaceContainerHigh） */
    val surfaceHigh: Color,
    /** 轨道、骨架等最深的容器层（surfaceContainerHighest） */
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
    /** 分割线与描边（outlineVariant） */
    val stroke: Color,
    val outline: Color,
    val scrimTop: Color,
)

@Immutable
data class ChargeTypography(
    val display: TextStyle,
    /** 可折叠顶栏展开态的大标题；收起时整体缩放到 [title] 的字号 */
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
    /** 状态栏 insets 之后，标题再略下沉 */
    val topBarTitleTop: Dp = 10.dp,
    /** 顶栏标题区自身底距（宜小；与正文的空隙交给 pageContentTop） */
    val topBarContentGap: Dp = 2.dp,
    /** 正文顶部相对顶栏的 padding（各页统一加在内容区） */
    val pageContentTop: Dp = 8.dp,
    /** 主 Tab 内容相对底栏顶边的呼吸 */
    val bottomBarContentGap: Dp = 20.dp,
    /** MD3 shape：extraLarge，用于首页主卡片 */
    val radiusXl: Dp = 28.dp,
    /** MD3 shape：large，用于分组卡片 */
    val radiusLg: Dp = 20.dp,
    /** MD3 shape：medium */
    val radiusMd: Dp = 12.dp,
    /** MD3 shape：small */
    val radiusSm: Dp = 8.dp,
    val primaryButton: Dp = 48.dp,
    val secondaryButton: Dp = 40.dp,
    val heroSize: Dp = 220.dp,
    val heroStroke: Dp = 11.dp,
)

/**
 * MD3 配色角色 → 业务语义色。页面用 surface，卡片用 surfaceContainer，
 * 纯黑模式下页面纯黑、卡片保留一层深色容器以维持层次。
 */
fun chargeColorsFromScheme(scheme: ColorScheme, dark: Boolean, amoled: Boolean): ChargeColors {
    val background = if (dark && amoled) Color.Black else scheme.surface
    return ChargeColors(
        background = background,
        surface = if (dark && amoled) scheme.surfaceContainerLow else scheme.surfaceContainer,
        surfaceHigh = scheme.surfaceContainerHigh,
        surfaceStrong = scheme.surfaceContainerHighest,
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

private val BaseTypography = Typography()

fun chargeTypography() = ChargeTypography(
    display = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    ),
    largeTitle = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.Normal),
    title = BaseTypography.titleLarge.copy(fontWeight = FontWeight.Normal),
    headline = BaseTypography.titleMedium.copy(fontFeatureSettings = "tnum"),
    body = BaseTypography.bodyLarge,
    label = BaseTypography.labelLarge.copy(fontFeatureSettings = "tnum"),
    caption = BaseTypography.bodySmall,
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
