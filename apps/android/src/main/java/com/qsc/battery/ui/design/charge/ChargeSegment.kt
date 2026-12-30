@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle

internal class ChargeSegmentState {
    var nextIndex: Int = 0
    val publishedCount = mutableIntStateOf(0)
}

internal val LocalChargeSegment = compositionLocalOf<ChargeSegmentState?> { null }

/** Material 分段列表容器：子项按出现顺序领取 [ListItemDefaults.segmentedShapes]。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeSegmentGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = remember { ChargeSegmentState() }
    state.nextIndex = 0
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        CompositionLocalProvider(LocalChargeSegment provides state) {
            content()
        }
    }
    val counted = state.nextIndex
    if (state.publishedCount.intValue != counted) {
        state.publishedCount.intValue = counted
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberChargeSegmentShapes(): ListItemShapes {
    val state = LocalChargeSegment.current
    val index = if (state != null) {
        val current = state.nextIndex
        state.nextIndex = current + 1
        current
    } else {
        0
    }
    val published = state?.publishedCount?.intValue ?: 0
    val count = when {
        state == null -> 1
        published > 0 -> published
        else -> index + 1
    }.coerceAtLeast(index + 1)
    return ListItemDefaults.segmentedShapes(index = index, count = count)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun chargeSegmentedColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.surfaceBright,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceBright,
    supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
    selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    selectedLeadingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    selectedTrailingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    selectedSupportingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
)

/** 自定义分段块：沿用分段列表外形与底色。 */
@Composable
fun ChargeSegmentContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalUiStyle.current == UiStyle.Material) {
        val shapes = rememberChargeSegmentShapes()
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shapes.shape,
            color = MaterialTheme.colorScheme.surfaceBright,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    } else {
        Column(modifier = modifier.fillMaxWidth(), content = content)
    }
}
