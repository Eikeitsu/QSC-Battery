package com.qsc.battery.ui.design.charge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.theme.LocalUiStyle
import com.qsc.battery.ui.theme.UiStyle
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * 统一底部抽屉：Material 3 使用 ModalBottomSheet，HyperOS 使用 WindowBottomSheet。
 * HyperOS 弹层必须保持组合，用 [show] 驱动进出场，避免提前移出导致闪退。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChargeBottomSheet(
    onDismissRequest: () -> Unit,
    title: String? = null,
    show: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalUiStyle.current == UiStyle.Miuix) {
        WindowBottomSheet(
            show = show,
            title = title,
            onDismissRequest = onDismissRequest,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
        return
    }
    if (!show) return
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}

/** %、°C、A 紧跟数值，其余单位空一格。 */
fun formatChargeValue(value: String, unit: String): String = when {
    unit.isBlank() -> value
    unit == "%" || unit == "°C" || unit == "A" -> value + unit
    else -> "$value $unit"
}

/**
 * 统一对话框：Material 3 使用 AlertDialog，HyperOS 使用 WindowDialog（底部/居中自适应弹窗）。
 */
@Composable
fun ChargeDialog(
    title: String,
    onDismissRequest: () -> Unit,
    summary: String? = null,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissText: String? = null,
    onDismissAction: (() -> Unit)? = null,
    show: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    if (LocalUiStyle.current == UiStyle.Miuix) {
        WindowDialog(
            show = show,
            title = title,
            summary = summary,
            onDismissRequest = onDismissRequest,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content?.invoke(this)
                if (confirmText != null || dismissText != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (dismissText != null) {
                            ChargeSecondaryButton(
                                text = dismissText,
                                equalHeight = true,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onDismissAction?.invoke() ?: onDismissRequest()
                                },
                            )
                        }
                        if (confirmText != null && onConfirm != null) {
                            ChargePrimaryButton(
                                text = confirmText,
                                modifier = Modifier.weight(1f),
                                onClick = onConfirm,
                            )
                        }
                    }
                }
            }
        }
        return
    }
    if (!show) return
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(text = title)
        },
        text = if (!summary.isNullOrBlank() || content != null) {
            {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!summary.isNullOrBlank()) {
                        Text(text = summary)
                    }
                    content?.invoke(this)
                }
            }
        } else {
            null
        },
        confirmButton = {
            if (confirmText != null && onConfirm != null) {
                ChargeTextAction(text = confirmText, onClick = onConfirm)
            }
        },
        dismissButton = if (dismissText != null) {
            {
                ChargeTextAction(
                    text = dismissText,
                    onClick = { onDismissAction?.invoke() ?: onDismissRequest() },
                )
            }
        } else {
            null
        },
    )
}

@Composable
fun ChargeEditSheet(
    title: String,
    value: String,
    unit: String = "",
    numeric: Boolean = true,
    step: Int? = null,
    hint: String? = null,
    show: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var draft by remember(value, show) { mutableStateOf(value) }
    ChargeBottomSheet(
        title = title,
        show = show,
        onDismissRequest = onDismiss,
    ) {
        if (!hint.isNullOrBlank()) {
            Text(
                text = hint,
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
        }
        if (numeric && step != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChargeSecondaryButton(
                    text = "−$step",
                    equalHeight = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val n = draft.toIntOrNull() ?: 0
                        // 大步长减到 0 为止，避免一步跨成负数
                        draft = (if (step > 1 && n >= 0) (n - step).coerceAtLeast(0) else n - step).toString()
                    },
                )
                Text(
                    text = formatChargeValue(draft, unit),
                    style = if (LocalUiStyle.current == UiStyle.Material) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        ChargeTheme.typography.headline
                    },
                    color = if (LocalUiStyle.current == UiStyle.Material) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        ChargeTheme.colors.ink
                    },
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                ChargeSecondaryButton(
                    text = "+$step",
                    equalHeight = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val n = draft.toIntOrNull() ?: 0
                        draft = (n + step).toString()
                    },
                )
            }
        }
        ChargeTextField(
            value = draft,
            onValueChange = { draft = it },
            suffix = unit.ifBlank { null },
            numeric = numeric,
        )
        Spacer(modifier = Modifier.height(4.dp))
        ChargePrimaryButton(
            text = t("android.common.confirm"),
            onClick = { onConfirm(draft.trim()) },
        )
    }
}
