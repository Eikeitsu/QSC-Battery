package com.qsc.battery.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeLargeTopBarPage
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeSegmented
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.theme.ColorMode
import com.qsc.battery.ui.theme.ThemeSettings
import com.qsc.battery.ui.theme.wallpaperColorSupported
import kotlinx.coroutines.launch

@Composable
fun AppearanceScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenPalette: () -> Unit,
) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = ThemeSettings(),
    )
    val scope = rememberCoroutineScope()
    var showAnimSheet by remember { mutableStateOf(false) }

    ChargeLargeTopBarPage(title = t("android.appearance.title"), onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                .padding(
                    top = ChargeTheme.dimens.pageContentTop,
                    bottom = ChargeTheme.dimens.sectionGap,
                ),
            verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
        ) {
            Text(
                text = t("android.appearance.description"),
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
            )

            val modes = listOf(
                ColorMode.SYSTEM to t("android.appearance.mode.system"),
                ColorMode.LIGHT to t("android.appearance.mode.light"),
                ColorMode.DARK to t("android.appearance.mode.dark"),
                ColorMode.DARK_AMOLED to t("android.appearance.mode.amoled"),
            )
            ChargeSection(title = t("android.appearance.color_mode")) {
                ChargeSegmented(
                    options = modes.map { it.second },
                    selectedIndex = modes.indexOfFirst { it.first == settings.colorMode }.coerceAtLeast(0),
                    onSelect = { index ->
                        val mode = modes[index].first
                        scope.launch { container.settingsRepository.setColorMode(mode) }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
                ChargeDivider()
                ChargeToggleRow(
                    title = t("android.appearance.dynamic_color"),
                    checked = settings.dynamicColor && wallpaperColorSupported,
                    enabled = wallpaperColorSupported,
                    summary = if (wallpaperColorSupported) {
                        t("android.appearance.dynamic_color_summary")
                    } else {
                        t("android.appearance.dynamic_color_summary_seed")
                    },
                    onCheckedChange = {
                        scope.launch { container.settingsRepository.setDynamicColor(it) }
                    },
                )
            }

            ChargeSection(title = t("android.appearance.charge_animation")) {
                ChargeListRow(
                    title = t("android.appearance.charge_animation_style"),
                    summary = chargeAnimSummary(settings.chargeAnim),
                    onClick = { showAnimSheet = true },
                )
            }
            Text(
                text = t("android.appearance.charge_animation_summary"),
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            ChargeSection(title = t("android.config.more")) {
                ChargeListRow(
                    title = t("android.appearance.palette_title"),
                    summary = t("android.appearance.palette_summary"),
                    onClick = onOpenPalette,
                )
                ChargeDivider()
                ChargeToggleRow(
                    title = t("android.appearance.alternative_icon"),
                    checked = settings.alternativeIcon,
                    summary = t("android.appearance.alternative_icon_summary"),
                    onCheckedChange = {
                        scope.launch { container.settingsRepository.setAlternativeIcon(it) }
                    },
                )
                ChargeDivider()
                ChargeToggleRow(
                    title = t("android.appearance.dynamic_icon"),
                    checked = settings.dynamicBatteryIcon,
                    summary = t("android.appearance.dynamic_icon_summary"),
                    onCheckedChange = {
                        scope.launch { container.settingsRepository.setDynamicBatteryIcon(it) }
                    },
                )
                ChargeDivider()
                ChargeToggleRow(
                    title = t("android.appearance.home_profile"),
                    checked = settings.homeProfileSwitcher,
                    summary = t("android.appearance.home_profile_summary"),
                    onCheckedChange = {
                        scope.launch { container.settingsRepository.setHomeProfileSwitcher(it) }
                    },
                )
            }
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
