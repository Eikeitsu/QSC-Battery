package com.qsc.battery.ui.design.charge

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t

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
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = ChargeTheme.typography.label,
                    color = ChargeTheme.colors.accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (!badgeText.isNullOrBlank()) {
                    ChargeStatusChip(text = badgeText, tone = ChargeChipTone.Update)
                }
                if (onResetSection != null) {
                    Text(
                        text = t("android.common.reset"),
                        style = ChargeTheme.typography.caption,
                        color = ChargeTheme.colors.accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onResetSection)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        ChargeSectionSurface(content = content)
    }
}

/** 可折叠分组：收起时仍是完整的白底卡片头，避免裸文字悬浮在背景上。 */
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
        animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasized),
        label = "secChevron",
    )
    val haptics = rememberChargeHaptics()
    val shape = RoundedCornerShape(ChargeTheme.dimens.radiusLg)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ChargeTheme.colors.surface)
            .border(1.dp, ChargeTheme.colors.stroke, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    haptics.tick()
                    expandedState = !expandedState
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = ChargeTheme.typography.body,
                color = ChargeTheme.colors.ink,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (!badgeText.isNullOrBlank()) {
                ChargeStatusChip(text = badgeText, tone = ChargeChipTone.Update)
            }
            if (expanded && onResetSection != null) {
                Text(
                    text = t("android.common.reset"),
                    style = ChargeTheme.typography.caption,
                    color = ChargeTheme.colors.accent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(ChargeTheme.colors.accent.copy(alpha = 0.10f))
                        .clickable(onClick = onResetSection)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(ChargeTheme.colors.surfaceStrong.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = ChargeTheme.colors.muted,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = chevronDeg },
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasizedDecelerate),
            ) + fadeIn(animationSpec = tween(ChargeMotion.DURATION_MEDIUM)),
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

@Composable
private fun ChargeSectionSurface(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(ChargeTheme.dimens.radiusLg)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ChargeTheme.colors.surface)
            .border(1.dp, ChargeTheme.colors.stroke, shape)
            .padding(vertical = 4.dp),
        content = content,
    )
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
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (modified && onReset != null) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(ChargeTheme.colors.accent.copy(alpha = 0.12f))
                    .clickable(onClick = onReset),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Replay,
                    contentDescription = t("android.common.reset"),
                    tint = ChargeTheme.colors.accent,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

/** 行首图标块：36dp 圆角方块 + 着色图标，让长列表一眼分出条目类型。 */
@Composable
fun ChargeIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = ChargeTheme.colors.accent,
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusSm))
            .background(tint.copy(alpha = 0.11f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            ChargeIconTile(icon = leadingIcon)
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            ChargeModifiedTitle(title = title, modified = modified, onReset = onReset)
            if (!summary.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = summary,
                    style = if (monoSummary) ChargeTheme.typography.mono else ChargeTheme.typography.caption,
                    color = ChargeTheme.colors.muted,
                )
            }
        }
        if (hasEnd) {
            Spacer(modifier = Modifier.width(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!value.isNullOrBlank()) {
                    Text(
                        text = value,
                        style = ChargeTheme.typography.label,
                        color = ChargeTheme.colors.accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                trailing?.invoke(this)
                if (showChevron) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = ChargeTheme.colors.muted.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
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
                colors = SwitchDefaults.colors(
                    checkedTrackColor = ChargeTheme.colors.accent,
                    checkedThumbColor = ChargeTheme.colors.onAccent,
                    checkedBorderColor = Color.Transparent,
                    checkedIconColor = ChargeTheme.colors.accent,
                    uncheckedTrackColor = ChargeTheme.colors.surfaceStrong,
                    uncheckedThumbColor = ChargeTheme.colors.muted,
                    uncheckedBorderColor = ChargeTheme.colors.muted.copy(alpha = 0.38f),
                    disabledCheckedTrackColor = ChargeTheme.colors.accent.copy(alpha = 0.35f),
                    disabledCheckedThumbColor = ChargeTheme.colors.onAccent.copy(alpha = 0.8f),
                    disabledCheckedBorderColor = Color.Transparent,
                    disabledCheckedIconColor = ChargeTheme.colors.accent.copy(alpha = 0.45f),
                    disabledUncheckedTrackColor = ChargeTheme.colors.surfaceStrong.copy(alpha = 0.55f),
                    disabledUncheckedThumbColor = ChargeTheme.colors.muted.copy(alpha = 0.38f),
                    disabledUncheckedBorderColor = ChargeTheme.colors.stroke,
                ),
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
