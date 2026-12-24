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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ExpandMore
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
    var expandedState by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    val expanded = if (!collapsible || forceExpand) true else expandedState
    val chevronDeg by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasized),
        label = "secChevron",
    )
    val haptics = rememberChargeHaptics()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!title.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (collapsible) {
                            Modifier
                                .clip(RoundedCornerShape(ChargeTheme.dimens.radiusSm))
                                .clickable {
                                    haptics.tick()
                                    expandedState = !expandedState
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        } else {
                            Modifier.padding(start = 4.dp)
                        },
                    ),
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
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                if (collapsible) {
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
        }
        if (collapsible) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = tween(ChargeMotion.DURATION_MEDIUM, easing = ChargeMotion.emphasizedDecelerate),
                ) + fadeIn(animationSpec = tween(ChargeMotion.DURATION_MEDIUM)),
                exit = shrinkVertically(
                    animationSpec = tween(ChargeMotion.DURATION_SHORT + 50, easing = ChargeMotion.emphasizedAccelerate),
                ) + fadeOut(animationSpec = tween(ChargeMotion.DURATION_SHORT)),
            ) {
                ChargeSectionSurface(content = content)
            }
        } else {
            ChargeSectionSurface(content = content)
        }
    }
}

@Composable
private fun ChargeSectionSurface(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusLg))
            .background(ChargeTheme.colors.surface)
            .border(1.dp, ChargeTheme.colors.stroke, RoundedCornerShape(ChargeTheme.dimens.radiusLg))
            .padding(vertical = 6.dp),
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
            Text(
                text = t("android.common.reset"),
                style = ChargeTheme.typography.caption,
                color = ChargeTheme.colors.accent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(ChargeTheme.colors.accent.copy(alpha = 0.12f))
                    .clickable(onClick = onReset)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

/**
 * 行首图标块：36dp 圆角方块 + 着色图标，
 * 让「我的」「排障」这类长列表一眼能分出条目类型。
 */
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
            .background(tint.copy(alpha = 0.12f)),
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
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (leadingIcon != null) 14.dp else 0.dp),
    ) {
        if (leadingIcon != null) {
            ChargeIconTile(icon = leadingIcon)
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
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = ChargeTheme.typography.label,
                color = ChargeTheme.colors.accent,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        trailing?.invoke(this)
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
        onClick = if (enabled) ({ change(!checked) }) else null,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = if (enabled) change else null,
                enabled = enabled,
                // 拇指内显示 ✓ / ✕，开关状态不靠颜色也能分辨
                thumbContent = {
                    Icon(
                        imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = ChargeTheme.colors.accent,
                    checkedThumbColor = ChargeTheme.colors.onAccent,
                    checkedIconColor = ChargeTheme.colors.accent,
                ),
            )
        },
    )
}

@Composable
fun ChargeDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = ChargeTheme.colors.stroke,
    )
}
