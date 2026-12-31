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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle

/**
 * 分段列表登记表：每次组内容重组都按当前组合顺序重新编号。
 * 展开、收起或中途插入行之后，顶底圆角会按新的首尾位置重算。
 */
internal class ChargeSegmentState {
    var nextIndex = 0
        private set
    val publishedCount = mutableIntStateOf(0)
    val revision = mutableIntStateOf(0)

    fun beginComposition() {
        nextIndex = 0
    }

    fun register(): Int {
        val index = nextIndex
        nextIndex += 1
        return index
    }

    fun publishCount() {
        val current = nextIndex
        if (publishedCount.intValue != current) {
            publishedCount.intValue = current
            revision.intValue++
        }
    }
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
    // 数量变化后整组重算圆角；子项通过 revision 订阅，避免跳过重组后沿用旧外形。
    state.revision.intValue
    state.beginComposition()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        CompositionLocalProvider(LocalChargeSegment provides state) {
            content()
        }
    }
    SideEffect { state.publishCount() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberChargeSegmentShapes(): ListItemShapes {
    val state = LocalChargeSegment.current
    if (state == null) {
        return ListItemDefaults.segmentedShapes(index = 0, count = 1)
    }
    state.revision.intValue
    val index = state.register()
    val published = state.publishedCount.intValue
    val count = maxOf(published, index + 1)
    return ListItemDefaults.segmentedShapes(index = index, count = count)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun chargeSegmentedColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = ChargeTheme.colors.surface,
    disabledContainerColor = ChargeTheme.colors.surface,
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
            color = ChargeTheme.colors.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    } else {
        Column(modifier = modifier.fillMaxWidth(), content = content)
    }
}
