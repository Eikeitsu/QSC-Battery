package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t

/** 底部导航项：MD3 NavigationBarItem（选中态药丸指示器 + 填充图标）。 */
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
            Text(text = label, style = ChargeTheme.typography.label)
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

@Composable
fun ChargeTitleBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = t("android.common.back"),
                tint = ChargeTheme.colors.ink,
            )
        }
        Text(text = title, style = ChargeTheme.typography.title, color = ChargeTheme.colors.ink)
    }
}
