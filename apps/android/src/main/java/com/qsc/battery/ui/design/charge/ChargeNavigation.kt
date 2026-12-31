package com.qsc.battery.ui.design.charge

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle

/** 底部导航项：MD3 NavigationBarItem。 */
@Composable
fun RowScope.ChargeNavItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    selectedIcon: ImageVector = icon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberChargeHaptics()
    NavigationBarItem(
        selected = selected,
        onClick = {
            if (!selected) haptics.tick()
            onClick()
        },
        icon = {
            Icon(imageVector = if (selected) selectedIcon else icon, contentDescription = null)
        },
        label = {
            Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        alwaysShowLabel = true,
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.onSurface,
            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = modifier,
    )
}

/**
 * 悬浮底栏单项：选中项展开为图标加标签的胶囊，其余项只保留图标。
 * 这是现代系统底栏的常规做法，避免把贴底导航条硬塞进圆角矩形。
 */
@Composable
fun ChargeFloatingNavItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    selectedIcon: ImageVector = icon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberChargeHaptics()
    val material = LocalUiStyle.current == UiStyle.Material
    val selectedBg = if (material) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        ChargeTheme.colors.accentContainer
    }
    val selectedFg = if (material) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        ChargeTheme.colors.onAccentContainer
    }
    val idleFg = if (material) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        ChargeTheme.colors.muted
    }
    val container by animateColorAsState(
        targetValue = if (selected) selectedBg else Color.Transparent,
        animationSpec = tween(220),
        label = "floatNavContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) selectedFg else idleFg,
        animationSpec = tween(220),
        label = "floatNavContent",
    )
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(role = Role.Tab) {
                if (!selected) haptics.tick()
                onClick()
            }
            .semantics {
                this.selected = selected
                role = Role.Tab
                contentDescription = label
            }
            .padding(horizontal = if (selected) 16.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(24.dp),
        )
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(180)) + expandHorizontally(tween(220)),
            exit = fadeOut(tween(120)) + shrinkHorizontally(tween(180)),
        ) {
            Text(
                text = label,
                style = if (material) {
                    MaterialTheme.typography.labelLarge
                } else {
                    ChargeTheme.typography.label
                },
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}
