package com.qsc.battery.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme
import com.qsc.battery.ui.design.charge.ChargeThemeProvider
import com.qsc.battery.ui.design.charge.chargeColorsFromScheme
import com.qsc.battery.ui.design.charge.chargeDarkColors
import com.qsc.battery.ui.design.charge.chargeLightColors

val LocalColorMode = staticCompositionLocalOf { ColorMode.SYSTEM }

/** 系统壁纸取色仅 Android 12+ 提供。 */
val wallpaperColorSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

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
    val amoled = mode.isAmoled && dark

    LaunchedEffect(settings.colorMode, settings.dynamicColor, settings.keyColor) {
        ThemeBootGuard.markThemeReady(context)
    }

    val seed = Color(settings.keyColor)
    val style = runCatching {
        PaletteStyle.valueOf(settings.paletteStyle.wire)
    }.getOrDefault(PaletteStyle.TonalSpot)
    val seedScheme = rememberDynamicColorScheme(
        seedColor = seed,
        isDark = dark,
        isAmoled = amoled,
        style = style,
    )
    val dynamic = settings.dynamicColor
    val scheme = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        seedScheme
    }

    // 动态取色：整套 MD3 色调层级；关闭时保持中性底色 + 种子色强调
    val colors = when {
        dynamic -> chargeColorsFromScheme(scheme, dark = dark, amoled = amoled)
        dark -> chargeDarkColors(accent = seed, amoled = mode.isAmoled)
        else -> chargeLightColors(accent = seed)
    }

    val m3 = when {
        dynamic -> scheme.copy(
            background = colors.background,
            surface = if (amoled) colors.background else scheme.surface,
        )

        dark -> darkColorScheme(
            primary = seed,
            background = colors.background,
            surface = colors.surface,
            onPrimary = colors.onAccent,
            onBackground = colors.ink,
            onSurface = colors.ink,
        )

        else -> lightColorScheme(
            primary = seed,
            background = colors.background,
            surface = colors.surface,
            onPrimary = colors.onAccent,
            onBackground = colors.ink,
            onSurface = colors.ink,
        )
    }

    CompositionLocalProvider(LocalColorMode provides mode) {
        MaterialTheme(colorScheme = m3) {
            ChargeThemeProvider(colors = colors, content = content)
        }
    }
}
