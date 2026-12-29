package com.qsc.battery.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ElectricMeter
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.core.RootFailureKind
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeHero
import com.qsc.battery.ui.design.charge.ChargeHomeSkeleton
import com.qsc.battery.ui.design.charge.ChargeIconButton
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeMetricCards
import com.qsc.battery.ui.design.charge.ChargeMetricItem
import com.qsc.battery.ui.design.charge.ChargeMotion
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTabScaffold
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeThresholdBand
import com.qsc.battery.ui.design.charge.MetricTone
import com.qsc.battery.ui.design.charge.cardContainerColor
import com.qsc.battery.ui.design.charge.isActivelyCharging
import com.qsc.battery.ui.design.charge.rememberChargeHaptics
import com.qsc.battery.ui.theme.LocalBottomBarPadding
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.ThemeSettings
import com.qsc.battery.ui.theme.UiStyle
import com.qsc.battery.ui.util.LifecycleResumePollEffect
import com.qsc.battery.xposed.XpRuntime

private enum class HomePhase { Loading, RootMissing, ModuleMissing, Ready }

private enum class HomeRunState { Running, Paused, Error }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenStrategy: () -> Unit,
    onOpenUpdates: () -> Unit = {},
    onOpenXp: () -> Unit = {},
    onOpenDebug: () -> Unit = {},
    onOpenEvents: () -> Unit = {},
) {
    val context = LocalContext.current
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
    val phase = when {
        !ui.bootstrapped -> HomePhase.Loading
        ui.rootSettled && !status.rootOk -> HomePhase.RootMissing
        ui.rootSettled && !status.modulePresent -> HomePhase.ModuleMissing
        else -> HomePhase.Ready
    }
    val runState = if (phase == HomePhase.Ready) {
        when {
            status.failed -> HomeRunState.Error
            status.moduleOff -> HomeRunState.Paused
            else -> HomeRunState.Running
        }
    } else {
        null
    }
    val haptics = rememberChargeHaptics()
    val pullState = rememberPullToRefreshState()
    val phaseEnterOffset = with(LocalDensity.current) { 16.dp.roundToPx() }
    val bottomBarPad = LocalBottomBarPadding.current

    ChargeTabScaffold(
        title = t("app.name"),
        titleTrailing = {
            if (runState != null) {
                val (label, tone) = when (runState) {
                    HomeRunState.Running -> t("android.home.state.running") to ChargeChipTone.Ok
                    HomeRunState.Paused -> t("android.home.state.paused") to ChargeChipTone.Neutral
                    HomeRunState.Error -> t("android.home.state.error") to ChargeChipTone.Warn
                }
                ChargeStatusChip(text = label, tone = tone, showDot = true)
            }
        },
        actions = {
            ChargeIconButton(
                icon = Icons.Outlined.BugReport,
                contentDescription = t("android.more.debug_page.title"),
                onClick = onOpenDebug,
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = ui.pullRefreshing,
            onRefresh = {
                haptics.threshold()
                vm.pullRefresh { haptics.confirm() }
            },
            state = pullState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = ui.pullRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                    .padding(top = 6.dp, bottom = bottomBarPad),
            ) {
                AnimatedContent(
                    targetState = phase,
                    transitionSpec = {
                        val enter = fadeIn(animationSpec = tween(ChargeMotion.DURATION_MEDIUM, delayMillis = 60)) +
                            slideInVertically(
                                animationSpec = tween(ChargeMotion.DURATION_LONG, easing = ChargeMotion.emphasizedDecelerate),
                                initialOffsetY = { phaseEnterOffset },
                            )
                        enter togetherWith fadeOut(animationSpec = tween(ChargeMotion.DURATION_SHORT))
                    },
                    label = "homePhase",
                ) { current ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (current) {
                            HomePhase.Loading -> ChargeHomeSkeleton()

                            HomePhase.RootMissing -> {
                                val diagKind = container.root.lastDiagnostic()?.kind
                                val manager = ui.managerApp
                                val detail = when (diagKind) {
                                    RootFailureKind.SuHidden -> t("android.onboarding.root_su_hidden")
                                    RootFailureKind.Timeout -> t("android.onboarding.root_timeout")
                                    RootFailureKind.Rejected -> t("android.onboarding.root_rejected")
                                    null -> t("android.home.root_required")
                                }
                                HomeActionStatusCard(
                                    title = t("android.home.card.root_missing_title"),
                                    detail = detail,
                                    envBadge = manager?.name,
                                    warn = true,
                                    primaryText = t(
                                        if (ui.refreshing) "android.onboarding.checking" else "android.onboarding.request_root",
                                    ),
                                    primaryEnabled = !ui.refreshing,
                                    onPrimary = { vm.retryRoot() },
                                    secondaryText = manager?.let {
                                        t("android.home.card.open_manager", mapOf("name" to it.name))
                                    },
                                    onSecondary = if (manager != null) {
                                        { container.root.openManagerApp(context, manager) }
                                    } else {
                                        null
                                    },
                                )
                            }

                            HomePhase.ModuleMissing -> {
                                HomeActionStatusCard(
                                    title = t("android.home.install_module"),
                                    detail = t("android.home.module_missing"),
                                    envBadge = ui.rootEnv.ifBlank { null },
                                    warn = false,
                                    primaryText = t("android.home.card.go_updates"),
                                    onPrimary = onOpenUpdates,
                                    secondaryText = t("android.more.debug_page.title"),
                                    onSecondary = onOpenDebug,
                                )
                            }

                            HomePhase.Ready -> HomeReadyContent(
                                ui = ui,
                                theme = theme,
                                onOpenStrategy = onOpenStrategy,
                                onOpenXp = onOpenXp,
                                onOpenDebug = onOpenDebug,
                                onOpenEvents = onOpenEvents,
                                onOpenProfiles = { showProfileSheet = true },
                                onToggleModule = { enabled -> vm.setModuleEnabled(enabled) },
                            )
                        }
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

@Composable
private fun HomeReadyContent(
    ui: HomeUiState,
    theme: ThemeSettings,
    onOpenStrategy: () -> Unit,
    onOpenXp: () -> Unit,
    onOpenDebug: () -> Unit,
    onOpenEvents: () -> Unit,
    onOpenProfiles: () -> Unit,
    onToggleModule: (Boolean) -> Unit,
) {
    val status = ui.status
    val conf = ui.conf
    val snapshot = status.snapshot
    val levelInt = snapshot.level.toIntOrNull()
    val levelText = if (snapshot.level.isBlank()) "--%" else "${snapshot.level}%"
    val charging = isActivelyCharging(snapshot.status, snapshot.powered, status.chargingStopped)
    val stopInt = conf["power_stop"]?.toIntOrNull()
    val resumeInt = conf["power_start"]?.toIntOrNull()
    val stopEnabled = stopInt != null && stopInt in 1..100

    val connectedLabel = t("android.home.power_connected")
    val powerLabel = if (snapshot.powered) connectedLabel else t("android.home.power_disconnected")
    val rawStatus = snapshot.status.trim().lowercase()
    val chargeLabel = when {
        status.chargingStopped -> t("android.home.status.stopped")

        rawStatus in listOf("charging", "2") ->
            t(if (snapshot.powered) "android.home.status.charging" else "android.home.status.not_charging")

        rawStatus in listOf("full", "5") ->
            t(if (snapshot.powered) "android.home.status.full" else "android.home.status.not_charging")

        rawStatus in listOf("discharging", "3") -> t("android.home.status.not_charging")

        rawStatus in listOf("not charging", "not_charging", "4") ->
            t(if (snapshot.powered) "android.home.status.powering" else "android.home.status.not_charging")

        rawStatus in listOf("unknown", "1", "") ->
            t(if (snapshot.powered) "android.home.power_connected" else "android.home.status.unknown")

        snapshot.powered -> snapshot.status.ifBlank { connectedLabel }

        else -> t("android.home.status.not_charging")
    }
    val statusLine = if (snapshot.powered && chargeLabel != powerLabel) "$powerLabel · $chargeLabel" else powerLabel

    val currentMa = parseCurrentMa(status.current)
    val fullMah = parseKeyValues(status.batteryInfo)["full_mah"]?.toIntOrNull()
    val etaTarget = stopInt?.takeIf { stopEnabled && levelInt != null && levelInt < it } ?: 100
    val eta = if (charging) chargeEtaMinutes(levelInt, etaTarget, fullMah, currentMa) else null
    val heroSubtitle = when {
        eta != null && eta >= 60 -> t(
            "android.home.eta.hours",
            mapOf("h" to eta / 60, "min" to eta % 60, "target" to etaTarget),
        )

        eta != null -> t("android.home.eta.minutes", mapOf("min" to eta, "target" to etaTarget))

        else -> ""
    }

    if (status.failed) {
        HomeAlert(
            text = t("android.home.alert.node_failed"),
            danger = true,
            onClick = onOpenDebug,
        )
    }
    if (ui.xpLevel == XpRuntime.Level.Enabled) {
        HomeAlert(
            text = t("android.home.alert.xp_pending"),
            danger = false,
            onClick = onOpenXp,
        )
    }

    val heroContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChargeHero(
                levelText = levelText,
                percent = levelInt?.div(100f),
                statusLine = statusLine,
                subtitle = heroSubtitle,
                charging = charging,
                currentUa = status.current,
                anim = theme.chargeAnim,
            )
            ChargeThresholdBand(
                levelPct = levelInt,
                stopPct = stopInt,
                resumePct = resumeInt,
                charging = charging,
                stopped = status.chargingStopped,
                powered = snapshot.powered,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
    if (LocalUiStyle.current == UiStyle.Material) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceBright,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            heroContent()
        }
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ChargeTheme.dimens.radiusXl),
            color = cardContainerColor(),
            contentColor = ChargeTheme.colors.ink,
        ) {
            heroContent()
        }
    }

    // 阈值已在上方区间条展示，这里只说明开关状态
    val masterSummary = t(if (status.moduleOff) "android.home.master.off_summary" else "android.home.master.on_summary")
    HomeMasterSwitch(
        enabled = !status.moduleOff,
        summary = masterSummary,
        onToggle = onToggleModule,
    )

    val tempC = parseTempC(snapshot.temp)
    val tempStopOn = conf["temperature_switch"] == "1"
    val tempLimit = conf["temperature_switch_stop"]?.toFloatOrNull() ?: 60f
    val tempTone = when {
        tempC == null -> MetricTone.Normal
        tempStopOn && tempC >= tempLimit -> MetricTone.Danger
        (tempStopOn && tempC >= tempLimit - 5f) || tempC >= 43f -> MetricTone.Caution
        else -> MetricTone.Normal
    }
    val directionLabel = when {
        currentMa == null || currentMa == 0 -> null
        charging -> t("android.home.metric.charging")
        else -> t("android.home.metric.discharging")
    }
    ChargeMetricCards(
        metrics = listOf(
            ChargeMetricItem(
                label = t("android.home.temperature"),
                value = formatTempC(tempC),
                sublabel = if (tempStopOn) {
                    t("android.home.metric.temp_limit", mapOf("value" to tempLimit.toInt()))
                } else {
                    t("android.home.metric.temp_no_limit")
                },
                tone = tempTone,
                icon = Icons.Outlined.Thermostat,
            ),
            ChargeMetricItem(
                label = t("android.home.current"),
                value = formatCurrentMa(currentMa),
                sublabel = directionLabel,
                tone = if (charging) MetricTone.Positive else MetricTone.Normal,
                icon = Icons.Outlined.ElectricMeter,
            ),
            ChargeMetricItem(
                label = t("android.home.metric.power"),
                value = formatWatts(status.current, status.voltage),
                sublabel = when {
                    directionLabel == null -> null
                    charging -> t("android.home.metric.power_in")
                    else -> t("android.home.metric.power_out")
                },
                icon = Icons.Outlined.Bolt,
            ),
            ChargeMetricItem(
                label = t("android.home.voltage"),
                value = formatVoltage(status.voltage),
                icon = Icons.Outlined.Speed,
            ),
        ),
        columns = 2,
    )

    ChargeSection(title = t("android.home.quick.title")) {
        ChargeListRow(
            title = t("android.home.quick.threshold"),
            leadingIcon = Icons.Outlined.BatteryChargingFull,
            value = when {
                !stopEnabled -> t("android.home.gauge.disabled")
                resumeInt != null -> "$stopInt% / $resumeInt%"
                else -> "$stopInt%"
            },
            showChevron = true,
            onClick = onOpenStrategy,
        )
        ChargeListRow(
            title = t("android.home.temperature_stop"),
            leadingIcon = Icons.Outlined.Thermostat,
            value = if (tempStopOn) {
                val stopLabel = conf["temperature_switch_stop"] ?: "--"
                val startLabel = conf["temperature_switch_start"] ?: "--"
                "$stopLabel°C / $startLabel°C"
            } else {
                t("android.home.not_enabled")
            },
            showChevron = true,
            onClick = onOpenStrategy,
        )
        if (theme.homeProfileSwitcher) {
            ChargeListRow(
                title = t("android.home.profile.title"),
                leadingIcon = Icons.Outlined.FolderCopy,
                value = theme.activeConfigProfile.ifBlank { t("android.home.profile.none") },
                showChevron = true,
                onClick = onOpenProfiles,
            )
        }
    }

    HomeRecentEvents(events = ui.recentEvents, onViewAll = onOpenEvents)
}
