package com.qsc.battery.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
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

/** 「我的」页顶部信息卡：应用版本 + Root / 模块 / XP 简洁状态卡。 */
@Composable
internal fun MoreInfoCard(
    rootCell: MoreInfoCell,
    moduleCell: MoreInfoCell,
    xpCell: MoreInfoCell,
    onOpenXp: () -> Unit,
    onOpenUpdates: () -> Unit,
) {
    val colors = ChargeTheme.colors
    val material = LocalUiStyle.current == UiStyle.Material
    val infoBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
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
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfoCell(rootCell)
                InfoCell(moduleCell, onClick = onOpenUpdates)
                InfoCell(xpCell, onClick = onOpenXp)
            }
        }
    }
    if (LocalUiStyle.current == UiStyle.Material) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceBright,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            infoBody()
        }
    } else {
        MiuixCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = ChargeTheme.dimens.radiusLg,
            insideMargin = PaddingValues(0.dp),
        ) {
            infoBody()
        }
    }
}

@Composable
private fun RowScope.InfoCell(cell: MoreInfoCell, onClick: (() -> Unit)? = null) {
    val colors = ChargeTheme.colors
    val material = LocalUiStyle.current == UiStyle.Material
    val scheme = MaterialTheme.colorScheme
    val dot = when (cell.tone) {
        ChargeChipTone.Ok -> if (material) scheme.secondary else colors.success
        ChargeChipTone.Warn -> if (material) scheme.error else colors.danger
        ChargeChipTone.Caution -> if (material) scheme.tertiary else colors.warn
        ChargeChipTone.Update -> if (material) scheme.primary else colors.accent
        ChargeChipTone.Neutral -> if (material) scheme.onSurfaceVariant else colors.muted
    }
    val cellBody: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dot),
                )
                Text(
                    text = cell.label,
                    style = if (material) MaterialTheme.typography.labelLarge else ChargeTheme.typography.caption,
                    color = if (material) scheme.onSurfaceVariant else colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = cell.value,
                style = if (material) MaterialTheme.typography.titleSmall else ChargeTheme.typography.label,
                color = if (material) scheme.onSurface else colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!cell.detail.isNullOrBlank()) {
                Text(
                    text = cell.detail,
                    style = if (material) MaterialTheme.typography.bodySmall else ChargeTheme.typography.caption,
                    color = if (material) scheme.onSurfaceVariant else colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    if (LocalUiStyle.current == UiStyle.Material) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            cellBody()
        }
    } else {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceHigh)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        ) {
            cellBody()
        }
    }
}
