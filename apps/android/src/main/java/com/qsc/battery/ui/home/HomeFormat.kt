package com.qsc.battery.ui.home

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 电池温度（°C）。模块快照输出整数 °C，读不到快照时回落 sysfs 的 0.1°C；
 * 电池温度不可能达到 100°C，绝对值 ≥ 100 一律按 0.1°C 换算。
 */
internal fun parseTempC(raw: String): Float? {
    val v = raw.trim().toFloatOrNull() ?: return null
    return if (abs(v) >= 100f) v / 10f else v
}

internal fun formatTempC(tempC: Float?): String {
    if (tempC == null) return "--"
    val rounded = (tempC * 10f).roundToInt() / 10f
    return if (rounded % 1f == 0f) "${rounded.toInt()}°C" else String.format(Locale.ROOT, "%.1f°C", rounded)
}

/** current_now（µA）取绝对值转 mA；各机型正负号约定不一，方向由充电状态决定。 */
internal fun parseCurrentMa(raw: String): Int? {
    val ua = raw.trim().toLongOrNull() ?: return null
    return (abs(ua) / 1000L).toInt()
}

internal fun formatCurrentMa(ma: Int?): String = if (ma == null) "--" else "$ma mA"

internal fun formatVoltage(raw: String): String {
    val uv = raw.trim().toLongOrNull() ?: return "--"
    return String.format(Locale.ROOT, "%.2f V", uv / 1_000_000f)
}

internal fun formatWatts(currentRaw: String, voltageRaw: String): String {
    val ua = currentRaw.trim().toLongOrNull() ?: return "--"
    val uv = voltageRaw.trim().toLongOrNull() ?: return "--"
    val w = (abs(ua) / 1_000_000.0) * (uv / 1_000_000.0)
    return String.format(Locale.ROOT, "%.1f W", w)
}

/** 解析 battery_info 的 key=value 行。 */
internal fun parseKeyValues(raw: String): Map<String, String> = raw.lineSequence()
    .mapNotNull { line ->
        val idx = line.indexOf('=')
        if (idx <= 0) null else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
    }
    .toMap()

/**
 * 充到 [target]% 的预计分钟数：(target − level) × 实际容量 ÷ 当前电流。
 * 数据缺失、已达目标或电流过小（< 50mA）时返回 null，不做猜测。
 */
internal fun chargeEtaMinutes(level: Int?, target: Int, fullMah: Int?, currentMa: Int?): Int? {
    if (level == null || fullMah == null || currentMa == null) return null
    if (fullMah <= 0 || currentMa < 50 || level >= target) return null
    val needMah = (target - level) / 100f * fullMah
    val minutes = (needMah / currentMa * 60f).roundToInt()
    return minutes.takeIf { it in 1..24 * 60 }
}
