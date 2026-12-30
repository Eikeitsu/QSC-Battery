package com.qsc.battery.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeBottomSheet
import com.qsc.battery.ui.design.charge.ChargeRadioRow
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle

@Composable
internal fun HomeConfigProfileSheet(
    names: List<String>,
    selectedName: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    show: Boolean = true,
) {
    ChargeBottomSheet(
        title = t("android.home.profile.sheet_title"),
        show = show,
        onDismissRequest = onDismiss,
    ) {
        Text(
            text = t("android.home.profile.sheet_hint"),
            style = if (LocalUiStyle.current == UiStyle.Material) {
                MaterialTheme.typography.bodyMedium
            } else {
                ChargeTheme.typography.caption
            },
            color = if (LocalUiStyle.current == UiStyle.Material) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                ChargeTheme.colors.muted
            },
        )
        if (names.isEmpty()) {
            Text(
                text = t("android.home.profile.empty"),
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
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            ChargeSection {
                Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
                    names.forEach { name ->
                        ChargeRadioRow(
                            title = name,
                            selected = name == selectedName,
                            summary = if (name == selectedName) t("android.home.profile.current") else null,
                            onClick = { onSelect(name) },
                        )
                    }
                }
            }
        }
    }
}
