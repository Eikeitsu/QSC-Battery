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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

// ─── 1. 柔光脉冲 ───────────────────────────────────────────────────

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
    // 上下对称余量：顶给光晕、底给粒子叠层；充电/未充电外框尺寸不变
    val canvasPad = 64.dp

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
                // 外扩不得顶破画布，避免顶部被裁成平边
                val maxR = size.minDimension * 0.49f
                val glowA = motion?.glowAlpha ?: 0.08f
                val expand = 0.14f + 0.18f * energy
                val ringAlpha = 0.12f + 0.14f * energy

                val glowR = min(ringR * (1.22f + 0.28f * energy), maxR)
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to progress.copy(alpha = glowA),
                        0.55f to progress.copy(alpha = glowA * 0.35f),
                        1f to Color.Transparent,
                        center = c,
                        radius = glowR,
                    ),
                    radius = glowR,
                    center = c,
                )

                if (motion != null) {
                    val layers = 2 + (energy * 2.5f).toInt().coerceIn(0, 2)
                    for (i in 0..layers) {
                        val phase = (motion.pulse + i / (layers + 1f)) % 1f
                        val ease = FastOutSlowInEasing.transform(phase)
                        val r = min(ringR * (1.04f + ease * expand), maxR)
                        val a = (1f - ease) * ringAlpha
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.72f to Color.Transparent,
                                0.88f to progress.copy(alpha = a * 0.55f),
                                0.94f to progress.copy(alpha = a),
                                1f to Color.Transparent,
                                center = c,
                                radius = r,
                            ),
                            radius = r,
                            center = c,
                        )
                    }
                }
            }

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(heroSize)) {
                Canvas(modifier = Modifier.size(heroSize)) {
                    val stroke = heroStroke.toPx()
                    val arcSize = Size(size.minDimension - stroke, size.minDimension - stroke)
                    val topLeft = Offset(stroke / 2f, stroke / 2f)
                    drawArc(
                        color = track.copy(alpha = 0.55f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke * 0.92f, cap = StrokeCap.Round),
                        size = arcSize,
                        topLeft = topLeft,
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                progress.copy(alpha = 0.75f),
                                progress,
                                progress.copy(alpha = 0.9f),
                                progress,
                            ),
                        ),
                        startAngle = -90f,
                        sweepAngle = 360f * animated,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                        size = arcSize,
                        topLeft = topLeft,
                    )
                    if (motion != null && animated > 0.02f) {
                        val shimmerSpan = 16f + 18f * energy
                        val shimmerA = 0.22f + 0.28f * energy
                        rotate(degrees = -90f + 360f * animated - 6f + motion.shimmer * (8f + 16f * energy)) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    0f to Color.Transparent,
                                    0.4f to Color.White.copy(alpha = shimmerA),
                                    1f to Color.Transparent,
                                ),
                                startAngle = 0f,
                                sweepAngle = shimmerSpan,
                                useCenter = false,
                                style = Stroke(width = stroke * (0.7f + 0.2f * energy), cap = StrokeCap.Round),
                                size = arcSize,
                                topLeft = topLeft,
                            )
                        }
                    }
                }
                // 徽标进环心：不占用环外高度，充/未充外框一致
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = levelText, style = ChargeTheme.typography.display, color = ink)
                    Text(text = statusLine, style = ChargeTheme.typography.body, color = muted)
                    if (charging) {
                        Spacer(modifier = Modifier.height(6.dp))
                        ChargingChip(progress)
                    }
                }
            }

            // 粒子叠在环底垫区内向上汇入，不额外撑高 Column
            if (charging) {
                SoftBubbleField(
                    accent = progress,
                    currentEnergy = energy,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                        .width(heroSize * 0.48f)
                        .height(canvasPad - 8.dp),
                )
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

/** 柔光脉冲上升粒子：环下正中软边圆点 + 底缘淡雾；密度/速度随电流。 */
@Composable
internal fun SoftBubbleField(
    accent: Color,
    currentEnergy: Float,
    modifier: Modifier = Modifier,
) {
    val energy = currentEnergy.coerceIn(0f, 1f)
    val infinite = rememberInfiniteTransition(label = "softBubbles")
    val clock by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 3600f,
        animationSpec = infiniteRepeatable(
            animation = tween(3_600_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bubbleClock",
    )
    val seeds = remember {
        List(14) { i ->
            val lane = ((i % 7) - 3) / 3f // ≈ -1..1
            BubbleSeed(
                xFrac = 0.50f + lane * 0.16f,
                size = 2.8f + (i % 5) * 1.15f,
                speed = 0.42f + (i % 5) * 0.12f,
                phase = (i * 0.17f) % 1f,
                sway = 4f + (i % 4) * 3.5f,
            )
        }
    }
    val activeCount = (7 + (energy * 7f).toInt()).coerceIn(7, 14)
    val speedBoost = 0.55f + 1.35f * energy
    val sizeBoost = 0.85f + 0.75f * energy
    val fogA = 0.07f + 0.10f * energy
    val particle = Color(
        red = accent.red * 0.42f,
        green = accent.green * 0.52f,
        blue = accent.blue * 0.45f,
        alpha = 1f,
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        drawRect(
            brush = Brush.radialGradient(
                0f to particle.copy(alpha = fogA),
                0.55f to particle.copy(alpha = fogA * 0.35f),
                1f to Color.Transparent,
                center = Offset(cx, h * 0.92f),
                radius = w * 0.55f,
            ),
        )

        seeds.take(activeCount).forEach { b ->
            val life = ((clock * b.speed * speedBoost * 0.22f) + b.phase) % 1f
            val y = h * (1.06f - life * 1.18f)
            val taper = 1f - life * 0.35f
            val x = cx + (w * (b.xFrac - 0.5f) + sin(life * PI.toFloat() * 2f + b.phase * 5f) * b.sway) * taper
            val edgeX = when {
                x < w * 0.18f -> (x / (w * 0.18f)).coerceIn(0f, 1f)
                x > w * 0.82f -> ((w - x) / (w * 0.18f)).coerceIn(0f, 1f)
                else -> 1f
            }
            val edgeY = when {
                y < h * 0.12f -> (y / (h * 0.12f)).coerceIn(0f, 1f)
                y > h * 0.92f -> ((h - y) / (h * 0.08f)).coerceIn(0f, 1f)
                else -> 1f
            }
            val lifeA = when {
                life < 0.1f -> life / 0.1f
                life > 0.72f -> ((1f - life) / 0.28f).coerceIn(0f, 1f)
                else -> 1f
            }
            val alpha = lifeA * edgeX * edgeY * (0.40f + 0.28f * energy)
            val r = b.size * sizeBoost * (0.75f + life * 0.55f)
            drawCircle(
                brush = Brush.radialGradient(
                    0f to particle.copy(alpha = alpha),
                    0.55f to particle.copy(alpha = alpha * 0.45f),
                    1f to Color.Transparent,
                    center = Offset(x, y),
                    radius = r,
                ),
                radius = r,
                center = Offset(x, y),
            )
        }
    }
}

// ─── Motion ───────────────────────────────────────────────────────

internal data class PulseMotion(val pulse: Float, val glowAlpha: Float, val shimmer: Float)

/** 脉冲相位/光晕/扫光速度与亮度随电流（energy 0..1）。 */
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
    // 大电流时也不要「频闪」：约 0.10~0.28Hz（一轮 3.5~10s）
    val pulseHz = 0.10f + 0.18f * e
    val shimmerHz = 0.08f + 0.14f * e
    val pulse = (clock * pulseHz) % 1f
    val shimmer = (clock * shimmerHz) % 1f
    val glowBase = 0.08f + 0.12f * e
    val glowAlpha = glowBase + 0.035f * (0.5f + 0.5f * sin(clock * PI.toFloat() * 2f * (0.12f + 0.10f * e)))
    return PulseMotion(pulse, glowAlpha, shimmer)
}

internal data class BubbleSeed(
    val xFrac: Float,
    val size: Float,
    val speed: Float,
    val phase: Float,
    val sway: Float,
)
