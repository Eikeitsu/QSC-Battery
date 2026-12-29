package com.qsc.battery.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.ChargeEvent
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeIconTile
import com.qsc.battery.ui.design.charge.ChargeMotion
import com.qsc.battery.ui.design.charge.ChargePrimaryButton
import com.qsc.battery.ui.design.charge.ChargeSecondaryButton
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTextAction
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.chargeEventIcon
import com.qsc.battery.ui.design.charge.chargeEventTint
import com.qsc.battery.ui.design.charge.chargeEventTypeLabel
import com.qsc.battery.ui.design.charge.chargeSectionItem
import com.qsc.battery.ui.design.charge.chargeSwitchColors
import com.qsc.battery.ui.design.charge.rememberChargeHaptics
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch

@Composable
internal fun HomeAlert(text: String, danger: Boolean, onClick: () -> Unit) {
    val colors = ChargeTheme.colors
    val container = if (danger) colors.dangerContainer else colors.warn.copy(alpha = 0.16f)
    val content = if (danger) colors.onDangerContainer else colors.ink
    val iconTint = if (danger) colors.onDangerContainer else colors.warn
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChargeTheme.dimens.radiusLg),
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (danger) Icons.Outlined.ErrorOutline else Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = text,
                style = ChargeTheme.typography.body,
                color = content,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(20.dp),
            )
        }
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
    val container by animateColorAsState(
        targetValue = if (enabled) colors.accentContainer else colors.surfaceHigh,
        animationSpec = tween(ChargeMotion.DURATION_MEDIUM),
        label = "masterBg",
    )
    val content by animateColorAsState(
        targetValue = if (enabled) colors.onAccentContainer else colors.ink,
        animationSpec = tween(ChargeMotion.DURATION_MEDIUM),
        label = "masterFg",
    )
    val toggle: (Boolean) -> Unit = { on ->
        haptics.toggle(on)
        onToggle(on)
    }
    Surface(
        onClick = { toggle(!enabled) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChargeTheme.dimens.radiusXl),
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ChargeIconTile(
                icon = Icons.Outlined.PowerSettingsNew,
                tint = if (enabled) colors.onAccentContainer else colors.muted,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = t("android.home.master.auto_stop"),
                    style = ChargeTheme.typography.headline,
                    color = content,
                )
                Text(
                    text = summary,
                    style = ChargeTheme.typography.caption,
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
}

@Composable
internal fun HomeRecentEvents(events: List<ChargeEvent>, onViewAll: () -> Unit) {
    val messages = LocalI18nMessages.current
    val todayLabel = t("android.common.today")
    val yesterdayLabel = t("android.common.yesterday")
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = t("android.home.events.title"),
                style = ChargeTheme.typography.label,
                color = ChargeTheme.colors.ink,
                modifier = Modifier.weight(1f),
            )
            ChargeTextAction(text = t("android.home.events.view_all"), onClick = onViewAll)
        }
        ChargeSection {
            if (events.isEmpty()) {
                Text(
                    text = t("android.log.empty.events"),
                    style = ChargeTheme.typography.body,
                    color = ChargeTheme.colors.muted,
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
                        add(shortWhen)
                        event.level?.let { add("$it%") }
                        event.temp?.let { add("$it°C") }
                    }.filter { it.isNotBlank() }.joinToString(" · ")
                    ListItem(
                        modifier = Modifier.chargeSectionItem(),
                        supportingContent = {
                            Text(
                                text = meta,
                                style = ChargeTheme.typography.caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingContent = {
                            ChargeIconTile(
                                icon = chargeEventIcon(event.type),
                                tint = chargeEventTint(event.type),
                            )
                        },
                        colors = ListItemDefaults.colors(
                            containerColor = Color.Transparent,
                            headlineColor = ChargeTheme.colors.ink,
                            supportingColor = ChargeTheme.colors.muted,
                        ),
                    ) {
                        Text(
                            text = chargeEventTypeLabel(event.type, messages),
                            style = ChargeTheme.typography.body,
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChargeTheme.dimens.radiusXl),
        color = if (warn) colors.dangerContainer else colors.surface,
        contentColor = if (warn) colors.onDangerContainer else colors.ink,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChargeIconTile(
                    icon = if (warn) Icons.Outlined.ErrorOutline else Icons.Outlined.Info,
                    tint = if (warn) colors.danger else colors.accent,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(text = title, style = ChargeTheme.typography.title)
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
                style = ChargeTheme.typography.body,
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
}
