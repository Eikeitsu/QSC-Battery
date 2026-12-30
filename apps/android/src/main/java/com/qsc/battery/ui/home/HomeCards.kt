@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qsc.battery.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.ChargeEvent
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeListLeading
import com.qsc.battery.ui.design.charge.ChargeMotion
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.cardContainerColor
import com.qsc.battery.ui.design.charge.chargeEventDetail
import com.qsc.battery.ui.design.charge.chargeEventIcon
import com.qsc.battery.ui.design.charge.chargeEventTint
import com.qsc.battery.ui.design.charge.chargeEventTypeLabel
import com.qsc.battery.ui.design.charge.chargeSectionItem
import com.qsc.battery.ui.design.charge.chargeSegmentedColors
import com.qsc.battery.ui.design.charge.chargeSwitchColors
import com.qsc.battery.ui.design.charge.rememberChargeHaptics
import com.qsc.battery.ui.design.charge.rememberChargeSegmentShapes
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch

@Composable
internal fun HomeAlert(text: String, danger: Boolean, onClick: () -> Unit) {
    val colors = ChargeTheme.colors
    val material = LocalUiStyle.current == UiStyle.Material
    val scheme = MaterialTheme.colorScheme
    val container = when {
        material && danger -> scheme.errorContainer
        material -> scheme.tertiaryContainer
        danger -> colors.dangerContainer
        else -> colors.warn.copy(alpha = 0.16f)
    }
    val content = when {
        material && danger -> scheme.onErrorContainer
        material -> scheme.onTertiaryContainer
        danger -> colors.onDangerContainer
        else -> colors.ink
    }
    val iconTint = when {
        material && danger -> scheme.onErrorContainer
        material -> scheme.onTertiaryContainer
        danger -> colors.onDangerContainer
        else -> colors.warn
    }
    val alertBody: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = if (material) 16.dp else 14.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (danger) Icons.Outlined.ErrorOutline else Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(if (material) 24.dp else 22.dp),
            )
            Text(
                text = text,
                style = if (material) MaterialTheme.typography.bodyLarge else ChargeTheme.typography.body,
                color = content,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(if (material) 24.dp else 20.dp),
            )
        }
    }
    if (material) {
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        ) {
            alertBody()
        }
        return
    }
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = ChargeTheme.dimens.radiusLg,
        insideMargin = PaddingValues(0.dp),
        colors = MiuixCardDefaults.defaultColors(color = container, contentColor = content),
        onClick = onClick,
    ) {
        alertBody()
    }
}

@Composable
internal fun HomeMasterSwitch(
    enabled: Boolean,
    summary: String,
    onToggle: (Boolean) -> Unit,
) {
    val colors = ChargeTheme.colors
    val haptics = rememberChargeHaptics()
    val material = LocalUiStyle.current == UiStyle.Material
    val container by animateColorAsState(
        targetValue = when {
            material -> MaterialTheme.colorScheme.surfaceBright
            enabled -> colors.accentContainer
            else -> cardContainerColor()
        },
        animationSpec = tween(ChargeMotion.DURATION_MEDIUM),
        label = "masterBg",
    )
    val content by animateColorAsState(
        targetValue = when {
            material -> MaterialTheme.colorScheme.onSurface
            enabled -> colors.onAccentContainer
            else -> colors.ink
        },
        animationSpec = tween(ChargeMotion.DURATION_MEDIUM),
        label = "masterFg",
    )
    val toggle: (Boolean) -> Unit = { on ->
        haptics.toggle(on)
        onToggle(on)
    }
    val masterBody: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(
                horizontal = if (material) 16.dp else 18.dp,
                vertical = 16.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (material) 16.dp else 14.dp),
        ) {
            ChargeListLeading(
                icon = Icons.Outlined.PowerSettingsNew,
                tint = when {
                    material && enabled -> MaterialTheme.colorScheme.primary
                    material -> MaterialTheme.colorScheme.onSurfaceVariant
                    enabled -> colors.onAccentContainer
                    else -> colors.muted
                },
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = t("android.home.master.auto_stop"),
                    style = if (material) MaterialTheme.typography.bodyLarge else ChargeTheme.typography.headline,
                    color = content,
                )
                Text(
                    text = summary,
                    style = if (material) MaterialTheme.typography.bodyMedium else ChargeTheme.typography.caption,
                    color = content.copy(alpha = 0.78f),
                )
            }
            if (LocalUiStyle.current == UiStyle.Miuix) {
                MiuixSwitch(
                    checked = enabled,
                    onCheckedChange = toggle,
                )
            } else {
                Switch(
                    checked = enabled,
                    onCheckedChange = toggle,
                    colors = chargeSwitchColors(),
                    thumbContent = if (enabled) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(SwitchDefaults.IconSize),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
    if (LocalUiStyle.current == UiStyle.Material) {
        Card(
            onClick = { toggle(!enabled) },
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        ) {
            masterBody()
        }
        return
    }
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = ChargeTheme.dimens.radiusLg,
        insideMargin = PaddingValues(0.dp),
        colors = MiuixCardDefaults.defaultColors(color = container, contentColor = content),
        onClick = { toggle(!enabled) },
    ) {
        masterBody()
    }
}

@Composable
internal fun HomeRecentEvents(events: List<ChargeEvent>, onViewAll: () -> Unit) {
    val messages = LocalI18nMessages.current
    val todayLabel = t("android.common.today")
    val yesterdayLabel = t("android.common.yesterday")
    ChargeSection(
        title = t("android.home.events.title"),
        actionText = t("android.home.events.view_all"),
        onAction = onViewAll,
    ) {
        if (events.isEmpty()) {
            Text(
                text = t("android.log.empty.events"),
                style = if (LocalUiStyle.current == UiStyle.Material) {
                    MaterialTheme.typography.bodyLarge
                } else {
                    ChargeTheme.typography.body
                },
                color = if (LocalUiStyle.current == UiStyle.Material) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    ChargeTheme.colors.muted
                },
                modifier = Modifier
                    .chargeSectionItem()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            )
        } else {
            events.forEach { event ->
                val shortWhen = formatShortEventTime(
                    dateText = event.dateText,
                    timeText = event.timeText,
                    todayLabel = todayLabel,
                    yesterdayLabel = yesterdayLabel,
                )
                val meta = buildList {
                    event.level?.let { add("$it%") }
                    event.temp?.let { add("$it°C") }
                    chargeEventDetail(event, messages).let { add(it) }
                }.filter { it.isNotBlank() }.joinToString(" · ")
                if (LocalUiStyle.current == UiStyle.Material) {
                    SegmentedListItem(
                        shapes = rememberChargeSegmentShapes(),
                        colors = chargeSegmentedColors(),
                        supportingContent = if (meta.isNotBlank()) {
                            {
                                Text(
                                    text = meta,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            null
                        },
                        leadingContent = {
                            ChargeListLeading(
                                icon = chargeEventIcon(event.type),
                                tint = chargeEventTint(event.type),
                            )
                        },
                        trailingContent = {
                            Text(text = shortWhen, maxLines = 1)
                        },
                        content = { Text(text = chargeEventTypeLabel(event.type, messages)) },
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .chargeSectionItem()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChargeListLeading(
                            icon = chargeEventIcon(event.type),
                            tint = chargeEventTint(event.type),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = chargeEventTypeLabel(event.type, messages),
                                style = ChargeTheme.typography.body,
                                color = ChargeTheme.colors.ink,
                            )
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = ChargeTheme.typography.caption,
                                    color = ChargeTheme.colors.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = shortWhen,
                            style = ChargeTheme.typography.caption,
                            color = ChargeTheme.colors.muted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeActionStatusCard(
    title: String,
    detail: String,
    envBadge: String?,
    warn: Boolean,
    primaryText: String,
    primaryEnabled: Boolean = true,
    onPrimary: () -> Unit,
    secondaryText: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val colors = ChargeTheme.colors
    val statusBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChargeListLeading(
                    icon = if (warn) Icons.Outlined.ErrorOutline else Icons.Outlined.Info,
                    tint = if (warn) colors.danger else colors.accent,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = if (LocalUiStyle.current == UiStyle.Material) {
                            MaterialTheme.typography.titleLarge
                        } else {
                            ChargeTheme.typography.title
                        },
                    )
                    if (!envBadge.isNullOrBlank()) {
                        ChargeStatusChip(
                            text = t("android.home.card.detected_env", mapOf("name" to envBadge)),
                            tone = ChargeChipTone.Neutral,
                        )
                    }
                }
            }
            Text(
                text = detail,
                style = if (LocalUiStyle.current == UiStyle.Material) {
                    MaterialTheme.typography.bodyLarge
                } else {
                    ChargeTheme.typography.body
                },
                color = if (warn) colors.onDangerContainer else colors.muted,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!secondaryText.isNullOrBlank() && onSecondary != null) {
                    ChargeSecondaryButton(
                        text = secondaryText,
                        equalHeight = true,
                        modifier = Modifier.weight(1f),
                        onClick = onSecondary,
                    )
                }
                ChargePrimaryButton(
                    text = primaryText,
                    enabled = primaryEnabled,
                    modifier = Modifier.weight(1f),
                    onClick = onPrimary,
                )
            }
        }
    }
    if (LocalUiStyle.current == UiStyle.Material) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (warn) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceBright
                },
                contentColor = if (warn) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            ),
        ) {
            statusBody()
        }
    } else {
        MiuixCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = ChargeTheme.dimens.radiusLg,
            insideMargin = PaddingValues(0.dp),
            colors = MiuixCardDefaults.defaultColors(
                color = if (warn) colors.dangerContainer else colors.surface,
                contentColor = if (warn) colors.onDangerContainer else colors.ink,
            ),
        ) {
            statusBody()
        }
    }
}
