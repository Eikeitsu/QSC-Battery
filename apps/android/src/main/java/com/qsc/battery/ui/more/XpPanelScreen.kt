@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qsc.battery.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.BannerTone
import com.qsc.battery.ui.design.charge.ChargeBanner
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeScrollSubpage
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.chargeSectionItem
import com.qsc.battery.ui.design.charge.chargeSegmentedColors
import com.qsc.battery.ui.design.charge.rememberChargeSegmentShapes
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import com.qsc.battery.ui.util.LifecycleResumeEffect
import com.qsc.battery.xposed.XpPrefs

private enum class XpStepState { Ok, Pending, Warn, Off }

@Composable
private fun formatBusAge(sec: Long): String = when {
    sec < 5 -> t("android.xp.just_now")
    sec < 60 -> t("android.xp.seconds_ago", mapOf("value" to sec))
    sec < 3600 -> t("android.xp.minutes_ago", mapOf("value" to sec / 60))
    sec < 86400 -> t("android.xp.hours_ago", mapOf("value" to sec / 3600))
    else -> t("android.xp.days_ago", mapOf("value" to sec / 86400))
}

@Composable
fun XpPanelScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenLspLog: () -> Unit,
    snackbar: SnackbarHostState,
) {
    val factory = remember(container) { AppViewModelFactory(container) }
    val vm: XpPanelViewModel = viewModel(factory = factory)
    val ui by vm.ui.collectAsStateWithLifecycle()
    val messages = LocalI18nMessages.current
    val status = ui.status
    val toggles = ui.toggles
    val busy = ui.busy

    LifecycleResumeEffect { vm.refresh() }
    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    val banner = when {
        status == null -> null

        status.frameworkAlive && toggles.xpOff ->
            t("android.xp.msg.soft_off_on") to BannerTone.Caution

        status.frameworkAlive ->
            t("android.xp.banner.active") to BannerTone.Ok

        status.scopeHintWrong ->
            t("android.xp.banner.wrong_scope") to BannerTone.Warn

        status.hasPrimaryScope && status.serviceBound ->
            t("android.xp.banner.restart") to BannerTone.Info

        status.serviceBound ->
            t("android.xp.banner.connected") to BannerTone.Warn

        else ->
            t("android.xp.banner.enable") to BannerTone.Warn
    }

    ChargeScrollSubpage(
        title = t("android.xp.title"),
        subtitle = t("android.xp.subtitle"),
        onBack = onBack,
    ) {
        banner?.let { (text, tone) -> ChargeBanner(text, tone) }

        ChargeSection(title = t("android.xp.progress")) {
            val serviceOk = status?.serviceBound == true
            XpStepRow(
                title = t("android.xp.service"),
                summary = if (serviceOk) {
                    listOfNotNull(
                        status.frameworkName,
                        status.frameworkVersion,
                        status.apiVersion?.let { "API $it" },
                    ).joinToString(" · ").ifBlank { t("android.xp.connected") }
                } else {
                    t("android.xp.service_disconnected")
                },
                state = if (serviceOk) XpStepState.Ok else XpStepState.Off,
                badgeText = t(if (serviceOk) "android.xp.connected" else "android.xp.disconnected"),
            )
            val scopeState = when {
                status?.hasPrimaryScope == true -> XpStepState.Ok
                status?.scopeHintWrong == true -> XpStepState.Warn
                status?.scopeKnown == true -> XpStepState.Pending
                else -> XpStepState.Off
            }
            XpStepRow(
                title = t("android.xp.scope_step"),
                summary = when {
                    status?.hasPrimaryScope == true -> t("android.xp.scope_selected")
                    status?.scopeHintWrong == true -> t("android.xp.scope_wrong")
                    status?.scopeKnown == true -> t("android.xp.scope_missing")
                    else -> t("android.common.unknown")
                },
                state = scopeState,
                badgeText = when (scopeState) {
                    XpStepState.Ok -> t("android.xp.step_ready")
                    XpStepState.Warn, XpStepState.Pending -> t("android.xp.missing")
                    XpStepState.Off -> t("android.common.unknown")
                },
            )
            val injectOk = status?.frameworkAlive == true
            val injectPending = !injectOk && status?.hasPrimaryScope == true && serviceOk
            XpStepRow(
                title = t("android.xp.injection"),
                summary = if (injectOk) {
                    status.aliveBusVer?.let { t("android.xp.injection_confirmed_ver", mapOf("version" to it)) }
                        ?: t("android.xp.injection_confirmed")
                } else {
                    t("android.xp.injection_pending")
                },
                state = when {
                    injectOk -> XpStepState.Ok
                    injectPending -> XpStepState.Pending
                    else -> XpStepState.Off
                },
                badgeText = if (injectOk) {
                    t("android.xp.step_active")
                } else {
                    t("android.xp.restart_pending")
                },
            )
        }

        val scopes = status?.scopeList.orEmpty()
        val primaryListed = XpPrefs.hasPrimaryScope(scopes)
        val scopeSettled = status?.hasPrimaryScope == true &&
            scopes.all { it.trim().equals(XpPrefs.PRIMARY_SCOPE, ignoreCase = true) }
        // 作用域已正确勾选时，上方进度已说明，不再重复一整组
        if (!scopeSettled) {
            ChargeSection(title = t("android.xp.scope")) {
                ChargeListRow(
                    title = t("android.xp.recommended"),
                    summary = t("android.xp.scope_recommendation"),
                )
                if (scopes.isEmpty()) {
                    ChargeListRow(
                        title = t("android.xp.current_scopes"),
                        summary = t("android.common.empty_parenthesized"),
                    )
                } else {
                    scopes.forEach { pkg ->
                        val primary = pkg.trim().equals(XpPrefs.PRIMARY_SCOPE, ignoreCase = true)
                        ChargeListRow(
                            title = XpPrefs.scopeLabel(pkg, messages),
                            summary = t(
                                if (primary) {
                                    "android.xp.scope_required"
                                } else {
                                    "android.xp.scope_invalid"
                                },
                            ),
                            trailing = {
                                ChargeStatusChip(
                                    text = if (primary) t("android.xp.step_ready") else t("android.xp.remove"),
                                    tone = if (primary) ChargeChipTone.Ok else ChargeChipTone.Warn,
                                )
                            },
                        )
                    }
                }
                if (!primaryListed) {
                    Box(
                        modifier = Modifier
                            .chargeSectionItem()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        ChargeSecondaryButton(
                            text = t(
                                if (busy) "android.xp.requesting" else "android.xp.request_scope",
                            ),
                            enabled = !busy && status?.serviceBound == true,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { vm.requestSystemScope() },
                        )
                    }
                }
            }
        }

        ChargeSection(title = t("android.xp.switches")) {
            ChargeToggleRow(
                title = t("android.xp.soft_disable"),
                checked = toggles.xpOff,
                summary = t("android.xp.soft_disable_summary"),
                locked = busy,
                onCheckedChange = { vm.setXpOff(it) },
            )
            ChargeToggleRow(
                title = t("android.xp.verbose_log"),
                checked = toggles.verboseLog,
                summary = t("android.xp.verbose_log_summary"),
                locked = busy,
                onCheckedChange = { vm.setVerboseLog(it) },
            )
        }

        ChargeSection(title = t("android.xp.armed_wake")) {
            ChargeToggleRow(
                title = t("android.xp.plug_wake"),
                checked = toggles.wakeEnabled && !toggles.xpOff,
                summary = t("android.xp.plug_wake_summary"),
                enabled = !toggles.xpOff,
                locked = busy,
                onCheckedChange = { vm.setWakeEnabled(it) },
            )
            ChargeToggleRow(
                title = t("android.xp.screen_wake"),
                checked = toggles.screenEdge && !toggles.xpOff,
                summary = t("android.xp.screen_wake_summary"),
                enabled = !toggles.xpOff,
                locked = busy,
                onCheckedChange = { vm.setScreenEdge(it) },
            )
            ChargeToggleRow(
                title = t("android.xp.doze_wake"),
                checked = toggles.dozeEdge && !toggles.xpOff,
                summary = t("android.xp.doze_wake_summary"),
                enabled = !toggles.xpOff,
                locked = busy,
                onCheckedChange = { vm.setDozeEdge(it) },
            )
            ChargeToggleRow(
                title = t("android.xp.broadcast_edge"),
                checked = toggles.bcastEdge && !toggles.xpOff,
                summary = t("android.xp.broadcast_edge_summary"),
                enabled = !toggles.xpOff,
                locked = busy,
                onCheckedChange = { vm.setBcastEdge(it) },
            )
        }

        // 诊断信息默认折叠
        ChargeSection(
            title = t("android.xp.bus_snapshot"),
            collapsible = !status?.busSnapshot.isNullOrEmpty(),
            initiallyExpanded = false,
        ) {
            val snaps = status?.busSnapshot.orEmpty()
            if (snaps.isEmpty()) {
                ChargeListRow(
                    title = t("android.common.no_data"),
                    summary = t(if (status?.frameworkAlive == true) "android.xp.bus_unavailable" else "android.xp.bus_empty_summary"),
                )
            } else {
                snaps.filter { it.present }.ifEmpty { snaps.take(1) }.forEach { snap ->
                    val age = snap.ageSec?.let { formatBusAge(it) } ?: "—"
                    val value = snap.preview.split('\t').drop(1).filter { it.isNotBlank() && !it.startsWith("v=") }
                        .joinToString(" · ")
                    ChargeListRow(
                        title = t("android.xp.bus." + snap.label),
                        summary = when {
                            !snap.present -> t("android.xp.missing")
                            value.isNotBlank() -> value
                            else -> null
                        },
                        value = if (snap.present) age else null,
                    )
                }
            }
        }

        ChargeSection(title = t("android.common.other")) {
            ChargeListRow(
                title = t("android.xp.magisk_armed"),
                summary = when {
                    status?.xpOffFile == true -> t("android.xp.soft_disabled")
                    status?.armed == true -> t("android.xp.armed")
                    else -> t("android.xp.not_armed")
                },
            )
            ChargeListRow(
                title = t("android.xp.running_targets"),
                summary = status?.runningTargets
                    ?.joinToString()
                    ?.ifBlank { t("android.xp.no_targets") }
                    ?: "—",
            )
            ChargeListRow(
                title = t("android.xp.lsp_log"),
                summary = t("android.xp.lsp_log_summary"),
                showChevron = true,
                onClick = onOpenLspLog,
            )
        }

        if (status != null && !status.frameworkAlive && status.detail.isNotBlank()) {
            Text(
                text = status.detail,
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

@Composable
private fun XpStepRow(
    title: String,
    summary: String,
    state: XpStepState,
    badgeText: String,
) {
    val colors = ChargeTheme.colors
    val (icon, tint, tone) = when (state) {
        XpStepState.Ok -> Triple(Icons.Outlined.CheckCircle, colors.success, ChargeChipTone.Ok)
        XpStepState.Pending -> Triple(Icons.Outlined.Schedule, colors.warn, ChargeChipTone.Caution)
        XpStepState.Warn -> Triple(Icons.Outlined.ErrorOutline, colors.danger, ChargeChipTone.Warn)
        XpStepState.Off -> Triple(Icons.Outlined.RadioButtonUnchecked, colors.muted, ChargeChipTone.Neutral)
    }
    if (LocalUiStyle.current == UiStyle.Material) {
        SegmentedListItem(
            shapes = rememberChargeSegmentShapes(),
            colors = chargeSegmentedColors(),
            leadingContent = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                )
            },
            trailingContent = { ChargeStatusChip(text = badgeText, tone = tone) },
            supportingContent = { Text(text = summary) },
            content = { Text(text = title) },
        )
        return
    }
    Row(
        modifier = Modifier
            .chargeSectionItem()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = ChargeTheme.typography.body,
                color = colors.ink,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = summary,
                style = ChargeTheme.typography.caption,
                color = colors.muted,
            )
        }
        ChargeStatusChip(text = badgeText, tone = tone)
    }
}
