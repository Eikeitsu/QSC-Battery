package com.qsc.battery.ui.config

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeThresholdBand
import com.qsc.battery.ui.design.charge.chargeSectionItem
import com.qsc.battery.ui.design.charge.formatChargeValue

@Composable
internal fun ConfigWindowSection(conf: Map<String, String>) {
    val stop = conf["power_stop"].orEmpty()
    val resume = conf["power_start"].orEmpty()
    val tempOn = conf["temperature_switch"] == "1"
    val tempStop = conf["temperature_switch_stop"].orEmpty()
    val tempResume = conf["temperature_switch_start"].orEmpty()
    val stopInt = stop.toIntOrNull()
    val resumeInt = resume.toIntOrNull()
    val stopEnabled = stopInt != null && stopInt in 1..100
    val tempLine = if (tempOn) {
        listOf(tempStop, tempResume)
            .filter { it.isNotBlank() }
            .joinToString(" / ") { formatChargeValue(it, "°C") }
            .ifBlank { t("android.common.on") }
    } else {
        t("android.home.not_enabled")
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
        if (stopEnabled) {
            ChargeThresholdBand(
                levelPct = null,
                stopPct = stopInt,
                resumePct = resumeInt,
                charging = false,
                stopped = false,
                powered = false,
                modifier = Modifier
                    .chargeSectionItem()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        ChargeListRow(
            title = t("android.config.temp.enable"),
            value = tempLine,
        )
    }
}
