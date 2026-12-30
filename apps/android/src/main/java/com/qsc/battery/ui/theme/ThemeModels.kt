package com.qsc.battery.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.I18nMessages

/** 界面组件风格：Material 3 Expressive 或 HyperOS（miuix）。 */
enum class UiStyle(val wire: String) {
    Material("material"),
    Miuix("miuix"),
    ;

    companion object {
        fun fromWire(s: String?) = entries.find { it.wire.equals(s, ignoreCase = true) } ?: Material
    }

    val isMiuix: Boolean get() = this == Miuix
}

/** 主导航底栏形态：贴底常规栏或悬浮胶囊栏。 */
enum class BottomBarStyle(val wire: String) {
    Docked("docked"),
    Floating("floating"),
    ;

    companion object {
        fun fromWire(s: String?) = entries.find { it.wire.equals(s, ignoreCase = true) } ?: Docked
    }

    val isFloating: Boolean get() = this == Floating
}

/** 深浅色模式；纯黑背景由 [ThemeSettings.pureBlack] 控制，壁纸取色由 [ThemeSettings.dynamicColor] 控制。 */
enum class ColorMode(val value: Int) {
    SYSTEM(0),
    LIGHT(1),
    DARK(2),
    ;

    companion object {
        /** 无法识别的值（含已移除的模式）一律回落到跟随系统 */
        fun fromValue(value: Int) = entries.find { it.value == value } ?: SYSTEM
    }

    val isSystem: Boolean get() = this == SYSTEM
    val isDark: Boolean get() = this == DARK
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
    val uiStyle: UiStyle = UiStyle.Material,
    val bottomBarStyle: BottomBarStyle = BottomBarStyle.Docked,
    val colorMode: ColorMode = ColorMode.SYSTEM,
    /** 深色下启用纯黑（#000000）页面底色 */
    val pureBlack: Boolean = false,
    val keyColor: Int = 0xFF0B6E4F.toInt(),
    val paletteStyle: PaletteStyleName = PaletteStyleName.TonalSpot,
    val colorSpec: String = "SPEC_2021",
    /** 壁纸取色（Android 12+）：配色取自系统壁纸；关闭或系统不支持时由种子色生成 */
    val dynamicColor: Boolean = false,
    /** 桌面使用备用环形图标 */
    val alternativeIcon: Boolean = false,
    /** 界面缩放倍率，见 [UiScale] */
    val uiScale: Float = UiScale.DEFAULT,
    /** 首页是否展示配置档快捷切换（默认关） */
    val homeProfileSwitcher: Boolean = false,
    /** 最近一次应用的配置档名称（仅 UI 展示） */
    val activeConfigProfile: String = "",
    /** 首页充电动画配置 */
    val chargeAnim: ChargeAnimConfig = ChargeAnimConfig.Default,
    /** 顶栏、底栏使用半透明模糊 */
    val enableBlur: Boolean = true,
    /** Android 14+ 预测性返回动画 */
    val enablePredictiveBack: Boolean = true,
)

/** 界面缩放：按倍率整体放大或缩小 dp 与 sp，不改动系统显示大小。 */
object UiScale {
    const val DEFAULT = 1f
    const val MIN = 0.8f
    const val MAX = 1.2f
    const val STEP = 0.05f

    /** [MIN]..[MAX] 之间按 [STEP] 划分的中间刻度数（不含两端） */
    val sliderSteps: Int = Math.round((MAX - MIN) / STEP) - 1

    /** 越界或非法值回落到默认倍率，并对齐到最近的刻度 */
    fun sanitize(value: Float?): Float {
        if (value == null || value.isNaN() || value < MIN - 0.001f || value > MAX + 0.001f) return DEFAULT
        return Math.round(value / STEP) * STEP
    }
}

val LocalUiStyle = staticCompositionLocalOf { UiStyle.Material }
val LocalBottomBarStyle = staticCompositionLocalOf { BottomBarStyle.Docked }
val LocalEnableBlur = staticCompositionLocalOf { false }

/** 主 Tab 页底部需要预留的间距（常规底栏仅需普通留白，悬浮胶囊底栏需避开浮层高度 + 手势条）。 */
val LocalBottomBarPadding = compositionLocalOf { 20.dp }
