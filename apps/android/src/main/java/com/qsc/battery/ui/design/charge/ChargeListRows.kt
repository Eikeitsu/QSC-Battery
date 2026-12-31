@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 标准列表行：
 * - 状态行用 [summary] 或右侧标签说明当前状态；设置行右侧只放当前值；入口行才传 [showChevron]。
 * - [showChevron] 默认为 false，仅真正跳转到新页面或打开选择器的入口传 true，杜绝假右箭头。
 * - Material 3 行首图标为 24dp，同一分组内要么都带图标，要么都不带。
 */
@Composable
fun ChargeListRow(
    title: String,
    summary: String? = null,
    value: String? = null,
    modified: Boolean = false,
    onReset: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    leadingIcon: ImageVector? = null,
    iconTint: Color = Color.Unspecified,
    monoSummary: Boolean = false,
    showChevron: Boolean = false,
    trailing: @Composable (RowScope.() -> Unit)? = null,
    dimmed: Boolean = false,
) {
    val showReset = modified && onReset != null
    val isMiuix = LocalUiStyle.current == UiStyle.Miuix
    val baseIconTint = when {
        iconTint != Color.Unspecified -> iconTint
        isMiuix -> ChargeTheme.colors.muted
        else -> Color.Unspecified
    }
    val resolvedIconTint = when {
        dimmed && !isMiuix && baseIconTint != Color.Unspecified -> baseIconTint.copy(alpha = 0.4f)
        dimmed && !isMiuix -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        else -> baseIconTint
    }

    if (LocalUiStyle.current == UiStyle.Miuix) {
        val displayTitle = if (modified) "$title •" else title
        val startSlot: (@Composable () -> Unit)? = leadingIcon?.let { icon ->
            {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = resolvedIconTint,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(22.dp),
                )
            }
        }
        val hasTrailing = !value.isNullOrBlank() || trailing != null || showReset
        if (showChevron) {
            ArrowPreference(
                title = displayTitle,
                summary = summary,
                startAction = startSlot,
                onClick = onClick,
                enabled = onClick != null,
                endActions = {
                    if (showReset) {
                        ChargeResetIconButton(onReset)
                    }
                    if (!value.isNullOrBlank()) {
                        Text(
                            text = value,
                            style = ChargeTheme.typography.label,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    trailing?.invoke(this)
                },
            )
        } else {
            BasicComponent(
                title = displayTitle,
                summary = summary,
                startAction = startSlot,
                onClick = onClick,
                enabled = true,
                endActions = if (hasTrailing) {
                    {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (showReset) {
                                ChargeResetIconButton(onReset)
                            }
                            if (!value.isNullOrBlank()) {
                                Text(
                                    text = value,
                                    style = ChargeTheme.typography.label,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            trailing?.invoke(this)
                        }
                    }
                } else {
                    null
                },
            )
        }
        return
    }

    val hasEnd = !value.isNullOrBlank() || trailing != null || showChevron || showReset
    val shapes = rememberChargeSegmentShapes()
    val colors = chargeSegmentedColors()
    val supporting: (@Composable () -> Unit)? = if (!summary.isNullOrBlank()) {
        {
            Text(
                text = summary,
                style = if (monoSummary) ChargeTheme.typography.mono else MaterialTheme.typography.bodyMedium,
            )
        }
    } else {
        null
    }
    val leading: (@Composable () -> Unit)? = leadingIcon?.let { icon ->
        {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (resolvedIconTint == Color.Unspecified) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    resolvedIconTint
                },
                modifier = Modifier.size(24.dp),
            )
        }
    }
    val trailingContent: (@Composable () -> Unit)? = if (hasEnd) {
        {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showReset) {
                    ChargeResetIconButton(onReset)
                }
                if (!value.isNullOrBlank()) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 200.dp),
                    )
                }
                trailing?.invoke(this)
                if (showChevron) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                    )
                }
            }
        }
    } else {
        null
    }
    val headline: @Composable () -> Unit = {
        ChargeModifiedTitle(title = title, modified = modified)
    }
    if (onClick != null) {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            enabled = !dimmed,
            colors = colors,
            supportingContent = supporting,
            leadingContent = leading,
            trailingContent = trailingContent,
            content = headline,
        )
    } else {
        SegmentedListItem(
            shapes = shapes,
            enabled = !dimmed,
            colors = colors,
            supportingContent = supporting,
            leadingContent = leading,
            trailingContent = trailingContent,
            content = headline,
        )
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
    /** 处理中暂时不响应点按，外观保持不变，避免整组开关闪烁。 */
    locked: Boolean = false,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptics = rememberChargeHaptics()
    val change: (Boolean) -> Unit = { on ->
        if (!locked) {
            haptics.toggle(on)
            onCheckedChange(on)
        }
    }
    if (LocalUiStyle.current == UiStyle.Miuix) {
        val showReset = modified && onReset != null
        SwitchPreference(
            checked = checked,
            onCheckedChange = change,
            title = if (modified) "$title •" else title,
            summary = summary,
            enabled = enabled,
            startAction = leadingIcon?.let { icon ->
                {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = ChargeTheme.colors.muted,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(22.dp),
                    )
                }
            },
            endActions = {
                if (showReset) {
                    ChargeResetIconButton(onReset)
                }
            },
        )
        return
    }
    val showReset = modified && onReset != null
    SegmentedListItem(
        onClick = { if (enabled) change(!checked) },
        shapes = rememberChargeSegmentShapes(),
        enabled = enabled,
        colors = chargeSegmentedColors(),
        supportingContent = summary?.takeIf { it.isNotBlank() }?.let { text ->
            @Composable { Text(text = text) }
        },
        leadingContent = leadingIcon?.let { icon ->
            @Composable {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showReset) {
                    ChargeResetIconButton(onReset)
                }
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    enabled = enabled,
                    colors = chargeSwitchColors(),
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
            }
        },
        content = { ChargeModifiedTitle(title = title, modified = modified) },
    )
}

/** 标准单选行（用于语言选择等单选列表）。 */
@Composable
fun ChargeRadioRow(
    title: String,
    selected: Boolean,
    summary: String? = null,
    onClick: () -> Unit,
) {
    val haptics = rememberChargeHaptics()
    val click = {
        if (!selected) haptics.tick()
        onClick()
    }
    if (LocalUiStyle.current == UiStyle.Miuix) {
        RadioButtonPreference(
            title = title,
            summary = summary,
            selected = selected,
            onClick = click,
        )
        return
    }
    SegmentedListItem(
        selected = selected,
        onClick = click,
        shapes = rememberChargeSegmentShapes(),
        colors = chargeSegmentedColors(),
        supportingContent = summary?.takeIf { it.isNotBlank() }?.let { text ->
            @Composable { Text(text = text) }
        },
        leadingContent = {
            RadioButton(selected = selected, onClick = null)
        },
        content = { Text(text = title) },
    )
}

/** 单选设置行：HyperOS 用下拉菜单，Material 3 用底部抽屉。 */
@Composable
fun <T> ChargePickerRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    leadingIcon: ImageVector? = null,
    onSelect: (T) -> Unit,
) {
    val haptics = rememberChargeHaptics()
    val useDropdown = LocalUiStyle.current == UiStyle.Miuix && options.size <= 6
    if (useDropdown) {
        val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
        OverlayDropdownPreference(
            items = options.map { it.second },
            selectedIndex = selectedIndex,
            title = title,
            startAction = leadingIcon?.let { icon ->
                {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = ChargeTheme.colors.muted,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(22.dp),
                    )
                }
            },
            maxHeight = 420.dp,
            renderInRootScaffold = false,
            onSelectedIndexChange = { index ->
                val next = options.getOrNull(index)?.first ?: return@OverlayDropdownPreference
                if (next != selected) {
                    haptics.tick()
                    onSelect(next)
                }
            },
        )
        return
    }
    var open by remember { mutableStateOf(false) }
    ChargeListRow(
        title = title,
        value = options.firstOrNull { it.first == selected }?.second,
        leadingIcon = leadingIcon,
        showChevron = true,
        onClick = { open = true },
    )
    ChargeBottomSheet(show = open, onDismissRequest = { open = false }, title = title) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .chargeVerticalScroll(rememberScrollState())
                .selectableGroup(),
        ) {
            ChargeSection {
                options.forEach { (value, label) ->
                    ChargeRadioRow(
                        title = label,
                        selected = value == selected,
                        onClick = {
                            open = false
                            if (value != selected) onSelect(value)
                        },
                    )
                }
            }
        }
    }
}

/** Material 开关使用主题主色，避免落到系统默认灰紫。 */
@Composable
fun chargeSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = ChargeTheme.colors.onAccent,
    checkedTrackColor = ChargeTheme.colors.accent,
    checkedBorderColor = ChargeTheme.colors.accent,
    checkedIconColor = ChargeTheme.colors.accent,
    uncheckedThumbColor = ChargeTheme.colors.outline,
    uncheckedTrackColor = ChargeTheme.colors.surfaceStrong,
    uncheckedBorderColor = ChargeTheme.colors.outline,
)

/** 分组列表内的细分隔线，用来区分同一张圆角面板里的相邻行。 */
@Composable
fun ChargeDivider(insetStart: Dp = 16.dp, insetEnd: Dp = 16.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = insetStart, end = insetEnd),
        thickness = 0.5.dp,
        color = if (LocalUiStyle.current == UiStyle.Material) {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        } else {
            ChargeTheme.colors.stroke.copy(alpha = 0.7f)
        },
    )
}
