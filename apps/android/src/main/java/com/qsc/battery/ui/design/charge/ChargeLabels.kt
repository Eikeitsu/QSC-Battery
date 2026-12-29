package com.qsc.battery.ui.design.charge

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material.icons.outlined.PowerOff
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.qsc.battery.data.i18n.I18nMessages
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.ChargeEvent

/** Presets aligned with WebUI. Labels are i18n keys (or literal units). */
object ChargePresets {
    val powerStop = listOf(
        ChargeChip("80", "80%"),
        ChargeChip("85", "85%"),
        ChargeChip("90", "90%"),
        ChargeChip("95", "95%"),
        ChargeChip("100", "100%"),
        ChargeChip("110", "android.common.close"),
    )
    val powerStart = listOf(
        ChargeChip("70", "70%"),
        ChargeChip("75", "75%"),
        ChargeChip("80", "80%"),
        ChargeChip("85", "85%"),
        ChargeChip("90", "90%"),
        ChargeChip("95", "95%"),
    )
    val tempStop = listOf(
        ChargeChip("45", "45°C"),
        ChargeChip("50", "50°C"),
        ChargeChip("55", "55°C"),
        ChargeChip("60", "60°C"),
    )
    val tempStart = listOf(
        ChargeChip("35", "35°C"),
        ChargeChip("40", "40°C"),
        ChargeChip("45", "45°C"),
        ChargeChip("50", "50°C"),
    )
    val currentA = listOf(
        ChargeChip("2000000", "2A"),
        ChargeChip("3000000", "3A"),
        ChargeChip("5000000", "5A"),
        ChargeChip("6000000", "6A"),
        ChargeChip("8000000", "8A"),
    )
    val bypassMode = listOf(
        ChargeChip("sim", "android.preset.bypass.sim"),
        ChargeChip("auto", "android.preset.bypass.auto"),
        ChargeChip("oplus", "android.preset.bypass.oplus"),
    )
    val trickleMode = listOf(
        ChargeChip("auto", "android.preset.trickle.auto"),
        ChargeChip("current", "android.preset.trickle.current"),
        ChargeChip("time", "android.preset.trickle.time"),
    )
    val nativeImpl = listOf(
        ChargeChip("rust", "android.preset.daemon.rust"),
        ChargeChip("c", "android.preset.daemon.c"),
        ChargeChip("off", "android.preset.daemon.off"),
    )
    val wireless = listOf(
        ChargeChip("same", "android.preset.wireless.same"),
        ChargeChip("ignore", "android.preset.wireless.ignore"),
    )
    val notifyKinds = listOf(
        ChargeChip("stop", "android.preset.notify.stop"),
        ChargeChip("resume", "android.preset.notify.resume"),
        ChargeChip("fail", "android.preset.notify.fail"),
    )
    val logLevels = listOf(
        ChargeChip("", "android.preset.log.all"),
        ChargeChip("info", "android.preset.log.info"),
        ChargeChip("warn", "android.preset.log.warn"),
        ChargeChip("error", "android.preset.log.error"),
        ChargeChip("debug", "android.preset.log.debug"),
    )
}

fun batteryStatusLabel(
    raw: String,
    powered: Boolean = false,
    stopped: Boolean = false,
    messages: I18nMessages = I18nMessages.Empty,
): String {
    if (stopped) return messages.t("android.charge.status.stopped")
    return when (raw.trim().lowercase()) {
        "charging", "2" ->
            if (powered) {
                messages.t("android.charge.status.charging")
            } else {
                messages.t("android.charge.status.not_charging")
            }

        "full", "5" ->
            if (powered) {
                messages.t("android.charge.status.full")
            } else {
                messages.t("android.charge.status.not_charging")
            }

        "discharging", "3" -> messages.t("android.charge.status.not_charging")

        "not charging", "not_charging", "4" ->
            if (powered) {
                messages.t("android.charge.status.powering")
            } else {
                messages.t("android.charge.status.not_charging")
            }

        "unknown", "1", "" ->
            if (powered) {
                messages.t("android.charge.status.plugged")
            } else {
                messages.t("android.charge.status.unknown")
            }

        else -> when {
            powered -> raw.ifBlank { messages.t("android.charge.status.plugged") }
            else -> messages.t("android.charge.status.not_charging")
        }
    }
}

fun chargeEventTypeLabel(
    type: String,
    messages: I18nMessages = I18nMessages.Empty,
): String = when (type.uppercase()) {
    "PLUG" -> messages.t("android.charge.event.plug")
    "UNPLUG" -> messages.t("android.charge.event.unplug")
    "CHARGE_START" -> messages.t("android.charge.event.charge_start")
    "CHARGE_STOP" -> messages.t("android.charge.event.charge_stop")
    "MAINTAIN" -> messages.t("android.charge.event.maintain")
    "HEALTH" -> messages.t("android.charge.event.health")
    "THERMAL" -> messages.t("android.charge.event.thermal")
    "WARNING" -> messages.t("android.charge.event.warning")
    "CUSTOM" -> messages.t("android.charge.event.custom")
    else -> type
}

fun chargeEventIcon(type: String): ImageVector = when (type.uppercase()) {
    "PLUG" -> Icons.Outlined.Power
    "UNPLUG" -> Icons.Outlined.PowerOff
    "CHARGE_START" -> Icons.Outlined.BatteryChargingFull
    "CHARGE_STOP" -> Icons.Outlined.PauseCircle
    "THERMAL" -> Icons.Outlined.Thermostat
    "WARNING" -> Icons.Outlined.WarningAmber
    "HEALTH" -> Icons.Outlined.MonitorHeart
    else -> Icons.Outlined.Bolt
}

private val healthSampleRe = Regex("""^.+ soh=(\S+) cycles=(\S+)$""")

/** 每日健康采样的机器格式换成可读文案，读不到的字段不展示。 */
fun chargeEventDetail(event: ChargeEvent, messages: I18nMessages): String {
    val detail = event.detail.trim()
    if (!event.type.equals("HEALTH", ignoreCase = true)) return detail
    val m = healthSampleRe.matchEntire(detail) ?: return detail
    val (soh, cycles) = m.destructured
    return buildList {
        add(messages.t("android.charge.event.health_daily"))
        if (soh != "--") add(messages.t("android.charge.event.health_soh", mapOf("value" to soh)))
        if (cycles != "--") add(messages.t("android.charge.event.health_cycles", mapOf("value" to cycles)))
    }.joinToString(" · ")
}

@Composable
fun chargeEventTint(type: String): Color = when (type.uppercase()) {
    "PLUG", "CHARGE_START" -> ChargeTheme.colors.accent
    "CHARGE_STOP", "MAINTAIN" -> ChargeTheme.colors.success
    "THERMAL", "WARNING" -> ChargeTheme.colors.warn
    else -> ChargeTheme.colors.muted
}

/**
 * 是否展示充电动效 / 「充电中」角标。
 * 必须已插电且未停充；未插电时即使 status=2 也不显示充电中。
 */
fun isActivelyCharging(statusRaw: String, powered: Boolean, stopped: Boolean): Boolean {
    if (stopped || !powered) return false
    return when (statusRaw.trim().lowercase()) {
        "3", "discharging" -> false
        "charging", "2" -> true
        "full", "5" -> true
        "not charging", "not_charging", "4" -> false
        "unknown", "1", "" -> true
        else -> true
    }
}
