@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qsc.battery.ui.design.charge

import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow

/** 底部导航项：MD3 ShortNavigationBarItem。 */
@Composable
fun ChargeNavItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    selectedIcon: ImageVector = icon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberChargeHaptics()
    ShortNavigationBarItem(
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
        modifier = modifier,
    )
}
