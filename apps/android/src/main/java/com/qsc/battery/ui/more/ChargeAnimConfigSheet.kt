package com.qsc.battery.ui.more

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeHero
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.theme.BatteryFillStyle
import com.qsc.battery.ui.theme.BatteryOrientation
import com.qsc.battery.ui.theme.ChargeAnimConfig
import com.qsc.battery.ui.theme.ChargeAnimShape
import com.qsc.battery.ui.theme.RingEffect
import kotlin.math.min

@Composable
internal fun chargeAnimSummary(config: ChargeAnimConfig): String {
    val cfg = config.normalized()
    return when (cfg.shape) {
        ChargeAnimShape.Battery -> t(
            "android.appearance.anim.battery_summary",
            mapOf(
                "orientation" to t(
                    if (cfg.batteryOrientation == BatteryOrientation.Vertical) {
                        "android.appearance.anim.vertical"
                    } else {
                        "android.appearance.anim.horizontal"
                    },
                ),
                "fill" to t(
                    when (cfg.batteryFill) {
                        BatteryFillStyle.Liquid -> "android.appearance.anim.liquid"
                        BatteryFillStyle.Blocks -> "android.appearance.anim.blocks"
                        BatteryFillStyle.Solid -> "android.appearance.anim.solid"
                    },
                ),
            ),
        )

        ChargeAnimShape.Ring -> t(
            "android.appearance.anim.ring_summary",
            mapOf("effect" to ringEffectTitle(cfg.ringEffect)),
        )
    }
}

@Composable
private fun ringEffectTitle(effect: RingEffect): String = t(
    when (effect) {
        RingEffect.SoftPulse -> "android.appearance.anim.effect.soft_pulse"
        RingEffect.ArcOrbit -> "android.appearance.anim.effect.arc_orbit"
        RingEffect.NeonMinimal -> "android.appearance.anim.effect.neon"
        RingEffect.LiquidRise -> "android.appearance.anim.effect.liquid_rise"
        RingEffect.Concentric -> "android.appearance.anim.effect.concentric"
        RingEffect.PlasmaWave -> "android.appearance.anim.effect.plasma"
    },
)

/**
 * 宽度吃满父级、高度不限，再按高度等比缩小。
 * （ChargeHero 含 fillMaxWidth，不能用完全无约束测量，否则宽度无穷、缩放失效。）
 */
@Composable
private fun ScaleToFitBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        val measurable = measurables.firstOrNull()
            ?: return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        val maxW = constraints.maxWidth
        val maxH = constraints.maxHeight
        // 限宽、不限高：圆环 Box(size=方) 保持正方形，不会被压成椭圆
        val childConstraints = Constraints(
            minWidth = 0,
            maxWidth = if (maxW == Constraints.Infinity) Constraints.Infinity else maxW,
            minHeight = 0,
            maxHeight = Constraints.Infinity,
        )
        val placeable = measurable.measure(childConstraints)
        val scale = when {
            placeable.width <= 0 || placeable.height <= 0 -> 1f
            maxH == Constraints.Infinity -> 1f
            else -> min(1f, maxH.toFloat() / placeable.height.toFloat())
        }
        val outW = when {
            maxW == Constraints.Infinity -> (placeable.width * scale).toInt()
            else -> maxW
        }.coerceAtLeast(constraints.minWidth)
        val outH = when {
            maxH == Constraints.Infinity -> (placeable.height * scale).toInt()
            else -> maxH
        }.coerceAtLeast(constraints.minHeight)
        layout(outW, outH) {
            placeable.placeWithLayer(
                x = ((outW - placeable.width * scale) / 2f).toInt(),
                y = ((outH - placeable.height * scale) / 2f).toInt(),
            ) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeAnimConfigSheet(
    config: ChargeAnimConfig,
    onChange: (ChargeAnimConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cfg = config.normalized()
    // 最高约 86% 屏高，圆角顶边始终留在状态栏下方（不是故意顶满）
    val maxSheetH = (LocalConfiguration.current.screenHeightDp * 0.86f).dp
    // 内容淡入稍慢，减轻「一下弹出」的生硬感（框架 sheet 弹簧本身不好改时长）
    val contentAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, animationSpec = tween(durationMillis = 380))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChargeTheme.colors.surface,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        // 只吃导航栏 inset，避免系统把 sheet 往状态栏里顶
        contentWindowInsets = { WindowInsets.navigationBars },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetH)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .alpha(contentAlpha.value),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = t("android.appearance.charge_animation"),
                style = ChargeTheme.typography.title,
                color = ChargeTheme.colors.ink,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = chargeAnimSummary(cfg),
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
            )

            // 固定预览高度：液体/圆环切换时不再改变 sheet 测量高度，杜绝顶边上爬。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(248.dp)
                    .clip(RoundedCornerShape(ChargeTheme.dimens.radiusLg))
                    .background(ChargeTheme.colors.surfaceStrong.copy(alpha = 0.45f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                // 电池形态本身较矮，直接铺完整 ChargeHero（电量/状态文字在右侧）。
                // 圆环外扩波高于预览框：限宽测量后按高度等比缩小，避免压成椭圆或裁掉光晕。
                // （切勿 Constraints() 无约束测量：fillMaxWidth + weight 会让右侧文字宽变 0，只剩电池壳。）
                val preview = @Composable {
                    ChargeHero(
                        levelText = "66%",
                        percent = 0.66f,
                        statusLine = t("android.appearance.anim.preview_charging"),
                        subtitle = t("android.appearance.anim.preview_subtitle"),
                        charging = true,
                        currentUa = "5000000",
                        anim = cfg,
                    )
                }
                if (cfg.shape == ChargeAnimShape.Ring) {
                    ScaleToFitBox(modifier = Modifier.fillMaxWidth(), content = preview)
                } else {
                    preview()
                }
            }

            Text(
                text = t("android.appearance.anim.shape"),
                style = ChargeTheme.typography.label,
                color = ChargeTheme.colors.accent,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ShapeCard(
                    title = t("android.appearance.anim.battery"),
                    summary = t("android.appearance.anim.battery_shape_summary"),
                    selected = cfg.shape == ChargeAnimShape.Battery,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onChange(cfg.copy(shape = ChargeAnimShape.Battery).normalized())
                    },
                )
                ShapeCard(
                    title = t("android.appearance.anim.ring"),
                    summary = t("android.appearance.anim.ring_shape_summary"),
                    selected = cfg.shape == ChargeAnimShape.Ring,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onChange(cfg.copy(shape = ChargeAnimShape.Ring))
                    },
                )
            }

            if (cfg.shape == ChargeAnimShape.Battery) {
                Text(
                    text = t("android.appearance.anim.orientation"),
                    style = ChargeTheme.typography.label,
                    color = ChargeTheme.colors.accent,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SegmentChip(
                        label = t("android.appearance.anim.vertical"),
                        selected = cfg.batteryOrientation == BatteryOrientation.Vertical,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onChange(cfg.copy(batteryOrientation = BatteryOrientation.Vertical))
                        },
                    )
                    SegmentChip(
                        label = t("android.appearance.anim.horizontal"),
                        selected = cfg.batteryOrientation == BatteryOrientation.Horizontal,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onChange(
                                cfg.copy(batteryOrientation = BatteryOrientation.Horizontal)
                                    .normalized(),
                            )
                        },
                    )
                }

                Text(
                    text = t("android.appearance.anim.fill_style"),
                    style = ChargeTheme.typography.label,
                    color = ChargeTheme.colors.accent,
                    fontWeight = FontWeight.SemiBold,
                )
                val liquidEnabled = cfg.batteryOrientation == BatteryOrientation.Vertical
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FillRow(
                        title = t("android.appearance.anim.liquid"),
                        summary = if (liquidEnabled) {
                            t("android.appearance.anim.liquid_summary")
                        } else {
                            t("android.appearance.anim.liquid_unsupported")
                        },
                        selected = cfg.batteryFill == BatteryFillStyle.Liquid,
                        enabled = liquidEnabled,
                        onClick = {
                            onChange(cfg.copy(batteryFill = BatteryFillStyle.Liquid).normalized())
                        },
                    )
                    FillRow(
                        title = t("android.appearance.anim.blocks"),
                        summary = t("android.appearance.anim.blocks_summary"),
                        selected = cfg.batteryFill == BatteryFillStyle.Blocks,
                        enabled = true,
                        onClick = {
                            onChange(cfg.copy(batteryFill = BatteryFillStyle.Blocks))
                        },
                    )
                    FillRow(
                        title = t("android.appearance.anim.solid"),
                        summary = t("android.appearance.anim.solid_summary"),
                        selected = cfg.batteryFill == BatteryFillStyle.Solid,
                        enabled = true,
                        onClick = {
                            onChange(cfg.copy(batteryFill = BatteryFillStyle.Solid))
                        },
                    )
                }
            } else {
                Text(
                    text = t("android.appearance.anim.ring_effect"),
                    style = ChargeTheme.typography.label,
                    color = ChargeTheme.colors.accent,
                    fontWeight = FontWeight.SemiBold,
                )
                val effects = listOf(
                    RingEffect.SoftPulse to (
                        ringEffectTitle(RingEffect.SoftPulse) to
                            t("android.appearance.anim.effect.soft_pulse_summary")
                        ),
                    RingEffect.ArcOrbit to (
                        ringEffectTitle(RingEffect.ArcOrbit) to
                            t("android.appearance.anim.effect.arc_orbit_summary")
                        ),
                    RingEffect.NeonMinimal to (
                        ringEffectTitle(RingEffect.NeonMinimal) to
                            t("android.appearance.anim.effect.neon_summary")
                        ),
                    RingEffect.LiquidRise to (
                        ringEffectTitle(RingEffect.LiquidRise) to
                            t("android.appearance.anim.effect.liquid_rise_summary")
                        ),
                    RingEffect.Concentric to (
                        ringEffectTitle(RingEffect.Concentric) to
                            t("android.appearance.anim.effect.concentric_summary")
                        ),
                    RingEffect.PlasmaWave to (
                        ringEffectTitle(RingEffect.PlasmaWave) to
                            t("android.appearance.anim.effect.plasma_summary")
                        ),
                )
                effects.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { (effect, labels) ->
                            val (title, summary) = labels
                            EffectCard(
                                title = title,
                                summary = summary,
                                selected = cfg.ringEffect == effect,
                                modifier = Modifier.weight(1f),
                                onClick = { onChange(cfg.copy(ringEffect = effect)) },
                            )
                        }
                        if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShapeCard(
    title: String,
    summary: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusMd))
            .background(
                if (selected) {
                    ChargeTheme.colors.accent.copy(alpha = 0.12f)
                } else {
                    ChargeTheme.colors.surfaceStrong.copy(alpha = 0.45f)
                },
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) ChargeTheme.colors.accent else ChargeTheme.colors.stroke,
                shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = ChargeTheme.typography.label,
            color = ChargeTheme.colors.ink,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        Text(
            text = summary,
            style = ChargeTheme.typography.caption,
            color = ChargeTheme.colors.muted,
        )
    }
}

@Composable
private fun SegmentChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusMd))
            .background(
                if (selected) {
                    ChargeTheme.colors.accent.copy(alpha = 0.14f)
                } else {
                    ChargeTheme.colors.surfaceStrong.copy(alpha = 0.4f)
                },
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) ChargeTheme.colors.accent else ChargeTheme.colors.stroke,
                shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = ChargeTheme.typography.label,
            color = ChargeTheme.colors.ink,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun FillRow(
    title: String,
    summary: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusMd))
            .background(
                when {
                    selected -> ChargeTheme.colors.accent.copy(alpha = 0.12f)
                    !enabled -> ChargeTheme.colors.surfaceStrong.copy(alpha = 0.28f)
                    else -> ChargeTheme.colors.surfaceStrong.copy(alpha = 0.5f)
                },
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = when {
                    selected -> ChargeTheme.colors.accent
                    !enabled -> ChargeTheme.colors.stroke.copy(alpha = 0.4f)
                    else -> ChargeTheme.colors.stroke
                },
                shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = ChargeTheme.typography.label,
                color = if (enabled) ChargeTheme.colors.ink else ChargeTheme.colors.muted,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
            Text(
                text = summary,
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.muted,
            )
        }
        if (selected) {
            Text(
                text = t("android.appearance.anim.in_use"),
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun EffectCard(
    title: String,
    summary: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusMd))
            .background(
                if (selected) {
                    ChargeTheme.colors.accent.copy(alpha = 0.12f)
                } else {
                    ChargeTheme.colors.surfaceStrong.copy(alpha = 0.45f)
                },
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) ChargeTheme.colors.accent else ChargeTheme.colors.stroke,
                shape = RoundedCornerShape(ChargeTheme.dimens.radiusMd),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = ChargeTheme.typography.label,
            color = ChargeTheme.colors.ink,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        Text(
            text = summary,
            style = ChargeTheme.typography.caption,
            color = ChargeTheme.colors.muted,
        )
    }
}
