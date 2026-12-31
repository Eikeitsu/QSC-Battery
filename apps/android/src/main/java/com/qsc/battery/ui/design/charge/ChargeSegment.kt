@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape

/**
 * Material 分组列表：整组裁成一块圆角面板，行本身不再各自计算首尾圆角。
 * 展开、收起或插入行时，外轮廓始终完整，不会出现圆角对调或中间行多出圆角。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeSegmentGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusXl))
            .background(ChargeTheme.colors.surface),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberChargeSegmentShapes(): ListItemShapes = ListItemDefaults.shapes(
    shape = RectangleShape,
    selectedShape = RectangleShape,
    pressedShape = RectangleShape,
    focusedShape = RectangleShape,
    hoveredShape = RectangleShape,
    draggedShape = RectangleShape,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun chargeSegmentedColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = ChargeTheme.colors.surface,
    supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** 自定义分组块：Material 由外层分组裁切，HyperOS 直接铺满卡片。 */
@Composable
fun ChargeSegmentContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), content = content)
}
