@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Card as MiuixSectionCard

/**
 * Material 分组列表：用官方 Card 承载 ListItem。
 * 外轮廓由卡片统一提供，展开收起时不会再按行去算圆角。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeSegmentGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalUiStyle.current == UiStyle.Miuix) {
        MiuixSectionCard(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = ChargeTheme.dimens.radiusLg,
            insideMargin = PaddingValues(0.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
        return
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = ChargeTheme.colors.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun chargeListColors(): ListItemColors = ListItemDefaults.colors(
    containerColor = Color.Transparent,
    supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** 自定义分组块：Material 由外层卡片承载，HyperOS 直接铺满卡片。 */
@Composable
fun ChargeSegmentContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), content = content)
}
