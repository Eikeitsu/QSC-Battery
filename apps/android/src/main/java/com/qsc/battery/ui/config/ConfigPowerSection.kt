package com.qsc.battery.ui.config

import androidx.compose.runtime.Composable
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.ui.design.charge.ChargeChoiceRow
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePresets
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeToggleRow

@Composable
internal fun ConfigPowerSection(
    conf: Map<String, String>,
    setLocal: (String, String) -> Unit,
    onEdit: (ConfigEditField) -> Unit,
) {
    fun v(key: String) = conf[key].orEmpty()
    val messages = LocalI18nMessages.current
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)
    ChargeSection(title = t("android.config.power.section")) {
        ChargeChoiceRow(
            title = t("android.config.power.stop"),
            chips = ChargePresets.powerStop,
            selectedId = v("power_stop").ifBlank { null },
            onSelect = {
                setLocal("power_stop", it)
                if (it != "100" && v("charge_full") == "1") {
                    setLocal("charge_full", "0")
                }
            },
            onCustom = {
                onEdit(
                    ConfigEditField(t("android.config.power.stop_level"), "%", true, 1, { v("power_stop") }) {
                        setLocal("power_stop", it)
                        if (it != "100" && v("charge_full") == "1") {
                            setLocal("charge_full", "0")
                        }
                    },
                )
            },
        )
        ChargeDivider()
        ChargeChoiceRow(
            title = t("android.config.power.resume"),
            chips = ChargePresets.powerStart,
            selectedId = v("power_start").ifBlank { null },
            onSelect = { setLocal("power_start", it) },
            onCustom = {
                onEdit(
                    ConfigEditField(t("android.config.power.resume_level"), "%", true, 1, { v("power_start") }) {
                        setLocal("power_start", it)
                    },
                )
            },
        )
        ChargeDivider()
        ChargeListRow(
            title = t("android.config.power.stop_delay"),
            value = t(
                "android.common.seconds_value",
                mapOf("value" to v("power_stop_time").ifBlank { "--" }),
            ),
            summary = if (v("charge_full") == "1" && v("power_stop") == "100") {
                t("android.config.power.delay_ignored")
            } else {
                null
            },
            onClick = {
                onEdit(
                    ConfigEditField(
                        t("android.config.power.stop_delay"),
                        t("android.common.seconds"),
                        true,
                        1,
                        { v("power_stop_time") },
                    ) {
                        setLocal("power_stop_time", it)
                    },
                )
            },
        )
        ChargeToggleRow(
            title = t("android.config.power.full_then_stop"),
            checked = v("charge_full") == "1" && v("power_stop") == "100",
            summary = if (v("power_stop") == "100") {
                t("android.config.power.full_then_stop_summary")
            } else {
                t("android.config.power.full_then_stop_requirement")
            },
            enabled = v("power_stop") == "100",
            onCheckedChange = {
                if (it && v("power_stop") != "100") return@ChargeToggleRow
                setLocal("charge_full", if (it) "1" else "0")
            },
        )
        if (v("charge_full") == "1" && v("power_stop") == "100") {
            ChargeChoiceRow(
                title = t("android.config.power.trickle_mode"),
                chips = ChargePresets.trickleMode,
                selectedId = v("charge_full_mode").ifBlank { "auto" },
                summary = when (v("charge_full_mode")) {
                    "time" -> t("android.config.power.trickle_time")
                    "current" -> t("android.config.power.trickle_current")
                    else -> t("android.config.power.trickle_auto")
                },
                onSelect = { setLocal("charge_full_mode", it) },
            )
        }
        ChargeToggleRow(
            title = t("android.config.power.auto_replug"),
            checked = v("power_reset") == "1",
            summary = t("android.config.power.auto_replug_summary"),
            onCheckedChange = {
                setLocal("power_reset", if (it) "1" else "0")
            },
        )
        ChargeToggleRow(t("android.config.power.compatibility"), v("compatibility_mode") == "1") {
            setLocal("compatibility_mode", if (it) "1" else "0")
        }
    }
}
