package com.qsc.battery.ui.design.charge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

enum class ChargeChipTone { Neutral, Ok, Update, Caution, Warn }

/** 状态标签：8dp 圆角色调填充，仅展示不可交互。 */
@Composable
fun ChargeStatusChip(
    text: String,
    tone: ChargeChipTone,
    modifier: Modifier = Modifier,
    showDot: Boolean = false,
) {
    val colors = ChargeTheme.colors
    val targetBg = when (tone) {
        ChargeChipTone.Neutral -> colors.surfaceStrong
        ChargeChipTone.Ok -> colors.success.copy(alpha = 0.16f)
        ChargeChipTone.Update -> colors.accentContainer
        ChargeChipTone.Caution -> colors.warn.copy(alpha = 0.18f)
        ChargeChipTone.Warn -> colors.dangerContainer
    }
    val targetFg = when (tone) {
        ChargeChipTone.Neutral -> colors.muted
        ChargeChipTone.Ok -> colors.success
        ChargeChipTone.Update -> colors.onAccentContainer
        ChargeChipTone.Caution -> colors.warn
        ChargeChipTone.Warn -> colors.onDangerContainer
    }
    val bg by animateColorAsState(targetBg, tween(240), label = "chipBg")
    val fg by animateColorAsState(targetFg, tween(240), label = "chipFg")
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg),
            )
        }
        Text(
            text = text,
            style = ChargeTheme.typography.label,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

enum class BannerTone { Info, Warn, Caution, Ok }

/** 提示横幅：色调容器 + 语义图标。 */
@Composable
fun ChargeBanner(text: String, tone: BannerTone = BannerTone.Info) {
    val colors = ChargeTheme.colors
    val targetBg = when (tone) {
        BannerTone.Info -> colors.secondaryContainer
        BannerTone.Warn -> colors.dangerContainer
        BannerTone.Caution -> colors.warn.copy(alpha = 0.16f)
        BannerTone.Ok -> colors.success.copy(alpha = 0.16f)
    }
    val targetFg = when (tone) {
        BannerTone.Info -> colors.onSecondaryContainer
        BannerTone.Warn -> colors.onDangerContainer
        BannerTone.Caution -> colors.ink
        BannerTone.Ok -> colors.ink
    }
    val iconTint = when (tone) {
        BannerTone.Info -> colors.onSecondaryContainer
        BannerTone.Warn -> colors.onDangerContainer
        BannerTone.Caution -> colors.warn
        BannerTone.Ok -> colors.success
    }
    val icon = when (tone) {
        BannerTone.Info -> Icons.Outlined.Info
        BannerTone.Warn -> Icons.Outlined.ErrorOutline
        BannerTone.Caution -> Icons.Outlined.WarningAmber
        BannerTone.Ok -> Icons.Outlined.CheckCircle
    }
    val bg by animateColorAsState(targetBg, tween(260), label = "bannerBg")
    val fg by animateColorAsState(targetFg, tween(260), label = "bannerFg")
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChargeTheme.dimens.radiusLg),
        color = bg,
        contentColor = fg,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Text(text = text, style = ChargeTheme.typography.body, color = fg)
        }
    }
}

/** 单选分段按钮：MD3 SegmentedButton。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberChargeHaptics()
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            SegmentedButton(
                selected = selected,
                onClick = {
                    if (!selected) haptics.tick()
                    onSelect(index)
                },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = ChargeTheme.colors.secondaryContainer,
                    activeContentColor = ChargeTheme.colors.onSecondaryContainer,
                    inactiveContainerColor = Color.Transparent,
                    inactiveContentColor = ChargeTheme.colors.ink,
                    activeBorderColor = ChargeTheme.colors.outline,
                    inactiveBorderColor = ChargeTheme.colors.outline,
                ),
                // 选项多为 3~4 个短词，省掉勾选图标把宽度留给文字
                icon = {},
                label = {
                    Text(
                        text = label,
                        style = ChargeTheme.typography.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}
