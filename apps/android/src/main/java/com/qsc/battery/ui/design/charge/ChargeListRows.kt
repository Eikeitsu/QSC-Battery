package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 标准列表行：
 * - [showChevron] 默认为 false，仅真正跳转到新页面或打开选择器的入口传 true，杜绝假右箭头。
 * - 行首图标采用干净的 22dp 图标，不再套高饱和圆底。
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
) {
    val showReset = modified && onReset != null
    val resolvedIconTint = if (iconTint == Color.Unspecified) ChargeTheme.colors.muted else iconTint

    if (LocalUiStyle.current == UiStyle.Miuix) {
        val displayTitle = if (modified) "• $title" else title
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
    ListItem(
        modifier = Modifier
            .chargeSectionItem()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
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
        leadingContent = leadingIcon?.let { icon ->
            {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = resolvedIconTint,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
        trailingContent = if (hasEnd) {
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
                            color = ChargeTheme.colors.muted,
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
            leadingIconColor = resolvedIconTint,
            trailingIconColor = ChargeTheme.colors.muted,
        ),
    ) {
        ChargeModifiedTitle(title = title, modified = modified)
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
    if (LocalUiStyle.current == UiStyle.Miuix) {
        val showReset = modified && onReset != null
        SwitchPreference(
            checked = checked,
            onCheckedChange = change,
            title = if (modified) "• $title" else title,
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
        },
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
    ListItem(
        supportingContent = summary?.takeIf { it.isNotBlank() }?.let {
            { Text(text = it, style = ChargeTheme.typography.caption, color = ChargeTheme.colors.muted) }
        },
        leadingContent = {
            RadioButton(selected = selected, onClick = null)
        },
        modifier = Modifier
            .chargeSectionItem()
            .selectable(
                selected = selected,
                onClick = click,
                role = Role.RadioButton,
            ),
        colors = ListItemDefaults.colors(
            containerColor = if (selected) ChargeTheme.colors.secondaryContainer.copy(alpha = 0.45f) else Color.Transparent,
        ),
    ) {
        Text(text = title, style = ChargeTheme.typography.body, color = ChargeTheme.colors.ink)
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

/** 分段列表与 HyperOS 卡片均不需要组内横线分割，保留空实现以兼容调用点且不产生任何布局节点。 */
@Suppress("UnusedParameter")
@Composable
fun ChargeDivider(insetStart: Dp = 16.dp, insetEnd: Dp = 16.dp) = Unit
