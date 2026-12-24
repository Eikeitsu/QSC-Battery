package com.qsc.battery.ui.design.charge

import androidx.compose.material3.ColorScheme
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

@Immutable
data class ChargeColors(
    val background: Color,
    val surface: Color,
    val surfaceStrong: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val warn: Color,
    val success: Color,
    val stroke: Color,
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
    val pageHorizontal: Dp = 18.dp,
    val sectionGap: Dp = 14.dp,
    /** 状态栏 insets 之后，标题再略下沉 */
    val topBarTitleTop: Dp = 10.dp,
    /** 顶栏标题区自身底距（宜小；与正文的空隙交给 pageContentTop） */
    val topBarContentGap: Dp = 2.dp,
    /** 正文顶部相对顶栏的 padding（各页统一加在内容区） */
    val pageContentTop: Dp = 12.dp,
    /** 主 Tab 内容相对底栏顶边的呼吸 */
    val bottomBarContentGap: Dp = 18.dp,
    val radiusLg: Dp = 20.dp,
    val radiusMd: Dp = 14.dp,
    val radiusSm: Dp = 10.dp,
    val primaryButton: Dp = 50.dp,
    val secondaryButton: Dp = 44.dp,
    val heroSize: Dp = 220.dp,
    val heroStroke: Dp = 11.dp,
)

fun chargeLightColors(accent: Color) = ChargeColors(
    background = Color(0xFFF3F6F4),
    surface = Color(0xFFFFFFFF),
    surfaceStrong = Color(0xFFE7EFEA),
    ink = Color(0xFF111D17),
    muted = Color(0xFF5A6D64),
    accent = accent,
    onAccent = Color.White,
    danger = Color(0xFFB3261E),
    warn = Color(0xFFB86E00),
    success = Color(0xFF197A46),
    stroke = Color(0x12111D17),
    scrimTop = Color(0xFFF3F6F4),
)

fun chargeDarkColors(accent: Color, amoled: Boolean) = ChargeColors(
    background = if (amoled) Color.Black else Color(0xFF0C120F),
    surface = if (amoled) Color(0xFF131615) else Color(0xFF151E1A),
    surfaceStrong = if (amoled) Color(0xFF1D2421) else Color(0xFF1E2A24),
    ink = Color(0xFFE8F0EC),
    muted = Color(0xFF96AAA0),
    accent = accent,
    onAccent = Color.White,
    danger = Color(0xFFFF8A80),
    warn = Color(0xFFFFB74D),
    success = Color(0xFF6FCF97),
    stroke = Color(0x22E8F0EC),
    scrimTop = if (amoled) Color.Black else Color(0xFF0C120F),
)

/**
 * MD3 动态取色：页面底色、卡片、文字层级与描边都取自色板的色调层级，整页随主色带上同一色相。
 * 浅色下页面比卡片略深，深色下卡片比页面略亮，保持卡片的层次感。
 */
fun chargeColorsFromScheme(scheme: ColorScheme, dark: Boolean, amoled: Boolean): ChargeColors {
    val base = if (dark) chargeDarkColors(scheme.primary, amoled) else chargeLightColors(scheme.primary)
    val background = when {
        dark && amoled -> Color.Black
        dark -> scheme.surface
        else -> scheme.surfaceContainer
    }
    return base.copy(
        background = background,
        surface = when {
            dark && amoled -> scheme.surfaceContainerLow
            dark -> scheme.surfaceContainer
            else -> scheme.surfaceContainerLowest
        },
        surfaceStrong = scheme.surfaceContainerHighest,
        ink = scheme.onSurface,
        muted = scheme.onSurfaceVariant,
        onAccent = scheme.onPrimary,
        danger = scheme.error,
        stroke = scheme.outlineVariant.copy(alpha = if (dark) 0.45f else 0.6f),
        scrimTop = background,
    )
}

fun chargeTypography() = ChargeTypography(
    display = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 54.sp,
        lineHeight = 58.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    ),
    largeTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    title = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
    ),
    headline = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontFeatureSettings = "tnum",
    ),
    body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    label = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    ),
    caption = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
    ),
)

val LocalChargeColors = staticCompositionLocalOf { chargeLightColors(Color(0xFF0B6E4F)) }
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
