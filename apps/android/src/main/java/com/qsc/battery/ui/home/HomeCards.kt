@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qsc.battery.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.ChargeEvent
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeListLeading
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.MetricTone
import com.qsc.battery.ui.design.charge.chargeEventDetail
import com.qsc.battery.ui.design.charge.chargeEventIcon
import com.qsc.battery.ui.design.charge.chargeEventTint
import com.qsc.battery.ui.design.charge.chargeEventTypeLabel
import com.qsc.battery.ui.design.charge.chargeSectionItem
import com.qsc.battery.ui.design.charge.chargeSegmentedColors
import com.qsc.battery.ui.design.charge.rememberChargeSegmentShapes
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults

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
    ChargeToggleRow(
        title = t("android.home.master.auto_stop"),
        checked = enabled,
        summary = summary,
        leadingIcon = Icons.Outlined.PowerSettingsNew,
        onCheckedChange = onToggle,
    )
}

@Composable
internal fun HomeRunChip(label: String, tone: ChargeChipTone) {
    ChargeStatusChip(text = label, tone = tone, showDot = true)
}

@Composable
internal fun HomeLiveSummary(
    tempValue: String,
    tempSublabel: String,
    tempTone: MetricTone,
    currentValue: String,
    currentSublabel: String?,
    powerValue: String,
    powerSublabel: String?,
    voltageValue: String,
    stopValue: String,
    tempStopValue: String,
    profileVisible: Boolean,
    profileValue: String,
    onOpenStrategy: () -> Unit,
    onOpenProfiles: () -> Unit,
) {
    val material = LocalUiStyle.current == UiStyle.Material
    val summaryBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenStrategy)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HomeSummaryMetric(
                    label = t("android.home.temperature"),
                    value = tempValue,
                    sublabel = tempSublabel,
                    tone = tempTone,
                    modifier = Modifier.weight(1f),
                )
                HomeSummaryMetric(
                    label = t("android.home.current"),
                    value = currentValue,
                    sublabel = currentSublabel,
                    modifier = Modifier.weight(1f),
                )
                HomeSummaryMetric(
                    label = t("android.home.metric.power"),
                    value = powerValue,
                    sublabel = powerSublabel,
                    modifier = Modifier.weight(1f),
                )
                HomeSummaryMetric(
                    label = t("android.home.voltage"),
                    value = voltageValue,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    if (material) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = ChargeTheme.colors.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            summaryBody()
        }
    } else {
        MiuixCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = ChargeTheme.dimens.radiusLg,
            insideMargin = PaddingValues(0.dp),
        ) {
            summaryBody()
        }
    }

    ChargeSection {
        ChargeListRow(
            title = t("android.home.quick.threshold"),
            leadingIcon = Icons.Outlined.BatteryChargingFull,
            value = stopValue,
            showChevron = true,
            onClick = onOpenStrategy,
        )
        ChargeListRow(
            title = t("android.home.temperature_stop"),
            leadingIcon = Icons.Outlined.Thermostat,
            value = tempStopValue,
            showChevron = true,
            onClick = onOpenStrategy,
        )
        if (profileVisible) {
            ChargeListRow(
                title = t("android.home.profile.title"),
                leadingIcon = Icons.Outlined.FolderCopy,
                value = profileValue,
                showChevron = true,
                onClick = onOpenProfiles,
            )
        }
    }
}

@Composable
private fun HomeSummaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sublabel: String? = null,
    tone: MetricTone = MetricTone.Normal,
) {
    val material = LocalUiStyle.current == UiStyle.Material
    val colors = ChargeTheme.colors
    val valueColor = when (tone) {
        MetricTone.Danger -> if (material) MaterialTheme.colorScheme.error else colors.danger
        MetricTone.Caution -> if (material) MaterialTheme.colorScheme.tertiary else colors.warn
        MetricTone.Positive -> if (material) MaterialTheme.colorScheme.primary else colors.accent
        MetricTone.Normal -> if (material) MaterialTheme.colorScheme.onSurface else colors.ink
    }
    val muted = if (material) MaterialTheme.colorScheme.onSurfaceVariant else colors.muted
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = if (material) MaterialTheme.typography.labelMedium else ChargeTheme.typography.caption,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = if (material) {
                MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            } else {
                ChargeTheme.typography.body.copy(fontWeight = FontWeight.SemiBold)
            },
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!sublabel.isNullOrBlank()) {
            Text(
                text = sublabel,
                style = if (material) MaterialTheme.typography.bodySmall else ChargeTheme.typography.caption,
                color = if (tone == MetricTone.Normal) muted else valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
                    ChargeTheme.colors.surface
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
