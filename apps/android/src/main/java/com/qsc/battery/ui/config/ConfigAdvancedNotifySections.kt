package com.qsc.battery.ui.config

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.design.charge.ChargeChipGroup
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeModifiedTitle
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeResetIconButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.chargeSectionItem

@Composable
internal fun ConfigAdvancedScope.NotificationSection() {
    val notifyKinds = v("notify_charge_kinds")
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
        .ifEmpty { setOf("stop", "resume", "fail") }

    val nfTitle = t("android.config.advanced.notifications")
    val nfMatches = matchesConfigQuery(
        query,
        nfTitle,
        t("android.config.advanced.charge_notifications"),
        t("android.config.advanced.power_notification"),
        t("android.config.advanced.notification_types"),
        t("android.config.advanced.app_stop"),
        t("android.config.advanced.app_stop_list"),
    )
    if (nfMatches) {
        val nfModCount = NOTIFY_SECTION_KEYS.count { mod(it) }
        ChargeSection(
            title = nfTitle,
            collapsible = true,
            initiallyExpanded = false,
            forceExpand = searching,
            badgeText = modifiedBadge(nfModCount),
            onResetSection = if (nfModCount > 0) ({ vm.resetKeys(NOTIFY_SECTION_KEYS) }) else null,
        ) {
            ChargeToggleRow(
                title = t("android.config.advanced.charge_notifications"),
                checked = v("notify_charge_event") == "1",
                modified = mod("notify_charge_event"),
                onReset = { vm.resetKey("notify_charge_event") },
            ) {
                setLocal("notify_charge_event", if (it) "1" else "0")
            }
            ChargeToggleRow(
                title = t("android.config.advanced.power_notification"),
                checked = v("notify_power_status") == "1",
                modified = mod("notify_power_status"),
                onReset = { vm.resetKey("notify_power_status") },
            ) {
                setLocal("notify_power_status", if (it) "1" else "0")
            }
            Column(
                modifier = Modifier
                    .chargeSectionItem()
                    .padding(top = 10.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 32.dp)
                        .padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChargeModifiedTitle(
                        title = t("android.config.advanced.notification_types"),
                        modified = mod("notify_charge_kinds"),
                        modifier = Modifier.weight(1f),
                    )
                    if (mod("notify_charge_kinds")) {
                        ChargeResetIconButton { vm.resetKey("notify_charge_kinds") }
                    }
                }
                ChargeChipGroup(
                    chips = ChargePresets.notifyKinds,
                    selectedId = null,
                    onSelect = {},
                    multiSelect = true,
                    selectedIds = notifyKinds,
                    edgePadding = 16.dp,
                    onToggle = { id ->
                        val next = notifyKinds.toMutableSet()
                        if (id in next) next.remove(id) else next.add(id)
                        setLocal(
                            "notify_charge_kinds",
                            next.ifEmpty { setOf("stop") }.joinToString(","),
                        )
                    },
                )
            }
            ChargeToggleRow(
                title = t("android.config.advanced.app_stop"),
                checked = v("app_stop") == "1",
                modified = mod("app_stop"),
                onReset = { vm.resetKey("app_stop") },
            ) {
                setLocal("app_stop", if (it) "1" else "0")
            }
            ChargeListRow(
                title = t("android.config.advanced.app_stop_list"),
                summary = v("app_stop_list").ifBlank { t("android.config.advanced.app_stop_list_empty") },
                modified = mod("app_stop_list"),
                onReset = { vm.resetKey("app_stop_list") },
                showChevron = true,
                onClick = {
                    onEdit(
                        ConfigEditField(t("android.config.advanced.app_stop_list"), "", false, null, { v("app_stop_list") }) {
                            setLocal("app_stop_list", it)
                        },
                    )
                },
            )
        }
    }
}

@Composable
internal fun ConfigAdvancedScope.LowBatterySection() {
    val lbTitle = t("android.config.advanced.low_battery")
    val lbMatches = matchesConfigQuery(
        query,
        lbTitle,
        t("android.config.advanced.fill_recommended"),
        t("android.config.advanced.low_warning"),
        t("android.config.advanced.auto_shutdown"),
        t("android.config.advanced.overheat_shutdown"),
        t("android.config.advanced.shutdown_delay"),
        t("android.config.advanced.minimum_uptime"),
    )
    if (lbMatches) {
        val lbModCount = LOW_BATT_KEYS.count { mod(it) }
        ChargeSection(
            title = lbTitle,
            collapsible = true,
            initiallyExpanded = false,
            forceExpand = searching,
            badgeText = modifiedBadge(lbModCount),
            onResetSection = if (lbModCount > 0) ({ vm.resetKeys(LOW_BATT_KEYS) }) else null,
        ) {
            Text(
                text = t("android.config.advanced.low_battery_note"),
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
                modifier = Modifier
                    .chargeSectionItem()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
            ChargeListRow(
                title = t("android.config.advanced.fill_recommended"),
                summary = t("android.config.advanced.fill_recommended_summary"),
                onClick = {
                    vm.setLocals(
                        "low_batt_warn" to "15",
                        "low_batt_shutdown" to "5",
                        "low_batt_temp_shutdown" to "55",
                        "low_batt_shutdown_delay_sec" to "60",
                        "low_batt_shutdown_min_uptime_sec" to "900",
                    )
                },
            )
            ChargeListRow(
                title = t("android.config.advanced.low_warning"),
                summary = v("low_batt_warn").ifBlank { "0" }.let {
                    if (it == "0") t("android.common.off") else t("android.config.advanced.warning_value", mapOf("value" to it))
                },
                modified = mod("low_batt_warn"),
                onReset = { vm.resetKey("low_batt_warn") },
                showChevron = true,
                onClick = {
                    onEdit(
                        ConfigEditField(
                            title = t("android.config.advanced.low_warning_edit"),
                            unit = "%",
                            hint = t("android.config.advanced.low_warning_unit"),
                            numeric = true,
                            step = 1,
                            get = { v("low_batt_warn") },
                        ) {
                            setLocal("low_batt_warn", it)
                        },
                    )
                },
            )
            ChargeListRow(
                title = t("android.config.advanced.auto_shutdown"),
                summary = v("low_batt_shutdown").ifBlank { "0" }.let {
                    if (it == "0") t("android.common.off") else t("android.config.advanced.shutdown_value", mapOf("value" to it))
                },
                modified = mod("low_batt_shutdown"),
                onReset = { vm.resetKey("low_batt_shutdown") },
                showChevron = true,
                onClick = {
                    onEdit(
                        ConfigEditField(
                            title = t("android.config.advanced.auto_shutdown_edit"),
                            unit = "%",
                            hint = t("android.config.advanced.auto_shutdown_unit"),
                            numeric = true,
                            step = 1,
                            get = { v("low_batt_shutdown") },
                        ) {
                            setLocal("low_batt_shutdown", it)
                        },
                    )
                },
            )
            ChargeListRow(
                title = t("android.config.advanced.overheat_shutdown"),
                summary = v("low_batt_temp_shutdown").ifBlank { "0" }.let {
                    if (it == "0") t("android.common.off") else t("android.config.advanced.overheat_value", mapOf("value" to it))
                },
                modified = mod("low_batt_temp_shutdown"),
                onReset = { vm.resetKey("low_batt_temp_shutdown") },
                showChevron = true,
                onClick = {
                    onEdit(
                        ConfigEditField(
                            title = t("android.config.advanced.overheat_shutdown_edit"),
                            unit = "°C",
                            hint = t("android.config.advanced.overheat_unit"),
                            numeric = true,
                            step = 1,
                            get = { v("low_batt_temp_shutdown") },
                        ) {
                            setLocal("low_batt_temp_shutdown", it)
                        },
                    )
                },
            )
            ChargeListRow(
                title = t("android.config.advanced.shutdown_delay"),
                summary = t("android.common.seconds_value", mapOf("value" to v("low_batt_shutdown_delay_sec").ifBlank { "60" })),
                modified = mod("low_batt_shutdown_delay_sec"),
                onReset = { vm.resetKey("low_batt_shutdown_delay_sec") },
                showChevron = true,
                onClick = {
                    onEdit(
                        ConfigEditField(
                            title = t("android.config.advanced.shutdown_delay"),
                            unit = t("android.common.seconds"),
                            numeric = true,
                            step = 10,
                            get = { v("low_batt_shutdown_delay_sec") },
                        ) {
                            setLocal("low_batt_shutdown_delay_sec", it)
                        },
                    )
                },
            )
            ChargeListRow(
                title = t("android.config.advanced.minimum_uptime"),
                summary = v("low_batt_shutdown_min_uptime_sec").ifBlank { "900" }.let {
                    if (it == "0") t("android.common.unlimited") else t("android.common.seconds_value", mapOf("value" to it))
                },
                modified = mod("low_batt_shutdown_min_uptime_sec"),
                onReset = { vm.resetKey("low_batt_shutdown_min_uptime_sec") },
                showChevron = true,
                onClick = {
                    onEdit(
                        ConfigEditField(
                            title = t("android.config.advanced.minimum_uptime"),
                            unit = t("android.common.seconds"),
                            hint = t("android.config.advanced.minimum_uptime_unit"),
                            numeric = true,
                            step = 60,
                            get = { v("low_batt_shutdown_min_uptime_sec") },
                        ) {
                            setLocal("low_batt_shutdown_min_uptime_sec", it)
                        },
                    )
                },
            )
        }
    }
}

@Composable
internal fun ConfigAdvancedScope.ScheduleSummarySection() {
    val stopSchedules = ui.stopSchedules
    val quietSchedules = ui.quietSchedules

    val scTitle = t("android.config.advanced.schedule_summary")
    val scMatches = matchesConfigQuery(
        query,
        scTitle,
        t("android.config.advanced.stop_schedule"),
        t("android.config.advanced.quiet_schedule"),
    )
    if (scMatches) {
        ChargeSection(
            title = scTitle,
            collapsible = true,
            initiallyExpanded = false,
            forceExpand = searching,
        ) {
            ChargeListRow(
                title = t("android.config.advanced.stop_schedule"),
                summary = if (stopSchedules.isEmpty()) {
                    t("android.common.not_configured")
                } else {
                    stopSchedules.joinToString(t("android.common.list_separator"))
                },
            )
            ChargeDivider()
            ChargeListRow(
                title = t("android.config.advanced.quiet_schedule"),
                summary = if (quietSchedules.isEmpty()) {
                    t("android.common.not_configured")
                } else {
                    quietSchedules.joinToString(t("android.common.list_separator"))
                },
            )
            Text(
                text = t("android.config.advanced.schedule_note"),
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
                modifier = Modifier
                    .chargeSectionItem()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
internal fun ConfigAdvancedScope.SamplingSection() {
    val spTitle = t("android.config.advanced.sampling")
    val spMatches = matchesConfigQuery(
        query,
        spTitle,
        t("android.config.advanced.history"),
        t("android.config.advanced.chart"),
    )
    if (spMatches) {
        val spModCount = SAMPLING_KEYS.count { mod(it) }
        ChargeSection(
            title = spTitle,
            collapsible = true,
            initiallyExpanded = false,
            forceExpand = searching,
            badgeText = modifiedBadge(spModCount),
            onResetSection = if (spModCount > 0) ({ vm.resetKeys(SAMPLING_KEYS) }) else null,
        ) {
            ChargeToggleRow(
                title = t("android.config.advanced.history"),
                checked = v("history_enable") == "1",
                modified = mod("history_enable"),
                onReset = { vm.resetKey("history_enable") },
            ) {
                setLocal("history_enable", if (it) "1" else "0")
            }
            ChargeDivider()
            ChargeToggleRow(
                title = t("android.config.advanced.chart"),
                checked = v("chart_show") == "1",
                modified = mod("chart_show"),
                onReset = { vm.resetKey("chart_show") },
            ) {
                setLocal("chart_show", if (it) "1" else "0")
            }
        }
    }
}
