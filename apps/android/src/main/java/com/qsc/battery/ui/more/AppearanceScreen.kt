package com.qsc.battery.ui.more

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
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
    var showAnimSheet by remember { mutableStateOf(false) }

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
                onSelectWallpaper = {
                    scope.launch { container.settingsRepository.setDynamicColor(true) }
                },
                onSelectSeed = { seed ->
                    scope.launch { container.settingsRepository.selectSeedColor(seed) }
                },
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
                onSelect = { index ->
                    val mode = modes[index].first
                    scope.launch { container.settingsRepository.setColorMode(mode) }
                },
            )
            ChargeSection {
                if (!wallpaperOn) {
                    PaletteOptionRows(
                        settings = settings,
                        styleIcon = Icons.Outlined.Colorize,
                        specIcon = Icons.Outlined.Tune,
                        onSelectPaletteStyle = { style ->
                            scope.launch { container.settingsRepository.setPaletteStyle(style) }
                        },
                        onToggleSpec2025 = { use2025 ->
                            val spec = if (use2025) "SPEC_2025" else "SPEC_2021"
                            scope.launch { container.settingsRepository.setColorSpec(spec) }
                        },
                    )
                }
                ChargeToggleRow(
                    title = t("android.appearance.pure_black"),
                    checked = settings.pureBlack,
                    summary = t("android.appearance.pure_black_summary"),
                    leadingIcon = Icons.Outlined.Contrast,
                    onCheckedChange = {
                        scope.launch { container.settingsRepository.setPureBlack(it) }
                    },
                )
            }
        }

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
                    selected = settings.uiStyle == UiStyle.Material,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = {
                        scope.launch { container.settingsRepository.setUiStyle(UiStyle.Material) }
                    },
                )
                UiStyleOptionCard(
                    title = t("android.appearance.ui_style.miuix"),
                    subtitle = t("android.appearance.ui_style.miuix_desc"),
                    icon = Icons.Outlined.Layers,
                    selected = settings.uiStyle == UiStyle.Miuix,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = {
                        scope.launch { container.settingsRepository.setUiStyle(UiStyle.Miuix) }
                    },
                )
            }
        }

        AppearanceDisplaySection(
            uiScale = settings.uiScale,
            alternativeIcon = settings.alternativeIcon,
            onUiScaleChange = { scale ->
                scope.launch { container.settingsRepository.setUiScale(scale) }
            },
            onAlternativeIconChange = { enabled ->
                scope.launch { container.settingsRepository.setAlternativeIcon(enabled) }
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
