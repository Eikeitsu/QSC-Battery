package com.qsc.battery.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.BannerTone
import com.qsc.battery.ui.design.charge.ChargeBanner
import com.qsc.battery.ui.design.charge.ChargeHero
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeMetricRow
import com.qsc.battery.ui.design.charge.ChargeMetricSkeleton
import com.qsc.battery.ui.design.charge.ChargeScreen
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.ChargeTopBar
import com.qsc.battery.ui.design.charge.isActivelyCharging
import com.qsc.battery.ui.theme.ThemeSettings
import com.qsc.battery.ui.util.LifecycleResumePollEffect

@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenStrategy: () -> Unit,
) {
    val factory = remember(container) { AppViewModelFactory(container) }
    val vm: HomeViewModel = viewModel(factory = factory)
    val ui by vm.ui.collectAsStateWithLifecycle()
    val theme by container.settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = ThemeSettings(),
    )
    var showProfileSheet by remember { mutableStateOf(false) }

    LifecycleResumePollEffect(intervalMs = 8_000) { first ->
        vm.refresh(full = first)
    }

    val status = ui.status
    val conf = ui.conf
    val levelRaw = status.snapshot.level
    val levelPct = levelRaw.toFloatOrNull()?.div(100f)
    val levelText = if (levelRaw.isBlank()) "--%" else "$levelRaw%"
    val connectedLabel = t("android.home.power_connected")
    val rawStatus = status.snapshot.status.trim().lowercase()
    val chargeLabel = when {
        status.chargingStopped -> t("android.home.status.stopped")

        rawStatus in listOf("charging", "2") ->
            t(if (status.snapshot.powered) "android.home.status.charging" else "android.home.status.not_charging")

        rawStatus in listOf("full", "5") ->
            t(if (status.snapshot.powered) "android.home.status.full" else "android.home.status.not_charging")

        rawStatus in listOf("discharging", "3") ->
            t("android.home.status.not_charging")

        rawStatus in listOf("not charging", "not_charging", "4") ->
            t(if (status.snapshot.powered) "android.home.status.powering" else "android.home.status.not_charging")

        rawStatus in listOf("unknown", "1", "") ->
            t(if (status.snapshot.powered) "android.home.power_connected" else "android.home.status.unknown")

        status.snapshot.powered -> status.snapshot.status.ifBlank { connectedLabel }

        else -> t("android.home.status.not_charging")
    }
    val powerLabel = if (status.snapshot.powered) connectedLabel else t("android.home.power_disconnected")
    val stoppedLabel = t("android.home.status.stopped")
    val moduleReadyLabel = t("android.home.module_ready")
    val statusLine = buildString {
        append(powerLabel)
        append(" · ")
        append(chargeLabel)
        // 真拔线后 power_switch 可能仍短暂残留；未插电时不追加「停充中」，避免像还插着
        if (status.chargingStopped && status.snapshot.powered) {
            append(" · ")
            append(stoppedLabel)
        }
    }
    val charging = isActivelyCharging(
        status.snapshot.status,
        status.snapshot.powered,
        status.chargingStopped,
    )

    ChargeScreen(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            ChargeTopBar(
                title = t("app.name"),
                subtitle = t("android.home.subtitle"),
                actions = {
                    Text(
                        text = t("android.home.refresh"),
                        style = ChargeTheme.typography.label,
                        color = ChargeTheme.colors.accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { vm.refreshAsync(full = true) },
                    )
                },
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
        ) {
            when {
                !ui.bootstrapped -> ChargeMetricSkeleton()

                ui.rootSettled && !status.rootOk -> {
                    ChargeBanner(t("android.home.root_required"), BannerTone.Warn)
                }

                ui.rootSettled && !status.modulePresent -> {
                    ChargeBanner(t("android.home.module_missing"), BannerTone.Info)
                    ChargeSection(title = t("android.home.next_step")) {
                        ChargeListRow(
                            title = t("android.home.install_module"),
                            summary = t("android.home.install_module_summary"),
                            onClick = onOpenStrategy,
                        )
                    }
                }

                else -> {
                    ChargeHero(
                        levelText = levelText,
                        percent = levelPct,
                        statusLine = statusLine,
                        subtitle = status.version.ifBlank { moduleReadyLabel },
                        charging = charging,
                        currentUa = status.current,
                        anim = theme.chargeAnim,
                    )

                    if (theme.homeProfileSwitcher) {
                        HomeConfigProfileCard(
                            activeName = theme.activeConfigProfile.ifBlank { null },
                            onClick = { showProfileSheet = true },
                        )
                    }

                    ChargeSection {
                        ChargeToggleRow(
                            title = t("app.name"),
                            summary = t(
                                if (status.moduleOff) {
                                    "android.home.control_off"
                                } else {
                                    "android.home.control_running"
                                },
                            ),
                            checked = !status.moduleOff,
                            onCheckedChange = { enabled -> vm.setModuleEnabled(enabled) },
                        )
                    }

                    ChargeMetricRow(
                        listOf(
                            t("android.home.temperature") to formatTemp(status.snapshot.temp),
                            t("android.home.current") to formatUa(status.current),
                            t("android.home.voltage") to formatUv(status.voltage),
                        ),
                    )

                    ChargeSection(title = t("android.home.common_strategies")) {
                        ChargeListRow(
                            title = t("android.home.stop_resume"),
                            value = "${conf["power_stop"] ?: "--"}% → ${conf["power_start"] ?: "--"}%",
                            onClick = onOpenStrategy,
                        )
                        ChargeListRow(
                            title = t("android.home.temperature_stop"),
                            summary = if (conf["temperature_switch"] == "1") {
                                "${conf["temperature_switch_stop"] ?: "--"}°C / ${conf["temperature_switch_start"] ?: "--"}°C"
                            } else {
                                t("android.home.not_enabled")
                            },
                            onClick = onOpenStrategy,
                        )
                    }
                }
            }
        }
    }

    if (showProfileSheet) {
        HomeConfigProfileSheet(
            names = ui.configProfiles,
            selectedName = theme.activeConfigProfile.ifBlank { null },
            onSelect = { name ->
                vm.applyConfigProfile(name)
                showProfileSheet = false
            },
            onDismiss = { showProfileSheet = false },
        )
    }
}

private fun formatTemp(raw: String): String {
    val t = raw.toFloatOrNull() ?: return "--"
    val c = if (t > 200) t / 10f else t
    return String.format("%.1f°C", c)
}

private fun formatUa(raw: String): String {
    val ua = raw.toLongOrNull() ?: return "--"
    // 内核 current_now 充电多为负；界面约定：充电为正、放电为负（更直觉）
    val displayUa = -ua
    val a = kotlin.math.abs(displayUa) / 1_000_000.0
    return String.format("%s%.2fA", if (displayUa < 0) "-" else "", a)
}

private fun formatUv(raw: String): String {
    val uv = raw.toLongOrNull() ?: return "--"
    return String.format("%.2fV", uv / 1_000_000.0)
}
