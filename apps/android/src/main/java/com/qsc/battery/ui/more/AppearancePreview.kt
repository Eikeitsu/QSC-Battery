package com.qsc.battery.ui.more

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.theme.BottomBarStyle
import com.qsc.battery.ui.theme.ThemeSettings
import com.qsc.battery.ui.theme.UiStyle

@Composable
internal fun AppearanceLivePreviewCard(settings: ThemeSettings) {
    val colors = ChargeTheme.colors
    val isMiuix = settings.uiStyle == UiStyle.Miuix
    val isFloating = settings.bottomBarStyle == BottomBarStyle.Floating
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChargeTheme.dimens.radiusXl),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.stroke.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = t("android.appearance.preview_label"),
                    style = ChargeTheme.typography.label,
                    color = colors.muted,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.accentContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (isMiuix) {
                            t("android.appearance.ui_style.miuix")
                        } else {
                            t("android.appearance.ui_style.material")
                        },
                        style = ChargeTheme.typography.caption,
                        color = colors.onAccentContainer,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.accentContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "80%",
                        style = ChargeTheme.typography.caption.copy(fontWeight = FontWeight.Bold),
                        color = colors.onAccentContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(colors.ink.copy(alpha = 0.78f)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceStrong),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(20.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .padding(3.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(colors.onAccent),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (isMiuix) 14.dp else 16.dp)),
                verticalArrangement = Arrangement.spacedBy(if (isMiuix) 0.dp else 2.dp),
            ) {
                repeat(2) { idx ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(if (isMiuix) 0.dp else 4.dp))
                            .background(colors.surface)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(if (idx == 0) 88.dp else 68.dp)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(colors.ink.copy(alpha = 0.65f)),
                        )
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(colors.muted.copy(alpha = 0.45f)),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .then(if (isFloating) Modifier.width(184.dp) else Modifier.fillMaxWidth())
                        .clip(RoundedCornerShape(if (isFloating) 20.dp else 12.dp))
                        .background(if (isFloating) colors.surfaceHigh else colors.surface)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == 0) colors.secondaryContainer else colors.muted.copy(alpha = 0.28f),
                                ),
                        )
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.secondaryContainer.copy(alpha = 0.6f) else colors.surfaceHigh.copy(alpha = 0.55f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.accent else colors.stroke.copy(alpha = 0.5f),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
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
                tint = if (selected) colors.accent else colors.muted,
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
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = ChargeTheme.typography.caption,
            color = colors.muted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
