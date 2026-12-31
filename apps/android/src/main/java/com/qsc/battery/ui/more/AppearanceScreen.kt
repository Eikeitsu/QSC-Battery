package com.qsc.battery.ui.more

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CallToAction
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SwipeLeft
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePickerRow
import com.qsc.battery.ui.design.charge.ChargeRadioRow
import com.qsc.battery.ui.design.charge.ChargeScrollSubpage
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeSectionHeader
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.theme.BottomBarStyle
import com.qsc.battery.ui.theme.ColorMode
import com.qsc.battery.ui.theme.PaletteStyleName
import com.qsc.battery.ui.theme.ThemeSettings
import com.qsc.battery.ui.theme.UiStyle
import com.qsc.battery.ui.theme.wallpaperColorSupported
import kotlinx.coroutines.launch

@Composable
fun AppearanceScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = ThemeSettings(),
    )
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showAnimSheet by remember { mutableStateOf(false) }
    val isMiuix = settings.uiStyle == UiStyle.Miuix

    val dark = when {
        settings.colorMode.isSystem -> isSystemInDarkTheme()
        settings.colorMode.isDark -> true
        else -> false
    }

    ChargeScrollSubpage(
        title = t("android.appearance.title"),
        onBack = onBack,
    ) {
        AppearanceLivePreviewCard(settings = settings)

        ChargeSection(title = t("android.appearance.ui_style_section")) {
            ChargeRadioRow(
                title = t("android.appearance.ui_style.material"),
                summary = t("android.appearance.ui_style.material_desc"),
                selected = settings.uiStyle == UiStyle.Material,
                onClick = { scope.launch { container.settingsRepository.setUiStyle(UiStyle.Material) } },
            )
            ChargeRadioRow(
                title = t("android.appearance.ui_style.miuix"),
                summary = t("android.appearance.ui_style.miuix_desc"),
                selected = settings.uiStyle == UiStyle.Miuix,
                onClick = { scope.launch { container.settingsRepository.setUiStyle(UiStyle.Miuix) } },
            )
            ChargeToggleRow(
                title = t("android.appearance.bottom_bar.floating"),
                summary = t("android.appearance.bottom_bar.floating_summary"),
                checked = settings.bottomBarStyle == BottomBarStyle.Floating,
                leadingIcon = Icons.Outlined.CallToAction,
                onCheckedChange = { floating ->
                    val style = if (floating) BottomBarStyle.Floating else BottomBarStyle.Docked
                    scope.launch { container.settingsRepository.setBottomBarStyle(style) }
                },
            )
        }

        AppearanceColorSection(
            settings = settings,
            dark = dark,
            isMiuix = isMiuix,
            onSetColorMode = { mode ->
                scope.launch { container.settingsRepository.setColorMode(mode) }
            },
            onSelectWallpaper = {
                scope.launch { container.settingsRepository.setDynamicColor(true) }
            },
            onSelectSeed = { seed ->
                scope.launch { container.settingsRepository.selectSeedColor(seed) }
            },
            onSelectPaletteStyle = { style ->
                scope.launch { container.settingsRepository.setPaletteStyle(style) }
            },
            onColorSpecChange = { spec ->
                scope.launch { container.settingsRepository.setColorSpec(spec) }
            },
            onPureBlackChange = {
                scope.launch { container.settingsRepository.setPureBlack(it) }
            },
            onDynamicColorChange = { enabled ->
                if (enabled) {
                    scope.launch { container.settingsRepository.setDynamicColor(true) }
                } else {
                    scope.launch { container.settingsRepository.selectSeedColor(settings.keyColor) }
                }
            },
        )

        AppearanceDisplaySection(
            uiScale = settings.uiScale,
            alternativeIcon = settings.alternativeIcon,
            enableBlur = settings.enableBlur,
            showBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
            onUiScaleChange = { scale ->
                scope.launch { container.settingsRepository.setUiScale(scale) }
            },
            onAlternativeIconChange = { enabled ->
                scope.launch { container.settingsRepository.setAlternativeIcon(enabled) }
            },
            onEnableBlurChange = { enabled ->
                scope.launch { container.settingsRepository.setEnableBlur(enabled) }
            },
        )

        ChargeSection(title = t("android.appearance.layout_section")) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ChargeToggleRow(
                    title = t("android.appearance.predictive_back"),
                    checked = settings.enablePredictiveBack,
                    summary = t("android.appearance.predictive_back_summary"),
                    leadingIcon = Icons.Outlined.SwipeLeft,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            container.settingsRepository.setEnablePredictiveBack(enabled)
                            (context as? Activity)?.recreate()
                        }
                    },
                )
            }
            ChargeListRow(
                title = t("android.appearance.charge_animation_style"),
                summary = chargeAnimSummary(settings.chargeAnim),
                leadingIcon = Icons.Outlined.BatteryChargingFull,
                showChevron = true,
                onClick = { showAnimSheet = true },
            )
            ChargeToggleRow(
                title = t("android.appearance.home_profile"),
                checked = settings.homeProfileSwitcher,
                summary = t("android.appearance.home_profile_summary"),
                leadingIcon = Icons.Outlined.FolderCopy,
                onCheckedChange = {
                    scope.launch { container.settingsRepository.setHomeProfileSwitcher(it) }
                },
            )
        }
    }

    ChargeAnimConfigSheet(
        show = showAnimSheet,
        config = settings.chargeAnim,
        onChange = { next ->
            scope.launch { container.settingsRepository.setChargeAnim(next) }
        },
        onDismiss = { showAnimSheet = false },
    )
}

@Composable
private fun AppearanceColorSection(
    settings: ThemeSettings,
    dark: Boolean,
    isMiuix: Boolean,
    onSetColorMode: (ColorMode) -> Unit,
    onSelectWallpaper: () -> Unit,
    onSelectSeed: (Int) -> Unit,
    onSelectPaletteStyle: (PaletteStyleName) -> Unit,
    onColorSpecChange: (String) -> Unit,
    onPureBlackChange: (Boolean) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
) {
    val wallpaperOn = settings.dynamicColor && wallpaperColorSupported
    val modeIcon = when (settings.colorMode) {
        ColorMode.SYSTEM -> Icons.Outlined.BrightnessAuto
        ColorMode.LIGHT -> Icons.Outlined.LightMode
        ColorMode.DARK -> Icons.Outlined.DarkMode
    }

    ChargeSection(title = t("android.appearance.color_section")) {
        ChargePickerRow(
            title = t("android.appearance.color_mode"),
            options = listOf(
                ColorMode.SYSTEM to t("android.appearance.mode.system"),
                ColorMode.LIGHT to t("android.appearance.mode.light"),
                ColorMode.DARK to t("android.appearance.mode.dark"),
            ),
            selected = settings.colorMode,
            leadingIcon = modeIcon,
            onSelect = onSetColorMode,
        )
        ChargeToggleRow(
            title = t("android.appearance.pure_black"),
            checked = settings.pureBlack,
            summary = t("android.appearance.pure_black_summary"),
            leadingIcon = Icons.Outlined.Contrast,
            onCheckedChange = onPureBlackChange,
        )
        ChargeToggleRow(
            title = t("android.appearance.palette.dynamic_color"),
            checked = wallpaperOn,
            summary = t("android.appearance.palette.wallpaper_summary"),
            leadingIcon = Icons.Outlined.Colorize,
            enabled = wallpaperColorSupported,
            onCheckedChange = onDynamicColorChange,
        )
        PaletteOptionRows(
            settings = settings,
            styleIcon = if (isMiuix) Icons.Outlined.Tune else Icons.Outlined.Colorize,
            specIcon = Icons.Outlined.Tune,
            onSelectPaletteStyle = onSelectPaletteStyle,
            onColorSpecChange = onColorSpecChange,
        )
    }

    if (!wallpaperOn) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChargeSectionHeader(title = t("android.appearance.palette_title"))
            ChargeSection {
                PaletteSwatchRow(
                    settings = settings,
                    dark = dark,
                    onSelectWallpaper = onSelectWallpaper,
                    onSelectSeed = onSelectSeed,
                    embedded = true,
                )
            }
        }
    }
}
