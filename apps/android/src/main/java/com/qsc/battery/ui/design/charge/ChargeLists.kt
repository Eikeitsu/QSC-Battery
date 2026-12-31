@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qsc.battery.ui.design.charge

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Card as MiuixSectionCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults

/**
 * 为放置在 [ChargeSection] 内的自定义块提供独立圆角底色；
 * 在 HyperOS 模式下外层已由 Card 包裹，内部直接透明铺满即可。
 */
@Composable
fun Modifier.chargeSectionItem(): Modifier = if (LocalUiStyle.current == UiStyle.Material) {
    val shapes = rememberChargeSegmentShapes()
    this
        .fillMaxWidth()
        .clip(shapes.shape)
        .background(chargeSegmentedColors().containerColor)
} else {
    this.fillMaxWidth()
}

/** 独立卡片底色：与页面底色拉开层次。 */
@Composable
fun cardContainerColor(): Color = ChargeTheme.colors.surface

/** 首页、状态卡等独立卡片：Material 用 large / extraLarge 外形，HyperOS 用圆角 Card。 */
@Composable
fun ChargeCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = ChargeTheme.colors.surface,
    contentColor: Color? = null,
    hero: Boolean = false,
    content: @Composable () -> Unit,
) {
    val material = LocalUiStyle.current == UiStyle.Material
    val resolvedContent = contentColor ?: if (material) {
        MaterialTheme.colorScheme.onSurface
    } else {
        ChargeTheme.colors.ink
    }
    if (material) {
        val shape = if (hero) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.large
        if (onClick != null) {
            Card(
                onClick = onClick,
                modifier = modifier.fillMaxWidth(),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = containerColor, contentColor = resolvedContent),
            ) {
                content()
            }
        } else {
            Card(
                modifier = modifier.fillMaxWidth(),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = containerColor, contentColor = resolvedContent),
            ) {
                content()
            }
        }
        return
    }
    if (onClick != null) {
        MiuixSectionCard(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = if (hero) ChargeTheme.dimens.radiusXl else ChargeTheme.dimens.radiusLg,
            insideMargin = PaddingValues(0.dp),
            colors = MiuixCardDefaults.defaultColors(color = containerColor, contentColor = resolvedContent),
            onClick = onClick,
        ) {
            content()
        }
    } else {
        MiuixSectionCard(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = if (hero) ChargeTheme.dimens.radiusXl else ChargeTheme.dimens.radiusLg,
            insideMargin = PaddingValues(0.dp),
            colors = MiuixCardDefaults.defaultColors(color = containerColor, contentColor = resolvedContent),
        ) {
            content()
        }
    }
}

/** 分区标题右侧的紧凑文字操作，不撑高标题行。 */
@Composable
fun ChargeHeaderAction(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    if (LocalUiStyle.current == UiStyle.Material) {
        TextButton(onClick = onClick, enabled = enabled) {
            Text(text = text, maxLines = 1)
        }
        return
    }
    Box(
        modifier = Modifier
            .heightIn(min = 28.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = ChargeTheme.typography.label,
            color = if (enabled) ChargeTheme.colors.accent else ChargeTheme.colors.muted.copy(alpha = 0.6f),
            maxLines = 1,
        )
    }
}

/** 分区标题行；内容直接铺在页面上的分区也复用它，保证左侧缩进一致。 */
@Composable
fun ChargeSectionHeader(
    title: String,
    note: String? = null,
    badgeText: String? = null,
    actionText: String? = null,
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null,
) {
    val isMiuix = LocalUiStyle.current == UiStyle.Miuix
    val hasAction = !actionText.isNullOrBlank() && onAction != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (isMiuix) 0.dp else 28.dp)
            .padding(
                start = if (isMiuix) 0.dp else 16.dp,
                end = if (hasAction) {
                    2.dp
                } else if (isMiuix) {
                    0.dp
                } else {
                    16.dp
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isMiuix) {
            SmallTitle(
                text = title,
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            )
        } else {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
        }
        if (!note.isNullOrBlank()) {
            Text(
                text = note,
                style = if (isMiuix) ChargeTheme.typography.caption else MaterialTheme.typography.bodyMedium,
                color = if (isMiuix) ChargeTheme.colors.muted else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (!badgeText.isNullOrBlank()) {
            ChargeStatusChip(text = badgeText, tone = ChargeChipTone.Neutral)
        }
        if (!actionText.isNullOrBlank() && onAction != null) {
            ChargeHeaderAction(text = actionText, enabled = actionEnabled, onClick = onAction)
        }
    }
}

/**
 * 分组容器：
 * - Material 3：SegmentedListItem 分段列表。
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
    actionText: String? = null,
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null,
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
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (isMiuix) 12.dp else 8.dp),
    ) {
        if (!title.isNullOrBlank() || onResetSection != null) {
            ChargeSectionHeader(
                title = title.orEmpty(),
                badgeText = badgeText,
                actionText = if (onResetSection != null) t("android.common.reset") else actionText,
                actionEnabled = actionEnabled,
                onAction = onResetSection ?: onAction,
            )
        }
        if (isMiuix) {
            MiuixSectionCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                insideMargin = PaddingValues(0.dp),
                content = content,
            )
        } else {
            ChargeSegmentGroup(content = content)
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
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) {
                        haptics.tick()
                        expandedState = !expandedState
                    }
                    .semantics { heading() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallTitle(
                    text = title,
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f),
                )
                if (!badgeText.isNullOrBlank() && !(expanded && onResetSection != null)) {
                    ChargeStatusChip(text = badgeText, tone = ChargeChipTone.Neutral)
                }
                if (expanded && onResetSection != null) {
                    ChargeHeaderAction(text = t("android.common.reset"), onClick = onResetSection)
                }
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = ChargeTheme.colors.muted,
                    modifier = Modifier
                        .padding(end = 14.dp)
                        .size(22.dp)
                        .graphicsLayer { rotationZ = chevronDeg },
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(ChargeMotion.expressiveSpatial()) + fadeIn(ChargeMotion.effects()),
                exit = shrinkVertically(tween(ChargeMotion.DURATION_SHORT + 50)) + fadeOut(tween(ChargeMotion.DURATION_SHORT)),
            ) {
                MiuixSectionCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    insideMargin = PaddingValues(0.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), content = content)
                }
            }
        }
        return
    }

    ChargeSegmentGroup(modifier = modifier.animateContentSize()) {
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
        if (expanded) {
            content()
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
    val trailing: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!badgeText.isNullOrBlank() && !(expanded && onResetSection != null)) {
                ChargeStatusChip(text = badgeText, tone = ChargeChipTone.Neutral)
            }
            if (expanded && onResetSection != null) {
                ChargeHeaderAction(text = t("android.common.reset"), onClick = onResetSection)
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
    if (LocalUiStyle.current == UiStyle.Material) {
        SegmentedListItem(
            onClick = onToggle,
            shapes = rememberChargeSegmentShapes(),
            colors = chargeSegmentedColors(),
            trailingContent = trailing,
            content = { Text(text = title) },
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = ChargeTheme.typography.headline,
            color = ChargeTheme.colors.ink,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

@Composable
internal fun ChargeModifiedTitle(
    title: String,
    modified: Boolean,
    modifier: Modifier = Modifier,
    color: Color = ChargeTheme.colors.ink,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = if (LocalUiStyle.current == UiStyle.Material) {
                MaterialTheme.typography.bodyLarge
            } else {
                ChargeTheme.typography.body
            },
            color = if (LocalUiStyle.current == UiStyle.Material && color == ChargeTheme.colors.ink) {
                MaterialTheme.colorScheme.onSurface
            } else {
                color
            },
            modifier = Modifier.weight(1f, fill = false),
        )
        // 圆点放在标题之后，修改前后标题左边距保持对齐
        if (modified) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (LocalUiStyle.current == UiStyle.Material) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            ChargeTheme.colors.accent
                        },
                    ),
            )
        }
    }
}

/** 列表行首图标：Material 3 用 24dp，HyperOS 与需要底托的场景用圆形底。 */
@Composable
fun ChargeListLeading(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    if (LocalUiStyle.current == UiStyle.Material) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (tint == Color.Unspecified) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                tint
            },
            modifier = modifier.size(24.dp),
        )
        return
    }
    ChargeIconTile(icon = icon, modifier = modifier, tint = tint)
}

/** 语义圆底图标：用于动态事件等需要按类别着色的场景；默认使用柔和容器色。 */
@Composable
fun ChargeIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    if (LocalUiStyle.current == UiStyle.Material) {
        val scheme = MaterialTheme.colorScheme
        val iconColor = if (tint == Color.Unspecified) scheme.onSurfaceVariant else tint
        val container = if (tint == Color.Unspecified) {
            scheme.surfaceContainerHighest
        } else {
            tint.copy(alpha = 0.16f)
        }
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
                modifier = Modifier.size(22.dp),
            )
        }
        return
    }
    val container = if (tint == Color.Unspecified) ChargeTheme.colors.surfaceHigh else tint.copy(alpha = 0.14f)
    val iconColor = if (tint == Color.Unspecified) ChargeTheme.colors.ink else tint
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
internal fun ChargeResetIconButton(onReset: () -> Unit) {
    IconButton(onClick = onReset) {
        Icon(
            imageVector = Icons.Outlined.Replay,
            contentDescription = t("android.common.reset"),
            tint = if (LocalUiStyle.current == UiStyle.Material) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                ChargeTheme.colors.muted
            },
        )
    }
}
