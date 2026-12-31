package com.qsc.battery.ui.more

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.theme.BottomBarStyle
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.ThemeSettings
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults

@Composable
private fun PreviewBar(width: Dp, color: Color, height: Dp = 6.dp) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun PreviewSwitch() {
    Box(
        modifier = Modifier
            .width(28.dp)
            .height(16.dp)
            .clip(CircleShape)
            .background(ChargeTheme.colors.accent)
            .padding(3.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(ChargeTheme.colors.onAccent),
        )
    }
}

/** 主题缩略预览：一台迷你手机，直观呈现配色、分组样式与底栏样式。 */
@Composable
internal fun AppearanceLivePreviewCard(settings: ThemeSettings) {
    val colors = ChargeTheme.colors
    val isMiuix = settings.uiStyle == UiStyle.Miuix
    val isFloating = settings.bottomBarStyle == BottomBarStyle.Floating
    val description = t("android.appearance.preview_label")
    val stage = colors.accent.copy(alpha = 0.10f).compositeOver(colors.surfaceStrong)
    val cardShape = RoundedCornerShape(if (isMiuix) 20.dp else ChargeTheme.dimens.radiusXl)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChargeTheme.dimens.radiusXl))
            .background(stage)
            .padding(vertical = 20.dp)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.width(176.dp),
            shape = RoundedCornerShape(20.dp),
            color = colors.background,
            shadowElevation = 0.dp,
        ) {
            Column {
                Column(
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(modifier = Modifier.padding(start = 4.dp)) { PreviewBar(52.dp, colors.ink.copy(alpha = 0.8f), 7.dp) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.surface)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "80%",
                            style = ChargeTheme.typography.label.copy(fontWeight = FontWeight.Bold),
                            color = colors.ink,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(colors.secondaryContainer),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.8f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(colors.accent),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.surface)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        PreviewBar(64.dp, colors.onAccentContainer.copy(alpha = 0.6f))
                        PreviewSwitch()
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.surface),
                    ) {
                        repeat(2) { idx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(colors.muted.copy(alpha = 0.4f)),
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    PreviewBar(if (idx == 0) 56.dp else 44.dp, colors.ink.copy(alpha = 0.55f))
                                }
                                if (idx == 0) PreviewSwitch() else PreviewBar(18.dp, colors.muted.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .then(
                            if (isFloating) {
                                Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.bar)
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .background(colors.bar)
                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                            },
                        ),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(4) { idx ->
                        val active = idx == 0
                        val showLabel = !isMiuix || active
                        Row(
                            modifier = Modifier
                                .height(16.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        active && isMiuix -> colors.accent.copy(alpha = 0.16f)
                                        active -> colors.secondaryContainer
                                        else -> Color.Transparent
                                    },
                                )
                                .padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PreviewBar(
                                7.dp,
                                when {
                                    active && isMiuix -> colors.accent
                                    active -> colors.onSecondaryContainer
                                    else -> colors.muted.copy(alpha = 0.5f)
                                },
                                7.dp,
                            )
                            if (showLabel) {
                                PreviewBar(
                                    12.dp,
                                    when {
                                        active && isMiuix -> colors.accent.copy(alpha = 0.7f)
                                        active -> colors.onSecondaryContainer.copy(alpha = 0.7f)
                                        else -> colors.muted.copy(alpha = 0.35f)
                                    },
                                    4.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun UiStyleOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = ChargeTheme.colors
    val optionBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected && LocalUiStyle.current != UiStyle.Material) {
                        colors.onAccentContainer
                    } else {
                        colors.ink.copy(alpha = 0.85f)
                    },
                    modifier = Modifier.size(22.dp),
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(colors.accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            Text(
                text = title,
                style = ChargeTheme.typography.headline,
                color = if (selected && LocalUiStyle.current != UiStyle.Material) colors.onAccentContainer else colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = ChargeTheme.typography.caption,
                color = if (selected && LocalUiStyle.current != UiStyle.Material) {
                    colors.onAccentContainer.copy(alpha = 0.8f)
                } else {
                    colors.muted
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (LocalUiStyle.current == UiStyle.Material) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    ChargeTheme.colors.surface
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            ),
        ) {
            optionBody()
        }
        return
    }
    MiuixCard(
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        cornerRadius = ChargeTheme.dimens.radiusLg,
        colors = MiuixCardDefaults.defaultColors(
            color = if (selected) colors.accentContainer else colors.surface,
            contentColor = if (selected) colors.onAccentContainer else colors.ink,
        ),
    ) {
        optionBody()
    }
}
