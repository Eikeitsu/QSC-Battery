package com.qsc.battery.ui.theme

import com.qsc.battery.data.i18n.I18nMessages

/** 颜色模式（含动态取色 / 纯黑）。 */
enum class ColorMode(val value: Int) {
    SYSTEM(0),
    LIGHT(1),
    DARK(2),
    MONET_SYSTEM(3),
    MONET_LIGHT(4),
    MONET_DARK(5),
    DARK_AMOLED(6),
    ;

    companion object {
        fun fromValue(value: Int) = entries.find { it.value == value } ?: SYSTEM
    }

    val isSystem: Boolean get() = value == 0 || value == 3
    val isDark: Boolean get() = value == 2 || value == 5 || value == 6
    val isAmoled: Boolean get() = value == 6
    val isMonet: Boolean get() = value >= 3
}

enum class PaletteStyleName(val wire: String) {
    TonalSpot("TonalSpot"),
    Neutral("Neutral"),
    Vibrant("Vibrant"),
    Expressive("Expressive"),
    Rainbow("Rainbow"),
    FruitSalad("FruitSalad"),
    Monochrome("Monochrome"),
    Fidelity("Fidelity"),
    Content("Content"),
    ;

    companion object {
        fun fromWire(s: String?) = entries.find { it.wire.equals(s, true) } ?: TonalSpot
    }
}

enum class ChargeAnimShape(val wire: String) {
    Battery("battery"),
    Ring("ring"),
    ;

    companion object {
        fun fromWire(s: String?) = entries.find { it.wire.equals(s, ignoreCase = true) } ?: Battery
    }
}

enum class BatteryOrientation(val wire: String) {
    Vertical("vertical"),
    Horizontal("horizontal"),
    ;

    companion object {
        fun fromWire(s: String?) = entries.find { it.wire.equals(s, ignoreCase = true) } ?: Vertical
    }
}

enum class BatteryFillStyle(val wire: String) {
    Liquid("liquid"),
    Blocks("blocks"),
    Solid("solid"),
    ;

    companion object {
        fun fromWire(s: String?) = entries.find { it.wire.equals(s, ignoreCase = true) } ?: Liquid
    }
}

enum class RingEffect(val wire: String) {
    SoftPulse("soft_pulse"),
    ArcOrbit("arc_orbit"),
    NeonMinimal("neon_minimal"),
    LiquidRise("liquid_rise"),
    Concentric("concentric"),
    PlasmaWave("plasma_wave"),
    ;

    companion object {
        fun fromWire(s: String?) = entries.find { it.wire.equals(s, ignoreCase = true) } ?: SoftPulse
    }
}

/**
 * 首页充电动画配置。
 * 横屏不支持液体：归一化时 Liquid → Solid。
 */
data class ChargeAnimConfig(
    val shape: ChargeAnimShape = ChargeAnimShape.Battery,
    val batteryOrientation: BatteryOrientation = BatteryOrientation.Vertical,
    val batteryFill: BatteryFillStyle = BatteryFillStyle.Liquid,
    val ringEffect: RingEffect = RingEffect.SoftPulse,
) {
    fun normalized(): ChargeAnimConfig {
        if (shape != ChargeAnimShape.Battery) return this
        if (batteryOrientation == BatteryOrientation.Horizontal &&
            batteryFill == BatteryFillStyle.Liquid
        ) {
            return copy(batteryFill = BatteryFillStyle.Solid)
        }
        return this
    }

    fun summaryLabel(messages: I18nMessages = I18nMessages.Empty): String {
        val cfg = normalized()
        return when (cfg.shape) {
            ChargeAnimShape.Battery -> messages.t(
                "android.appearance.anim.battery_summary",
                mapOf(
                    "orientation" to messages.t(
                        if (cfg.batteryOrientation == BatteryOrientation.Vertical) {
                            "android.appearance.anim.vertical"
                        } else {
                            "android.appearance.anim.horizontal"
                        },
                    ),
                    "fill" to messages.t(
                        when (cfg.batteryFill) {
                            BatteryFillStyle.Liquid -> "android.appearance.anim.liquid"
                            BatteryFillStyle.Blocks -> "android.appearance.anim.blocks"
                            BatteryFillStyle.Solid -> "android.appearance.anim.solid"
                        },
                    ),
                ),
            )

            ChargeAnimShape.Ring -> messages.t(
                "android.appearance.anim.ring_summary",
                mapOf(
                    "effect" to messages.t(
                        when (cfg.ringEffect) {
                            RingEffect.SoftPulse -> "android.appearance.anim.effect.soft_pulse"
                            RingEffect.ArcOrbit -> "android.appearance.anim.effect.arc_orbit"
                            RingEffect.NeonMinimal -> "android.appearance.anim.effect.neon"
                            RingEffect.LiquidRise -> "android.appearance.anim.effect.liquid_rise"
                            RingEffect.Concentric -> "android.appearance.anim.effect.concentric"
                            RingEffect.PlasmaWave -> "android.appearance.anim.effect.plasma"
                        },
                    ),
                ),
            )
        }
    }

    companion object {
        val Default = ChargeAnimConfig()
    }
}

data class ThemeSettings(
    val colorMode: ColorMode = ColorMode.SYSTEM,
    val keyColor: Int = 0xFF0B6E4F.toInt(),
    val paletteStyle: PaletteStyleName = PaletteStyleName.TonalSpot,
    val colorSpec: String = "SPEC_2021",
    /** 动态取色时改用系统壁纸色（Android 12+），忽略种子色 */
    val wallpaperColor: Boolean = false,
    val alternativeIcon: Boolean = false,
    val dynamicBatteryIcon: Boolean = false,
    /** 首页是否展示配置档快捷切换（默认关） */
    val homeProfileSwitcher: Boolean = false,
    /** 最近一次应用的配置档名称（仅 UI 展示） */
    val activeConfigProfile: String = "",
    /** 首页充电动画配置 */
    val chargeAnim: ChargeAnimConfig = ChargeAnimConfig.Default,
)
