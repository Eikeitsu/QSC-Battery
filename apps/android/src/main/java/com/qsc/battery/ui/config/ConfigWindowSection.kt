package com.qsc.battery.ui.config

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeThresholdBand
import com.qsc.battery.ui.design.charge.formatChargeValue
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Card as MiuixCard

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
    val result = when {
        !stopEnabled -> t("android.home.gauge.disabled")

        resume.isNotBlank() -> t(
            "android.home.master.rule_summary",
            mapOf("stop" to stop, "resume" to resume),
        )

        else -> formatChargeValue(stop, "%")
    }
    val tempLine = if (tempOn) {
        listOf(tempStop, tempResume)
            .filter { it.isNotBlank() }
            .joinToString(" / ") { formatChargeValue(it, "°C") }
            .ifBlank { t("android.common.on") }
    } else {
        t("android.home.not_enabled")
    }
    val body: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = t("android.config.window.section"),
                style = if (material) MaterialTheme.typography.labelLarge else ChargeTheme.typography.caption,
                color = muted,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = t("android.config.power.stop"),
                        style = if (material) MaterialTheme.typography.bodyMedium else ChargeTheme.typography.caption,
                        color = muted,
                    )
                    Text(
                        text = if (stop.isBlank()) t("android.common.not_configured") else formatChargeValue(stop, "%"),
                        style = if (material) {
                            MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold)
                        } else {
                            ChargeTheme.typography.title
                        },
                        color = ink,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = t("android.config.power.resume"),
                        style = if (material) MaterialTheme.typography.bodyMedium else ChargeTheme.typography.caption,
                        color = muted,
                    )
                    Text(
                        text = if (resume.isBlank()) t("android.common.not_configured") else formatChargeValue(resume, "%"),
                        style = if (material) {
                            MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold)
                        } else {
                            ChargeTheme.typography.title
                        },
                        color = ink,
                    )
                }
            }
            ChargeThresholdBand(
                levelPct = null,
                stopPct = stopInt,
                resumePct = resumeInt,
                charging = false,
                stopped = false,
                powered = false,
            )
            Text(
                text = result,
                style = if (material) MaterialTheme.typography.bodyLarge else ChargeTheme.typography.body,
                color = ink,
            )
            Text(
                text = "${t("android.config.temp.enable")} · $tempLine",
                style = if (material) MaterialTheme.typography.bodyMedium else ChargeTheme.typography.caption,
                color = muted,
            )
        }
    }
    if (material) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = colors.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            body()
        }
    } else {
        MiuixCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = ChargeTheme.dimens.radiusLg,
            insideMargin = PaddingValues(0.dp),
        ) {
            body()
        }
    }
}
