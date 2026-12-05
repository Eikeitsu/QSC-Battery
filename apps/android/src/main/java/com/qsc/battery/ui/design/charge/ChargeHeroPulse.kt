package com.qsc.battery.ui.design.charge

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// ─── 柔光脉冲（环呼吸 + 进度拖尾；无底部上升气泡）────────────────

@Composable
internal fun ChargeHeroPulse(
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
    val motion = if (charging) rememberPulseMotion(energy) else null
    // 外扩波需要余量；充/未充外框同尺寸
    val canvasPad = 56.dp
    val sparkSeeds = remember {
        List(5) { i ->
            SparkSeed(
                angleFrac = (i + 0.5f) / 5f,
                radiusJitter = 0.92f + (i % 3) * 0.03f,
                phase = (i * 0.19f) % 1f,
                size = 2.4f + (i % 3) * 0.7f,
            )
        }
    }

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
                val strokePx = heroStroke.toPx()
                val ringR = (heroSize.toPx() - strokePx) / 2f
                val maxR = size.minDimension * 0.49f
                val lvl = animated.coerceIn(0f, 1f)

                // 1) 底晕：明显可见的 soft bloom
                val glowBase = if (motion != null) motion.glowAlpha else 0.06f
                val glowR = min(ringR * (1.28f + 0.22f * energy), maxR)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to progress.copy(alpha = glowBase * 1.15f),
                        0.45f to progress.copy(alpha = glowBase * 0.55f),
                        0.78f to progress.copy(alpha = glowBase * 0.18f),
                        1f to Color.Transparent,
                        center = c,
                        radius = glowR,
                    ),
                    radius = glowR,
                    center = c,
                )

                // 2) 外扩描边波（充电）
                if (motion != null) {
                    val waves = 3
                    val expand = 0.10f + 0.22f * energy
                    val strokeW = (2.6f + 1.4f * energy).coerceIn(2.4f, 4.2f)
                    for (i in 0 until waves) {
                        val phase = (motion.pulse + i / waves.toFloat()) % 1f
                        val ease = FastOutSlowInEasing.transform(phase)
                        val r = min(ringR * (1.02f + ease * expand), maxR)
                        val a = (1f - ease) * (0.34f + 0.28f * energy)
                        if (a < 0.02f) continue
                        drawCircle(
                            color = progress.copy(alpha = a),
                            radius = r,
                            center = c,
                            style = Stroke(width = strokeW * (1f - ease * 0.35f)),
                        )
                    }
                }

                // 轨道 + 进度（画在同一层，保证与外扩波同心）
                val arcStroke = strokePx
                val arcSize = Size(ringR * 2f, ringR * 2f)
                val topLeft = Offset(c.x - ringR, c.y - ringR)
                drawArc(
                    color = track.copy(alpha = 0.50f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = arcStroke * 0.92f, cap = StrokeCap.Round),
                    size = arcSize,
                    topLeft = topLeft,
                )
                if (lvl > 0.005f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                progress.copy(alpha = 0.70f),
                                progress,
                                progress.copy(alpha = 0.88f),
                                progress,
                            ),
                            center = c,
                        ),
                        startAngle = -90f,
                        sweepAngle = 360f * lvl,
                        useCenter = false,
                        style = Stroke(width = arcStroke, cap = StrokeCap.Round),
                        size = arcSize,
                        topLeft = topLeft,
                    )
                }

                // 3) 进度头拖尾亮弧
                if (motion != null && lvl > 0.02f) {
                    val headSpan = 18f + 22f * energy
                    val headA = 0.35f + 0.40f * energy
                    val headStart = -90f + 360f * lvl - headSpan
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = headA * 0.35f),
                                Color.White.copy(alpha = headA),
                                progress.copy(alpha = headA * 0.55f),
                            ),
                            center = c,
                        ),
                        startAngle = headStart,
                        sweepAngle = headSpan,
                        useCenter = false,
                        style = Stroke(
                            width = arcStroke * (0.72f + 0.18f * energy),
                            cap = StrokeCap.Round,
                        ),
                        size = arcSize,
                        topLeft = topLeft,
                    )
                    // 进度端点光核
                    val tipAng = (-90f + 360f * lvl) * (PI.toFloat() / 180f)
                    val tip = Offset(
                        c.x + cos(tipAng) * ringR,
                        c.y + sin(tipAng) * ringR,
                    )
                    val tipR = 3.2f + 2.2f * energy
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color.White.copy(alpha = 0.85f),
                            0.45f to progress.copy(alpha = 0.55f),
                            1f to Color.Transparent,
                            center = tip,
                            radius = tipR * 2.2f,
                        ),
                        radius = tipR * 2.2f,
                        center = tip,
                    )
                }

                // 4) 环缘微光点：贴在进度弧附近缓慢漂移
                if (motion != null && lvl > 0.05f) {
                    val count = (3 + (energy * 2.5f).toInt()).coerceIn(3, 5)
                    sparkSeeds.take(count).forEach { s ->
                        val drift = (motion.shimmer + s.phase) % 1f
                        val along = (s.angleFrac * 0.85f + drift * 0.15f).coerceIn(0f, 1f)
                        val angDeg = -90f + 360f * lvl * along
                        val ang = angDeg * (PI.toFloat() / 180f)
                        val rr = ringR * s.radiusJitter
                        val p = Offset(c.x + cos(ang) * rr, c.y + sin(ang) * rr)
                        val twinkle = 0.55f + 0.45f * sin((motion.pulse + s.phase) * PI.toFloat() * 2f)
                        val a = (0.18f + 0.22f * energy) * twinkle
                        val r = s.size * (0.9f + 0.35f * energy)
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to Color.White.copy(alpha = a),
                                0.5f to progress.copy(alpha = a * 0.55f),
                                1f to Color.Transparent,
                                center = p,
                                radius = r * 2.4f,
                            ),
                            radius = r * 2.4f,
                            center = p,
                        )
                    }
                }
            }

            // 环心文案（不占环外高度）
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = levelText, style = ChargeTheme.typography.display, color = ink)
                Text(text = statusLine, style = ChargeTheme.typography.body, color = muted)
                if (charging) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ChargingChip(progress)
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

// ─── Motion ───────────────────────────────────────────────────────

internal data class PulseMotion(val pulse: Float, val glowAlpha: Float, val shimmer: Float)

private data class SparkSeed(
    val angleFrac: Float,
    val radiusJitter: Float,
    val phase: Float,
    val size: Float,
)

/** 外扩波 / bloom / 拖尾速度与亮度随电流（energy 0..1）。 */
@Composable
internal fun rememberPulseMotion(energy: Float): PulseMotion {
    val e = energy.coerceIn(0f, 1f)
    val infinite = rememberInfiniteTransition(label = "pulseMotion")
    val clock by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 3600f,
        animationSpec = infiniteRepeatable(
            animation = tween(3_600_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseClock",
    )
    // 外扩波约 0.18~0.42Hz（一轮 ~2.4–5.5s），比旧版更易察觉
    val pulseHz = 0.18f + 0.24f * e
    val shimmerHz = 0.10f + 0.16f * e
    val pulse = (clock * pulseHz) % 1f
    val shimmer = (clock * shimmerHz) % 1f
    val glowBase = 0.14f + 0.18f * e
    val glowAlpha = glowBase + 0.05f * (0.5f + 0.5f * sin(clock * PI.toFloat() * 2f * (0.14f + 0.12f * e)))
    return PulseMotion(pulse, glowAlpha, shimmer)
}
