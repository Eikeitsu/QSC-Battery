package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow

/** 底部常规导航项：MD3 NavigationBarItem。 */
@Composable
fun RowScope.ChargeNavItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    selectedIcon: ImageVector = icon,
    onClick: () -> Unit,
) {
    val haptics = rememberChargeHaptics()
    val colors = ChargeTheme.colors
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
            Text(text = label, style = ChargeTheme.typography.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = colors.onSecondaryContainer,
            selectedTextColor = colors.ink,
            indicatorColor = colors.secondaryContainer,
            unselectedIconColor = colors.muted,
            unselectedTextColor = colors.muted,
        ),
    )
}
