package com.qsc.battery.ui.design.charge

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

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
    val surface = ChargeTheme.colors.surface
    val surfaceStrong = ChargeTheme.colors.surfaceStrong
    val track = ChargeTheme.colors.stroke
    val boltAlpha = if (charging) 0.65f + 0.35f * currentEnergy else 1f

    val cardShape = RoundedCornerShape(ChargeTheme.dimens.radiusLg)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(surface)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = if (charging) 0.11f else 0.055f),
                        surfaceStrong.copy(alpha = 0.30f),
                        Color.Transparent,
                    ),
                ),
            )
            .border(
                width = 1.dp,
                color = if (charging) accent.copy(alpha = 0.24f) else track,
                shape = cardShape,
            )
            .padding(horizontal = 20.dp, vertical = 18.dp),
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
private data class HBattGeom(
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

private fun DrawScope.horizontalBatteryGeom(): HBattGeom {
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

private fun DrawScope.drawHorizontalBatteryShell(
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

private fun DrawScope.drawBatteryBolt(g: HBattGeom, ink: Color) {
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

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val u = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * u,
        green = a.green + (b.green - a.green) * u,
        blue = a.blue + (b.blue - a.blue) * u,
        alpha = 1f,
    )
}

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
private fun BatterySolidCanvas(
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

// ─── 圆环变体 ────────────────────────────────────────────────────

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
