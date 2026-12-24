package com.qsc.battery.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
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
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeHero
import com.qsc.battery.ui.design.charge.ChargeHomeSkeleton
import com.qsc.battery.ui.design.charge.ChargeIconButton
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeMetricCards
import com.qsc.battery.ui.design.charge.ChargeMetricItem
import com.qsc.battery.ui.design.charge.ChargeMotion
import com.qsc.battery.ui.design.charge.ChargePolicyGauge
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeScreen
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.ChargeTopBar
import com.qsc.battery.ui.design.charge.MetricTone
import com.qsc.battery.ui.design.charge.isActivelyCharging
import com.qsc.battery.ui.design.charge.rememberChargeHaptics
import com.qsc.battery.ui.theme.ThemeSettings
import com.qsc.battery.ui.util.LifecycleResumePollEffect
import com.qsc.battery.xposed.XpRuntime
import kotlin.math.abs

private enum class HomePhase { Loading, RootMissing, ModuleMissing, Ready }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenStrategy: () -> Unit,
    onOpenUpdates: () -> Unit = {},
    onOpenXp: () -> Unit = {},
    onOpenDebug: () -> Unit = {},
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
    val conf = ui.conf
    val levelRaw = status.snapshot.level
    val levelInt = levelRaw.toIntOrNull()
    val levelPct = levelInt?.div(100f)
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
    val phase = when {
        !ui.bootstrapped -> HomePhase.Loading
        ui.rootSettled && !status.rootOk -> HomePhase.RootMissing
        ui.rootSettled && !status.modulePresent -> HomePhase.ModuleMissing
        else -> HomePhase.Ready
    }
    val haptics = rememberChargeHaptics()
    val pullState = rememberPullToRefreshState()
    val phaseEnterOffset = with(LocalDensity.current) { 16.dp.roundToPx() }

    ChargeScreen(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            ChargeTopBar(
                title = t("app.name"),
                subtitle = t("android.home.subtitle"),
                actions = {
                    ChargeIconButton(
                        icon = Icons.Outlined.Build,
                        contentDescription = t("android.more.debug_page.title"),
                        onClick = onOpenDebug,
                    )
                    ChargeIconButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = t("android.home.refresh"),
                        spinning = ui.refreshing,
                        tinted = ui.refreshing,
                        onClick = { vm.refreshAsync(full = true) },
                    )
                },
            )
        },
    ) {
        PullToRefreshBox(
            isRefreshing = ui.pullRefreshing,
            onRefresh = {
                haptics.threshold()
                vm.pullRefresh { haptics.confirm() }
            },
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = ui.pullRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                    containerColor = ChargeTheme.colors.surface,
                    color = ChargeTheme.colors.accent,
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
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
                        verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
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
                                        if (ui.refreshing) {
                                            "android.onboarding.checking"
                                        } else {
                                            "android.onboarding.request_root"
                                        },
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

                            HomePhase.Ready -> {
                                val stopInt = conf["power_stop"]?.toIntOrNull()
                                val resumeInt = conf["power_start"]?.toIntOrNull()
                                val heroSubtitle = when {
                                    status.moduleOff -> t("android.home.control_off")

                                    stopInt != null && stopInt in 1..100 -> buildString {
                                        append(t("android.home.gauge.stop_mark", mapOf("value" to stopInt)))
                                        if (resumeInt != null) {
                                            append(" · ")
                                            append(t("android.home.gauge.resume_mark", mapOf("value" to resumeInt)))
                                        }
                                    }

                                    else -> moduleReadyLabel
                                }

                                HomeEnvStrip(
                                    rootEnv = ui.rootEnv,
                                    moduleVersion = status.version,
                                    xpLevel = ui.xpLevel,
                                    nodeFailed = status.failed,
                                    onOpenXp = onOpenXp,
                                    onOpenDebug = onOpenDebug,
                                )

                                ChargeHero(
                                    levelText = levelText,
                                    percent = levelPct,
                                    statusLine = statusLine,
                                    subtitle = heroSubtitle,
                                    charging = charging,
                                    currentUa = status.current,
                                    anim = theme.chargeAnim,
                                )

                                val tempC = status.snapshot.temp.toFloatOrNull()?.div(10f)
                                val tempStopOn = conf["temperature_switch"] == "1"
                                val tempLimit = conf["temperature_switch_stop"]?.toFloatOrNull() ?: 60f
                                val tempTone = when {
                                    tempC == null -> MetricTone.Normal
                                    tempStopOn && tempC >= tempLimit -> MetricTone.Danger
                                    (tempStopOn && tempC >= tempLimit - 5f) || tempC >= 43f -> MetricTone.Caution
                                    else -> MetricTone.Normal
                                }
                                val tempSub = if (tempStopOn) {
                                    t("android.home.metric.temp_limit", mapOf("value" to tempLimit.toInt()))
                                } else {
                                    t("android.home.not_enabled")
                                }
                                val tempStopLabel = conf["temperature_switch_stop"] ?: "--"
                                val tempStartLabel = conf["temperature_switch_start"] ?: "--"
                                val tempRangeLabel = "$tempStopLabel°C / $tempStartLabel°C"
                                val watts = formatWatts(status.current, status.voltage)
                                ChargeMetricCards(
                                    listOf(
                                        ChargeMetricItem(
                                            label = t("android.home.temperature"),
                                            value = formatTemp(status.snapshot.temp),
                                            sublabel = tempSub,
                                            tone = tempTone,
                                            icon = Icons.Outlined.Thermostat,
                                        ),
                                        ChargeMetricItem(
                                            label = t("android.home.current"),
                                            value = formatUa(status.current),
                                            sublabel = watts ?: "-- W",
                                            tone = if (charging) MetricTone.Positive else MetricTone.Normal,
                                            icon = Icons.Outlined.Bolt,
                                        ),
                                        ChargeMetricItem(
                                            label = t("android.home.voltage"),
                                            value = formatUv(status.voltage),
                                            sublabel = powerLabel,
                                            tone = MetricTone.Normal,
                                            icon = Icons.Outlined.Power,
                                        ),
                                    ),
                                )

                                ChargePolicyGauge(
                                    levelPct = levelInt,
                                    stopPct = stopInt,
                                    resumePct = resumeInt,
                                    charging = charging,
                                    stopped = status.chargingStopped,
                                    powered = status.snapshot.powered,
                                    onClick = onOpenStrategy,
                                )

                                if (theme.homeProfileSwitcher) {
                                    HomeConfigProfileCard(
                                        activeName = theme.activeConfigProfile.ifBlank { null },
                                        onClick = { showProfileSheet = true },
                                    )
                                }

                                ChargeSection(title = t("android.home.common_strategies")) {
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
                                        leadingIcon = Icons.Outlined.PowerSettingsNew,
                                        onCheckedChange = { enabled -> vm.setModuleEnabled(enabled) },
                                    )
                                    ChargeDivider(insetStart = 66.dp)
                                    ChargeListRow(
                                        title = t("android.home.temperature_stop"),
                                        leadingIcon = Icons.Outlined.Thermostat,
                                        value = if (tempStopOn) {
                                            tempRangeLabel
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
private fun HomeEnvStrip(
    rootEnv: String,
    moduleVersion: String,
    xpLevel: XpRuntime.Level?,
    nodeFailed: Boolean,
    onOpenXp: () -> Unit,
    onOpenDebug: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rootEnv.isNotBlank()) {
            ChargeStatusChip(text = rootEnv, tone = ChargeChipTone.Ok, showDot = true)
        }
        if (moduleVersion.isNotBlank()) {
            ChargeStatusChip(text = moduleVersion, tone = ChargeChipTone.Neutral)
        }
        val xpPair = when (xpLevel) {
            XpRuntime.Level.Active -> "XP ✓" to ChargeChipTone.Ok
            XpRuntime.Level.Enabled -> t("android.more.status.xp_enabled") to ChargeChipTone.Update
            XpRuntime.Level.Framework, XpRuntime.Level.ManagerOnly -> t("android.more.status.xp_disabled") to ChargeChipTone.Caution
            else -> null
        }
        xpPair?.let { (label, tone) ->
            ChargeStatusChip(
                text = label,
                tone = tone,
                modifier = Modifier.clickable(onClick = onOpenXp),
            )
        }
        if (nodeFailed) {
            ChargeStatusChip(
                text = t("android.home.badge.node_warn"),
                tone = ChargeChipTone.Warn,
                modifier = Modifier.clickable(onClick = onOpenDebug),
            )
        }
    }
}

@Composable
private fun HomeActionStatusCard(
    title: String,
    detail: String,
    envBadge: String?,
    warn: Boolean,
    primaryText: String,
    primaryEnabled: Boolean = true,
    onPrimary: () -> Unit,
    secondaryText: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val toneColor = if (warn) ChargeTheme.colors.danger else ChargeTheme.colors.accent
    val shape = RoundedCornerShape(ChargeTheme.dimens.radiusLg)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ChargeTheme.colors.surface)
            // 整卡着色为 tonal 容器，边框只留一圈淡描边
            .background(toneColor.copy(alpha = 0.08f))
            .border(1.dp, toneColor.copy(alpha = 0.18f), shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(toneColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (warn) Icons.Outlined.Warning else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = toneColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = ChargeTheme.typography.headline,
                    color = ChargeTheme.colors.ink,
                )
                if (!envBadge.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    ChargeStatusChip(
                        text = t("android.home.card.detected_env", mapOf("name" to envBadge)),
                        tone = ChargeChipTone.Neutral,
                    )
                }
            }
        }
        Text(
            text = detail,
            style = ChargeTheme.typography.body,
            color = ChargeTheme.colors.muted,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!secondaryText.isNullOrBlank() && onSecondary != null) {
                ChargeSecondaryButton(
                    text = secondaryText,
                    equalHeight = true,
                    modifier = Modifier.weight(1f),
                    onClick = onSecondary,
                )
            }
            ChargePrimaryButton(
                text = primaryText,
                enabled = primaryEnabled,
                modifier = Modifier.weight(1f),
                onClick = onPrimary,
            )
        }
    }
}

private fun formatTemp(raw: String): String {
    val v = raw.toFloatOrNull() ?: return "--"
    return String.format("%.1f°C", v / 10f)
}

private fun formatUa(raw: String): String {
    val v = raw.toLongOrNull() ?: return "--"
    val ma = v / 1000
    return "$ma mA"
}

private fun formatUv(raw: String): String {
    val v = raw.toLongOrNull() ?: return "--"
    return String.format("%.2f V", v / 1_000_000f)
}

private fun formatWatts(currentRaw: String, voltageRaw: String): String? {
    val ua = currentRaw.toLongOrNull() ?: return null
    val uv = voltageRaw.toLongOrNull() ?: return null
    val w = (abs(ua) / 1_000_000.0) * (uv / 1_000_000.0)
    return String.format("%.1f W", w)
}
