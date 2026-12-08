package com.qsc.battery.ui.more

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.UpdateCheckResult
import com.qsc.battery.update.UpdateTarget

@Composable
internal fun UpdateCiConfirmDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("android.updates.ci_title")) },
        text = {
            Text(t("android.updates.ci_body"))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(t("android.updates.confirm_switch")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t("android.common.cancel")) }
        },
    )
}

@Composable
internal fun UpdateSwitchConfirmDialog(
    target: UpdateTarget?,
    result: UpdateCheckResult?,
    onDismiss: () -> Unit,
    onConfirm: (UpdateTarget, UpdateCheckResult?) -> Unit,
) {
    if (target == null) return
    val r = result
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("android.updates.switch_back_title")) },
        text = {
            Text(
                when (target) {
                    UpdateTarget.Daemon ->
                        t(
                            "android.updates.switch_daemon_body",
                            mapOf("version" to (r?.daemonRemote?.version ?: "--")),
                        )

                    UpdateTarget.Module ->
                        t(
                            "android.updates.switch_module_body",
                            mapOf("version" to (r?.moduleRemote?.version ?: "--")),
                        )

                    UpdateTarget.App ->
                        t(
                            "android.updates.switch_app_body",
                            mapOf("version" to (r?.appRemote?.version ?: "--")),
                        )
                },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(target, r) }) {
                Text(t("android.updates.confirm_switch"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t("android.common.cancel")) }
        },
    )
}
