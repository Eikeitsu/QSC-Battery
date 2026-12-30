package com.qsc.battery.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qsc.battery.BuildConfig
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Card as MiuixCard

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

/** 「我的」页顶部：版本头 + Root / 模块 / LSPosed 三格状态。 */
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
    val headerBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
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
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = t("app.name"),
                        style = if (material) MaterialTheme.typography.titleLarge else ChargeTheme.typography.title,
                        color = if (material) MaterialTheme.colorScheme.onSurface else colors.ink,
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = if (material) MaterialTheme.typography.bodyMedium else ChargeTheme.typography.caption,
                        color = if (material) MaterialTheme.colorScheme.onSurfaceVariant else colors.muted,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MoreStatusCell(cell = rootCell, onClick = onOpenDebug, modifier = Modifier.weight(1f))
                MoreStatusCell(cell = moduleCell, onClick = onOpenUpdates, modifier = Modifier.weight(1f))
                MoreStatusCell(cell = xpCell, onClick = onOpenXp, modifier = Modifier.weight(1f))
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
            headerBody()
        }
    } else {
        MiuixCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = ChargeTheme.dimens.radiusLg,
            insideMargin = PaddingValues(0.dp),
        ) {
            headerBody()
        }
    }
}

@Composable
private fun MoreStatusCell(
    cell: MoreInfoCell,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val material = LocalUiStyle.current == UiStyle.Material
    val colors = ChargeTheme.colors
    val valueColor = when (cell.tone) {
        ChargeChipTone.Ok -> colors.success
        ChargeChipTone.Warn -> colors.danger
        ChargeChipTone.Caution -> colors.warn
        ChargeChipTone.Update -> colors.accent
        ChargeChipTone.Neutral -> if (material) MaterialTheme.colorScheme.onSurface else colors.ink
    }
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .background(
                if (material) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    colors.surfaceHigh
                },
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = cell.label,
            style = if (material) MaterialTheme.typography.labelMedium else ChargeTheme.typography.caption,
            color = if (material) MaterialTheme.colorScheme.onSurfaceVariant else colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = cell.value,
            style = if (material) {
                MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            } else {
                ChargeTheme.typography.body.copy(fontWeight = FontWeight.SemiBold)
            },
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!cell.detail.isNullOrBlank()) {
            Text(
                text = cell.detail,
                style = if (material) MaterialTheme.typography.bodySmall else ChargeTheme.typography.caption,
                color = if (material) MaterialTheme.colorScheme.onSurfaceVariant else colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
