package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val SLOT_NAV = "nav"
private const val SLOT_ACTIONS = "actions"
private const val SLOT_TITLE = "title"
private const val SLOT_SUBTITLE = "subtitle"

private val CollapsedBarHeight = 56.dp

/**
 * MD3 大标题页：展开时大字号标题，正文上滑时先收起为常规标题栏再滚动正文。
 * [content] 内需自带可滚动容器（如 verticalScroll），滚动经 nestedScroll 驱动顶栏收起。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeLargeTopBarPage(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Column(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) {
        ChargeCollapsingHeader(
            title = title,
            subtitle = subtitle,
            onBack = onBack,
            actions = actions,
            state = scrollBehavior.state,
        )
        content()
    }
}

/**
 * 标题只绘制一份，随折叠进度连续缩放、平移到导航行内，避免两份标题交替淡入淡出造成的闪烁。
 * 折叠进度只在布局与绘制阶段读取，滚动时不触发重组。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChargeCollapsingHeader(
    title: String,
    subtitle: String?,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    state: TopAppBarState,
) {
    val colors = ChargeTheme.colors
    val typography = ChargeTheme.typography
    val pageHorizontal = ChargeTheme.dimens.pageHorizontal
    val collapsedScale = typography.title.fontSize.value / typography.largeTitle.fontSize.value
    val divider = colors.stroke
    Layout(
        content = {
            Box(modifier = Modifier.layoutId(SLOT_NAV)) {
                if (onBack != null) ChargeBackButton(onBack)
            }
            Row(
                modifier = Modifier
                    .layoutId(SLOT_ACTIONS)
                    .padding(end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
            Text(
                text = title,
                modifier = Modifier.layoutId(SLOT_TITLE),
                style = typography.largeTitle,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    modifier = Modifier.layoutId(SLOT_SUBTITLE),
                    style = typography.caption,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .clipToBounds()
            .drawBehind {
                val fraction = state.collapsedFraction
                if (fraction > 0f) {
                    val y = size.height - 0.5.dp.toPx()
                    drawLine(
                        color = divider.copy(alpha = divider.alpha * fraction),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val barH = CollapsedBarHeight.roundToPx()
        val hPad = pageHorizontal.roundToPx()
        val loose = Constraints(maxWidth = width, maxHeight = barH)
        val nav = measurables.first { it.layoutId == SLOT_NAV }.measure(loose)
        val actionBar = measurables.first { it.layoutId == SLOT_ACTIONS }.measure(loose.copy(maxWidth = width / 2))

        val navX = (hPad - 12.dp.roundToPx()).coerceAtLeast(0)
        val collapsedX = if (nav.width > 0) navX + nav.width + 4.dp.roundToPx() else hPad
        val expandedTextW = (width - hPad * 2).coerceAtLeast(0)
        val collapsedTextW = ((width - collapsedX - actionBar.width - 8.dp.roundToPx()) / collapsedScale).toInt()
        val titleW = min(expandedTextW, collapsedTextW).coerceAtLeast(0)
        val titleText = measurables.first { it.layoutId == SLOT_TITLE }.measure(Constraints(maxWidth = titleW))
        val subtitleMeasurable = measurables.firstOrNull { it.layoutId == SLOT_SUBTITLE }
        val subtitleText = subtitleMeasurable?.measure(Constraints(maxWidth = expandedTextW))

        val subtitleGap = 2.dp.roundToPx()
        val subtitleBlock = subtitleText?.let { it.height + subtitleGap } ?: 0
        val expandedH = barH + titleText.height + subtitleBlock + 12.dp.roundToPx()
        val limit = (barH - expandedH).toFloat()
        if (state.heightOffsetLimit != limit) state.heightOffsetLimit = limit
        val offset = state.heightOffset.coerceIn(limit, 0f)
        val fraction = if (limit < 0f) offset / limit else 0f
        val height = max(barH, (expandedH + offset).roundToInt())

        val scale = 1f + (collapsedScale - 1f) * fraction
        val titleExpandedY = barH.toFloat()
        val titleCollapsedY = (barH - titleText.height * collapsedScale) / 2f
        val titleX = (hPad + (collapsedX - hPad) * fraction).roundToInt()
        val titleY = (titleExpandedY + (titleCollapsedY - titleExpandedY) * fraction).roundToInt()
        val origin = TransformOrigin(if (layoutDirection == LayoutDirection.Rtl) 1f else 0f, 0f)
        val subtitleAlpha = (1f - fraction * 2.5f).coerceIn(0f, 1f)

        layout(width, height) {
            nav.placeRelative(navX, (barH - nav.height) / 2)
            actionBar.placeRelative(width - actionBar.width, (barH - actionBar.height) / 2)
            titleText.placeRelativeWithLayer(titleX, titleY) {
                scaleX = scale
                scaleY = scale
                transformOrigin = origin
            }
            subtitleText?.placeRelativeWithLayer(hPad, barH + titleText.height + subtitleGap + offset.roundToInt()) {
                alpha = subtitleAlpha
            }
        }
    }
}

@Composable
private fun ChargeBackButton(onBack: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, pressedScale = 0.86f)
    Icon(
        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
        contentDescription = t("android.common.back"),
        tint = ChargeTheme.colors.ink,
        modifier = Modifier
            .padding(start = 4.dp)
            .size(40.dp)
            .pressScale(scale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onBack,
            )
            .padding(8.dp),
    )
}
