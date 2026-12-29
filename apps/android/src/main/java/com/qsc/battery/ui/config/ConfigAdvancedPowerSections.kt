package com.qsc.battery.ui.config

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.design.charge.ChargeChip
import com.qsc.battery.ui.design.charge.ChargeChoiceRow
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.chargeSectionItem

@Composable
internal fun ConfigAdvancedScope.PowerSavingSection() {
    val nightSchedules = ui.nightSchedules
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
    )

    if (psMatches) {
        val psModCount = POWER_SAVING_KEYS.count { mod(it) }
        ChargeSection(
            title = psTitle,
            collapsible = true,
            initiallyExpanded = true,
            forceExpand = searching,
            badgeText = modifiedBadge(psModCount),
            onResetSection = if (psModCount > 0) {
                (
                    {
                        vm.resetKeys(if (mod("power_profile")) POWER_SAVING_KEYS + PROFILE_INTERVAL_KEYS else POWER_SAVING_KEYS)
                    }
                    )
            } else {
                null
            },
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
                    onReset = { vm.resetKeys(PROFILE_INTERVAL_KEYS + "power_profile") },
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
                        showChevron = true,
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
            if (!searching) {
                Text(
                    text = t("android.config.advanced.power_saving_note"),
                    style = ChargeTheme.typography.caption,
                    color = ChargeTheme.colors.muted,
                    modifier = Modifier
                        .chargeSectionItem()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
internal fun ConfigAdvancedScope.IntervalSection() {
    val intervalRows = listOf(
        Triple(t("android.config.advanced.idle_interval"), "loop_interval_idle_sec", 10),
        Triple(t("android.config.advanced.idle_native_interval"), "loop_interval_idle_native_sec", 60),
        Triple(t("android.config.advanced.plugged_interval"), "loop_interval_plugged_sec", 5),
        Triple(t("android.config.advanced.plugged_native_interval"), "loop_interval_plugged_native_sec", 10),
        Triple(t("android.config.advanced.maintain_interval"), "loop_interval_maintain_sec", 10),
        Triple(t("android.config.advanced.deep_wait"), "deep_after_sec", 60),
        Triple(t("android.config.advanced.deep_idle_interval"), "deep_idle_sec", 300),
        Triple(t("android.config.advanced.heartbeat_interval"), "heartbeat_sec", 60),
    )
    val ivTitle = t("android.config.advanced.intervals")
    if (!matchesConfigQuery(query, ivTitle) && intervalRows.none { (label, key, _) -> matchesConfigQuery(query, label, key) }) {
        return
    }
    val ivModCount = INTERVAL_KEYS.count { mod(it) }
    val customProfile = v("power_profile") == "custom"
    // 切到自定义档位时自动展开，方便接着调整
    key(customProfile) {
        ChargeSection(
            title = ivTitle,
            collapsible = true,
            initiallyExpanded = customProfile,
            forceExpand = searching,
            badgeText = modifiedBadge(ivModCount),
            onResetSection = if (ivModCount > 0) {
                { vm.resetKeys(if (v("power_profile") == "aggressive") INTERVAL_KEYS + "power_profile" else INTERVAL_KEYS) }
            } else {
                null
            },
        ) {
            intervalRows.forEach { (title, key, step) ->
                if (matchesConfigQuery(query, ivTitle, title, key)) {
                    ChargeListRow(
                        title = title,
                        summary = durationHint(v(key)),
                        value = t("android.common.seconds_value", mapOf("value" to v(key).ifBlank { "--" })),
                        modified = mod(key),
                        onReset = { vm.resetKey(key) },
                        showChevron = true,
                        onClick = {
                            onEdit(
                                ConfigEditField(
                                    title = title,
                                    unit = t("android.common.seconds"),
                                    numeric = true,
                                    step = step,
                                    get = { v(key) },
                                    hint = if (key == "deep_idle_sec") t("android.config.advanced.seconds_hours") else null,
                                ) { setLocal(key, it) },
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ConfigAdvancedScope.StopBehaviorSection() {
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
            badgeText = modifiedBadge(sbModCount),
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
}

@Composable
internal fun ConfigAdvancedScope.DaemonSection() {
    val daemonStatus = ui.daemonStatus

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
            badgeText = modifiedBadge(dmModCount),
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
            ChargeChoiceRow(
                title = t("android.config.advanced.daemon_preference"),
                chips = ChargePresets.nativeImpl,
                selectedId = v("native_impl").ifBlank { "rust" },
                modified = mod("native_impl"),
                onReset = { vm.resetKey("native_impl") },
                onSelect = { setLocal("native_impl", it) },
            )
            ChargeListRow(
                title = t("android.config.advanced.daemon_status"),
                summary = daemonStatus.ifBlank { t("android.common.unknown") },
            )
            Column(
                modifier = Modifier
                    .chargeSectionItem()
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
