package com.qsc.battery.xposed

/**
 * [QscXposedModule] 原 companion 常量（路径表、时序、内置管理器包名）。
 * 仅从类内迁出，数值/内容不变。
 */
internal object QscXpConsts {
    const val TAG = "QscXp"
    const val ARM_RECHECK_MS = 60_000L

    /** 随 BatteryService 周期性续命；Magisk 以 ~48h 新鲜度判定注入 */
    const val ALIVE_HEARTBEAT_MS = 6L * 60L * 60L * 1000L
    const val PKG_LIST_CACHE_MS = 8_000L
    const val POLICY_CACHE_MS = 15_000L
    const val VERBOSE_CACHE_MS = 5_000L
    const val FG_IDLE_CACHE_MS = 10_000L
    const val VIEWER_LOG_DEBOUNCE_MS = 2_000L

    /** 进出管理器边沿稳定时间（防抖） */
    const val MANAGER_STABLE_MS = 3_000L

    /** 普通 App 前台落盘稳定时间（≈800ms，与列表墓碑进入对齐） */
    const val FG_STABLE_DEBOUNCE_MS = 800L
    const val LOG_MAX_BYTES = 48_000L
    const val LOG_KEEP_BYTES = 24_000
    const val VIEWER_QUEUE_MAX_BYTES = 4_096L
    const val VIEWER_QUEUE_KEEP_LINES = 16

    val LOG_PATHS = listOf(
        "/data/system/qsc_xp.log",
        "/data/local/tmp/qsc_xp.log",
        "/cache/qsc_xp.log",
    )

    val ALIVE_PATHS = listOf(
        "/data/system/qsc_xp_alive",
        "/data/local/tmp/qsc_xp_alive",
        "/cache/qsc_xp_alive",
        "/data/adb/modules/QSC_Battery/data/xp_alive",
    )

    val PLUG_ONLINE_PATHS = listOf(
        "/sys/class/power_supply/usb/online",
        "/sys/class/power_supply/usb/present",
        "/sys/class/power_supply/pc_port/online",
        "/sys/class/power_supply/ac/online",
        "/sys/class/power_supply/wireless/online",
        "/sys/class/power_supply/dc/online",
        "/sys/class/power_supply/main-charger/online",
        "/sys/class/power_supply/battery/charger_online",
        // UCSI / 小米：K90U 常 online=0，但 UCSI 口仍 online=1
        "/sys/class/power_supply/ucsi-source-psy-soc:qcom,pmic_glink:qcom,ucsi1/online",
    )

    val MCA_REAL_TYPE_PATHS = listOf(
        "/sys/devices/platform/soc/soc:mca_business_charger/real_type",
        "/sys/devices/platform/soc/soc:mca_charger/real_type",
        "/sys/class/xm_power/charger/mca_business_charger/real_type",
        "/sys/class/power_supply/usb/real_type",
    )

    val MCA_POWER_PATHS = listOf(
        "/sys/devices/platform/soc/soc:mca_business_charger/power_max",
        "/sys/devices/platform/soc/soc:mca_business_charger/quick_charge_type",
        "/sys/devices/platform/soc/soc:mca_strategy_quick_charge/power_max",
        "/sys/devices/platform/soc/soc:mca_strategy_quick_charge/quick_charge_type",
    )

    /** 插电边沿短持锁：叫醒 DeepPark 中的 Magisk 主循环 */
    const val PLUG_WAKELOCK_TAG = "qsc_xp_plug"
    const val PLUG_WAKELOCK_HOLD_MS = 5_000L

    /** 未插电时 MCA/电流重探最小间隔（ms） */
    const val PLUG_HEAVY_PROBE_MS = 3_000L

    /** 详细日志下插电探测状态最小间隔（ms），避免刷屏 */
    const val PLUG_VERBOSE_STATUS_MS = 30_000L

    /** 与 module/bin/lib/manager_viewers.sh 内置表保持同步（冷启动尚无 pkgs 文件时也能命中） */
    val BUILTIN_MANAGER_PKGS = setOf(
        "com.topjohnwu.magisk",
        "io.github.vvb2060.magisk",
        "io.github.huskydg.magisk",
        "com.rifsxd.ksunext",
        "me.weishu.kernelsu",
        "com.tiann.kernelsu",
        "com.sukisu.nova",
        "com.sukisu.ultra",
        "org.bakasu.bakasu",
        "com.resukisu.resukisu",
        "me.yuki.fina",
        "me.bmax.apatch",
        "me.garfieldhan.apatch.next",
        "me.yuki.aster",
        "me.yuki.folk",
        "com.dergoogler.mmrl",
        "com.dergoogler.mmrl.wx",
        "com.dergoogler.mmrl.ksuwebui",
        "io.github.a13e300.ksuwebui",
        "com.yujincheng1994.wx",
    )
}
