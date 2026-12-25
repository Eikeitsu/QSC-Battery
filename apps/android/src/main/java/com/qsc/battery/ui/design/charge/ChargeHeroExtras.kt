package com.qsc.battery.ui.design.charge

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min

// ─── 电池：电量块 / 普通填充 ─────────────────────────────────────

@Composable
internal fun ChargeHeroBatteryBlocks(
    levelText: String,
    statusLine: String,
    subtitle: String,
    charging: Boolean,
    level: Float,
    currentEnergy: Float,
    horizontal: Boolean,
) {
    BatteryInfoRow(
        levelText = levelText,
        statusLine = statusLine,
        subtitle = subtitle,
        charging = charging,
        currentEnergy = currentEnergy,
        glyphWidth = if (horizontal) 148.dp else 86.dp,
        glyphHeight = if (horizontal) 82.dp else 132.dp,
    ) { accent, ink, track ->
        BatteryBlocksCanvas(
            level = level,
            charging = charging,
            energy = currentEnergy,
            horizontal = horizontal,
            accent = accent,
            ink = ink,
            track = track,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun ChargeHeroBatterySolid(
    levelText: String,
    statusLine: String,
    subtitle: String,
    charging: Boolean,
    level: Float,
    currentEnergy: Float,
    horizontal: Boolean,
) {
    BatteryInfoRow(
        levelText = levelText,
        statusLine = statusLine,
        subtitle = subtitle,
        charging = charging,
        currentEnergy = currentEnergy,
        glyphWidth = if (horizontal) 148.dp else 86.dp,
        glyphHeight = if (horizontal) 82.dp else 132.dp,
    ) { accent, ink, track ->
        BatterySolidCanvas(
            level = level,
            charging = charging,
            energy = currentEnergy,
            horizontal = horizontal,
            accent = accent,
            ink = ink,
            track = track,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun BatteryInfoRow(
    levelText: String,
    statusLine: String,
    subtitle: String,
    charging: Boolean,
    currentEnergy: Float,
    glyphWidth: Dp,
    glyphHeight: Dp,
    glyph: @Composable (accent: Color, ink: Color, track: Color) -> Unit,
) {
    val accent = ChargeTheme.colors.accent
    val ink = ChargeTheme.colors.ink
    val muted = ChargeTheme.colors.muted
    val track = ChargeTheme.colors.stroke
    val boltAlpha = if (charging) 0.65f + 0.35f * currentEnergy else 1f

    // 外层由首页电量卡片提供容器，这里只负责内容排布
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(modifier = Modifier.width(glyphWidth).height(glyphHeight)) {
            glyph(accent, ink, track)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = levelText,
                style = ChargeTheme.typography.display,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = statusLine,
                style = ChargeTheme.typography.body,
                color = ink.copy(alpha = 0.84f),
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (charging) {
                Spacer(modifier = Modifier.height(2.dp))
                ChargingChip(accent, boltAlpha = boltAlpha)
            }
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = ChargeTheme.typography.caption,
                    color = muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BatteryBlocksCanvas(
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
    // 壳体呼吸约 1.4–2.8s 一个来回；「注满」循环约 0.8–1.6s，电流越大越快
    val pulsePhase = rememberChargePhase(charging) { 500f / (1400f - 500f * e) }
    val wavePhase = rememberChargePhase(charging) { 1000f / (1600f - 800f * e) }
    val clip = remember { Path() }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lvl = level.coerceIn(0f, 1f)
        val pulse = 0.88f + 0.12f * (0.5f - 0.5f * cos(pulsePhase.value * PI.toFloat() * 2f))
        val chargeWave = FastOutSlowInEasing.transform(wavePhase.value)
        val segments = 5
        val lit = (lvl * segments).toInt().coerceIn(0, segments)
        val partial = (lvl * segments) - lit
        // 正在充的那一格：有部分进度用 lit；满格时顶格呼吸
        val activeIdx = when {
            !charging -> -1
            lit >= segments -> segments - 1
            partial > 0.02f -> lit
            lit > 0 -> lit - 1
            else -> 0
        }
        val waveEase = FastOutSlowInEasing.transform(chargeWave)

        if (horizontal) {
            val g = horizontalBatteryGeom()
            drawHorizontalBatteryShell(
                g,
                ink,
                track,
                frameAlpha = if (charging) 0.70f + 0.30f * pulse else 0.88f,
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
                val gap = g.innerH * 0.08f
                val segW = (g.innerW - gap * (segments - 1)) / segments
                val segRx = (g.innerH * 0.18f).coerceAtMost(g.innerRx)
                for (i in 0 until segments) {
                    val x = g.innerL + i * (segW + gap)
                    val t = (i + 0.5f) / segments
                    val slot = blockColor(t, accent).copy(alpha = 0.10f)
                    drawRoundRect(
                        color = slot,
                        topLeft = Offset(x, g.innerT),
                        size = Size(segW, g.innerH),
                        cornerRadius = CornerRadius(segRx),
                    )
                    val targetFill = when {
                        i < lit -> 1f
                        i == lit -> partial
                        else -> 0f
                    }
                    val isActive = charging && i == activeIdx
                    val fill = when {
                        isActive && i == lit -> {
                            // 注满感：从约 12% 目标拉到目标（循环）
                            val base = targetFill.coerceAtLeast(0.08f)
                            (0.12f + 0.88f * waveEase) * base
                        }

                        isActive && lit >= segments -> 1f

                        else -> targetFill
                    }
                    if (fill <= 0.02f) continue
                    val highlight = isActive && waveEase > 0.55f
                    val col = blockColor(t, accent).copy(
                        alpha = when {
                            highlight -> 0.82f + 0.18f * ((waveEase - 0.55f) / 0.45f)
                            isActive -> 0.88f + 0.12f * pulse
                            else -> 0.96f
                        },
                    )
                    val segFillW = segW * fill.coerceIn(0.08f, 1f)
                    drawRoundRect(
                        color = col,
                        topLeft = Offset(x, g.innerT),
                        size = Size(segFillW, g.innerH),
                        cornerRadius = CornerRadius(segRx),
                    )
                    if (highlight) {
                        // 渐变坐标须给绝对值，否则会从画布原点起算而落在格子外
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.28f),
                                    Color.Transparent,
                                ),
                                startX = x,
                                endX = x + segFillW,
                            ),
                            topLeft = Offset(x, g.innerT),
                            size = Size(segFillW, g.innerH),
                            cornerRadius = CornerRadius(segRx),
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
                color = ink.copy(alpha = if (charging) 0.48f + 0.18f * pulse else 0.5f),
                topLeft = Offset((w - bodyW * 0.4f) / 2f, 0f),
                size = Size(bodyW * 0.4f, capH),
                cornerRadius = CornerRadius(capH * 0.4f),
            )
            drawRoundRect(
                color = ink.copy(alpha = if (charging) 0.50f + 0.22f * pulse else 0.55f),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = CornerRadius(bodyRx),
                style = Stroke(width = stroke),
            )
            val pad = stroke * 1.2f
            val innerL = bodyLeft + pad
            val innerT = bodyTop + pad
            val innerW = bodyW - pad * 2f
            val innerH = bodyH - pad * 2f
            val innerRx = (bodyRx - pad).coerceAtLeast(4f)
            clip.reset()
            clip.addRoundRect(
                RoundRect(
                    left = innerL,
                    top = innerT,
                    right = innerL + innerW,
                    bottom = innerT + innerH,
                    cornerRadius = CornerRadius(innerRx),
                ),
            )
            clipPath(clip) {
                val gap = 5f
                val segH = (innerH - gap * (segments - 1)) / segments
                val segRx = (innerW * 0.08f).coerceAtMost(innerRx)
                for (i in 0 until segments) {
                    val fromBottom = i
                    val y = innerT + innerH - (fromBottom + 1) * segH - fromBottom * gap
                    val t = (fromBottom + 0.5f) / segments
                    drawRoundRect(
                        color = blockColor(t, accent).copy(alpha = 0.10f),
                        topLeft = Offset(innerL, y),
                        size = Size(innerW, segH),
                        cornerRadius = CornerRadius(segRx),
                    )
                    val targetFill = when {
                        fromBottom < lit -> 1f
                        fromBottom == lit -> partial
                        else -> 0f
                    }
                    val isActive = charging && fromBottom == activeIdx
                    val fill = when {
                        isActive && fromBottom == lit -> {
                            val base = targetFill.coerceAtLeast(0.08f)
                            (0.12f + 0.88f * waveEase) * base
                        }

                        isActive && lit >= segments -> 1f

                        else -> targetFill
                    }
                    if (fill <= 0.02f) continue
                    val highlight = isActive && waveEase > 0.55f
                    val col = blockColor(t, accent).copy(
                        alpha = when {
                            highlight -> 0.82f + 0.18f * ((waveEase - 0.55f) / 0.45f)
                            isActive -> 0.86f + 0.14f * pulse
                            else -> 0.95f
                        },
                    )
                    val hSeg = segH * fill.coerceIn(0.08f, 1f)
                    drawRoundRect(
                        color = col,
                        topLeft = Offset(innerL, y + (segH - hSeg)),
                        size = Size(innerW, hSeg),
                        cornerRadius = CornerRadius(segRx),
                    )
                    if (highlight) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.30f),
                                    Color.Transparent,
                                ),
                                startY = y + (segH - hSeg),
                                endY = y + segH,
                            ),
                            topLeft = Offset(innerL, y + (segH - hSeg)),
                            size = Size(innerW, hSeg),
                            cornerRadius = CornerRadius(segRx),
                        )
                    }
                }
            }
        }
    }
}

/** 对齐 WebUI BatteryGlyph：viewBox 48×26、frame 40×19 rx≈4、内填充 inset≈2.5。 */
internal data class HBattGeom(
    val stroke: Float,
    val bodyL: Float,
    val bodyT: Float,
    val bodyW: Float,
    val bodyH: Float,
    val bodyRx: Float,
    val capL: Float,
    val capT: Float,
    val capW: Float,
    val capH: Float,
    val innerL: Float,
    val innerT: Float,
    val innerW: Float,
    val innerH: Float,
    val innerRx: Float,
    val tipRx: Float,
)

internal fun DrawScope.horizontalBatteryGeom(): HBattGeom {
    val w = size.width
    val h = size.height
    // 壳体加高：约占画布 84%，圆角比 WebUI 4/19
    val stroke = (h * 0.085f).coerceIn(3.4f, 5.8f)
    val bodyH = h * 0.84f
    val bodyT = (h - bodyH) / 2f
    val capW = w * 0.055f
    val bodyL = stroke * 0.55f
    val bodyW = w - bodyL - capW - stroke * 0.35f
    val bodyRx = bodyH * (4f / 19f)
    val capH = bodyH * 0.42f
    val capT = bodyT + (bodyH - capH) / 2f
    val capL = bodyL + bodyW + stroke * 0.05f
    val inset = stroke * 1.15f
    val innerL = bodyL + inset
    val innerT = bodyT + inset
    val innerW = bodyW - inset * 2f
    val innerH = bodyH - inset * 2f
    val innerRx = (bodyRx - inset * 0.65f).coerceAtLeast(bodyH * 0.08f)
    val tipRx = (innerH * (1.5f / 14f)).coerceIn(2.2f, 5f)
    return HBattGeom(
        stroke = stroke,
        bodyL = bodyL,
        bodyT = bodyT,
        bodyW = bodyW,
        bodyH = bodyH,
        bodyRx = bodyRx,
        capL = capL,
        capT = capT,
        capW = capW,
        capH = capH,
        innerL = innerL,
        innerT = innerT,
        innerW = innerW,
        innerH = innerH,
        innerRx = innerRx,
        tipRx = tipRx,
    )
}

internal fun DrawScope.drawHorizontalBatteryShell(
    g: HBattGeom,
    ink: Color,
    track: Color,
    frameAlpha: Float,
) {
    drawRoundRect(
        color = ink.copy(alpha = frameAlpha),
        topLeft = Offset(g.bodyL, g.bodyT),
        size = Size(g.bodyW, g.bodyH),
        cornerRadius = CornerRadius(g.bodyRx),
        style = Stroke(width = g.stroke),
    )
    drawRoundRect(
        color = track.copy(alpha = 0.85f),
        topLeft = Offset(g.capL, g.capT),
        size = Size(g.capW, g.capH),
        cornerRadius = CornerRadius(g.capW * 0.45f),
    )
}

internal fun DrawScope.drawBatteryBolt(g: HBattGeom, ink: Color) {
    val cx = g.innerL + g.innerW * 0.52f
    val cy = g.innerT + g.innerH * 0.5f
    val s = g.innerH * 0.42f
    val bolt = Path().apply {
        moveTo(cx + s * 0.08f, cy - s * 0.55f)
        lineTo(cx - s * 0.28f, cy + s * 0.05f)
        lineTo(cx + s * 0.02f, cy + s * 0.05f)
        lineTo(cx - s * 0.1f, cy + s * 0.55f)
        lineTo(cx + s * 0.32f, cy - s * 0.08f)
        lineTo(cx + s * 0.02f, cy - s * 0.08f)
        close()
    }
    drawPath(bolt, color = ink.copy(alpha = 0.72f))
}

private fun blockColor(t: Float, accent: Color): Color {
    val red = Color(0xFFE53935)
    val orange = Color(0xFFFB8C00)
    val yellow = Color(0xFFFDD835)
    return when {
        t < 0.25f -> lerpColor(red, orange, t / 0.25f)
        t < 0.5f -> lerpColor(orange, yellow, (t - 0.25f) / 0.25f)
        t < 0.75f -> lerpColor(yellow, accent, (t - 0.5f) / 0.25f)
        else -> accent
    }
}

internal fun lerpColor(a: Color, b: Color, t: Float): Color {
    val u = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * u,
        green = a.green + (b.green - a.green) * u,
        blue = a.blue + (b.blue - a.blue) * u,
        alpha = 1f,
    )
}

// ─── 圆环变体 ────────────────────────────────────────────────────
