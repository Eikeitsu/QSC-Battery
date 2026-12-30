package com.qsc.battery.ui.more

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.UpdateChannel
import com.qsc.battery.ui.design.charge.ChargePickerRow
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.chargeCaptionTextStyle
import com.qsc.battery.ui.design.charge.chargeSectionItem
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
    ChargeSection(
        title = t("android.updates.channel_title"),
        actionText = t(if (showTech) "android.updates.channel.collapse" else "android.updates.channel.learn"),
        onAction = { onShowTechChange(!showTech) },
    ) {
        ChargePickerRow(
            title = t("android.updates.channel_title"),
            options = UpdateChannel.entries.mapIndexed { index, item -> item to channelOptions[index] },
            selected = channel,
            onSelect = { next ->
                if (busy) return@ChargePickerRow
                if (next == UpdateChannel.Ci && channel != UpdateChannel.Ci) {
                    onPendingCi()
                } else {
                    session.setChannel(next)
                }
            },
        )
        Text(
            text = when (channel) {
                UpdateChannel.Stable -> t(if (showTech) "android.updates.channel.stable_tech" else "android.updates.channel.stable_hint")
                UpdateChannel.Prerelease -> t(if (showTech) "android.updates.channel.prerelease_tech" else "android.updates.channel.prerelease_hint")
                UpdateChannel.Ci -> t(if (showTech) "android.updates.channel.ci_tech" else "android.updates.channel.ci_hint")
            },
            style = chargeCaptionTextStyle(),
            color = ChargeTheme.colors.muted,
            modifier = Modifier
                .chargeSectionItem()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
        if (channel == UpdateChannel.Ci) {
            ChargeToggleRow(
                title = t("android.updates.cdn"),
                checked = preferCdn,
                summary = t("android.updates.cdn_summary"),
                locked = busy,
                onCheckedChange = { session.setPreferCdn(it) },
            )
        }
    }
}
