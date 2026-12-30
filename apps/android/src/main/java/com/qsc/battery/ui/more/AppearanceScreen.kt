package com.qsc.battery.ui.more

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CallToAction
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SwipeLeft
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePickerRow
import com.qsc.battery.ui.design.charge.ChargeScrollSubpage
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeSectionHeader
import com.qsc.battery.ui.design.charge.ChargeSegmented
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

        if (isMiuix) {
            AppearanceMiuixColorSection(
                settings = settings,
                dark = dark,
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
                onToggleSpec2025 = { use2025 ->
                    val spec = if (use2025) "SPEC_2025" else "SPEC_2021"
                    scope.launch { container.settingsRepository.setColorSpec(spec) }
                },
                onPureBlackChange = {
                    scope.launch { container.settingsRepository.setPureBlack(it) }
                },
            )
        } else {
            AppearanceMaterialColorSection(
                settings = settings,
                dark = dark,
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
                onToggleSpec2025 = { use2025 ->
                    val spec = if (use2025) "SPEC_2025" else "SPEC_2021"
                    scope.launch { container.settingsRepository.setColorSpec(spec) }
                },
                onPureBlackChange = {
                    scope.launch { container.settingsRepository.setPureBlack(it) }
                },
            )
        }

        AppearanceUiStyleSection(
            selected = settings.uiStyle,
            onSelect = { style ->
                scope.launch { container.settingsRepository.setUiStyle(style) }
            },
        )

        AppearanceDisplaySection(
            uiScale = settings.uiScale,
            alternativeIcon = settings.alternativeIcon,
            enableBlur = settings.enableBlur,
            showBlur = isMiuix,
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
            ChargePickerRow(
                title = t("android.appearance.bottom_bar_label"),
                options = listOf(
                    BottomBarStyle.Docked to t("android.appearance.bottom_bar.docked"),
                    BottomBarStyle.Floating to t("android.appearance.bottom_bar.floating"),
                ),
                selected = settings.bottomBarStyle,
                leadingIcon = Icons.Outlined.CallToAction,
                onSelect = { style ->
                    scope.launch { container.settingsRepository.setBottomBarStyle(style) }
                },
            )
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

    if (showAnimSheet) {
        ChargeAnimConfigSheet(
            config = settings.chargeAnim,
            onChange = { next ->
                scope.launch { container.settingsRepository.setChargeAnim(next) }
            },
            onDismiss = { showAnimSheet = false },
        )
    }
}

@Composable
private fun AppearanceMaterialColorSection(
    settings: ThemeSettings,
    dark: Boolean,
    onSetColorMode: (ColorMode) -> Unit,
    onSelectWallpaper: () -> Unit,
    onSelectSeed: (Int) -> Unit,
    onSelectPaletteStyle: (PaletteStyleName) -> Unit,
    onToggleSpec2025: (Boolean) -> Unit,
    onPureBlackChange: (Boolean) -> Unit,
) {
    val wallpaperOn = settings.dynamicColor && wallpaperColorSupported
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChargeSectionHeader(
            title = t("android.appearance.palette_title"),
            note = when {
                !wallpaperColorSupported -> null
                wallpaperOn -> t("android.appearance.palette.wallpaper")
                else -> t("android.appearance.palette.wallpaper_hint")
            },
        )
        PaletteSwatchRow(
            settings = settings,
            dark = dark,
            onSelectWallpaper = onSelectWallpaper,
            onSelectSeed = onSelectSeed,
        )
    }

    val modes = listOf(
        ColorMode.SYSTEM to t("android.appearance.mode.system"),
        ColorMode.LIGHT to t("android.appearance.mode.light"),
        ColorMode.DARK to t("android.appearance.mode.dark"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChargeSectionHeader(title = t("android.appearance.color_mode"))
        ChargeSegmented(
            options = modes.map { it.second },
            icons = listOf(Icons.Outlined.BrightnessAuto, Icons.Outlined.LightMode, Icons.Outlined.DarkMode),
            selectedIndex = modes.indexOfFirst { it.first == settings.colorMode }.coerceAtLeast(0),
            onSelect = { index -> onSetColorMode(modes[index].first) },
        )
        ChargeSection {
            PaletteOptionRows(
                settings = settings,
                styleIcon = Icons.Outlined.Colorize,
                specIcon = Icons.Outlined.Tune,
                onSelectPaletteStyle = onSelectPaletteStyle,
                onToggleSpec2025 = onToggleSpec2025,
            )
            ChargeToggleRow(
                title = t("android.appearance.pure_black"),
                checked = settings.pureBlack,
                summary = t("android.appearance.pure_black_summary"),
                leadingIcon = Icons.Outlined.Contrast,
                onCheckedChange = onPureBlackChange,
            )
        }
    }
}

@Composable
private fun AppearanceMiuixColorSection(
    settings: ThemeSettings,
    dark: Boolean,
    onSetColorMode: (ColorMode) -> Unit,
    onSelectWallpaper: () -> Unit,
    onSelectSeed: (Int) -> Unit,
    onSelectPaletteStyle: (PaletteStyleName) -> Unit,
    onToggleSpec2025: (Boolean) -> Unit,
    onPureBlackChange: (Boolean) -> Unit,
) {
    val wallpaperOn = settings.dynamicColor && wallpaperColorSupported
    ChargeSection(title = t("android.appearance.color_mode")) {
        ChargeToggleRow(
            title = t("android.appearance.mode.system"),
            checked = settings.colorMode.isSystem,
            leadingIcon = Icons.Outlined.BrightnessAuto,
            onCheckedChange = { followSystem ->
                val next = if (followSystem) {
                    ColorMode.SYSTEM
                } else if (dark) {
                    ColorMode.DARK
                } else {
                    ColorMode.LIGHT
                }
                onSetColorMode(next)
            },
        )
        if (!settings.colorMode.isSystem) {
            ChargePickerRow(
                title = t("android.appearance.color_mode"),
                options = listOf(
                    ColorMode.LIGHT to t("android.appearance.mode.light"),
                    ColorMode.DARK to t("android.appearance.mode.dark"),
                ),
                selected = if (settings.colorMode.isDark) ColorMode.DARK else ColorMode.LIGHT,
                leadingIcon = if (settings.colorMode.isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                onSelect = onSetColorMode,
            )
        }
        ChargeToggleRow(
            title = t("android.appearance.palette.wallpaper"),
            checked = wallpaperOn,
            summary = t("android.appearance.palette.wallpaper_summary"),
            leadingIcon = Icons.Outlined.Colorize,
            enabled = wallpaperColorSupported,
            onCheckedChange = { enabled ->
                if (enabled) onSelectWallpaper() else onSelectSeed(settings.keyColor)
            },
        )
    }

    if (!wallpaperOn) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChargeSectionHeader(title = t("android.appearance.palette_title"))
            PaletteSwatchRow(
                settings = settings,
                dark = dark,
                onSelectWallpaper = onSelectWallpaper,
                onSelectSeed = onSelectSeed,
            )
        }
    }
    ChargeSection {
        PaletteOptionRows(
            settings = settings,
            styleIcon = Icons.Outlined.Tune,
            specIcon = Icons.Outlined.Tune,
            onSelectPaletteStyle = onSelectPaletteStyle,
            onToggleSpec2025 = onToggleSpec2025,
        )
        ChargeToggleRow(
            title = t("android.appearance.pure_black"),
            checked = settings.pureBlack,
            summary = t("android.appearance.pure_black_summary"),
            leadingIcon = Icons.Outlined.Contrast,
            onCheckedChange = onPureBlackChange,
        )
    }
}

@Composable
private fun AppearanceUiStyleSection(
    selected: UiStyle,
    onSelect: (UiStyle) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChargeSectionHeader(title = t("android.appearance.ui_style_section"))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            UiStyleOptionCard(
                title = t("android.appearance.ui_style.material"),
                subtitle = t("android.appearance.ui_style.material_desc"),
                icon = Icons.Outlined.Widgets,
                selected = selected == UiStyle.Material,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = { onSelect(UiStyle.Material) },
            )
            UiStyleOptionCard(
                title = t("android.appearance.ui_style.miuix"),
                subtitle = t("android.appearance.ui_style.miuix_desc"),
                icon = Icons.Outlined.Layers,
                selected = selected == UiStyle.Miuix,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = { onSelect(UiStyle.Miuix) },
            )
        }
    }
}
