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
import com.qsc.battery.data.model.CurrentConfig
import com.qsc.battery.ui.design.charge.ChargeChip
import com.qsc.battery.ui.design.charge.ChargeChipGroup
import com.qsc.battery.ui.design.charge.ChargeChoiceRow
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeModifiedTitle
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow

private val POWER_SAVING_KEYS = listOf(
    "power_saver",
    "power_profile",
    "screen_off_saver",
    "night_saver",
    "deep_idle_enable",
    "description_enable",
    "loop_interval_idle_sec",
    "loop_interval_idle_native_sec",
    "loop_interval_plugged_sec",
    "loop_interval_plugged_native_sec",
    "loop_interval_maintain_sec",
    "deep_after_sec",
    "deep_idle_sec",
    "heartbeat_sec",
)

private val STOP_BEHAVIOR_KEYS = listOf(
    "wireless_policy",
    "unplug_restore",
    "switch_batch_blind",
    "switch_hard_verify",
)

private val NOTIFY_SECTION_KEYS = listOf(
    "notify_charge_event",
    "notify_power_status",
    "notify_charge_kinds",
    "app_stop",
    "app_stop_list",
)

private val LOW_BATT_KEYS = listOf(
    "low_batt_warn",
    "low_batt_shutdown",
    "low_batt_temp_shutdown",
    "low_batt_shutdown_delay_sec",
    "low_batt_shutdown_min_uptime_sec",
)

private val SAMPLING_KEYS = listOf("history_enable", "chart_show")

private val DAEMON_KEYS = listOf("native_daemon", "native_impl")

internal val ALL_ADVANCED_CONF_KEYS: List<String> =
    POWER_SAVING_KEYS + STOP_BEHAVIOR_KEYS + NOTIFY_SECTION_KEYS + LOW_BATT_KEYS + SAMPLING_KEYS + DAEMON_KEYS

@Composable
internal fun ConfigAdvancedSections(
    vm: ConfigViewModel,
    ui: ConfigUiState,
    setLocal: (String, String) -> Unit,
    onEdit: (ConfigEditField) -> Unit,
    onEditNightSchedules: () -> Unit = {},
    query: String = "",
) {
    val conf = ui.conf
    fun v(key: String) = conf[key].orEmpty()
    fun mod(key: String) = isConfModified(conf, key)
    val messages = LocalI18nMessages.current
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)
    val searching = query.isNotBlank()
    val current = ui.current
    val defCurrent = CurrentConfig()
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

    val intervalRows = listOf(
        Triple(t("android.config.advanced.idle_interval"), "loop_interval_idle_sec", t("android.common.seconds")),
        Triple(t("android.config.advanced.idle_native_interval"), "loop_interval_idle_native_sec", t("android.common.seconds")),
        Triple(t("android.config.advanced.plugged_interval"), "loop_interval_plugged_sec", t("android.common.seconds")),
        Triple(t("android.config.advanced.plugged_native_interval"), "loop_interval_plugged_native_sec", t("android.common.seconds")),
        Triple(t("android.config.advanced.maintain_interval"), "loop_interval_maintain_sec", t("android.common.seconds")),
        Triple(t("android.config.advanced.deep_wait"), "deep_after_sec", t("android.common.seconds")),
        Triple(t("android.config.advanced.deep_idle_interval"), "deep_idle_sec", t("android.config.advanced.seconds_hours")),
        Triple(t("android.config.advanced.heartbeat_interval"), "heartbeat_sec", t("android.common.seconds")),
    )

    // 1. 省电与轮询
    val psTitle = t("android.config.advanced.power_saving")
    val psMatches = matchesConfigQuery(
        query,
        psTitle,
        t("android.config.advanced.power_saver"),
        t("android.config.advanced.profile"),
        t("android.config.advanced.profile_summary"),
        t("android.config.advanced.shallow_idle"),
        t("android.config.advanced.night_saver"),
        t("android.config.advanced.night_schedule"),
        t("android.config.advanced.deep_idle"),
        t("android.config.advanced.dynamic_description"),
    ) || intervalRows.any { (label, key, _) -> matchesConfigQuery(query, label, key) }

    if (psMatches) {
        val psModCount = POWER_SAVING_KEYS.count { mod(it) }
        ChargeSection(
            title = psTitle,
            collapsible = true,
            initiallyExpanded = true,
            forceExpand = searching,
            badgeText = if (psModCount > 0) t("android.config.modified_count", mapOf("count" to psModCount)) else null,
            onResetSection = if (psModCount > 0) ({ vm.resetKeys(POWER_SAVING_KEYS) }) else null,
        ) {
            var hasRow = false

            @Composable
            fun nextRow() {
                if (hasRow) ChargeDivider()
                hasRow = true
            }

            if (matchesConfigQuery(query, psTitle, t("android.config.advanced.power_saver"), "power_saver")) {
                nextRow()
                ChargeToggleRow(
                    title = t("android.config.advanced.power_saver"),
                    checked = v("power_saver") != "0",
                    modified = mod("power_saver"),
                    onReset = { vm.resetKey("power_saver") },
                ) {
                    setLocal("power_saver", if (it) "1" else "0")
                }
            }
            if (
                matchesConfigQuery(
                    query,
                    psTitle,
                    t("android.config.advanced.profile"),
                    t("android.config.advanced.profile_summary"),
                    "power_profile",
                )
            ) {
                nextRow()
                ChargeChoiceRow(
                    title = t("android.config.advanced.profile"),
                    chips = listOf(
                        ChargeChip("balanced", t("android.config.advanced.profile_balanced")),
                        ChargeChip("aggressive", t("android.config.advanced.profile_aggressive")),
                        ChargeChip("custom", t("android.config.advanced.profile_custom")),
                    ),
                    selectedId = v("power_profile").ifBlank { "balanced" },
                    summary = t("android.config.advanced.profile_summary"),
                    modified = mod("power_profile"),
                    onReset = { vm.resetKey("power_profile") },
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
            }
            if (matchesConfigQuery(query, psTitle, t("android.config.advanced.shallow_idle"), "screen_off_saver")) {
                nextRow()
                ChargeToggleRow(
                    title = t("android.config.advanced.shallow_idle"),
                    checked = v("screen_off_saver") != "0",
                    modified = mod("screen_off_saver"),
                    onReset = { vm.resetKey("screen_off_saver") },
                ) {
                    setLocal("screen_off_saver", if (it) "1" else "0")
                }
            }
            if (
                matchesConfigQuery(
                    query,
                    psTitle,
                    t("android.config.advanced.night_saver"),
                    t("android.config.advanced.night_schedule"),
                    "night_saver",
                )
            ) {
                nextRow()
                ChargeToggleRow(
                    title = t("android.config.advanced.night_saver"),
                    checked = v("night_saver") == "1",
                    modified = mod("night_saver"),
                    onReset = { vm.resetKey("night_saver") },
                ) {
                    setLocal("night_saver", if (it) "1" else "0")
                    if (it) vm.ensureDefaultNightSchedule()
                }
                if (v("night_saver") == "1") {
                    nextRow()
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
            }
            if (matchesConfigQuery(query, psTitle, t("android.config.advanced.deep_idle"), "deep_idle_enable")) {
                nextRow()
                ChargeToggleRow(
                    title = t("android.config.advanced.deep_idle"),
                    checked = v("deep_idle_enable") != "0",
                    modified = mod("deep_idle_enable"),
                    onReset = { vm.resetKey("deep_idle_enable") },
                ) {
                    setLocal("deep_idle_enable", if (it) "1" else "0")
                }
            }
            if (
                matchesConfigQuery(
                    query,
                    psTitle,
                    t("android.config.advanced.dynamic_description"),
                    t("android.config.advanced.dynamic_description_summary"),
                    "description_enable",
                )
            ) {
                nextRow()
                ChargeToggleRow(
                    title = t("android.config.advanced.dynamic_description"),
                    checked = v("description_enable") != "0",
                    summary = t("android.config.advanced.dynamic_description_summary"),
                    modified = mod("description_enable"),
                    onReset = { vm.resetKey("description_enable") },
                    onCheckedChange = {
                        setLocal("description_enable", if (it) "1" else "0")
                    },
                )
            }
            intervalRows.forEach { (title, key, unit) ->
                if (matchesConfigQuery(query, psTitle, title, key)) {
                    nextRow()
                    ChargeListRow(
                        title = title,
                        value = "${v(key).ifBlank { "--" }} $unit",
                        modified = mod(key),
                        onReset = { vm.resetKey(key) },
                        onClick = {
                            onEdit(ConfigEditField(title, unit, true, 1, { v(key) }) { setLocal(key, it) })
                        },
                    )
                }
            }
            if (!searching) {
                if (hasRow) ChargeDivider()
                Text(
                    text = t("android.config.advanced.power_saving_note"),
                    style = ChargeTheme.typography.caption,
                    color = ChargeTheme.colors.muted,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }

    // 2. 停充行为
    val sbTitle = t("android.config.advanced.stop_behavior")
    val sbMatches = matchesConfigQuery(
        query,
        sbTitle,
        t("android.config.advanced.wireless_policy"),
        t("android.config.advanced.unplug_restore"),
        t("android.config.advanced.unplug_restore_summary"),
        t("android.config.advanced.blind_write"),
        t("android.config.advanced.hard_verify"),
    )
    if (sbMatches) {
        val sbModCount = STOP_BEHAVIOR_KEYS.count { mod(it) }
        ChargeSection(
            title = sbTitle,
            collapsible = true,
            initiallyExpanded = true,
            forceExpand = searching,
            badgeText = if (sbModCount > 0) t("android.config.modified_count", mapOf("count" to sbModCount)) else null,
            onResetSection = if (sbModCount > 0) ({ vm.resetKeys(STOP_BEHAVIOR_KEYS) }) else null,
        ) {
            var hasSbRow = false

            @Composable
            fun nextSbRow() {
                if (hasSbRow) ChargeDivider()
                hasSbRow = true
            }

            if (matchesConfigQuery(query, sbTitle, t("android.config.advanced.wireless_policy"), "wireless_policy")) {
                nextSbRow()
                ChargeChoiceRow(
                    title = t("android.config.advanced.wireless_policy"),
                    chips = ChargePresets.wireless,
                    selectedId = v("wireless_policy").ifBlank { "same" },
                    modified = mod("wireless_policy"),
                    onReset = { vm.resetKey("wireless_policy") },
                    onSelect = { setLocal("wireless_policy", it) },
                )
            }
            if (
                matchesConfigQuery(
                    query,
                    sbTitle,
                    t("android.config.advanced.unplug_restore"),
                    t("android.config.advanced.unplug_restore_summary"),
                    "unplug_restore",
                )
            ) {
                nextSbRow()
                ChargeToggleRow(
                    title = t("android.config.advanced.unplug_restore"),
                    checked = v("unplug_restore") != "0",
                    summary = t("android.config.advanced.unplug_restore_summary"),
                    modified = mod("unplug_restore"),
                    onReset = { vm.resetKey("unplug_restore") },
                    onCheckedChange = {
                        setLocal("unplug_restore", if (it) "1" else "0")
                    },
                )
            }
            if (
                matchesConfigQuery(
                    query,
                    sbTitle,
                    t("android.config.advanced.blind_write"),
                    t("android.config.advanced.blind_write_summary"),
                    "switch_batch_blind",
                )
            ) {
                nextSbRow()
                ChargeToggleRow(
                    title = t("android.config.advanced.blind_write"),
                    checked = v("switch_batch_blind") != "0",
                    summary = t("android.config.advanced.blind_write_summary"),
                    modified = mod("switch_batch_blind"),
                    onReset = { vm.resetKey("switch_batch_blind") },
                    onCheckedChange = {
                        setLocal("switch_batch_blind", if (it) "1" else "0")
                    },
                )
            }
            if (
                matchesConfigQuery(
                    query,
                    sbTitle,
                    t("android.config.advanced.hard_verify"),
                    t("android.config.advanced.hard_verify_summary"),
                    "switch_hard_verify",
                )
            ) {
                nextSbRow()
                ChargeToggleRow(
                    title = t("android.config.advanced.hard_verify"),
                    checked = v("switch_hard_verify") == "1",
                    summary = t("android.config.advanced.hard_verify_summary"),
                    modified = mod("switch_hard_verify"),
                    onReset = { vm.resetKey("switch_hard_verify") },
                    onCheckedChange = {
                        setLocal("switch_hard_verify", if (it) "1" else "0")
                    },
                )
            }
        }
    }

    // 3. 通知与应用停充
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
            badgeText = if (nfModCount > 0) t("android.config.modified_count", mapOf("count" to nfModCount)) else null,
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
            ChargeDivider()
            ChargeToggleRow(
                title = t("android.config.advanced.power_notification"),
                checked = v("notify_power_status") == "1",
                modified = mod("notify_power_status"),
                onReset = { vm.resetKey("notify_power_status") },
            ) {
                setLocal("notify_power_status", if (it) "1" else "0")
            }
            ChargeDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ChargeModifiedTitle(
                    title = t("android.config.advanced.notification_types"),
                    modified = mod("notify_charge_kinds"),
                    onReset = { vm.resetKey("notify_charge_kinds") },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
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
            ChargeDivider()
            ChargeToggleRow(
                title = t("android.config.advanced.app_stop"),
                checked = v("app_stop") == "1",
                modified = mod("app_stop"),
                onReset = { vm.resetKey("app_stop") },
            ) {
                setLocal("app_stop", if (it) "1" else "0")
            }
            ChargeDivider()
            ChargeListRow(
                title = t("android.config.advanced.app_stop_list"),
                summary = v("app_stop_list").ifBlank { t("android.config.advanced.app_stop_list_empty") },
                modified = mod("app_stop_list"),
                onReset = { vm.resetKey("app_stop_list") },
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

    // 4. 低电量与过热保护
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
            badgeText = if (lbModCount > 0) t("android.config.modified_count", mapOf("count" to lbModCount)) else null,
            onResetSection = if (lbModCount > 0) ({ vm.resetKeys(LOW_BATT_KEYS) }) else null,
        ) {
            Text(
                text = t("android.config.advanced.low_battery_note"),
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            ChargeDivider()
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
            ChargeDivider()
            ChargeListRow(
                title = t("android.config.advanced.low_warning"),
                summary = v("low_batt_warn").ifBlank { "0" }.let {
                    if (it == "0") t("android.common.off") else t("android.config.advanced.warning_value", mapOf("value" to it))
                },
                modified = mod("low_batt_warn"),
                onReset = { vm.resetKey("low_batt_warn") },
                onClick = {
                    onEdit(
                        ConfigEditField(t("android.config.advanced.low_warning_edit"), t("android.config.advanced.low_warning_unit"), true, 1, { v("low_batt_warn") }) {
                            setLocal("low_batt_warn", it)
                        },
                    )
                },
            )
            ChargeDivider()
            ChargeListRow(
                title = t("android.config.advanced.auto_shutdown"),
                summary = v("low_batt_shutdown").ifBlank { "0" }.let {
                    if (it == "0") t("android.common.off") else t("android.config.advanced.shutdown_value", mapOf("value" to it))
                },
                modified = mod("low_batt_shutdown"),
                onReset = { vm.resetKey("low_batt_shutdown") },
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
            ChargeDivider()
            ChargeListRow(
                title = t("android.config.advanced.overheat_shutdown"),
                summary = v("low_batt_temp_shutdown").ifBlank { "0" }.let {
                    if (it == "0") t("android.common.off") else t("android.config.advanced.overheat_value", mapOf("value" to it))
                },
                modified = mod("low_batt_temp_shutdown"),
                onReset = { vm.resetKey("low_batt_temp_shutdown") },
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
            ChargeDivider()
            ChargeListRow(
                title = t("android.config.advanced.shutdown_delay"),
                summary = t("android.common.seconds_value", mapOf("value" to v("low_batt_shutdown_delay_sec").ifBlank { "60" })),
                modified = mod("low_batt_shutdown_delay_sec"),
                onReset = { vm.resetKey("low_batt_shutdown_delay_sec") },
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
            ChargeDivider()
            ChargeListRow(
                title = t("android.config.advanced.minimum_uptime"),
                summary = v("low_batt_shutdown_min_uptime_sec").ifBlank { "900" }.let {
                    if (it == "0") t("android.common.unlimited") else t("android.common.seconds_compact", mapOf("value" to it))
                },
                modified = mod("low_batt_shutdown_min_uptime_sec"),
                onReset = { vm.resetKey("low_batt_shutdown_min_uptime_sec") },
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
    }

    // 5. 时段摘要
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
                summary = if (stopSchedules.isEmpty()) t("android.common.not_configured") else stopSchedules.joinToString(t("android.common.list_separator")),
            )
            ChargeDivider()
            ChargeListRow(
                title = t("android.config.advanced.quiet_schedule"),
                summary = if (quietSchedules.isEmpty()) t("android.common.not_configured") else quietSchedules.joinToString(t("android.common.list_separator")),
            )
            ChargeDivider()
            Text(
                text = t("android.config.advanced.schedule_note"),
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }

    // 6. 历史采样与图表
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
            badgeText = if (spModCount > 0) t("android.config.modified_count", mapOf("count" to spModCount)) else null,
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

    // 7. 电流与旁路控制
    val ccTitle = t("android.config.advanced.current_control")
    val ccMatches = matchesConfigQuery(
        query,
        ccTitle,
        t("android.config.advanced.current_control_enable"),
        t("android.config.advanced.bypass"),
        t("android.config.advanced.bypass_mode"),
        t("android.config.advanced.block_usb"),
        t("android.config.advanced.temperature_current"),
        t("android.config.advanced.safe_temperature"),
        t("android.config.advanced.default_current"),
    )
    if (ccMatches) {
        val curModCount = listOf(
            current.current_control != defCurrent.current_control,
            current.bypass_enable != defCurrent.bypass_enable,
            current.bypass_mode != defCurrent.bypass_mode,
            current.usb_slow_block_enable != defCurrent.usb_slow_block_enable,
            current.usb_slow_block_min_level != defCurrent.usb_slow_block_min_level,
            current.temperature_current != defCurrent.temperature_current,
            current.safety_temp_max != defCurrent.safety_temp_max,
            current.default_current_max_limit != defCurrent.default_current_max_limit,
        ).count { it }
        ChargeSection(
            title = ccTitle,
            collapsible = true,
            initiallyExpanded = false,
            forceExpand = searching,
            badgeText = if (curModCount > 0) t("android.config.modified_count", mapOf("count" to curModCount)) else null,
            onResetSection = if (curModCount > 0) ({ vm.resetCurrentSection() }) else null,
        ) {
            ChargeToggleRow(
                title = t("android.config.advanced.current_control_enable"),
                checked = current.current_control == 1,
                modified = current.current_control != defCurrent.current_control,
                onReset = { vm.updateCurrent { c -> c.copy(current_control = defCurrent.current_control) } },
            ) {
                vm.updateCurrent { c -> c.copy(current_control = if (it) 1 else 0) }
            }
            ChargeDivider()
            ChargeToggleRow(
                title = t("android.config.advanced.bypass"),
                checked = current.bypass_enable == 1,
                modified = current.bypass_enable != defCurrent.bypass_enable,
                onReset = { vm.updateCurrent { c -> c.copy(bypass_enable = defCurrent.bypass_enable) } },
            ) {
                vm.updateCurrent { c -> c.copy(bypass_enable = if (it) 1 else 0) }
            }
            if (current.bypass_enable == 1) {
                ChargeDivider()
                ChargeChoiceRow(
                    title = t("android.config.advanced.bypass_mode"),
                    chips = ChargePresets.bypassMode,
                    selectedId = current.bypass_mode.ifBlank { "sim" },
                    modified = current.bypass_mode != defCurrent.bypass_mode,
                    onReset = { vm.updateCurrent { c -> c.copy(bypass_mode = defCurrent.bypass_mode) } },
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
            ChargeDivider()
            ChargeToggleRow(
                title = t("android.config.advanced.block_usb"),
                checked = current.usb_slow_block_enable == 1,
                modified = current.usb_slow_block_enable != defCurrent.usb_slow_block_enable,
                onReset = { vm.updateCurrent { c -> c.copy(usb_slow_block_enable = defCurrent.usb_slow_block_enable) } },
            ) {
                vm.updateCurrent { c -> c.copy(usb_slow_block_enable = if (it) 1 else 0) }
            }
            if (current.usb_slow_block_enable == 1) {
                ChargeDivider()
                ChargeListRow(
                    title = t("android.config.advanced.block_usb_level"),
                    value = "${current.usb_slow_block_min_level} %",
                    modified = current.usb_slow_block_min_level != defCurrent.usb_slow_block_min_level,
                    onReset = { vm.updateCurrent { c -> c.copy(usb_slow_block_min_level = defCurrent.usb_slow_block_min_level) } },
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
            ChargeDivider()
            ChargeToggleRow(
                title = t("android.config.advanced.temperature_current"),
                checked = current.temperature_current == 1,
                modified = current.temperature_current != defCurrent.temperature_current,
                onReset = { vm.updateCurrent { c -> c.copy(temperature_current = defCurrent.temperature_current) } },
            ) {
                vm.updateCurrent { c -> c.copy(temperature_current = if (it) 1 else 0) }
            }
            ChargeDivider()
            ChargeListRow(
                title = t("android.config.advanced.safe_temperature"),
                value = "${current.safety_temp_max} °C",
                modified = current.safety_temp_max != defCurrent.safety_temp_max,
                onReset = { vm.updateCurrent { c -> c.copy(safety_temp_max = defCurrent.safety_temp_max) } },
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
            ChargeDivider()
            ChargeChoiceRow(
                title = t("android.config.advanced.default_current"),
                chips = ChargePresets.currentA,
                selectedId = current.default_current_max_limit.toString(),
                summary = String.format("%.1f A", current.default_current_max_limit / 1_000_000.0),
                modified = current.default_current_max_limit != defCurrent.default_current_max_limit,
                onReset = { vm.updateCurrent { c -> c.copy(default_current_max_limit = defCurrent.default_current_max_limit) } },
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
    }

    // 8. 原生守护进程
    val dmTitle = t("android.config.advanced.daemon")
    val dmMatches = matchesConfigQuery(
        query,
        dmTitle,
        t("android.config.advanced.daemon_enable"),
        t("android.config.advanced.daemon_preference"),
        t("android.config.advanced.daemon_status"),
    )
    if (dmMatches) {
        val dmModCount = DAEMON_KEYS.count { mod(it) }
        ChargeSection(
            title = dmTitle,
            collapsible = true,
            initiallyExpanded = false,
            forceExpand = searching,
            badgeText = if (dmModCount > 0) t("android.config.modified_count", mapOf("count" to dmModCount)) else null,
            onResetSection = if (dmModCount > 0) ({ vm.resetKeys(DAEMON_KEYS) }) else null,
        ) {
            ChargeToggleRow(
                title = t("android.config.advanced.daemon_enable"),
                checked = v("native_daemon") == "1",
                modified = mod("native_daemon"),
                onReset = { vm.resetKey("native_daemon") },
            ) {
                setLocal("native_daemon", if (it) "1" else "0")
            }
            ChargeDivider()
            ChargeChoiceRow(
                title = t("android.config.advanced.daemon_preference"),
                chips = ChargePresets.nativeImpl,
                selectedId = v("native_impl").ifBlank { "rust" },
                modified = mod("native_impl"),
                onReset = { vm.resetKey("native_impl") },
                onSelect = { setLocal("native_impl", it) },
            )
            ChargeDivider()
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
}
