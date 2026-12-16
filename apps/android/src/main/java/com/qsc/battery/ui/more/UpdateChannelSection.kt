package com.qsc.battery.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.UpdateChannel
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeSegmented
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.update.UpdatesSession

@Composable
internal fun UpdateChannelSection(
    channel: UpdateChannel,
    channelOptions: List<String>,
    preferCdn: Boolean,
    busy: Boolean,
    showTech: Boolean,
    onShowTechChange: (Boolean) -> Unit,
    onPendingCi: () -> Unit,
    session: UpdatesSession,
) {
    ChargeSection(title = t("android.updates.channel_title")) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChargeSegmented(
                    options = channelOptions,
                    selectedIndex = channel.ordinal,
                    onSelect = { index ->
                        if (busy) return@ChargeSegmented
                        val next = UpdateChannel.entries.getOrElse(index) { UpdateChannel.Stable }
                        if (next == UpdateChannel.Ci && channel != UpdateChannel.Ci) {
                            onPendingCi()
                        } else {
                            session.setChannel(next)
                        }
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = when (channel) {
                            UpdateChannel.Stable -> t("android.updates.channel.stable_hint")
                            UpdateChannel.Prerelease -> t("android.updates.channel.prerelease_hint")
                            UpdateChannel.Ci -> t("android.updates.channel.ci_hint")
                        },
                        style = ChargeTheme.typography.caption,
                        color = ChargeTheme.colors.muted,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = t(
                            if (showTech) {
                                "android.updates.channel.collapse"
                            } else {
                                "android.updates.channel.learn"
                            },
                        ),
                        style = ChargeTheme.typography.caption,
                        color = ChargeTheme.colors.accent,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable { onShowTechChange(!showTech) }
                            .padding(start = 8.dp, top = 2.dp, bottom = 2.dp),
                    )
                }
                if (showTech) {
                    Text(
                        text = when (channel) {
                            UpdateChannel.Stable -> t("android.updates.channel.stable_tech")
                            UpdateChannel.Prerelease -> t("android.updates.channel.prerelease_tech")
                            UpdateChannel.Ci -> t("android.updates.channel.ci_tech")
                        },
                        style = ChargeTheme.typography.caption,
                        color = ChargeTheme.colors.muted,
                    )
                }
            }
            if (channel == UpdateChannel.Ci) {
                ChargeDivider()
                ChargeToggleRow(
                    title = t("android.updates.cdn"),
                    checked = preferCdn,
                    summary = t("android.updates.cdn_summary"),
                    enabled = !busy,
                    onCheckedChange = { session.setPreferCdn(it) },
                )
            }
        }
    }
}
