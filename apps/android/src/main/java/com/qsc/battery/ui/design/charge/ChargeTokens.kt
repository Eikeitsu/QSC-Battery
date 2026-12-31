package com.qsc.battery.ui.design.charge

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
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
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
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
    /** 卡片内的次级容器 */
    val surfaceHigh: Color,
    /** 对话框、底部抽屉等浮层底色 */
    val overlay: Color,
    /** 常规底栏与悬浮底栏底色 */
    val bar: Color,
    val floatingBar: Color,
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
    val sectionGap: Dp = 20.dp,
    val topBarTitleTop: Dp = 10.dp,
    val topBarContentGap: Dp = 2.dp,
    val pageContentTop: Dp = 8.dp,
    val bottomBarContentGap: Dp = 20.dp,
    val radiusXl: Dp = 28.dp,
    val radiusLg: Dp = 16.dp,
    val radiusMd: Dp = 12.dp,
    val radiusSm: Dp = 8.dp,
    val primaryButton: Dp = 48.dp,
    val secondaryButton: Dp = 40.dp,
    val heroSize: Dp = 220.dp,
    val heroStroke: Dp = 11.dp,
)

/**
 * MD3 配色角色 → 业务语义色。
 * 浅色页面用 surfaceContainer，卡片与底栏用更亮的 surfaceBright，拉开层次。
 * 深色卡片逐级提亮。纯黑模式页面为黑。
 */
fun chargeColorsFromScheme(scheme: ColorScheme, dark: Boolean, amoled: Boolean): ChargeColors {
    val background = when {
        dark && amoled -> Color.Black
        else -> scheme.surfaceContainer
    }
    val surface = when {
        dark && amoled -> scheme.surfaceContainerLow
        else -> scheme.surfaceBright
    }
    val surfaceHigh = when {
        dark && amoled -> scheme.surfaceContainer
        !dark -> scheme.surfaceContainer
        else -> scheme.surfaceContainerHigh
    }
    val overlay = if (dark && amoled) scheme.surfaceContainer else scheme.surfaceContainerHigh
    val bar = when {
        dark && amoled -> scheme.surfaceContainerLow
        dark -> overlay
        else -> surface
    }
    val surfaceStrong = when {
        dark && amoled -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerHighest
    }
    return ChargeColors(
        background = background,
        surface = surface,
        surfaceHigh = surfaceHigh,
        overlay = overlay,
        bar = bar,
        floatingBar = bar,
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
        warn = scheme.tertiary,
        success = if (dark) Color(0xFF7DD99E) else Color(0xFF1B6D3F),
        stroke = scheme.outlineVariant,
        outline = scheme.outline,
        scrimTop = background,
    )
}

/** HyperOS 页面与卡片拉开层次：浅色卡片更亮，深色卡片逐级提亮。 */
fun miuixSurfaceTones(miuix: Colors, dark: Boolean, amoled: Boolean): Colors {
    if (amoled) {
        return miuix.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceVariant = Color(0xFF050505),
            surfaceContainer = Color(0xFF0C0C0C),
            surfaceContainerHigh = Color(0xFF111111),
            surfaceContainerHighest = Color(0xFF171717),
        )
    }
    val page = miuix.surfaceContainer
    val card = if (dark) miuix.surfaceContainerHighest else miuix.surface
    return miuix.copy(
        background = page,
        surface = page,
        surfaceContainer = card,
    )
}

/** HyperOS（miuix）配色方案 → 业务语义色。调用前应先套 [miuixSurfaceTones]。 */
fun chargeColorsFromMiuix(miuix: Colors, dark: Boolean, amoled: Boolean): ChargeColors {
    val background = if (dark && amoled) Color.Black else miuix.background
    return ChargeColors(
        background = background,
        surface = miuix.surfaceContainer,
        surfaceHigh = miuix.surfaceContainerHigh,
        overlay = miuix.surfaceContainerHigh,
        bar = miuix.surfaceContainer,
        floatingBar = miuix.surfaceContainer,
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

private val MonoTypography = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 18.sp,
)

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
    title = base.titleLarge.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
    headline = base.titleMedium.copy(fontFeatureSettings = "tnum"),
    body = base.bodyLarge.copy(letterSpacing = 0.2.sp),
    label = base.labelLarge.copy(fontFeatureSettings = "tnum"),
    caption = base.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.2.sp),
    mono = MonoTypography,
)

/** Material 3：按系统角色映射字号，列表标题用 bodyLarge，辅助说明用 bodyMedium。 */
fun chargeTypographyFromMaterial(base: Typography) = ChargeTypography(
    display = base.displaySmall.copy(fontFeatureSettings = "tnum"),
    largeTitle = base.headlineLarge,
    title = base.titleLarge,
    headline = base.titleMedium,
    body = base.bodyLarge,
    label = base.labelLarge,
    caption = base.bodyMedium,
    mono = MonoTypography,
)

val LocalChargeColors = staticCompositionLocalOf {
    chargeColorsFromScheme(lightColorScheme(), dark = false, amoled = false)
}
val LocalChargeTypography = staticCompositionLocalOf { chargeTypography() }
val LocalChargeDimens = staticCompositionLocalOf { ChargeDimens() }

/** HyperOS 页边距更紧，卡片圆角更大。 */
fun chargeDimensFor(miuix: Boolean) = if (miuix) {
    ChargeDimens(pageHorizontal = 12.dp, sectionGap = 12.dp, radiusLg = 20.dp, radiusXl = 24.dp)
} else {
    ChargeDimens(
        pageHorizontal = 16.dp,
        sectionGap = 20.dp,
        radiusXl = 28.dp,
        radiusLg = 20.dp,
        radiusMd = 16.dp,
        radiusSm = 12.dp,
    )
}

object ChargeTheme {
    val colors: ChargeColors
        @Composable get() = LocalChargeColors.current
    val typography: ChargeTypography
        @Composable get() = LocalChargeTypography.current
    val dimens: ChargeDimens
        @Composable get() = LocalChargeDimens.current
}

/** Material 3 用系统标题字号，HyperOS 用业务标题字号。 */
@Composable
fun chargeTitleTextStyle(): TextStyle = if (LocalUiStyle.current == UiStyle.Material) {
    MaterialTheme.typography.titleLarge
} else {
    ChargeTheme.typography.title
}

/** Material 3 用系统正文字号，HyperOS 用业务正文字号。 */
@Composable
fun chargeBodyTextStyle(): TextStyle = if (LocalUiStyle.current == UiStyle.Material) {
    MaterialTheme.typography.bodyLarge
} else {
    ChargeTheme.typography.body
}

/** Material 3 用系统标签字号，HyperOS 用业务标签字号。 */
@Composable
fun chargeLabelTextStyle(): TextStyle = if (LocalUiStyle.current == UiStyle.Material) {
    MaterialTheme.typography.labelLarge
} else {
    ChargeTheme.typography.label
}

/** Material 3 用系统辅助字号，HyperOS 用业务说明字号。 */
@Composable
fun chargeCaptionTextStyle(): TextStyle = if (LocalUiStyle.current == UiStyle.Material) {
    MaterialTheme.typography.bodyMedium
} else {
    ChargeTheme.typography.caption
}
