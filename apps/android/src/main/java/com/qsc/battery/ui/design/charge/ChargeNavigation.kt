package com.qsc.battery.ui.design.charge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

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

/** Material 3 悬浮胶囊底栏的单个导航项。 */
@Composable
internal fun ChargeFloatingPillItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = ChargeTheme.colors
    val pillBg by animateColorAsState(
        targetValue = if (selected) colors.secondaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "floatPillBg",
    )
    val contentTint by animateColorAsState(
        targetValue = if (selected) colors.onSecondaryContainer else colors.muted,
        animationSpec = tween(200),
        label = "floatPillFg",
    )
    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 64.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(pillBg)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
            )
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentTint,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = label,
            style = ChargeTheme.typography.caption.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = contentTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
