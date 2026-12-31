package com.qsc.battery.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.qsc.battery.BuildConfig
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeCard
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle

internal data class MoreInfoCell(
    val label: String,
    val value: String,
    val tone: ChargeChipTone,
    /** 长版本号的尾段，单独占一行，避免被省略号截掉。 */
    val detail: String? = null,
)

internal fun compactRootEnvLabel(raw: String, fallbackOk: String, fallbackMissing: String, rootOk: Boolean): String {
    if (!rootOk) return fallbackMissing
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return fallbackOk
    return when {
        trimmed.contains("KernelSU", ignoreCase = true) && trimmed.contains("Next", ignoreCase = true) -> "KSU Next"
        trimmed.contains("KernelSU", ignoreCase = true) || trimmed.startsWith("ksu", ignoreCase = true) -> "KernelSU"
        trimmed.contains("APatch", ignoreCase = true) -> "APatch"
        trimmed.contains("Magisk", ignoreCase = true) -> "Magisk"
        else -> trimmed.substringBefore('(').substringBefore(' ').trim().ifBlank { fallbackOk }
    }
}

internal fun compactModuleVersionLabel(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return trimmed
    return trimmed
        .substringBefore('(')
        .substringBefore(' ')
        .substringBefore('-')
        .trim()
        .ifBlank { trimmed }
}

private val moduleVersionRe = Regex("""^v?(\d{4}\.\d{1,2}\.\d{1,2})[._]?(.+)$""")

/** 把 2026.12.23.ci.583 拆成日期与构建号两段。 */
internal fun splitModuleVersion(raw: String): Pair<String, String?> {
    val v = compactModuleVersionLabel(raw)
    val m = moduleVersionRe.matchEntire(v) ?: return v to null
    return m.groupValues[1] to m.groupValues[2]
}

/** 「我的」页顶部：应用信息，以及 Root / 模块 / LSPosed 状态列表。 */
@Composable
internal fun MoreInfoCard(
    rootCell: MoreInfoCell,
    moduleCell: MoreInfoCell,
    xpCell: MoreInfoCell,
    onOpenXp: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenDebug: () -> Unit,
) {
    val colors = ChargeTheme.colors
    val material = LocalUiStyle.current == UiStyle.Material
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
    ) {
        ChargeCard(hero = true) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            if (material) MaterialTheme.colorScheme.primaryContainer else colors.accentContainer,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BatteryChargingFull,
                        contentDescription = null,
                        tint = if (material) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            colors.onAccentContainer
                        },
                        modifier = Modifier.size(28.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = t("app.name"),
                        style = if (material) MaterialTheme.typography.headlineSmall else ChargeTheme.typography.title,
                        color = if (material) MaterialTheme.colorScheme.onSurface else colors.ink,
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = if (material) MaterialTheme.typography.bodyMedium else ChargeTheme.typography.caption,
                        color = if (material) MaterialTheme.colorScheme.onSurfaceVariant else colors.muted,
                    )
                }
            }
        }
        ChargeSection(title = t("android.more.section.device")) {
            ChargeListRow(
                title = rootCell.label,
                summary = rootCell.detail,
                value = rootCell.value,
                leadingIcon = Icons.Outlined.Security,
                showChevron = true,
                onClick = onOpenDebug,
            )
            ChargeListRow(
                title = moduleCell.label,
                summary = moduleCell.detail,
                value = moduleCell.value,
                leadingIcon = Icons.Outlined.Update,
                showChevron = true,
                onClick = onOpenUpdates,
            )
            ChargeListRow(
                title = xpCell.label,
                summary = xpCell.detail,
                value = xpCell.value,
                leadingIcon = Icons.Outlined.Extension,
                showChevron = true,
                onClick = onOpenXp,
            )
        }
    }
}
