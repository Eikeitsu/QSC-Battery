package com.qsc.battery.xposed

import com.qsc.battery.xposed.QscXpConsts.MCA_POWER_PATHS
import com.qsc.battery.xposed.QscXpConsts.MCA_REAL_TYPE_PATHS
import com.qsc.battery.xposed.QscXpConsts.PLUG_ONLINE_PATHS
import java.io.File

/**
 * 从 [QscXposedModule] 迁出的无实例状态插电探测（sysfs / BatteryService 反射）。
 * 节流与缓存（lastHeavyPlugProbe*）仍在 [QscXposedModule.probePlugged]。
 */

/** 优先 BatteryService 内部状态；读不到返回 null。 */
internal fun readPluggedFromService(service: Any?): Boolean? {
    if (service == null) return null
    runCatching {
        val f = findField(service.javaClass, "mPlugType") ?: return@runCatching
        f.isAccessible = true
        return f.getInt(service) != 0
    }
    runCatching {
        val hiField = findField(service.javaClass, "mHealthInfo") ?: return@runCatching
        hiField.isAccessible = true
        val hi = hiField.get(service) ?: return@runCatching
        val cls = hi.javaClass
        fun flag(name: String): Boolean = runCatching {
            val f = findField(cls, name) ?: return false
            f.isAccessible = true
            f.getBoolean(hi)
        }.getOrDefault(false)
        val plugged = flag("chargerAcOnline") || flag("chargerUsbOnline") ||
            flag("chargerWirelessOnline") || flag("chargerDockOnline")
        return plugged
    }
    return null
}

/** 与 Magisk qsc_ps_mca_adapter_live 对齐：online=0 时仍能看见适配器。 */
internal fun readMcaAdapterLive(): Boolean {
    for (path in MCA_REAL_TYPE_PATHS) {
        val v = runCatching { File(path).readText().trim() }.getOrNull() ?: continue
        if (v.isNotEmpty() &&
            !v.equals("Unknown", true) &&
            !v.equals("None", true)
        ) {
            return true
        }
    }
    for (path in MCA_POWER_PATHS) {
        val v = runCatching { File(path).readText().trim() }.getOrNull() ?: continue
        val n = v.toIntOrNull() ?: continue
        if (n > 0) return true
    }
    return false
}

/**
 * status 像在充且非明确放电。K90U 待机 Discharging+|I|大，故要求非 Discharging，
 * 且 |I|≥150mA 或 status∈{Charging,Full}。
 */
internal fun readChargingLikeNotDischarging(): Boolean {
    val st = runCatching {
        File("/sys/class/power_supply/battery/status").readText().trim()
    }.getOrNull() ?: return false
    if (st.equals("Discharging", true)) return false
    if (st.equals("Charging", true) || st.equals("Full", true)) return true
    // Not charging + 大电流（MCA 停充态也可能，但至少说明口上有电）
    val cur = runCatching {
        File("/sys/class/power_supply/battery/current_now").readText().trim().toLong()
    }.getOrNull() ?: return false
    var abs = kotlin.math.abs(cur)
    if (abs in 1 until 10_000L) abs *= 1000L // mA → µA
    return abs >= 150_000L
}

/**
 * USB VBUS 约 >3V。对齐 Magisk：µV>3_000_000 直接信；
 * mV(3k..20k) 仅当 usb online/present=1（避免未插电噪声假插电）。
 */
internal fun readVbusLive(): Boolean {
    val raw = runCatching {
        File("/sys/class/power_supply/usb/voltage_now").readText().trim()
    }.getOrNull() ?: return false
    val v = raw.toLongOrNull() ?: return false
    if (v > 3_000_000L) return true
    if (v in 3_000L..20_000L) {
        val online = runCatching {
            File("/sys/class/power_supply/usb/online").readText().trim()
        }.getOrNull()
        val present = runCatching {
            File("/sys/class/power_supply/usb/present").readText().trim()
        }.getOrNull()
        return online == "1" || present == "1"
    }
    return false
}

internal fun readPluggedSysfs(): Boolean {
    for (path in PLUG_ONLINE_PATHS) {
        val v = runCatching { File(path).readText().trim() }.getOrNull() ?: continue
        if (v == "1") return true
    }
    return false
}
