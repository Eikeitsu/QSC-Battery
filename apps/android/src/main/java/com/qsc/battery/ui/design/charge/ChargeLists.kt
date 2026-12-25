package com.qsc.battery.ui.design.charge

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t

/** 分组：组标题（primary 色 labelLarge）+ surfaceContainer 填充卡片。 */
@Composable
fun ChargeSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    collapsible: Boolean = false,
    initiallyExpanded: Boolean = true,
    forceExpand: Boolean = false,
    badgeText: String? = null,
    onResetSection: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (collapsible) {
        ChargeCollapsibleSection(
            title = title.orEmpty(),
            modifier = modifier,
            initiallyExpanded = initiallyExpanded,
            forceExpand = forceExpand,
            badgeText = badgeText,
            onResetSection = onResetSection,
            content = content,
        )
        return
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!title.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = ChargeTheme.typography.label,
                    color = ChargeTheme.colors.accent,
                    modifier = Modifier.weight(1f),
                )
                if (!badgeText.isNullOrBlank()) {
                    ChargeStatusChip(text = badgeText, tone = ChargeChipTone.Update)
                }
                if (onResetSection != null) {
                    TextButton(onClick = onResetSection) {
                        Text(text = t("android.common.reset"), style = ChargeTheme.typography.label)
                    }
                }
            }
        }
        ChargeSectionSurface(content = content)
    }
}

/** 可折叠分组：收起时保留完整卡片头。 */
@Composable
private fun ChargeCollapsibleSection(
    title: String,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean,
    forceExpand: Boolean,
    badgeText: String?,
    onResetSection: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expandedState by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    val expanded = if (forceExpand) true else expandedState
    val chevronDeg by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = ChargeMotion.expressiveSpatialFast(),
        label = "secChevron",
    )
    val haptics = rememberChargeHaptics()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChargeTheme.dimens.radiusLg),
        color = ChargeTheme.colors.surface,
        contentColor = ChargeTheme.colors.ink,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.tick()
                        expandedState = !expandedState
                    }
                    .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = ChargeTheme.typography.headline,
                    color = ChargeTheme.colors.ink,
                    modifier = Modifier.weight(1f),
                )
                if (!badgeText.isNullOrBlank()) {
                    ChargeStatusChip(text = badgeText, tone = ChargeChipTone.Update)
                }
                if (expanded && onResetSection != null) {
                    TextButton(onClick = onResetSection) {
                        Text(text = t("android.common.reset"), style = ChargeTheme.typography.label)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(ChargeTheme.colors.surfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = ChargeTheme.colors.muted,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronDeg },
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = ChargeMotion.expressiveSpatial(),
                ) + fadeIn(animationSpec = ChargeMotion.effects()),
                exit = shrinkVertically(
                    animationSpec = tween(ChargeMotion.DURATION_SHORT + 50, easing = ChargeMotion.emphasizedAccelerate),
                ) + fadeOut(animationSpec = tween(ChargeMotion.DURATION_SHORT)),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = ChargeTheme.colors.stroke)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChargeSectionSurface(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChargeTheme.dimens.radiusLg),
        color = ChargeTheme.colors.surface,
        contentColor = ChargeTheme.colors.ink,
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp), content = content)
    }
}

@Composable
internal fun ChargeModifiedTitle(
    title: String,
    modified: Boolean,
    onReset: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (modified) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(ChargeTheme.colors.accent),
            )
        }
        Text(
            text = title,
            style = ChargeTheme.typography.body,
            color = ChargeTheme.colors.ink,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (modified && onReset != null) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(ChargeTheme.colors.secondaryContainer)
                    .clickable(onClick = onReset),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Replay,
                    contentDescription = t("android.common.reset"),
                    tint = ChargeTheme.colors.onSecondaryContainer,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

/**
 * 行首图标：40dp 圆形色调容器。默认取 secondaryContainer；
 * 传入 [tint] 时按该色生成浅色容器，用于告警等语义着色。
 */
@Composable
fun ChargeIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    val container = if (tint == Color.Unspecified) ChargeTheme.colors.secondaryContainer else tint.copy(alpha = 0.14f)
    val iconColor = if (tint == Color.Unspecified) ChargeTheme.colors.onSecondaryContainer else tint
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun ChargeListRow(
    title: String,
    summary: String? = null,
    value: String? = null,
    modified: Boolean = false,
    onReset: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    leadingIcon: ImageVector? = null,
    monoSummary: Boolean = false,
    showChevron: Boolean = onClick != null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val hasEnd = !value.isNullOrBlank() || trailing != null || showChevron
    ListItem(
        headlineContent = {
            ChargeModifiedTitle(title = title, modified = modified, onReset = onReset)
        },
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        supportingContent = if (!summary.isNullOrBlank()) {
            {
                Text(
                    text = summary,
                    style = if (monoSummary) ChargeTheme.typography.mono else ChargeTheme.typography.caption,
                    color = ChargeTheme.colors.muted,
                )
            }
        } else {
            null
        },
        leadingContent = leadingIcon?.let { icon -> { ChargeIconTile(icon = icon) } },
        trailingContent = if (hasEnd) {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!value.isNullOrBlank()) {
                        Text(
                            text = value,
                            style = ChargeTheme.typography.label,
                            color = ChargeTheme.colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    trailing?.invoke(this)
                    if (showChevron) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = ChargeTheme.colors.muted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        } else {
            null
        },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            headlineColor = ChargeTheme.colors.ink,
            supportingColor = ChargeTheme.colors.muted,
            leadingIconColor = ChargeTheme.colors.onSecondaryContainer,
            trailingIconColor = ChargeTheme.colors.muted,
        ),
    )
}

@Composable
fun ChargeToggleRow(
    title: String,
    checked: Boolean,
    summary: String? = null,
    enabled: Boolean = true,
    modified: Boolean = false,
    onReset: (() -> Unit)? = null,
    leadingIcon: ImageVector? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptics = rememberChargeHaptics()
    val change: (Boolean) -> Unit = { on ->
        haptics.toggle(on)
        onCheckedChange(on)
    }
    ChargeListRow(
        title = title,
        summary = summary,
        modified = modified,
        onReset = onReset,
        leadingIcon = leadingIcon,
        showChevron = false,
        onClick = if (enabled) ({ change(!checked) }) else null,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = if (enabled) change else null,
                enabled = enabled,
                thumbContent = if (checked) {
                    {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    }
                } else {
                    null
                },
            )
        },
    )
}

@Composable
fun ChargeDivider(insetStart: Dp = 16.dp, insetEnd: Dp = 16.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = insetStart, end = insetEnd),
        color = ChargeTheme.colors.stroke,
    )
}
