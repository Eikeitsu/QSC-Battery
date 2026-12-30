package com.qsc.battery.ui.more

import androidx.compose.runtime.Composable
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.UpdateCheckResult
import com.qsc.battery.ui.design.charge.ChargeDialog
import com.qsc.battery.update.UpdateTarget

@Composable
internal fun UpdateCiConfirmDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    ChargeDialog(
        show = visible,
        title = t("android.updates.ci_title"),
        summary = t("android.updates.ci_body"),
        onDismissRequest = onDismiss,
        confirmText = t("android.updates.confirm_switch"),
        onConfirm = onConfirm,
        dismissText = t("android.common.cancel"),
    )
}

@Composable
internal fun UpdateSwitchConfirmDialog(
    target: UpdateTarget?,
    result: UpdateCheckResult?,
    onDismiss: () -> Unit,
    onConfirm: (UpdateTarget, UpdateCheckResult?) -> Unit,
) {
    val r = result
    val summary = when (target) {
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

        null -> ""
    }
    ChargeDialog(
        show = target != null,
        title = t("android.updates.switch_back_title"),
        summary = summary,
        onDismissRequest = onDismiss,
        confirmText = t("android.updates.confirm_switch"),
        onConfirm = { if (target != null) onConfirm(target, r) },
        dismissText = t("android.common.cancel"),
    )
}
