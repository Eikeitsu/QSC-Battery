package com.qsc.battery.ui.design.charge

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.theme.BatteryFillStyle
import com.qsc.battery.ui.theme.BatteryOrientation
import com.qsc.battery.ui.theme.ChargeAnimConfig
import com.qsc.battery.ui.theme.ChargeAnimShape
import com.qsc.battery.ui.theme.RingEffect
import kotlin.math.abs

/**
 * 首页电量 Hero。由 [ChargeAnimConfig] 配置电池/圆环及填充效果。
 */
@Composable
fun ChargeHero(
    levelText: String,
    percent: Float?,
    statusLine: String,
    subtitle: String,
    charging: Boolean = false,
    /** 内核 current_now（µA）；仅充电时驱动动效强弱/快慢。 */
    currentUa: String = "",
    anim: ChargeAnimConfig = ChargeAnimConfig.Default,
) {
    val cfg = anim.normalized()
    val p = (percent ?: 0f).coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = p,
        animationSpec = tween(800, easing = FastOutSlowInEasing),
        label = "hero",
    )
    val currentEnergy = remember(currentUa, charging) {
        chargeCurrentEnergy(currentUa, charging)
    }
    when (cfg.shape) {
        ChargeAnimShape.Battery -> when (cfg.batteryFill) {
            BatteryFillStyle.Liquid -> ChargeHeroBattery(
                levelText,
                statusLine,
                subtitle,
                charging,
                animated,
                currentEnergy,
            )

            BatteryFillStyle.Blocks -> ChargeHeroBatteryBlocks(
                levelText = levelText,
                statusLine = statusLine,
                subtitle = subtitle,
                charging = charging,
                level = animated,
                currentEnergy = currentEnergy,
                horizontal = cfg.batteryOrientation == BatteryOrientation.Horizontal,
            )

            BatteryFillStyle.Solid -> ChargeHeroBatterySolid(
                levelText = levelText,
                statusLine = statusLine,
                subtitle = subtitle,
                charging = charging,
                level = animated,
                currentEnergy = currentEnergy,
                horizontal = cfg.batteryOrientation == BatteryOrientation.Horizontal,
            )
        }

        ChargeAnimShape.Ring -> when (cfg.ringEffect) {
            RingEffect.SoftPulse -> ChargeHeroPulse(
                levelText,
                statusLine,
                subtitle,
                charging,
                animated,
                currentEnergy,
            )

            RingEffect.ArcOrbit -> ChargeHeroOrbit(
                levelText,
                statusLine,
                subtitle,
                charging,
                animated,
                currentEnergy,
            )

            RingEffect.NeonMinimal -> ChargeHeroRingNeon(
                levelText,
                statusLine,
                subtitle,
                charging,
                animated,
                currentEnergy,
            )

            RingEffect.LiquidRise -> ChargeHeroRingLiquidRise(
                levelText,
                statusLine,
                subtitle,
                charging,
                animated,
                currentEnergy,
            )

            RingEffect.Concentric -> ChargeHeroRingConcentric(
                levelText,
                statusLine,
                subtitle,
                charging,
                animated,
                currentEnergy,
            )

            RingEffect.PlasmaWave -> ChargeHeroRingPlasma(
                levelText,
                statusLine,
                subtitle,
                charging,
                animated,
                currentEnergy,
            )
        }
    }
}

/**
 * 充电电流强度 0..1。未充电恒为 0。
 * 约 10A 视为满档（0→1）；读不到电流时给中等默认，避免浪完全静死。
 * 例：2.5A≈0.25、5A≈0.5、6.5A≈0.65、10A=1。
 */
private fun chargeCurrentEnergy(currentUa: String, charging: Boolean): Float {
    if (!charging) return 0f
    val ua = currentUa.toLongOrNull() ?: return 0.4f
    val amps = abs(ua) / 1_000_000f
    return (amps / 10f).coerceIn(0f, 1f)
}

@Composable
fun ChargeMetricRow(items: List<Pair<String, String>>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.take(3).forEach { (label, value) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(ChargeTheme.dimens.radiusMd))
                    .background(ChargeTheme.colors.surface)
                    .border(1.dp, ChargeTheme.colors.stroke, RoundedCornerShape(ChargeTheme.dimens.radiusMd))
                    .padding(14.dp),
            ) {
                Text(text = label, style = ChargeTheme.typography.caption, color = ChargeTheme.colors.muted)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = value,
                    style = ChargeTheme.typography.headline,
                    color = ChargeTheme.colors.ink,
                )
            }
        }
    }
}
