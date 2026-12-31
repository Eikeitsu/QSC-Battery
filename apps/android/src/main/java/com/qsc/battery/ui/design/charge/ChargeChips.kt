package com.qsc.battery.ui.design.charge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.TabRowWithContour

enum class ChargeChipTone { Neutral, Ok, Update, Caution, Warn }

/** 状态标签：柔和色调胶囊，仅展示不可交互。 */
@Composable
fun ChargeStatusChip(
    text: String,
    tone: ChargeChipTone,
    modifier: Modifier = Modifier,
    showDot: Boolean = false,
) {
    if (LocalUiStyle.current == UiStyle.Material) {
        val scheme = MaterialTheme.colorScheme
        val (container, content) = when (tone) {
            ChargeChipTone.Neutral -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
            ChargeChipTone.Ok -> scheme.secondaryContainer to scheme.onSecondaryContainer
            ChargeChipTone.Update -> scheme.primaryContainer to scheme.onPrimaryContainer
            ChargeChipTone.Caution -> scheme.tertiaryContainer to scheme.onTertiaryContainer
            ChargeChipTone.Warn -> scheme.errorContainer to scheme.onErrorContainer
        }
        Surface(
            modifier = modifier.heightIn(min = 32.dp),
            shape = MaterialTheme.shapes.small,
            color = container,
            contentColor = content,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showDot) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(content),
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        return
    }
    val colors = ChargeTheme.colors
    val targetBg = when (tone) {
        ChargeChipTone.Neutral -> if (LocalUiStyle.current == UiStyle.Material) {
            colors.ink.copy(alpha = 0.07f)
        } else {
            colors.surfaceHigh
        }

        ChargeChipTone.Ok -> colors.success.copy(alpha = 0.15f)

        ChargeChipTone.Update -> colors.accentContainer

        ChargeChipTone.Caution -> colors.warn.copy(alpha = 0.16f)

        ChargeChipTone.Warn -> colors.dangerContainer
    }
    val targetFg = when (tone) {
        ChargeChipTone.Neutral -> if (LocalUiStyle.current == UiStyle.Material) colors.muted else colors.ink
        ChargeChipTone.Ok -> colors.success
        ChargeChipTone.Update -> colors.onAccentContainer
        ChargeChipTone.Caution -> colors.warn
        ChargeChipTone.Warn -> colors.onDangerContainer
    }
    val bg by animateColorAsState(targetBg, tween(240), label = "chipBg")
    val fg by animateColorAsState(targetFg, tween(240), label = "chipFg")
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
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
        BannerTone.Info -> colors.surface
        BannerTone.Warn -> colors.dangerContainer
        BannerTone.Caution -> colors.warn.copy(alpha = 0.14f)
        BannerTone.Ok -> colors.success.copy(alpha = 0.14f)
    }
    val targetFg = when (tone) {
        BannerTone.Info -> colors.ink
        BannerTone.Warn -> colors.onDangerContainer
        BannerTone.Caution -> colors.ink
        BannerTone.Ok -> colors.ink
    }
    val iconTint = when (tone) {
        BannerTone.Info -> colors.accent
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
    if (LocalUiStyle.current == UiStyle.Material) {
        val scheme = MaterialTheme.colorScheme
        val (container, content) = when (tone) {
            BannerTone.Info -> ChargeTheme.colors.surface to scheme.onSurface
            BannerTone.Warn -> scheme.errorContainer to scheme.onErrorContainer
            BannerTone.Caution -> scheme.tertiaryContainer to scheme.onTertiaryContainer
            BannerTone.Ok -> scheme.secondaryContainer to scheme.onSecondaryContainer
        }
        ChargeCard(containerColor = container, contentColor = content) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(22.dp))
                Text(text = text, style = MaterialTheme.typography.bodyLarge)
            }
        }
        return
    }
    ChargeCard(containerColor = bg, contentColor = fg) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Text(text = text, style = ChargeTheme.typography.body, color = fg)
        }
    }
}

/** 内容切换：Material 用胶囊分段，HyperOS 用 TabRowWithContour。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberChargeHaptics()
    val selected = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    if (LocalUiStyle.current == UiStyle.Miuix) {
        ChargeSegmented(
            options = options,
            selectedIndex = selected,
            onSelect = onSelect,
            modifier = modifier,
        )
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            Color.Transparent
                        },
                    )
                    .clickable(role = Role.Tab) {
                        if (!active) haptics.tick()
                        onSelect(index)
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 单选分段按钮：MD3 SegmentedButton / HyperOS TabRowWithContour。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector>? = null,
) {
    val haptics = rememberChargeHaptics()
    if (LocalUiStyle.current == UiStyle.Miuix) {
        TabRowWithContour(
            tabs = options,
            selectedTabIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)),
            onTabSelected = { idx ->
                if (idx != selectedIndex) haptics.tick()
                onSelect(idx)
            },
            modifier = modifier.fillMaxWidth(),
        )
        return
    }
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val icon = icons?.getOrNull(index)
            SegmentedButton(
                selected = selected,
                onClick = {
                    if (!selected) haptics.tick()
                    onSelect(index)
                },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                icon = {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                        )
                    } else {
                        SegmentedButtonDefaults.Icon(active = selected)
                    }
                },
                label = {
                    Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
            )
        }
    }
}
