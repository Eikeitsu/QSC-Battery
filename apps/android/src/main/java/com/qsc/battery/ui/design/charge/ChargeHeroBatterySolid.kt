package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min

/** 低电量红 → 橙 → 强调色，阈值附近渐变过渡，避免电量跨档时颜色硬切。 */
private fun solidFillColor(level: Float, accent: Color): Color {
    val red = Color(0xFFEF4444)
    val orange = Color(0xFFF59E0B)
    return when {
        level <= 0.13f -> red
        level <= 0.19f -> lerpColor(red, orange, (level - 0.13f) / 0.06f)
        level <= 0.28f -> orange
        level <= 0.36f -> lerpColor(orange, accent, (level - 0.28f) / 0.08f)
        else -> accent
    }
}

@Composable
internal fun BatterySolidCanvas(
    level: Float,
    charging: Boolean,
    energy: Float,
    horizontal: Boolean,
    accent: Color,
    ink: Color,
    track: Color,
    modifier: Modifier = Modifier,
) {
    val e = energy.coerceIn(0f, 1f)
    // 亮带扫过约 1.7–2.4s；壳体呼吸 4.8s 一个来回
    val shimmerPhase = rememberChargePhase(charging) { 1000f / (2400f - 700f * e) }
    val pulsePhase = rememberChargePhase(charging) { 1f / 4.8f }
    val clip = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lvl = level.coerceIn(0f, 1f)
        val shimmer = shimmerPhase.value
        val pulse = 0.88f + 0.12f * (0.5f - 0.5f * cos(pulsePhase.value * PI.toFloat() * 2f))
        val fillColor = solidFillColor(lvl, accent)
        if (horizontal) {
            val g = horizontalBatteryGeom()
            drawHorizontalBatteryShell(
                g,
                ink,
                track,
                frameAlpha = if (charging) 0.70f + 0.30f * pulse else 0.9f,
            )
            clip.reset()
            clip.addRoundRect(
                RoundRect(
                    left = g.innerL,
                    top = g.innerT,
                    right = g.innerL + g.innerW,
                    bottom = g.innerT + g.innerH,
                    cornerRadius = CornerRadius(g.innerRx),
                ),
            )
            clipPath(clip) {
                val fillW = g.innerW * lvl
                if (fillW > 1.5f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(fillColor.copy(alpha = 0.82f), fillColor),
                            startX = g.innerL,
                            endX = g.innerL + fillW,
                        ),
                        topLeft = Offset(g.innerL, g.innerT),
                        size = Size(fillW, g.innerH),
                        cornerRadius = CornerRadius(g.tipRx),
                    )
                    // 填充前沿高光描边（WebUI 层次）
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.22f),
                        topLeft = Offset(g.innerL + fillW - 2.2f, g.innerT + 1.5f),
                        size = Size(2.2f, (g.innerH - 3f).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(1.1f),
                    )
                    if (charging) {
                        // 窄亮带扫过，峰值更接近 WebUI shine
                        val band = (g.innerH * 0.55f).coerceIn(10f, g.innerW * 0.35f)
                        val sx = g.innerL - band + (fillW + band * 2f) * shimmer
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.06f),
                                    Color.White.copy(alpha = 0.42f),
                                    Color.White.copy(alpha = 0.06f),
                                    Color.Transparent,
                                ),
                                startX = sx,
                                endX = sx + band,
                            ),
                            topLeft = Offset(sx, g.innerT),
                            size = Size(band, g.innerH),
                        )
                    }
                }
            }
            if (charging) drawBatteryBolt(g, ink)
        } else {
            val stroke = (min(w, h) * 0.055f).coerceIn(3.5f, 6f)
            val bodyW = w * 0.88f
            val bodyLeft = (w - bodyW) / 2f
            val capH = h * 0.08f
            val bodyTop = capH * 0.7f
            val bodyH = h - bodyTop - h * 0.02f
            val bodyRx = bodyW * 0.18f
            drawRoundRect(
                color = ink.copy(alpha = if (charging) 0.48f + 0.22f * pulse else 0.55f),
                topLeft = Offset((w - bodyW * 0.4f) / 2f, 0f),
                size = Size(bodyW * 0.4f, capH),
                cornerRadius = CornerRadius(capH * 0.4f),
            )
            drawRoundRect(
                color = ink.copy(alpha = if (charging) 0.48f + 0.28f * pulse else 0.55f),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(bodyRx),
                style = Stroke(width = stroke),
            )
            val pad = stroke * 1.2f
            val innerL = bodyLeft + pad
            val innerW = bodyW - pad * 2f
            val innerHMax = bodyH - pad * 2f
            val innerRx = (bodyRx - pad).coerceAtLeast(4f)
            val tipRx = (innerW * 0.08f).coerceIn(3f, 8f)
            clip.reset()
            clip.addRoundRect(
                RoundRect(
                    left = innerL,
                    top = bodyTop + pad,
                    right = innerL + innerW,
                    bottom = bodyTop + pad + innerHMax,
                    cornerRadius = CornerRadius(innerRx),
                ),
            )
            clipPath(clip) {
                val fillH = innerHMax * lvl
                val innerT = bodyTop + pad + (innerHMax - fillH)
                if (fillH > 1.5f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(fillColor.copy(alpha = 0.78f), fillColor),
                            startY = innerT,
                            endY = innerT + fillH,
                        ),
                        topLeft = Offset(innerL, innerT),
                        size = Size(innerW, fillH),
                        cornerRadius = CornerRadius(tipRx),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.20f),
                        topLeft = Offset(innerL + 1.5f, innerT),
                        size = Size((innerW - 3f).coerceAtLeast(1f), 2.2f),
                        cornerRadius = CornerRadius(1.1f),
                    )
                    if (charging) {
                        val band = (innerW * 0.28f).coerceIn(12f, 36f)
                        val sy = innerT + fillH - (fillH + band) * shimmer
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.12f),
                                    Color.White.copy(alpha = 0.40f),
                                    Color.White.copy(alpha = 0.12f),
                                    Color.Transparent,
                                ),
                                startY = sy,
                                endY = sy + band,
                            ),
                            topLeft = Offset(innerL, sy),
                            size = Size(innerW, band),
                        )
                    }
                }
            }
        }
    }
}
