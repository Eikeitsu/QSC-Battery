package com.qsc.battery.ui.design.charge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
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
    val targetEnergy = remember(currentUa, charging) {
        chargeCurrentEnergy(currentUa, charging)
    }
    // 电流每次轮询是阶跃变化，平滑后光晕/波幅才会渐变而不是跳档
    val currentEnergy by animateFloatAsState(
        targetValue = targetEnergy,
        animationSpec = tween(1200, easing = FastOutSlowInEasing),
        label = "heroEnergy",
    )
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

enum class MetricTone { Normal, Positive, Caution, Danger }

data class ChargeMetricItem(
    val label: String,
    val value: String,
    val sublabel: String? = null,
    val tone: MetricTone = MetricTone.Normal,
    val icon: ImageVector? = null,
)

@Composable
fun ChargeMetricRow(items: List<Pair<String, String>>) {
    ChargeMetricCards(
        metrics = items.map { (label, value) -> ChargeMetricItem(label = label, value = value) },
    )
}

@Composable
fun ChargeMetricCards(metrics: List<ChargeMetricItem>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        metrics.take(3).forEach { item ->
            val targetValueColor = when (item.tone) {
                MetricTone.Positive -> ChargeTheme.colors.accent
                MetricTone.Caution -> ChargeTheme.colors.warn
                MetricTone.Danger -> ChargeTheme.colors.danger
                MetricTone.Normal -> ChargeTheme.colors.ink
            }
            val targetTint = when (item.tone) {
                MetricTone.Danger -> ChargeTheme.colors.danger.copy(alpha = 0.06f)
                MetricTone.Caution -> ChargeTheme.colors.warn.copy(alpha = 0.06f)
                MetricTone.Positive -> ChargeTheme.colors.accent.copy(alpha = 0.05f)
                MetricTone.Normal -> Color.Transparent
            }
            val targetBorder = when (item.tone) {
                MetricTone.Danger -> ChargeTheme.colors.danger.copy(alpha = 0.30f)
                MetricTone.Caution -> ChargeTheme.colors.warn.copy(alpha = 0.28f)
                MetricTone.Positive -> ChargeTheme.colors.accent.copy(alpha = 0.22f)
                MetricTone.Normal -> ChargeTheme.colors.stroke
            }
            val valueColor by animateColorAsState(targetValueColor, tween(280), label = "metricVal")
            val tintColor by animateColorAsState(targetTint, tween(280), label = "metricTint")
            val borderColor by animateColorAsState(targetBorder, tween(280), label = "metricBorder")
            val shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(ChargeTheme.colors.surface)
                    .background(tintColor)
                    .border(1.dp, borderColor, shape)
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (item.icon != null) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = if (item.tone == MetricTone.Normal) {
                                ChargeTheme.colors.muted
                            } else {
                                valueColor
                            },
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = item.label,
                        style = ChargeTheme.typography.caption,
                        color = ChargeTheme.colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Column {
                    ChargeRollingText(value = item.value) { shown ->
                        Text(
                            text = shown,
                            style = ChargeTheme.typography.headline,
                            color = valueColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!item.sublabel.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.sublabel,
                            style = ChargeTheme.typography.caption,
                            color = ChargeTheme.colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** 首页停充 / 恢复阈值可视化标尺卡片。 */
@Composable
fun ChargePolicyGauge(
    levelPct: Int?,
    stopPct: Int?,
    resumePct: Int?,
    charging: Boolean,
    stopped: Boolean,
    powered: Boolean,
    onClick: () -> Unit,
) {
    val stopEnabled = stopPct != null && stopPct in 1..100
    val stopClamped = (stopPct ?: 100).coerceIn(0, 100)
    val resumeClamped = (resumePct ?: 0).coerceIn(0, stopClamped)
    val curFrac by animateFloatAsState(
        targetValue = ((levelPct ?: 0).coerceIn(0, 100)) / 100f,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "gaugeLevel",
    )
    val chipPair = when {
        !stopEnabled -> t("android.home.gauge.disabled") to ChargeChipTone.Neutral
        stopped && powered -> t("android.home.gauge.holding") to ChargeChipTone.Ok
        charging -> t("android.home.gauge.charging_to", mapOf("stop" to stopClamped)) to ChargeChipTone.Update
        levelPct != null && levelPct <= resumeClamped -> t("android.home.gauge.below_resume") to ChargeChipTone.Caution
        else -> "$resumeClamped% – $stopClamped%" to ChargeChipTone.Neutral
    }
    val thumbTarget = when {
        stopped && powered -> ChargeTheme.colors.success
        charging -> ChargeTheme.colors.accent
        levelPct != null && levelPct <= 20 -> ChargeTheme.colors.warn
        else -> ChargeTheme.colors.accent
    }
    val thumbColor by animateColorAsState(thumbTarget, tween(300), label = "gaugeThumb")
    val trackColor = ChargeTheme.colors.surfaceStrong
    val bandColor = ChargeTheme.colors.accent.copy(alpha = 0.22f)
    val stopTickColor = ChargeTheme.colors.accent
    val resumeTickColor = ChargeTheme.colors.muted.copy(alpha = 0.65f)
    val surfaceColor = ChargeTheme.colors.surface

    val shape = RoundedCornerShape(ChargeTheme.dimens.radiusLg)
    val interaction = remember { MutableInteractionSource() }
    val pressed = rememberPressScale(interaction, pressedScale = 0.98f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(pressed)
            .clip(shape)
            .background(ChargeTheme.colors.surface)
            .border(1.dp, ChargeTheme.colors.stroke, shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = t("android.home.gauge.title"),
                style = ChargeTheme.typography.body,
                color = ChargeTheme.colors.ink,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            ChargeStatusChip(text = chipPair.first, tone = chipPair.second)
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = ChargeTheme.colors.muted.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp),
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
        ) {
            val barH = 10.dp.toPx()
            val topY = (size.height - barH) / 2f
            val r = CornerRadius(barH / 2f, barH / 2f)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, topY),
                size = Size(size.width, barH),
                cornerRadius = r,
            )
            if (stopEnabled) {
                val xStart = size.width * (resumeClamped / 100f)
                val xStop = size.width * (stopClamped / 100f)
                if (xStop > xStart) {
                    drawRoundRect(
                        color = bandColor,
                        topLeft = Offset(xStart, topY),
                        size = Size(xStop - xStart, barH),
                        cornerRadius = r,
                    )
                }
                val tickW = 2.dp.toPx()
                drawLine(
                    color = resumeTickColor,
                    start = Offset(xStart, topY - 2.5.dp.toPx()),
                    end = Offset(xStart, topY + barH + 2.5.dp.toPx()),
                    strokeWidth = tickW,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = stopTickColor,
                    start = Offset(xStop, topY - 2.5.dp.toPx()),
                    end = Offset(xStop, topY + barH + 2.5.dp.toPx()),
                    strokeWidth = tickW,
                    cap = StrokeCap.Round,
                )
            }
            if (levelPct != null) {
                val cx = (size.width * curFrac).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())
                val cy = size.height / 2f
                drawCircle(color = thumbColor.copy(alpha = 0.18f), radius = 9.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = surfaceColor, radius = 6.5.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = thumbColor, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (stopEnabled) {
                    t("android.home.gauge.resume_mark", mapOf("value" to resumeClamped))
                } else {
                    "0%"
                },
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
            )
            Text(
                text = if (stopEnabled) {
                    t("android.home.gauge.stop_mark", mapOf("value" to stopClamped))
                } else {
                    t("android.common.close")
                },
                style = ChargeTheme.typography.caption,
                color = if (stopEnabled) ChargeTheme.colors.accent else ChargeTheme.colors.muted,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
