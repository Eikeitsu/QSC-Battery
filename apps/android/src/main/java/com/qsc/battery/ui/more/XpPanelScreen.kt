package com.qsc.battery.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.BannerTone
import com.qsc.battery.ui.design.charge.ChargeBanner
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.ChargeTopBar
import com.qsc.battery.ui.util.LifecycleResumeEffect
import com.qsc.battery.xposed.XpPrefs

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

    Column(modifier = Modifier.fillMaxSize()) {
        ChargeTopBar(
            title = "LSPosed / XP",
            subtitle = t("android.xp.subtitle"),
            onBack = onBack,
        )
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
            banner?.let { (text, tone) -> ChargeBanner(text, tone) }

            ChargeSection(title = t("android.xp.progress")) {
                ChargeListRow(
                    title = t("android.xp.service"),
                    summary = if (status?.serviceBound == true) {
                        listOfNotNull(
                            status.frameworkName,
                            status.frameworkVersion,
                            status.apiVersion?.let { "API $it" },
                        ).joinToString(" · ").ifBlank { t("android.xp.connected") }
                    } else {
                        t("android.xp.disconnected")
                    },
                    value = if (status?.serviceBound == true) "OK" else null,
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.xp.scope_step"),
                    summary = when {
                        status?.hasPrimaryScope == true ->
                            t(
                                "android.xp.scope_included",
                                mapOf(
                                    "scope" to XpPrefs.scopeLabel(XpPrefs.PRIMARY_SCOPE, messages),
                                ),
                            )

                        status?.scopeHintWrong == true ->
                            t("android.xp.scope_wrong")

                        status?.scopeKnown == true ->
                            t("android.xp.scope_missing")

                        else -> t("android.common.unknown")
                    },
                    value = when {
                        status?.hasPrimaryScope == true -> "OK"
                        status?.scopeKnown == true -> t("android.xp.missing")
                        else -> null
                    },
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.xp.injection"),
                    summary = if (status?.frameworkAlive == true) {
                        t("android.xp.injection_confirmed")
                    } else {
                        t("android.xp.injection_pending")
                    },
                    value = if (status?.frameworkAlive == true) "OK" else t("android.xp.restart_pending"),
                )
            }

            ChargeSection(title = t("android.xp.scope")) {
                ChargeListRow(
                    title = t("android.xp.recommended"),
                    summary = t("android.xp.scope_recommendation"),
                )
                ChargeDivider()
                val scopes = status?.scopeList.orEmpty()
                if (scopes.isEmpty()) {
                    ChargeListRow(
                        title = t("android.xp.current_scopes"),
                        summary = t("android.common.empty_parenthesized"),
                    )
                } else {
                    scopes.forEachIndexed { index, pkg ->
                        if (index > 0) ChargeDivider()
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
                            value = if (primary) "OK" else t("android.xp.remove"),
                        )
                    }
                }
                ChargeDivider()
                ChargeSecondaryButton(
                    text = t(
                        if (busy) "android.xp.requesting" else "android.xp.request_scope",
                    ),
                    enabled = !busy && status?.serviceBound == true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    onClick = { vm.requestSystemScope() },
                )
            }

            ChargeSection(title = t("android.xp.switches")) {
                ChargeToggleRow(
                    title = t("android.xp.plug_wake"),
                    checked = toggles.wakeEnabled && !toggles.xpOff,
                    summary = t("android.xp.plug_wake_summary"),
                    enabled = !busy,
                    onCheckedChange = { vm.setWakeEnabled(it) },
                )
                ChargeDivider()
                ChargeToggleRow(
                    title = t("android.xp.soft_disable"),
                    checked = toggles.xpOff,
                    summary = t("android.xp.soft_disable_summary"),
                    enabled = !busy,
                    onCheckedChange = { vm.setXpOff(it) },
                )
                ChargeDivider()
                ChargeToggleRow(
                    title = t("android.xp.verbose_log"),
                    checked = toggles.verboseLog,
                    summary = t("android.xp.verbose_log_summary"),
                    enabled = !busy,
                    onCheckedChange = { vm.setVerboseLog(it) },
                )
            }

            ChargeSection(title = t("android.xp.armed_wake")) {
                ChargeToggleRow(
                    title = t("android.xp.screen_wake"),
                    checked = toggles.screenEdge && !toggles.xpOff,
                    summary = t("android.xp.screen_wake_summary"),
                    enabled = !busy && !toggles.xpOff,
                    onCheckedChange = { vm.setScreenEdge(it) },
                )
                ChargeDivider()
                ChargeToggleRow(
                    title = t("android.xp.doze_wake"),
                    checked = toggles.dozeEdge && !toggles.xpOff,
                    summary = t("android.xp.doze_wake_summary"),
                    enabled = !busy && !toggles.xpOff,
                    onCheckedChange = { vm.setDozeEdge(it) },
                )
                ChargeDivider()
                ChargeToggleRow(
                    title = t("android.xp.broadcast_edge"),
                    checked = toggles.bcastEdge && !toggles.xpOff,
                    summary = t("android.xp.broadcast_edge_summary"),
                    enabled = !busy && !toggles.xpOff,
                    onCheckedChange = { vm.setBcastEdge(it) },
                )
            }

            ChargeSection(title = t("android.xp.bus_snapshot")) {
                val snaps = status?.busSnapshot.orEmpty()
                if (snaps.isEmpty()) {
                    ChargeListRow(
                        title = t("android.common.no_data"),
                        summary = status?.aliveBusVer?.let { "alive v=$it" }
                            ?: t("android.xp.bus_empty_summary"),
                    )
                } else {
                    snaps.forEachIndexed { index, snap ->
                        if (index > 0) ChargeDivider()
                        val age = snap.ageSec?.let { formatBusAge(it) } ?: "—"
                        ChargeListRow(
                            title = snap.label,
                            summary = if (snap.present) {
                                listOfNotNull(
                                    age,
                                    snap.preview.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")
                            } else {
                                t("android.xp.missing")
                            },
                            value = when {
                                !snap.present -> null

                                snap.label == "alive" && status?.aliveBusVer != null ->
                                    "v${status.aliveBusVer}"

                                else -> t("android.xp.present")
                            },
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
                ChargeDivider()
                ChargeListRow(
                    title = t("android.xp.running_targets"),
                    summary = status?.runningTargets
                        ?.joinToString()
                        ?.ifBlank { t("android.xp.no_targets") }
                        ?: "—",
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.xp.lsp_log"),
                    summary = t("android.xp.lsp_log_summary"),
                    onClick = onOpenLspLog,
                )
            }

            Text(
                text = status?.detail ?: "",
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}
