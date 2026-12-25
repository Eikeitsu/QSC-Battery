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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle

/**
 * 为放置在 [ChargeSection] 内的自定义块提供分段列表单元底色与 4dp 内圆角；
 * 在 HyperOS 模式下外层已由 Card 包裹，内部直接透明铺满即可。
 */
@Composable
fun Modifier.chargeSectionItem(): Modifier = if (LocalUiStyle.current == UiStyle.Material) {
    this
        .fillMaxWidth()
        .clip(RoundedCornerShape(4.dp))
        .background(ChargeTheme.colors.surface)
} else {
    this.fillMaxWidth()
}

/**
 * 分组容器：
 * - Material 3：分段列表（外轮廓 20dp 圆角裁剪 + 每项独立 surface 容器 4dp 圆角 + 2dp 间隙，无分割线）。
 * - HyperOS：SmallTitle + 圆角 Card。
 */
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

    val isMiuix = LocalUiStyle.current == UiStyle.Miuix
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!title.isNullOrBlank() || onResetSection != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (isMiuix) 12.dp else 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isMiuix) {
                    SmallTitle(
                        text = title.orEmpty(),
                        insideMargin = PaddingValues(vertical = 2.dp),
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Text(
                        text = title.orEmpty(),
                        style = ChargeTheme.typography.label,
                        color = ChargeTheme.colors.accent,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    ChargeStatusChip(text = badgeText, tone = ChargeChipTone.Neutral)
                }
                if (onResetSection != null) {
                    ChargeTextAction(text = t("android.common.reset"), onClick = onResetSection)
                }
            }
        }
        if (isMiuix) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                insideMargin = PaddingValues(0.dp),
                content = content,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ChargeTheme.dimens.radiusLg)),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun ChargeCollapsibleSection(
    title: String,
    modifier: Modifier,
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
    val isMiuix = LocalUiStyle.current == UiStyle.Miuix

    if (isMiuix) {
        Card(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(0.dp),
        ) {
            CollapsibleHeaderRow(
                title = title,
                expanded = expanded,
                chevronDeg = chevronDeg,
                badgeText = badgeText,
                onResetSection = onResetSection,
                onToggle = {
                    haptics.tick()
                    expandedState = !expandedState
                },
            )
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(ChargeMotion.expressiveSpatial()) + fadeIn(ChargeMotion.effects()),
                exit = shrinkVertically(tween(ChargeMotion.DURATION_SHORT + 50)) + fadeOut(tween(ChargeMotion.DURATION_SHORT)),
            ) {
                Column(modifier = Modifier.fillMaxWidth(), content = content)
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusLg)),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(ChargeTheme.colors.surface),
        ) {
            CollapsibleHeaderRow(
                title = title,
                expanded = expanded,
                chevronDeg = chevronDeg,
                badgeText = badgeText,
                onResetSection = onResetSection,
                onToggle = {
                    haptics.tick()
                    expandedState = !expandedState
                },
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(ChargeMotion.expressiveSpatial()) + fadeIn(ChargeMotion.effects()),
            exit = shrinkVertically(tween(ChargeMotion.DURATION_SHORT + 50)) + fadeOut(tween(ChargeMotion.DURATION_SHORT)),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun CollapsibleHeaderRow(
    title: String,
    expanded: Boolean,
    chevronDeg: Float,
    badgeText: String?,
    onResetSection: (() -> Unit)?,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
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
            ChargeStatusChip(text = badgeText, tone = ChargeChipTone.Neutral)
        }
        if (expanded && onResetSection != null) {
            ChargeTextAction(text = t("android.common.reset"), onClick = onResetSection)
        }
        Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = ChargeTheme.colors.muted,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer { rotationZ = chevronDeg },
        )
    }
}

@Composable
internal fun ChargeModifiedTitle(
    title: String,
    modified: Boolean,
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
        )
    }
}

/** 语义圆底图标：用于动态事件等需要按类别着色的场景；默认使用柔和容器色。 */
@Composable
fun ChargeIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    val container = if (tint == Color.Unspecified) ChargeTheme.colors.surfaceHigh else tint.copy(alpha = 0.14f)
    val iconColor = if (tint == Color.Unspecified) ChargeTheme.colors.ink else tint
    Box(
        modifier = modifier
            .size(38.dp)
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
internal fun ChargeResetIconButton(onReset: () -> Unit) {
    IconButton(
        onClick = onReset,
        modifier = Modifier.size(32.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Replay,
            contentDescription = t("android.common.reset"),
            tint = ChargeTheme.colors.muted,
            modifier = Modifier.size(17.dp),
        )
    }
}
