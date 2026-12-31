package com.qsc.battery.ui.config

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeCard
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeThresholdBand
import com.qsc.battery.ui.design.charge.formatChargeValue
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle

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
    val material = LocalUiStyle.current == UiStyle.Material
    val colors = ChargeTheme.colors
    val muted = if (material) MaterialTheme.colorScheme.onSurfaceVariant else colors.muted
    val ink = if (material) MaterialTheme.colorScheme.onSurface else colors.ink
    val tempLine = if (tempOn) {
        listOf(tempStop, tempResume)
            .filter { it.isNotBlank() }
            .joinToString(" / ") { formatChargeValue(it, "°C") }
            .ifBlank { t("android.common.on") }
    } else {
        t("android.home.not_enabled")
    }
    ChargeCard(hero = true) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = t("android.config.window.section"),
                style = if (material) MaterialTheme.typography.titleSmall else ChargeTheme.typography.caption,
                color = muted,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val cellShape = RoundedCornerShape(ChargeTheme.dimens.radiusMd)
                val cellColor = if (material) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    colors.surfaceHigh
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(cellShape)
                        .background(cellColor)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = t("android.config.power.stop"),
                        style = if (material) MaterialTheme.typography.bodyMedium else ChargeTheme.typography.caption,
                        color = muted,
                    )
                    Text(
                        text = if (stop.isBlank()) t("android.common.not_configured") else formatChargeValue(stop, "%"),
                        style = if (material) {
                            MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold)
                        } else {
                            ChargeTheme.typography.largeTitle.copy(fontWeight = FontWeight.SemiBold)
                        },
                        color = ink,
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(cellShape)
                        .background(cellColor)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = t("android.config.power.resume"),
                        style = if (material) MaterialTheme.typography.bodyMedium else ChargeTheme.typography.caption,
                        color = muted,
                    )
                    Text(
                        text = if (resume.isBlank()) t("android.common.not_configured") else formatChargeValue(resume, "%"),
                        style = if (material) {
                            MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold)
                        } else {
                            ChargeTheme.typography.largeTitle.copy(fontWeight = FontWeight.SemiBold)
                        },
                        color = ink,
                    )
                }
            }
            if (stopEnabled) {
                ChargeThresholdBand(
                    levelPct = null,
                    stopPct = stopInt,
                    resumePct = resumeInt,
                    charging = false,
                    stopped = false,
                    powered = false,
                )
            }
            Text(
                text = "${t("android.config.temp.enable")} · $tempLine",
                style = if (material) MaterialTheme.typography.bodyMedium else ChargeTheme.typography.caption,
                color = muted,
            )
        }
    }
}
