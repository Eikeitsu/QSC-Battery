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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun ChargeHeroRingNeon(
    levelText: String,
    statusLine: String,
    subtitle: String,
    charging: Boolean,
    level: Float,
    currentEnergy: Float,
) {
    // 中心已有闪电：徽标放环内状态行下，避免环外再挂一枚
    RingHeroScaffold(subtitle, charging, currentEnergy, chipBelowRing = false) { accent, ink, muted, energy ->
        // 呼吸约 1.4–2.4s 一个来回；流光沿进度弧约 1.2–3s 走一趟
        val breathPhase = rememberChargePhase(charging) { 500f / (1200f - 500f * energy) }
        val flowPhase = rememberChargePhase(charging) { 0.35f + 0.5f * energy }
        val breathOf = { 0.55f + 0.45f * (0.5f - 0.5f * cos(breathPhase.value * PI.toFloat() * 2f)) }
        val heroSize = ChargeTheme.dimens.heroSize
        val heroStroke = ChargeTheme.dimens.heroStroke
        val track = ChargeTheme.colors.stroke
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(heroSize)) {
            Canvas(modifier = Modifier.size(heroSize)) {
                val stroke = heroStroke.toPx() * 0.85f
                val arcSize = Size(size.minDimension - stroke, size.minDimension - stroke)
                val topLeft = Offset(stroke / 2f, stroke / 2f)
                val c = Offset(size.width / 2f, size.height / 2f)
                val breath = if (charging) breathOf() else 1f
                if (charging) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to accent.copy(alpha = 0.20f * breath * (0.55f + 0.45f * energy)),
                            0.7f to accent.copy(alpha = 0.06f * breath),
                            1f to Color.Transparent,
                            center = c,
                            radius = size.minDimension * 0.58f,
                        ),
                        radius = size.minDimension * 0.58f,
                        center = c,
                    )
                }
                drawArc(
                    color = track.copy(alpha = 0.45f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke * 0.7f, cap = StrokeCap.Round),
                    size = arcSize,
                    topLeft = topLeft,
                )
                drawArc(
                    color = accent.copy(alpha = 0.62f + 0.38f * if (charging) breath else 1f),
                    startAngle = -90f,
                    sweepAngle = 360f * level,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                    size = arcSize,
                    topLeft = topLeft,
                )
                // 沿进度弧流动的光彗，两端淡入淡出
                if (charging && level > 0.08f) {
                    val flow = flowPhase.value
                    val span = (22f + 14f * energy).coerceAtMost(360f * level * 0.5f)
                    val head = -90f + (360f * level + span) * flow
                    val start = (head - span).coerceAtLeast(-90f)
                    val end = head.coerceAtMost(-90f + 360f * level)
                    if (end - start > 1f) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.55f * sin(flow * PI.toFloat())),
                            startAngle = start,
                            sweepAngle = end - start,
                            useCenter = false,
                            style = Stroke(width = stroke * 0.55f, cap = StrokeCap.Round),
                            size = arcSize,
                            topLeft = topLeft,
                        )
                    }
                }
                // 进度头光点，充电时更易察觉
                if (charging && level > 0.02f) {
                    val tipAng = (-90f + 360f * level) * (PI.toFloat() / 180f)
                    val rr = (size.minDimension - stroke) / 2f
                    val tip = Offset(c.x + cos(tipAng) * rr, c.y + sin(tipAng) * rr)
                    val tipR = 3.0f + 1.8f * energy
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color.White.copy(alpha = 0.75f * breath),
                            0.55f to accent.copy(alpha = 0.45f * breath),
                            1f to Color.Transparent,
                            center = tip,
                            radius = tipR * 2.4f,
                        ),
                        radius = tipR * 2.4f,
                        center = tip,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = levelText, style = ChargeTheme.typography.display, color = ink)
                if (charging) {
                    Icon(
                        imageVector = Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = Color(0xFFFFC107),
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { alpha = 0.55f + 0.45f * breathOf() },
                    )
                }
                Text(text = statusLine, style = ChargeTheme.typography.body, color = muted)
                if (charging) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ChargingChip(accent, breathOf)
                }
            }
        }
    }
}

@Composable
internal fun ChargeHeroRingLiquidRise(
    levelText: String,
    statusLine: String,
    subtitle: String,
    charging: Boolean,
    level: Float,
    currentEnergy: Float,
) {
    // 环内已是液面/粘团：徽标放环心文字下，不挡底部上涌
    RingHeroScaffold(subtitle, charging, currentEnergy, chipBelowRing = false) { accent, ink, muted, energy ->
        // 波形里相位还会乘 1.35，取 2π·20 为公共周期才能无缝回绕；气泡速率系数的公共周期为 100
        val waveWrap = PI.toFloat() * 2f * 20f
        val frontPhase = rememberChargePhase(charging, wrap = waveWrap) { 1.15f + 1.4f * energy }
        val backPhase = rememberChargePhase(charging, wrap = waveWrap) { 0.85f * (1.15f + 1.4f * energy) }
        val bubblePhase = rememberChargePhase(charging, wrap = 100f) { 0.4f + 1.1f * energy }
        val disc = remember { Path() }
        val back = remember { Path() }
        val front = remember { Path() }
        val gloss = remember { Path() }
        val seeds = remember {
            List(10) { i ->
                floatArrayOf(
                    0.12f + (i * 0.085f) % 0.76f,
                    3.2f + (i % 5) * 1.6f,
                    0.45f + (i % 4) * 0.14f,
                    (i * 0.19f) % 1f,
                )
            }
        }
        val heroSize = ChargeTheme.dimens.heroSize
        val heroStroke = ChargeTheme.dimens.heroStroke
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(heroSize + 36.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val stroke = heroStroke.toPx()
                val ringR = (heroSize.toPx() - stroke) / 2f
                val lvl = level.coerceIn(0f, 1f)
                val surfaceY = c.y + ringR - 2f * ringR * lvl
                val waveAmp = (4.5f + 5.5f * energy) * if (charging) 1f else 0.45f
                val phase = frontPhase.value
                val backWave = backPhase.value + 0.7f
                val bubbles = bubblePhase.value

                drawCircle(
                    brush = Brush.radialGradient(
                        0f to accent.copy(alpha = 0.1f + 0.08f * energy),
                        1f to Color.Transparent,
                        center = c,
                        radius = ringR * 1.05f,
                    ),
                    radius = ringR * 1.05f,
                    center = c,
                )

                disc.reset()
                disc.addOval(Rect(c.x - ringR, c.y - ringR, c.x + ringR, c.y + ringR))
                clipPath(disc) {
                    if (lvl > 0.015f) {
                        fun surfaceAt(x: Float, ph: Float, amp: Float): Float {
                            val t = ((x - (c.x - ringR)) / (ringR * 2f)).coerceIn(0f, 1f)
                            return surfaceY +
                                sin(t * PI.toFloat() * 2.2f + ph) * amp +
                                sin(t * PI.toFloat() * 4.1f - ph * 1.35f) * amp * 0.38f
                        }
                        val steps = 56
                        val left = c.x - ringR
                        val right = c.x + ringR
                        back.reset()
                        back.moveTo(left, c.y + ringR + 4f)
                        for (i in 0..steps) {
                            val x = left + (right - left) * (i / steps.toFloat())
                            back.lineTo(x, surfaceAt(x, backWave, waveAmp * 0.7f))
                        }
                        back.lineTo(right, c.y + ringR + 4f)
                        back.close()
                        drawPath(back, color = accent.copy(alpha = 0.28f))
                        front.reset()
                        front.moveTo(left, c.y + ringR + 4f)
                        for (i in 0..steps) {
                            val x = left + (right - left) * (i / steps.toFloat())
                            front.lineTo(x, surfaceAt(x, phase, waveAmp))
                        }
                        front.lineTo(right, c.y + ringR + 4f)
                        front.close()
                        drawPath(
                            front,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.42f),
                                    accent.copy(alpha = 0.82f),
                                ),
                                startY = surfaceY - waveAmp,
                                endY = c.y + ringR,
                            ),
                        )
                        // 液面高光
                        val glossSteps = 40
                        val glossL = c.x - ringR * 0.92f
                        val glossR = c.x + ringR * 0.92f
                        gloss.reset()
                        gloss.moveTo(glossL, surfaceAt(glossL, phase, waveAmp))
                        for (i in 1..glossSteps) {
                            val x = glossL + (glossR - glossL) * (i / glossSteps.toFloat())
                            gloss.lineTo(x, surfaceAt(x, phase, waveAmp))
                        }
                        drawPath(
                            gloss,
                            color = Color.White.copy(alpha = 0.28f + 0.12f * energy),
                            style = Stroke(width = 2.2f, cap = StrokeCap.Round),
                        )
                    }
                    if (charging) {
                        seeds.forEach { s ->
                            val life = ((bubbles * s[2]) + s[3]) % 1f
                            val rise = life * ringR * (1.15f + 0.35f * lvl)
                            val y = c.y + ringR * 0.92f - rise
                            // 液面以下的气泡缩小、变淡，像在液体里上浮
                            val submerged = y > surfaceY + 4f
                            val sizeScale = if (submerged) 0.6f else 1f
                            val alphaScale = if (submerged) 0.22f else 0.55f
                            val x = c.x - ringR * 0.75f + ringR * 1.5f * s[0] +
                                sin(life * 7f + s[3]) * (6f + 6f * energy)
                            val r = s[1] * (0.75f + life * 0.55f) * (0.75f + 0.45f * energy) * sizeScale
                            val a = when {
                                life < 0.12f -> life / 0.12f
                                life > 0.7f -> ((1f - life) / 0.3f).coerceIn(0f, 1f)
                                else -> 1f
                            } * alphaScale
                            if (a < 0.02f) return@forEach
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0f to Color.White.copy(alpha = a * 0.85f),
                                    0.45f to accent.copy(alpha = a),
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

                drawCircle(
                    color = accent.copy(alpha = 0.92f),
                    radius = ringR,
                    center = c,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                // 进度弧暗示液位
                drawArc(
                    color = accent.copy(alpha = 0.35f),
                    startAngle = -90f,
                    sweepAngle = 360f * lvl,
                    useCenter = false,
                    style = Stroke(width = stroke * 0.45f, cap = StrokeCap.Round),
                    topLeft = Offset(c.x - ringR, c.y - ringR),
                    size = Size(ringR * 2f, ringR * 2f),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = levelText, style = ChargeTheme.typography.display, color = ink)
                Text(text = statusLine, style = ChargeTheme.typography.body, color = muted)
                if (charging) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ChargingChip(accent, boltAlpha = 0.65f + 0.35f * energy)
                }
            }
        }
    }
}

@Composable
internal fun ChargeHeroRingConcentric(
    levelText: String,
    statusLine: String,
    subtitle: String,
    charging: Boolean,
    level: Float,
    currentEnergy: Float,
) {
    RingHeroScaffold(subtitle, charging, currentEnergy) { accent, ink, muted, energy ->
        // 三层环转速系数 1 / 0.75 / 0.5，1440° 为公共周期，回绕无跳变
        val spinPhase = rememberChargePhase(charging, wrap = 1440f) { 40f + 160f * energy }
        val heroSize = ChargeTheme.dimens.heroSize
        val heroStroke = ChargeTheme.dimens.heroStroke
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(heroSize + 24.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val baseR = heroSize.toPx() / 2f
                val strokePx = heroStroke.toPx()
                val spin = spinPhase.value
                val spinRad = spin * (PI.toFloat() / 180f)
                for (i in 0..2) {
                    val r = baseR * (0.72f + i * 0.16f)
                    // 每层呼吸节奏不同，层次更分明
                    val ripple = if (charging) 0.82f + 0.18f * sin(spinRad * (i + 1) * 0.5f) else 1f
                    val a = (0.68f - i * 0.14f) * (0.55f + 0.45f * level) * ripple
                    rotate(degrees = spin * (1f - i * 0.25f) * if (i % 2 == 0) 1f else -1f, pivot = c) {
                        drawArc(
                            color = accent.copy(alpha = a),
                            startAngle = -90f + i * 25f,
                            sweepAngle = 220f + level * 100f,
                            useCenter = false,
                            style = Stroke(width = 2.6f + i * 0.7f, cap = StrokeCap.Round),
                            topLeft = Offset(c.x - r, c.y - r),
                            size = Size(r * 2f, r * 2f),
                        )
                    }
                }
                if (charging) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to accent.copy(alpha = 0.22f + 0.24f * energy),
                            0.65f to accent.copy(alpha = 0.08f + 0.08f * energy),
                            1f to Color.Transparent,
                            center = c,
                            radius = baseR * 0.95f,
                        ),
                        radius = baseR * 0.95f,
                        center = c,
                    )
                }
                drawArc(
                    color = accent.copy(alpha = 0.92f),
                    startAngle = -90f,
                    sweepAngle = 360f * level,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    topLeft = Offset(c.x - baseR * 0.62f, c.y - baseR * 0.62f),
                    size = Size(baseR * 1.24f, baseR * 1.24f),
                )
                // 最外环进度头：充电时略抬亮度
                if (charging && level > 0.02f) {
                    val tipAng = (-90f + 360f * level) * (PI.toFloat() / 180f)
                    val tipR = baseR * 0.62f
                    val tip = Offset(c.x + cos(tipAng) * tipR, c.y + sin(tipAng) * tipR)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.55f + 0.25f * energy),
                        radius = 2.6f + 1.4f * energy,
                        center = tip,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = levelText, style = ChargeTheme.typography.display, color = ink)
                Text(text = statusLine, style = ChargeTheme.typography.body, color = muted)
            }
        }
    }
}

@Composable
internal fun ChargeHeroRingPlasma(
    levelText: String,
    statusLine: String,
    subtitle: String,
    charging: Boolean,
    level: Float,
    currentEnergy: Float,
) {
    // 环缘/底缘粒子较多：徽标放环心，避免和轨道粒子抢底边
    RingHeroScaffold(subtitle, charging, currentEnergy, chipBelowRing = false) { accent, ink, muted, energy ->
        // 各层波相位系数含 15/16、9/20、18/25 等，取 2π·400 为公共周期才能无缝回绕
        val wavePhase = rememberChargePhase(charging, wrap = PI.toFloat() * 2f * 400f) { 1.6f + 2.4f * energy }
        val particlePhase = rememberChargePhase(charging) { 0.85f + energy }
        val trig = remember { PlasmaTrig(PLASMA_STEPS) }
        val rings = remember { List(3) { Path() } }
        val progress = remember { Path() }
        val heroSize = ChargeTheme.dimens.heroSize
        val heroStroke = ChargeTheme.dimens.heroStroke
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(heroSize + 40.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val baseR = heroSize.toPx() / 2f * 0.9f
                val stroke = heroStroke.toPx()
                val lvl = level.coerceIn(0f, 1f)
                val amp = (5f + 7f * energy) * if (charging) 1f else 0.55f
                val phase = wavePhase.value

                drawCircle(
                    brush = Brush.radialGradient(
                        0f to accent.copy(alpha = 0.20f + 0.22f * energy * if (charging) 1f else 0.4f),
                        0.55f to accent.copy(alpha = 0.08f),
                        1f to Color.Transparent,
                        center = c,
                        radius = baseR * 1.15f,
                    ),
                    radius = baseR * 1.15f,
                    center = c,
                )

                fun waveRing(path: Path, pathPhase: Float, radius: Float, alpha: Float, width: Float) {
                    path.reset()
                    for (i in 0..PLASMA_STEPS) {
                        val ang = trig.angle[i]
                        val rr = radius +
                            sin(ang * 3f + pathPhase) * amp +
                            sin(ang * 5f - pathPhase * 1.25f) * amp * 0.45f +
                            sin(ang * 7f + pathPhase * 0.6f) * amp * 0.18f
                        val x = c.x + trig.cosOf[i] * rr
                        val y = c.y + trig.sinOf[i] * rr
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(
                        path,
                        color = accent.copy(alpha = alpha),
                        style = Stroke(width = width, cap = StrokeCap.Round),
                    )
                }

                // 外层柔波 → 中层 → 内层实波（略抬 alpha，充电时更易察觉）
                val outerA = if (charging) 0.30f else 0.22f
                val midA = if (charging) 0.52f else 0.42f
                val innerA = if (charging) 0.82f else 0.70f
                waveRing(rings[0], phase * 0.75f, baseR * 1.06f, outerA, 6.5f)
                waveRing(rings[1], phase, baseR, midA, 4.2f)
                waveRing(rings[2], phase * 1.2f + 0.9f, baseR * 0.94f, innerA, 2.6f)

                // 进度：沿波纹环扫过，加宽更明显
                progress.reset()
                val sweepSteps = (PLASMA_STEPS * lvl).toInt().coerceIn(2, PLASMA_STEPS)
                for (i in 0..sweepSteps) {
                    val ang = trig.angle[i]
                    val rr = baseR +
                        sin(ang * 3f + phase) * amp * 0.55f +
                        sin(ang * 5f - phase * 1.25f) * amp * 0.25f
                    val x = c.x + trig.cosOf[i] * rr
                    val y = c.y + trig.sinOf[i] * rr
                    if (i == 0) progress.moveTo(x, y) else progress.lineTo(x, y)
                }
                drawPath(
                    progress,
                    color = accent.copy(alpha = 0.35f),
                    style = Stroke(width = stroke * 1.8f, cap = StrokeCap.Round),
                )
                drawPath(
                    progress,
                    color = accent,
                    style = Stroke(width = stroke * 0.95f, cap = StrokeCap.Round),
                )

                // 轨道底环，避免空窗看不清
                drawCircle(
                    color = accent.copy(alpha = 0.18f),
                    radius = baseR,
                    center = c,
                    style = Stroke(width = stroke * 0.55f),
                )

                if (charging) {
                    // 电流越大粒子越密：6～11 颗
                    val particles = 6 + (energy * 5f).toInt()
                    val spacing = 1f / particles
                    for (i in 0 until particles) {
                        val life = (particlePhase.value + i * spacing) % 1f
                        val ang = life * PI.toFloat() * 2f + i * 0.7f
                        val rr = baseR * (0.55f + 0.4f * ((sin(life * PI.toFloat() * 2f) + 1f) * 0.5f))
                        val x = c.x + cos(ang) * rr
                        val y = c.y + sin(ang) * rr
                        val a = (1f - abs(life - 0.5f) * 2f).coerceIn(0f, 1f) * (0.35f + 0.35f * energy)
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to Color.White.copy(alpha = a),
                                1f to Color.Transparent,
                                center = Offset(x, y),
                                radius = 5f + 4f * energy,
                            ),
                            radius = 5f + 4f * energy,
                            center = Offset(x, y),
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = levelText, style = ChargeTheme.typography.display, color = ink)
                Text(text = statusLine, style = ChargeTheme.typography.body, color = muted)
                if (charging) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ChargingChip(accent, boltAlpha = 0.6f + 0.4f * energy)
                }
            }
        }
    }
}

private const val PLASMA_STEPS = 96

/** 波纹环采样角及其正余弦，只算一次，避免每帧重复三角函数。 */
private class PlasmaTrig(steps: Int) {
    val angle = FloatArray(steps + 1) { i -> i / steps.toFloat() * PI.toFloat() * 2f - PI.toFloat() / 2f }
    val cosOf = FloatArray(steps + 1) { i -> cos(angle[i]) }
    val sinOf = FloatArray(steps + 1) { i -> sin(angle[i]) }
}

/**
 * @param chipBelowRing 是否在环外下方放「充电中」徽标；部分效果会改在环内自放。
 */
@Composable
private fun RingHeroScaffold(
    subtitle: String,
    charging: Boolean,
    currentEnergy: Float,
    chipBelowRing: Boolean = true,
    content: @Composable (accent: Color, ink: Color, muted: Color, energy: Float) -> Unit,
) {
    val accent = ChargeTheme.colors.accent
    val ink = ChargeTheme.colors.ink
    val muted = ChargeTheme.colors.muted
    val energy = if (charging) currentEnergy.coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content(accent, ink, muted, energy)
        if (charging && chipBelowRing) {
            Spacer(modifier = Modifier.height(8.dp))
            ChargingChip(accent, boltAlpha = 0.6f + 0.4f * energy)
        }
        Spacer(modifier = Modifier.height(if (charging) 6.dp else 10.dp))
        Text(
            text = subtitle,
            style = ChargeTheme.typography.caption,
            color = muted,
            textAlign = TextAlign.Center,
        )
    }
}
