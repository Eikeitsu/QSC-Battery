package com.qsc.battery.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeConfigProfileSheet(
    names: List<String>,
    selectedName: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChargeTheme.colors.surfaceHigh,
        shape = RoundedCornerShape(topStart = ChargeTheme.dimens.radiusXl, topEnd = ChargeTheme.dimens.radiusXl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = t("android.home.profile.sheet_title"),
                    style = ChargeTheme.typography.title,
                    color = ChargeTheme.colors.ink,
                )
                Text(
                    text = t("android.home.profile.sheet_hint"),
                    style = ChargeTheme.typography.caption,
                    color = ChargeTheme.colors.muted,
                )
            }
            if (names.isEmpty()) {
                Text(
                    text = t("android.home.profile.empty"),
                    style = ChargeTheme.typography.body,
                    color = ChargeTheme.colors.muted,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                )
            } else {
                names.forEach { name ->
                    val selected = name == selectedName
                    Surface(
                        onClick = { onSelect(name) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(ChargeTheme.dimens.radiusLg),
                        color = if (selected) ChargeTheme.colors.secondaryContainer else ChargeTheme.colors.surface,
                        contentColor = if (selected) ChargeTheme.colors.onSecondaryContainer else ChargeTheme.colors.ink,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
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
                }
            }
        }
    }
}
