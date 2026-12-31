package com.qsc.battery.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.qsc.battery.ui.design.charge.ChargeThemeProvider
import com.qsc.battery.ui.design.charge.chargeColorsFromMiuix
import com.qsc.battery.ui.design.charge.chargeColorsFromScheme
import com.qsc.battery.ui.design.charge.chargeDimensFor
import com.qsc.battery.ui.design.charge.chargeTypographyFromMaterial
import com.qsc.battery.ui.design.charge.miuixSurfaceTones
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

val LocalColorMode = staticCompositionLocalOf { ColorMode.SYSTEM }

/** 系统壁纸取色仅 Android 12+ 提供。 */
val wallpaperColorSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

fun supportsSpec2025(style: PaletteStyle): Boolean = when (style) {
    PaletteStyle.TonalSpot, PaletteStyle.Neutral, PaletteStyle.Vibrant, PaletteStyle.Expressive -> true
    else -> false
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QscTheme(
    settings: ThemeSettings,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val mode = settings.colorMode
    val dark = when {
        mode.isSystem -> isSystemInDarkTheme()
        mode.isDark -> true
        else -> false
    }
    val amoled = dark && settings.pureBlack

    LaunchedEffect(
        settings.uiStyle,
        settings.colorMode,
        settings.pureBlack,
        settings.dynamicColor,
        settings.keyColor,
    ) {
        ThemeBootGuard.markThemeReady(context)
    }

    val seed = Color(settings.keyColor)
    val style = runCatching {
        PaletteStyle.valueOf(settings.paletteStyle.wire)
    }.getOrDefault(PaletteStyle.TonalSpot)
    val specVersion = if (settings.colorSpec == "SPEC_2025" && supportsSpec2025(style)) {
        ColorSpec.SpecVersion.SPEC_2025
    } else {
        ColorSpec.SpecVersion.SPEC_2021
    }
    val seedScheme = rememberDynamicColorScheme(
        seedColor = seed,
        isDark = dark,
        isAmoled = amoled,
        style = style,
        specVersion = specVersion,
    )
    val baseScheme = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        seedScheme
    }
    val scheme = if (amoled) {
        baseScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
        )
    } else {
        baseScheme
    }

    val systemDensity = LocalDensity.current
    val scaledDensity = remember(systemDensity, settings.uiScale) {
        Density(systemDensity.density * settings.uiScale, systemDensity.fontScale)
    }

    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalColorMode provides mode,
        LocalUiStyle provides settings.uiStyle,
        LocalBottomBarStyle provides settings.bottomBarStyle,
        LocalEnableBlur provides (settings.enableBlur && settings.uiStyle == UiStyle.Miuix),
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            shapes = MaterialShapes,
            typography = Typography(),
        ) {
            when (settings.uiStyle) {
                UiStyle.Material -> {
                    val colors = chargeColorsFromScheme(scheme, dark = dark, amoled = amoled)
                    ChargeThemeProvider(
                        colors = colors,
                        typography = chargeTypographyFromMaterial(MaterialTheme.typography),
                        dimens = chargeDimensFor(miuix = false),
                        content = content,
                    )
                }

                UiStyle.Miuix -> {
                    MiuixThemeBranch(
                        settings = settings,
                        seed = seed,
                        dark = dark,
                        amoled = amoled,
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixThemeBranch(
    settings: ThemeSettings,
    seed: Color,
    dark: Boolean,
    amoled: Boolean,
    content: @Composable () -> Unit,
) {
    val miuixMode = when {
        settings.colorMode.isSystem -> ColorSchemeMode.MonetSystem
        settings.colorMode.isDark -> ColorSchemeMode.MonetDark
        else -> ColorSchemeMode.MonetLight
    }
    val miuixKey = if (settings.dynamicColor && wallpaperColorSupported) null else seed
    val miuixSpec = if (settings.colorSpec == "SPEC_2025") {
        ThemeColorSpec.Spec2025
    } else {
        ThemeColorSpec.Spec2021
    }
    val miuixPalette = runCatching {
        ThemePaletteStyle.valueOf(settings.paletteStyle.wire)
    }.getOrDefault(ThemePaletteStyle.TonalSpot)
    val controller = remember(miuixMode, miuixKey, miuixSpec, miuixPalette, dark) {
        ThemeController(
            colorSchemeMode = miuixMode,
            keyColor = miuixKey,
            colorSpec = miuixSpec,
            paletteStyle = miuixPalette,
            isDark = dark,
        )
    }
    MiuixTheme(controller = controller) {
        val themed = miuixSurfaceTones(MiuixTheme.colorScheme, dark = dark, amoled = amoled)
        val chargeColors = chargeColorsFromMiuix(themed, dark = dark, amoled = amoled)
        MiuixTheme(colors = themed) {
            ChargeThemeProvider(
                colors = chargeColors,
                dimens = chargeDimensFor(miuix = true),
                content = content,
            )
        }
    }
}

/** Material 3 外形 token：extraSmall 4 / small 8 / medium 12 / large 16 / extraLarge 28。 */
private val MaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
