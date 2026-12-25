package com.qsc.battery.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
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
    // 任何模式都用完整的 MD3 色调方案：壁纸取色开启且系统支持时取自壁纸，否则由种子色生成
    val baseScheme = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        seedScheme
    }
    val scheme = if (amoled) {
        baseScheme.copy(background = Color.Black, surface = Color.Black)
    } else {
        baseScheme
    }
    val colors = chargeColorsFromScheme(scheme, dark = dark, amoled = amoled)

    CompositionLocalProvider(LocalColorMode provides mode) {
        MaterialTheme(colorScheme = scheme) {
            ChargeThemeProvider(colors = colors, content = content)
        }
    }
}
