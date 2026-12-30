package com.qsc.battery.ui.config

import androidx.compose.runtime.Composable
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.formatChargeValue

@Composable
internal fun ConfigWindowSection(conf: Map<String, String>) {
    val stop = conf["power_stop"].orEmpty()
    val resume = conf["power_start"].orEmpty()
    val tempOn = conf["temperature_switch"] == "1"
    val tempStop = conf["temperature_switch_stop"].orEmpty()
    val tempResume = conf["temperature_switch_start"].orEmpty()
    val stopInt = stop.toIntOrNull()
    val stopEnabled = stopInt != null && stopInt in 1..100
    val result = when {
        !stopEnabled -> t("android.home.gauge.disabled")

        resume.isNotBlank() -> t(
            "android.home.master.rule_summary",
            mapOf("stop" to stop, "resume" to resume),
        )

        else -> formatChargeValue(stop, "%")
    }
    ChargeSection(title = t("android.config.window.section")) {
        ChargeListRow(
            title = t("android.config.power.stop"),
            value = if (stop.isBlank()) t("android.common.not_configured") else formatChargeValue(stop, "%"),
        )
        ChargeListRow(
            title = t("android.config.power.resume"),
            value = if (resume.isBlank()) t("android.common.not_configured") else formatChargeValue(resume, "%"),
        )
        ChargeListRow(
            title = t("android.config.temp.enable"),
            value = if (tempOn) {
                listOf(tempStop, tempResume)
                    .filter { it.isNotBlank() }
                    .joinToString(" / ") { formatChargeValue(it, "°C") }
                    .ifBlank { t("android.common.on") }
            } else {
                t("android.home.not_enabled")
            },
        )
        ChargeListRow(
            title = t("android.config.window.result"),
            summary = result,
        )
    }
}
