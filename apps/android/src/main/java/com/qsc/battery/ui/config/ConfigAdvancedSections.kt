package com.qsc.battery.ui.config

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.ui.design.charge.ChargeChip
import com.qsc.battery.ui.design.charge.ChargeChipGroup
import com.qsc.battery.ui.design.charge.ChargeChoiceRow
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow

@Composable
internal fun ConfigAdvancedSections(
    vm: ConfigViewModel,
    ui: ConfigUiState,
    setLocal: (String, String) -> Unit,
    onEdit: (ConfigEditField) -> Unit,
    onEditNightSchedules: () -> Unit = {},
) {
    val conf = ui.conf
    fun v(key: String) = conf[key].orEmpty()
    val messages = LocalI18nMessages.current
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)
    val current = ui.current
    val stopSchedules = ui.stopSchedules
    val quietSchedules = ui.quietSchedules
    val nightSchedules = ui.nightSchedules
    val daemonStatus = ui.daemonStatus
    val notifyKinds = v("notify_charge_kinds")
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
        .ifEmpty { setOf("stop", "resume", "fail") }

    ChargeSection(title = t("android.config.advanced.power_saving")) {
        ChargeToggleRow(t("android.config.advanced.power_saver"), v("power_saver") != "0") {
            setLocal("power_saver", if (it) "1" else "0")
        }
        ChargeChoiceRow(
            title = t("android.config.advanced.profile"),
            chips = listOf(
                ChargeChip("balanced", t("android.config.advanced.profile_balanced")),
                ChargeChip("aggressive", t("android.config.advanced.profile_aggressive")),
                ChargeChip("custom", t("android.config.advanced.profile_custom")),
            ),
            selectedId = v("power_profile").ifBlank { "balanced" },
            summary = t("android.config.advanced.profile_summary"),
            onSelect = {
                when (it) {
                    "aggressive" -> {
                        vm.setLocals(
                            "power_profile" to it,
                            "loop_interval_idle_native_sec" to "3600",
                            "deep_idle_sec" to "7200",
                            "heartbeat_sec" to "1800",
                        )
                    }

                    "balanced" -> {
                        vm.setLocals(
                            "power_profile" to it,
                            "loop_interval_idle_native_sec" to "1800",
                            "deep_idle_sec" to "3600",
                            "heartbeat_sec" to "600",
                        )
                    }

                    else -> setLocal("power_profile", it)
                }
            },
        )
        ChargeDivider()
        ChargeToggleRow(t("android.config.advanced.shallow_idle"), v("screen_off_saver") != "0") {
            setLocal("screen_off_saver", if (it) "1" else "0")
        }
        ChargeToggleRow(t("android.config.advanced.night_saver"), v("night_saver") == "1") {
            setLocal("night_saver", if (it) "1" else "0")
            if (it) vm.ensureDefaultNightSchedule()
        }
        if (v("night_saver") == "1") {
            ChargeListRow(
                title = t("android.config.advanced.night_schedule"),
                summary = if (nightSchedules.isEmpty()) {
                    t("android.config.advanced.night_schedule_empty")
                } else {
                    nightSchedules.joinToString(t("android.common.list_separator"))
                },
                onClick = { onEditNightSchedules() },
            )
        }
        ChargeToggleRow(t("android.config.advanced.deep_idle"), v("deep_idle_enable") != "0") {
            setLocal("deep_idle_enable", if (it) "1" else "0")
        }
        ChargeToggleRow(
            title = t("android.config.advanced.dynamic_description"),
            checked = v("description_enable") != "0",
            summary = t("android.config.advanced.dynamic_description_summary"),
            onCheckedChange = {
                setLocal("description_enable", if (it) "1" else "0")
            },
        )
        listOf(
            Triple(t("android.config.advanced.idle_interval"), "loop_interval_idle_sec", t("android.common.seconds")),
            Triple(t("android.config.advanced.idle_native_interval"), "loop_interval_idle_native_sec", t("android.common.seconds")),
            Triple(t("android.config.advanced.plugged_interval"), "loop_interval_plugged_sec", t("android.common.seconds")),
            Triple(t("android.config.advanced.plugged_native_interval"), "loop_interval_plugged_native_sec", t("android.common.seconds")),
            Triple(t("android.config.advanced.near_interval"), "loop_interval_sec", t("android.common.seconds")),
            Triple(t("android.config.advanced.maintain_interval"), "loop_interval_maintain_sec", t("android.common.seconds")),
            Triple(t("android.config.advanced.near_window"), "loop_interval_near_window", "%"),
            Triple(t("android.config.advanced.deep_wait"), "deep_after_sec", t("android.common.seconds")),
            Triple(t("android.config.advanced.deep_idle_interval"), "deep_idle_sec", t("android.config.advanced.seconds_hours")),
            Triple(t("android.config.advanced.heartbeat_interval"), "heartbeat_sec", t("android.common.seconds")),
        ).forEach { (title, key, unit) ->
            ChargeListRow(
                title = title,
                value = "${v(key).ifBlank { "--" }} $unit",
                onClick = {
                    onEdit(ConfigEditField(title, unit, true, 1, { v(key) }) { setLocal(key, it) })
                },
            )
        }
        Text(
            text = t("android.config.advanced.power_saving_note"),
            style = ChargeTheme.typography.caption,
            color = ChargeTheme.colors.muted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }

    ChargeSection(title = t("android.config.advanced.stop_behavior")) {
        ChargeChoiceRow(
            title = t("android.config.advanced.wake_lock"),
            chips = ChargePresets.wakeLock,
            selectedId = v("stop_hold_wakelock").ifBlank { "auto" },
            summary = t("android.config.advanced.wake_lock_summary"),
            onSelect = { setLocal("stop_hold_wakelock", it) },
        )
        ChargeDivider()
        ChargeChoiceRow(
            title = t("android.config.advanced.wireless_policy"),
            chips = ChargePresets.wireless,
            selectedId = v("wireless_policy").ifBlank { "same" },
            onSelect = { setLocal("wireless_policy", it) },
        )
        ChargeDivider()
        ChargeToggleRow(
            title = t("android.config.advanced.unplug_restore"),
            checked = v("unplug_restore") != "0",
            summary = t("android.config.advanced.unplug_restore_summary"),
            onCheckedChange = {
                setLocal("unplug_restore", if (it) "1" else "0")
            },
        )
        ChargeDivider()
        ChargeToggleRow(
            title = t("android.config.advanced.blind_write"),
            checked = v("switch_batch_blind") != "0",
            summary = t("android.config.advanced.blind_write_summary"),
            onCheckedChange = {
                setLocal("switch_batch_blind", if (it) "1" else "0")
            },
        )
        ChargeDivider()
        ChargeToggleRow(
            title = t("android.config.advanced.hard_verify"),
            checked = v("switch_hard_verify") == "1",
            summary = t("android.config.advanced.hard_verify_summary"),
            onCheckedChange = {
                setLocal("switch_hard_verify", if (it) "1" else "0")
            },
        )
    }

    ChargeSection(title = t("android.config.advanced.notifications")) {
        ChargeToggleRow(t("android.config.advanced.charge_notifications"), v("notify_charge_event") == "1") {
            setLocal("notify_charge_event", if (it) "1" else "0")
        }
        ChargeToggleRow(t("android.config.advanced.power_notification"), v("notify_power_status") == "1") {
            setLocal("notify_power_status", if (it) "1" else "0")
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = t("android.config.advanced.notification_types"),
                style = ChargeTheme.typography.body,
                color = ChargeTheme.colors.ink,
            )
            ChargeChipGroup(
                chips = ChargePresets.notifyKinds,
                selectedId = null,
                onSelect = {},
                multiSelect = true,
                selectedIds = notifyKinds,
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
        ChargeToggleRow(t("android.config.advanced.app_stop"), v("app_stop") == "1") {
            setLocal("app_stop", if (it) "1" else "0")
        }
        ChargeListRow(
            title = t("android.config.advanced.app_stop_list"),
            summary = v("app_stop_list").ifBlank { t("android.config.advanced.app_stop_list_empty") },
            onClick = {
                onEdit(
                    ConfigEditField(t("android.config.advanced.app_stop_list"), "", false, null, { v("app_stop_list") }) {
                        setLocal("app_stop_list", it)
                    },
                )
            },
        )
    }

    ChargeSection(title = t("android.config.advanced.low_battery")) {
        Text(
            text = t("android.config.advanced.low_battery_note"),
            style = ChargeTheme.typography.caption,
            color = ChargeTheme.colors.muted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        ChargeListRow(
            title = t("android.config.advanced.fill_recommended"),
            summary = t("android.config.advanced.fill_recommended_summary"),
            onClick = {
                setLocal("low_batt_warn", "15")
                setLocal("low_batt_shutdown", "5")
                setLocal("low_batt_temp_shutdown", "55")
                setLocal("low_batt_shutdown_delay_sec", "60")
                setLocal("low_batt_shutdown_min_uptime_sec", "900")
            },
        )
        ChargeListRow(
            title = t("android.config.advanced.low_warning"),
            summary = v("low_batt_warn").ifBlank { "0" }.let {
                if (it == "0") t("android.common.off") else t("android.config.advanced.warning_value", mapOf("value" to it))
            },
            onClick = {
                onEdit(
                    ConfigEditField(t("android.config.advanced.low_warning_edit"), t("android.config.advanced.low_warning_unit"), true, 1, { v("low_batt_warn") }) {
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
            onClick = {
                onEdit(
                    ConfigEditField(t("android.config.advanced.auto_shutdown_edit"), t("android.config.advanced.auto_shutdown_unit"), true, 1, {
                        v("low_batt_shutdown")
                    }) {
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
            onClick = {
                onEdit(
                    ConfigEditField(t("android.config.advanced.overheat_shutdown_edit"), t("android.config.advanced.overheat_unit"), true, 1, {
                        v("low_batt_temp_shutdown")
                    }) {
                        setLocal("low_batt_temp_shutdown", it)
                    },
                )
            },
        )
        ChargeListRow(
            title = t("android.config.advanced.shutdown_delay"),
            summary = t("android.common.seconds_value", mapOf("value" to v("low_batt_shutdown_delay_sec").ifBlank { "60" })),
            onClick = {
                onEdit(
                    ConfigEditField(t("android.config.advanced.shutdown_delay"), t("android.common.seconds"), true, 1, {
                        v("low_batt_shutdown_delay_sec")
                    }) {
                        setLocal("low_batt_shutdown_delay_sec", it)
                    },
                )
            },
        )
        ChargeListRow(
            title = t("android.config.advanced.minimum_uptime"),
            summary = v("low_batt_shutdown_min_uptime_sec").ifBlank { "900" }.let {
                if (it == "0") t("android.common.unlimited") else t("android.common.seconds_compact", mapOf("value" to it))
            },
            onClick = {
                onEdit(
                    ConfigEditField(t("android.config.advanced.minimum_uptime"), t("android.config.advanced.minimum_uptime_unit"), true, 1, {
                        v("low_batt_shutdown_min_uptime_sec")
                    }) {
                        setLocal("low_batt_shutdown_min_uptime_sec", it)
                    },
                )
            },
        )
    }

    ChargeSection(title = t("android.config.advanced.schedule_summary")) {
        ChargeListRow(
            title = t("android.config.advanced.stop_schedule"),
            summary = if (stopSchedules.isEmpty()) t("android.common.not_configured") else stopSchedules.joinToString(t("android.common.list_separator")),
        )
        ChargeListRow(
            title = t("android.config.advanced.quiet_schedule"),
            summary = if (quietSchedules.isEmpty()) t("android.common.not_configured") else quietSchedules.joinToString(t("android.common.list_separator")),
        )
        Text(
            text = t("android.config.advanced.schedule_note"),
            style = ChargeTheme.typography.caption,
            color = ChargeTheme.colors.muted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }

    ChargeSection(title = t("android.config.advanced.sampling")) {
        ChargeToggleRow(t("android.config.advanced.history"), v("history_enable") == "1") {
            setLocal("history_enable", if (it) "1" else "0")
        }
        ChargeToggleRow(t("android.config.advanced.chart"), v("chart_show") == "1") {
            setLocal("chart_show", if (it) "1" else "0")
        }
    }

    ChargeSection(title = t("android.config.advanced.current_control")) {
        ChargeToggleRow(t("android.config.advanced.current_control_enable"), current.current_control == 1) {
            vm.updateCurrent { c -> c.copy(current_control = if (it) 1 else 0) }
        }
        ChargeToggleRow(t("android.config.advanced.bypass"), current.bypass_enable == 1) {
            vm.updateCurrent { c -> c.copy(bypass_enable = if (it) 1 else 0) }
        }
        if (current.bypass_enable == 1) {
            ChargeChoiceRow(
                title = t("android.config.advanced.bypass_mode"),
                chips = ChargePresets.bypassMode,
                selectedId = current.bypass_mode.ifBlank { "sim" },
                onSelect = { mode ->
                    vm.updateCurrent { c ->
                        c.copy(
                            bypass_mode = when (mode) {
                                "auto", "oplus" -> mode
                                else -> "sim"
                            },
                        )
                    }
                },
            )
        }
        ChargeToggleRow(t("android.config.advanced.block_usb"), current.usb_slow_block_enable == 1) {
            vm.updateCurrent { c -> c.copy(usb_slow_block_enable = if (it) 1 else 0) }
        }
        if (current.usb_slow_block_enable == 1) {
            ChargeListRow(
                title = t("android.config.advanced.block_usb_level"),
                value = "${current.usb_slow_block_min_level} %",
                onClick = {
                    onEdit(
                        ConfigEditField(t("android.config.advanced.block_usb_level"), "%", true, 1, {
                            current.usb_slow_block_min_level.toString()
                        }) {
                            val n = it.toIntOrNull() ?: current.usb_slow_block_min_level
                            vm.updateCurrent { c ->
                                c.copy(usb_slow_block_min_level = n.coerceIn(1, 50))
                            }
                        },
                    )
                },
            )
        }
        ChargeToggleRow(t("android.config.advanced.temperature_current"), current.temperature_current == 1) {
            vm.updateCurrent { c -> c.copy(temperature_current = if (it) 1 else 0) }
        }
        ChargeListRow(
            title = t("android.config.advanced.safe_temperature"),
            value = "${current.safety_temp_max} °C",
            onClick = {
                onEdit(
                    ConfigEditField(t("android.config.advanced.safe_temperature"), "°C", true, 1, {
                        current.safety_temp_max.toString()
                    }) {
                        vm.updateCurrent { c ->
                            c.copy(safety_temp_max = it.toIntOrNull() ?: c.safety_temp_max)
                        }
                    },
                )
            },
        )
        ChargeChoiceRow(
            title = t("android.config.advanced.default_current"),
            chips = ChargePresets.currentA,
            selectedId = current.default_current_max_limit.toString(),
            summary = String.format("%.1f A", current.default_current_max_limit / 1_000_000.0),
            onSelect = {
                vm.updateCurrent { c ->
                    c.copy(
                        default_current_max_limit = it.toLongOrNull()
                            ?: c.default_current_max_limit,
                    )
                }
            },
            onCustom = {
                onEdit(
                    ConfigEditField(t("android.config.advanced.default_current_ua"), "µA", true, 100_000, {
                        current.default_current_max_limit.toString()
                    }) {
                        vm.updateCurrent { c ->
                            c.copy(
                                default_current_max_limit = it.toLongOrNull()
                                    ?: c.default_current_max_limit,
                            )
                        }
                    },
                )
            },
        )
    }

    ChargeSection(title = t("android.config.advanced.daemon")) {
        ChargeToggleRow(t("android.config.advanced.daemon_enable"), v("native_daemon") == "1") {
            setLocal("native_daemon", if (it) "1" else "0")
        }
        ChargeChoiceRow(
            title = t("android.config.advanced.daemon_preference"),
            chips = ChargePresets.nativeImpl,
            selectedId = v("native_impl").ifBlank { "rust" },
            onSelect = { setLocal("native_impl", it) },
        )
        ChargeListRow(
            title = t("android.config.advanced.daemon_status"),
            summary = daemonStatus.ifBlank { t("android.common.unknown") },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChargeSecondaryButton(
                text = t("android.config.advanced.daemon_check"),
                equalHeight = true,
                onClick = { vm.checkDaemon() },
            )
            ChargeSecondaryButton(
                text = t("android.config.advanced.daemon_install"),
                equalHeight = true,
                onClick = {
                    vm.installDaemon(v("native_impl").ifBlank { "rust" })
                },
            )
        }
    }
}
