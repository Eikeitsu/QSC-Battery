package com.qsc.battery.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeBottomSheet
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults

@Composable
internal fun HomeConfigProfileSheet(
    names: List<String>,
    selectedName: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ChargeBottomSheet(
        title = t("android.home.profile.sheet_title"),
        onDismissRequest = onDismiss,
    ) {
        Text(
            text = t("android.home.profile.sheet_hint"),
            style = ChargeTheme.typography.caption,
            color = ChargeTheme.colors.muted,
        )
        if (names.isEmpty()) {
            Text(
                text = t("android.home.profile.empty"),
                style = ChargeTheme.typography.body,
                color = ChargeTheme.colors.muted,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            names.forEach { name ->
                val selected = name == selectedName
                val row: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(
                            imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Outlined.FolderCopy,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = name,
                            style = ChargeTheme.typography.body,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Text(text = t("android.home.profile.current"), style = ChargeTheme.typography.label)
                        }
                    }
                }
                if (LocalUiStyle.current == UiStyle.Material) {
                    Card(
                        onClick = { onSelect(name) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceBright
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        ),
                    ) {
                        row()
                    }
                } else {
                    MiuixCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = ChargeTheme.dimens.radiusLg,
                        insideMargin = PaddingValues(0.dp),
                        colors = MiuixCardDefaults.defaultColors(
                            color = if (selected) ChargeTheme.colors.secondaryContainer else ChargeTheme.colors.surface,
                            contentColor = if (selected) {
                                ChargeTheme.colors.onSecondaryContainer
                            } else {
                                ChargeTheme.colors.ink
                            },
                        ),
                        onClick = { onSelect(name) },
                    ) {
                        row()
                    }
                }
            }
        }
    }
}
