package com.qsc.battery.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeLargeTopBarPage
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeSection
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

            Text(
                text = t("android.appearance.color_mode"),
                style = ChargeTheme.typography.label,
                color = ChargeTheme.colors.accent,
                fontWeight = FontWeight.SemiBold,
            )

            val modes = listOf(
                ColorMode.SYSTEM to t("android.appearance.mode.system"),
                ColorMode.LIGHT to t("android.appearance.mode.light"),
                ColorMode.DARK to t("android.appearance.mode.dark"),
                ColorMode.DARK_AMOLED to t("android.appearance.mode.amoled"),
            )
            modes.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { (mode, label) ->
                        val selected = settings.colorMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(72.dp)
                                .clip(RoundedCornerShape(ChargeTheme.dimens.radiusMd))
                                .background(
                                    if (selected) {
                                        ChargeTheme.colors.accent.copy(alpha = 0.12f)
                                    } else {
                                        ChargeTheme.colors.surface
                                    },
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        ChargeTheme.colors.accent
                                    } else {
                                        ChargeTheme.colors.stroke
                                    },
                                    shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd),
                                )
                                .clickable {
                                    scope.launch { container.settingsRepository.setColorMode(mode) }
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = label,
                                style = ChargeTheme.typography.label,
                                color = ChargeTheme.colors.ink,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }

            ChargeSection {
                ChargeToggleRow(
                    title = t("android.appearance.dynamic_color"),
                    checked = settings.dynamicColor,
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

            Text(
                text = t("android.appearance.charge_animation"),
                style = ChargeTheme.typography.label,
                color = ChargeTheme.colors.accent,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = t("android.appearance.charge_animation_summary"),
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
            )

            ChargeSection {
                ChargeListRow(
                    title = t("android.appearance.charge_animation_style"),
                    summary = chargeAnimSummary(settings.chargeAnim),
                    onClick = { showAnimSheet = true },
                )
            }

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
