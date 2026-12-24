package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

// ─── 2. 弧光流转（旧转圈升级） ─────────────────────────────────────

@Composable
internal fun ChargeHeroOrbit(
    levelText: String,
    statusLine: String,
    subtitle: String,
    charging: Boolean,
    animated: Float,
    currentEnergy: Float,
) {
    val track = ChargeTheme.colors.stroke
    val progress = ChargeTheme.colors.accent
    val heroSize = ChargeTheme.dimens.heroSize
    val heroStroke = ChargeTheme.dimens.heroStroke
    val ink = ChargeTheme.colors.ink
    val muted = ChargeTheme.colors.muted
    val energy = if (charging) currentEnergy.coerceIn(0f, 1f) else 0f
    // deg/s：约 80→220，过快在 60Hz 屏上会出现频闪感
    val spinPhase = rememberChargePhase(charging, wrap = 360f) { 80f + 140f * energy }
    val breathPhase = rememberChargePhase(charging) { 0.35f + 0.9f * energy }
    val boltPhase = rememberChargePhase(charging) { 0.5f + 1.4f * energy }
    val twoPi = PI.toFloat() * 2f
    val breathOf = { (0.14f + 0.16f * energy) + (0.06f + 0.12f * energy) * sin(breathPhase.value * twoPi) }
    val boltOf = { 0.55f + 0.45f * (0.5f + 0.5f * sin(boltPhase.value * twoPi)) }
    val canvasPad = 28.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(heroSize + canvasPad),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val ringR = (heroSize.toPx() - heroStroke.toPx()) / 2f
                val breath = if (charging) breathOf() else 0.12f
                val glowA = breath.coerceAtLeast(0.12f) * (0.85f + 0.35f * energy)
                val glowR = ringR * (1.28f + 0.32f * energy)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to progress.copy(alpha = glowA * 1.15f),
                        0.55f to progress.copy(alpha = glowA * 0.45f),
                        1f to Color.Transparent,
                        center = c,
                        radius = glowR,
                    ),
                    radius = glowR,
                    center = c,
                )
                // 外圈软呼吸环：电流越大张得越开（描边更易读）
                if (charging) {
                    val pulseR = ringR * (1.06f + breath * (0.10f + 0.16f * energy))
                    drawCircle(
                        color = progress.copy(alpha = 0.16f + 0.18f * energy),
                        radius = pulseR,
                        center = c,
                        style = Stroke(width = 2.8f + 1.2f * energy),
                    )
                }
            }

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(heroSize)) {
                Canvas(modifier = Modifier.size(heroSize)) {
                    val stroke = heroStroke.toPx()
                    val arcSize = Size(size.minDimension - stroke, size.minDimension - stroke)
                    val topLeft = Offset(stroke / 2f, stroke / 2f)
                    drawArc(
                        color = track.copy(alpha = 0.5f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke * 0.9f, cap = StrokeCap.Round),
                        size = arcSize,
                        topLeft = topLeft,
                    )
                    drawArc(
                        color = progress,
                        startAngle = -90f,
                        sweepAngle = 360f * animated,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                        size = arcSize,
                        topLeft = topLeft,
                    )
                    if (charging) {
                        // 拖尾弧：电流大 → 更长更亮更多层，尾端逐层变细变淡
                        val bolt = boltOf()
                        val trails = 3 + (energy * 2.2f).toInt().coerceIn(0, 2)
                        val gap = 12f + 6f * energy
                        val headSweep = 32f + 22f * energy
                        rotate(degrees = spinPhase.value) {
                            for (i in 0..trails) {
                                val start = -90f - i * gap
                                val sweep = (headSweep - i * (5f + 2f * energy)).coerceAtLeast(10f)
                                val tail = i / (trails + 1f)
                                val a = (0.88f - i * (0.14f - 0.03f * energy)).coerceAtLeast(0.10f) * (1f - tail * 0.5f)
                                drawArc(
                                    color = if (i == 0) {
                                        Color.White.copy(alpha = a * bolt)
                                    } else {
                                        progress.copy(alpha = a * (0.45f + 0.25f * energy))
                                    },
                                    startAngle = start,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    style = Stroke(
                                        width = stroke * (1.1f + 0.2f * energy - i * 0.12f).coerceAtLeast(0.4f),
                                        cap = StrokeCap.Round,
                                    ),
                                    size = arcSize,
                                    topLeft = topLeft,
                                )
                            }
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = levelText, style = ChargeTheme.typography.display, color = ink)
                    Text(text = statusLine, style = ChargeTheme.typography.body, color = muted)
                    if (charging) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ChargingChip(progress, boltOf)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = subtitle,
            style = ChargeTheme.typography.caption,
            color = muted,
            textAlign = TextAlign.Center,
        )
    }
}
