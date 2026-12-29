package com.qsc.battery.ui.config

import androidx.compose.runtime.Composable
import com.qsc.battery.data.model.CurrentConfig
import com.qsc.battery.ui.design.charge.ChargeChoiceRow
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeToggleRow

@Composable
internal fun ConfigAdvancedScope.CurrentControlSection() {
    val current = ui.current
    val defCurrent = CurrentConfig()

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
            badgeText = modifiedBadge(curModCount),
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
                    value = "${current.usb_slow_block_min_level}%",
                    modified = current.usb_slow_block_min_level != defCurrent.usb_slow_block_min_level,
                    onReset = { vm.updateCurrent { c -> c.copy(usb_slow_block_min_level = defCurrent.usb_slow_block_min_level) } },
                    showChevron = true,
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
                value = "${current.safety_temp_max}°C",
                modified = current.safety_temp_max != defCurrent.safety_temp_max,
                onReset = { vm.updateCurrent { c -> c.copy(safety_temp_max = defCurrent.safety_temp_max) } },
                showChevron = true,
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
                customValue = String.format(java.util.Locale.ROOT, "%.2f", current.default_current_max_limit / 1_000_000.0)
                    .trimEnd('0').trimEnd('.') + "A",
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
}
