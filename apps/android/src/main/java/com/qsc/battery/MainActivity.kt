package com.qsc.battery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.ui.LaunchSplash
import com.qsc.battery.ui.QscAppRoot
import com.qsc.battery.ui.theme.ColorMode
import com.qsc.battery.ui.theme.QscTheme
import com.qsc.battery.ui.theme.ThemeBootGuard
import com.qsc.battery.ui.theme.ThemeSettings
import com.qsc.battery.ui.theme.UiScale
import com.qsc.battery.ui.theme.UiStyle

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeBootGuard.onProcessStart(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = Color.Transparent.toArgb(),
                darkScrim = Color.Transparent.toArgb(),
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = Color.Transparent.toArgb(),
                darkScrim = Color.Transparent.toArgb(),
            ),
        )
        val container = (application as QscApp).container
        val forceSafe = ThemeBootGuard.consumeSafeMode(this)
        setContent {
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = ThemeSettings(),
            )
            val messages by container.localeRepository.messages.collectAsStateWithLifecycle()
            val effective = remember(settings, forceSafe) {
                if (forceSafe) ThemeBootGuard.safeSettings(settings) else settings
            }
            val dark = when {
                effective.colorMode.isSystem -> isSystemInDarkTheme()
                effective.colorMode.isDark -> true
                else -> false
            }
            DisposableEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
                onDispose { }
            }
            QscTheme(settings = effective) {
                DisposableEffect(Unit) {
                    ThemeBootGuard.markThemeReady(this@MainActivity)
                    onDispose { }
                }
                LaunchedEffect(forceSafe) {
                    if (forceSafe) {
                        container.settingsRepository.setUiStyle(UiStyle.Material)
                        container.settingsRepository.setColorMode(ColorMode.SYSTEM)
                        container.settingsRepository.setPureBlack(false)
                        container.settingsRepository.setDynamicColor(false)
                        container.settingsRepository.setUiScale(UiScale.DEFAULT)
                    }
                }
                LaunchedEffect(container) {
                    container.root.isRootAvailable()
                    container.localeRepository.refresh()
                }
                CompositionLocalProvider(LocalI18nMessages provides messages) {
                    var showSplash by rememberSaveable { mutableStateOf(true) }
                    Box(modifier = Modifier.fillMaxSize()) {
                        QscAppRoot(container = container)
                        if (showSplash) {
                            LaunchSplash(onFinished = { showSplash = false })
                        }
                    }
                }
            }
        }
    }
}
