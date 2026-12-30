package com.qsc.battery.ui.more

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.UpdateCheckResult
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeTonalButton
import com.qsc.battery.ui.design.charge.chargeBodyTextStyle
import com.qsc.battery.ui.design.charge.chargeCaptionTextStyle
import com.qsc.battery.ui.design.charge.chargeLabelTextStyle
import com.qsc.battery.ui.design.charge.chargeSectionItem
import com.qsc.battery.update.UpdateTarget
import com.qsc.battery.update.UpdateWork

internal data class UpdateChipSpec(val text: String, val tone: ChargeChipTone)

internal fun openUpdateChangelog(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

@Composable
internal fun updateModuleChip(r: UpdateCheckResult): UpdateChipSpec = when {
    r.moduleRemote == null -> UpdateChipSpec(t("android.updates.chip.no_data"), ChargeChipTone.Warn)
    r.moduleLocal == null -> UpdateChipSpec(t("android.common.not_installed"), ChargeChipTone.Caution)
    r.moduleHasUpdate -> UpdateChipSpec(t("android.updates.chip.updatable"), ChargeChipTone.Update)
    r.moduleCanSwitch -> UpdateChipSpec(t("android.updates.chip.switchable"), ChargeChipTone.Neutral)
    else -> UpdateChipSpec(t("android.updates.chip.latest"), ChargeChipTone.Neutral)
}

@Composable
internal fun updateAppChip(r: UpdateCheckResult): UpdateChipSpec = when {
    r.appRemote == null -> UpdateChipSpec(t("android.updates.chip.no_data"), ChargeChipTone.Warn)
    r.appHasUpdate -> UpdateChipSpec(t("android.updates.chip.updatable"), ChargeChipTone.Update)
    r.appCanSwitch -> UpdateChipSpec(t("android.updates.chip.switchable"), ChargeChipTone.Neutral)
    else -> UpdateChipSpec(t("android.updates.chip.latest"), ChargeChipTone.Neutral)
}

@Composable
internal fun updateDaemonChip(r: UpdateCheckResult): UpdateChipSpec = when {
    r.daemonRemote == null -> UpdateChipSpec(t("android.updates.chip.no_data"), ChargeChipTone.Warn)
    r.daemonHasUpdate -> UpdateChipSpec(t("android.updates.chip.updatable"), ChargeChipTone.Update)
    r.daemonCanSwitch -> UpdateChipSpec(t("android.updates.chip.switchable"), ChargeChipTone.Neutral)
    else -> UpdateChipSpec(t("android.updates.chip.latest"), ChargeChipTone.Neutral)
}

internal fun updateVersionLine(local: String, remote: String): String {
    val l = local.ifBlank { "--" }
    val rem = remote.ifBlank { "--" }
    return if (l == rem) l else "$l → $rem"
}

/**
 * 单个更新产物行：
 * - 有操作按钮时右侧只放一个按钮：更新 / 安装用主色实心，切回旧版本用柔和色。
 * - 已是最新时右侧仅显示柔和中性「最新」标签。
 */
@Composable
internal fun UpdateProductRow(
    title: String,
    localText: String,
    remoteText: String,
    chip: UpdateChipSpec,
    changelog: String?,
    actionLabel: String?,
    work: UpdateWork,
    target: UpdateTarget,
    actionsEnabled: Boolean,
    onAction: () -> Unit,
    onOpenChangelog: (String) -> Unit,
    rowError: String? = null,
    isSwitch: Boolean = false,
) {
    val active = when (work) {
        is UpdateWork.Downloading -> work.target == target
        is UpdateWork.Installing -> work.target == target
        else -> false
    }
    val progressLabel = when {
        work is UpdateWork.Downloading && work.target == target -> work.label
        work is UpdateWork.Installing && work.target == target -> work.label
        else -> null
    }
    val fraction = (work as? UpdateWork.Downloading)?.takeIf { it.target == target }?.fraction
    val hasAction = !actionLabel.isNullOrBlank()
    val colors = ChargeTheme.colors
    val emphasized = hasAction && !isSwitch

    Column(
        modifier = Modifier
            .chargeSectionItem()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = chargeBodyTextStyle(),
                    color = colors.ink,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = updateVersionLine(localText, remoteText),
                    style = chargeCaptionTextStyle(),
                    color = if (emphasized) colors.accent else colors.muted,
                    fontWeight = if (emphasized) FontWeight.Medium else FontWeight.Normal,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (!changelog.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .offset(x = (-8).dp)
                            .heightIn(min = 32.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenChangelog(changelog) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = t("android.updates.changelog_action"),
                            style = chargeLabelTextStyle(),
                            color = colors.accent,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            if (hasAction && progressLabel == null) {
                ChargeTonalButton(
                    text = actionLabel,
                    primary = emphasized,
                    enabled = actionsEnabled && !active,
                    onClick = onAction,
                )
            } else if (!hasAction) {
                ChargeStatusChip(text = chip.text, tone = chip.tone)
            }
        }

        if (progressLabel != null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = progressLabel,
                    style = chargeCaptionTextStyle(),
                    color = colors.accent,
                    fontWeight = FontWeight.Medium,
                )
                if (fraction != null) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = colors.accent,
                        trackColor = colors.stroke,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = colors.accent,
                        trackColor = colors.stroke,
                    )
                }
            }
        }
        if (!rowError.isNullOrBlank()) {
            Text(
                text = rowError,
                style = chargeCaptionTextStyle(),
                color = colors.danger,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
