package com.qsc.battery.ui.design.charge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.theme.BatteryFillStyle
import com.qsc.battery.ui.theme.BatteryOrientation
import com.qsc.battery.ui.theme.ChargeAnimConfig
import com.qsc.battery.ui.theme.ChargeAnimShape
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.RingEffect
import com.qsc.battery.ui.theme.UiStyle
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

/** 指标面板：Material 用独立填充卡片，HyperOS 用一张白卡片里的浅灰格子。 */
@Composable
fun ChargeMetricCards(
    metrics: List<ChargeMetricItem>,
    columns: Int = 3,
    compact: Boolean = false,
) {
    val cols = columns.coerceAtLeast(1)
    val gap = if (LocalUiStyle.current == UiStyle.Material) 8.dp else 4.dp
    val grid: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (LocalUiStyle.current == UiStyle.Miuix) Modifier.padding(if (compact) 6.dp else 8.dp) else Modifier),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            metrics.chunked(cols).forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    row.forEach { item ->
                        ChargeMetricTile(
                            item = item,
                            compact = compact,
                            standalone = LocalUiStyle.current == UiStyle.Material,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    repeat(cols - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
    if (LocalUiStyle.current == UiStyle.Miuix) {
        ChargeCard { grid() }
    } else {
        grid()
    }
}

@Composable
private fun ChargeMetricTile(
    item: ChargeMetricItem,
    compact: Boolean = false,
    standalone: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = ChargeTheme.colors
    val targetContainer = when (item.tone) {
        MetricTone.Danger -> colors.dangerContainer
        MetricTone.Caution -> colors.warn.copy(alpha = 0.16f).compositeOver(colors.surface)
        MetricTone.Positive, MetricTone.Normal -> cardContainerColor()
    }
    val targetValue = when (item.tone) {
        MetricTone.Danger -> colors.onDangerContainer
        MetricTone.Caution -> colors.warn
        MetricTone.Positive, MetricTone.Normal -> colors.ink
    }
    val container by animateColorAsState(targetContainer, tween(280), label = "metricBg")
    val valueColor by animateColorAsState(targetValue, tween(280), label = "metricVal")
    val tileContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 16.dp,
                vertical = if (compact) 12.dp else 16.dp,
            ),
            verticalArrangement = Arrangement.Top,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.icon != null) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = when {
                            LocalUiStyle.current == UiStyle.Material && item.tone == MetricTone.Normal ->
                                MaterialTheme.colorScheme.onSurfaceVariant

                            item.tone == MetricTone.Normal -> colors.accent

                            else -> valueColor
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = item.label,
                    style = if (LocalUiStyle.current == UiStyle.Material) {
                        MaterialTheme.typography.labelLarge
                    } else {
                        ChargeTheme.typography.caption
                    },
                    color = if (item.tone == MetricTone.Normal || LocalUiStyle.current == UiStyle.Material) {
                        colors.muted
                    } else {
                        valueColor.copy(alpha = 0.8f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = item.value,
                style = if (compact) {
                    if (LocalUiStyle.current == UiStyle.Material) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        ChargeTheme.typography.headline
                    }
                } else if (LocalUiStyle.current == UiStyle.Material) {
                    MaterialTheme.typography.titleLarge
                } else {
                    ChargeTheme.typography.title
                },
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.sublabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.sublabel,
                    style = if (LocalUiStyle.current == UiStyle.Material) {
                        MaterialTheme.typography.bodySmall
                    } else {
                        ChargeTheme.typography.caption
                    },
                    color = if (item.tone == MetricTone.Normal || LocalUiStyle.current == UiStyle.Material) {
                        colors.muted
                    } else {
                        valueColor.copy(alpha = 0.8f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    val cellShape = RoundedCornerShape(if (standalone) ChargeTheme.dimens.radiusLg else ChargeTheme.dimens.radiusMd)
    val tileColor = if (item.tone == MetricTone.Normal) {
        if (standalone) {
            colors.surface
        } else {
            colors.surfaceHigh
        }
    } else {
        container
    }
    if (standalone) {
        Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = tileColor,
                contentColor = valueColor,
            ),
        ) {
            tileContent()
        }
        return
    }
    Column(
        modifier = modifier
            .clip(cellShape)
            .background(tileColor),
    ) {
        tileContent()
    }
}

/** 停充 / 恢复区间槽：融合在首页电量卡片底部，圆润直观展示恢复点、停充点与当前电量。 */
@Composable
fun ChargeThresholdBand(
    levelPct: Int?,
    stopPct: Int?,
    resumePct: Int?,
    charging: Boolean,
    stopped: Boolean,
    powered: Boolean,
    modifier: Modifier = Modifier,
) {
    val stopEnabled = stopPct != null && stopPct in 1..100
    val stopClamped = (stopPct ?: 100).coerceIn(0, 100)
    val resumeClamped = (resumePct ?: 0).coerceIn(0, stopClamped)
    val curFrac by animateFloatAsState(
        targetValue = ((levelPct ?: 0).coerceIn(0, 100)) / 100f,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "bandLevel",
    )
    val statusText = when {
        !stopEnabled -> t("android.home.gauge.disabled")
        stopped && powered -> t("android.home.gauge.holding")
        charging -> t("android.home.gauge.charging_to", mapOf("stop" to stopClamped))
        levelPct != null && levelPct <= resumeClamped -> t("android.home.gauge.below_resume")
        else -> ""
    }
    val thumbTarget = when {
        stopped && powered -> ChargeTheme.colors.success
        levelPct != null && levelPct <= 20 && !charging -> ChargeTheme.colors.warn
        else -> ChargeTheme.colors.accent
    }
    val thumbColor by animateColorAsState(thumbTarget, tween(300), label = "bandThumb")
    val trackColor = ChargeTheme.colors.surfaceStrong
    val bandColor = ChargeTheme.colors.accent.copy(alpha = 0.35f)
    val knobRing = ChargeTheme.colors.surface

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
        ) {
            val barH = 12.dp.toPx()
            val topY = (size.height - barH) / 2f
            val r = CornerRadius(barH / 2f, barH / 2f)
            drawRoundRect(color = trackColor, topLeft = Offset(0f, topY), size = Size(size.width, barH), cornerRadius = r)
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
            }
            if (levelPct != null) {
                val cx = (size.width * curFrac).coerceIn(7.dp.toPx(), size.width - 7.dp.toPx())
                val cy = size.height / 2f
                drawCircle(color = knobRing, radius = 7.5.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = thumbColor, radius = 5.dp.toPx(), center = Offset(cx, cy))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (stopEnabled) t("android.home.gauge.resume_mark", mapOf("value" to resumeClamped)) else "0%",
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
                maxLines = 1,
            )
            if (statusText.isNotEmpty()) {
                Text(
                    text = statusText,
                    style = ChargeTheme.typography.caption,
                    color = ChargeTheme.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                )
            }
            Text(
                text = if (stopEnabled) t("android.home.gauge.stop_mark", mapOf("value" to stopClamped)) else "100%",
                style = ChargeTheme.typography.caption,
                color = if (stopEnabled) ChargeTheme.colors.accent else ChargeTheme.colors.muted,
                maxLines = 1,
            )
        }
    }
}
