package com.qsc.battery.ui.more

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qsc.battery.data.model.UpdateChannel
import com.qsc.battery.data.model.UpdateCheckResult
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTextAction
import com.qsc.battery.update.UpdateTarget
import com.qsc.battery.update.UpdateWork
import com.qsc.battery.update.UpdatesSession

@Composable
internal fun UpdateResultsSection(
    r: UpdateCheckResult,
    work: UpdateWork,
    busy: Boolean,
    actionError: String?,
    actionErrorTarget: UpdateTarget?,
    context: Context,
    session: UpdatesSession,
    onInstallModule: (zipUrl: String) -> Unit,
    onPendingSwitch: (UpdateTarget) -> Unit,
) {
    val stableHint = buildString {
        r.stableModuleNewer?.let {
            append(t("android.updates.module_version", mapOf("version" to it.version)))
        }
        r.stableAppNewer?.let {
            if (isNotEmpty()) append(" · ")
            append("APP ${it.version}")
        }
        r.stableDaemonNewer?.let {
            if (isNotEmpty()) append(" · ")
            append(t("android.updates.daemon_version", mapOf("version" to it.version)))
        }
    }
    if (stableHint.isNotEmpty()) {
        UpdateInlineNotice(
            text = t("android.updates.stable_available", mapOf("details" to stableHint)),
            tone = UpdateNoticeTone.Info,
            action = t("android.updates.switch_stable"),
            actionEnabled = !busy,
            onAction = { session.setChannel(UpdateChannel.Stable) },
        )
    }

    val switchHint = buildList {
        if (r.moduleCanSwitch) add(t("android.updates.module"))
        if (r.appCanSwitch) add("APP")
        if (r.daemonCanSwitch) add(t("android.updates.daemon"))
    }
    if (switchHint.isNotEmpty()) {
        UpdateInlineNotice(
            text = t(
                "android.updates.local_newer",
                mapOf("components" to switchHint.joinToString(t("android.common.list_separator_short"))),
            ),
            tone = UpdateNoticeTone.Info,
        )
    }

    ChargeSection(title = t("android.updates.components")) {
        UpdateProductRow(
            title = t("android.updates.module"),
            localText = r.moduleLocal?.version ?: t("android.common.not_installed"),
            remoteText = r.moduleRemote?.version ?: "--",
            chip = updateModuleChip(r),
            changelog = r.moduleRemote?.changelog,
            actionLabel = when {
                r.moduleLocal == null && UpdatesSession.canUpdateModule(r) -> t("android.common.install")
                UpdatesSession.isModuleSwitch(r) -> t("android.common.switch")
                UpdatesSession.canUpdateModule(r) -> t("android.common.update")
                else -> null
            },
            work = work,
            target = UpdateTarget.Module,
            actionsEnabled = !busy,
            onAction = {
                val url = r.moduleRemote?.zipUrl ?: return@UpdateProductRow
                if (UpdatesSession.isModuleSwitch(r)) {
                    onPendingSwitch(UpdateTarget.Module)
                } else {
                    onInstallModule(url)
                }
            },
            onOpenChangelog = { openUpdateChangelog(context, it) },
        )
        ChargeDivider()
        UpdateProductRow(
            title = "APP",
            localText = r.appLocalVersion,
            remoteText = r.appRemote?.version ?: "--",
            chip = updateAppChip(r),
            changelog = r.appRemote?.changelog,
            actionLabel = when {
                UpdatesSession.isAppSwitch(r) -> t("android.common.switch")
                UpdatesSession.canUpdateApp(r) -> t("android.common.update")
                else -> null
            },
            work = work,
            target = UpdateTarget.App,
            actionsEnabled = !busy,
            onAction = {
                if (UpdatesSession.isAppSwitch(r)) {
                    onPendingSwitch(UpdateTarget.App)
                } else {
                    session.updateTarget(UpdateTarget.App)
                }
            },
            onOpenChangelog = { openUpdateChangelog(context, it) },
        )
        ChargeDivider()
        UpdateProductRow(
            title = t(
                "android.updates.daemon_impl",
                mapOf("implementation" to if (r.daemonImpl == "c") "C" else "Rust"),
            ),
            localText = r.daemonLocalVersion ?: "--",
            remoteText = r.daemonRemote?.version ?: "--",
            chip = updateDaemonChip(r),
            changelog = r.daemonRemote?.changelog,
            actionLabel = when {
                UpdatesSession.isDaemonSwitch(r) -> t("android.common.switch")
                UpdatesSession.canUpdateDaemon(r) -> t("android.common.update")
                else -> null
            },
            work = work,
            target = UpdateTarget.Daemon,
            actionsEnabled = !busy,
            onAction = {
                if (UpdatesSession.isDaemonSwitch(r)) {
                    onPendingSwitch(UpdateTarget.Daemon)
                } else {
                    session.updateTarget(UpdateTarget.Daemon)
                }
            },
            onOpenChangelog = { openUpdateChangelog(context, it) },
            rowError = actionError?.takeIf {
                actionErrorTarget == UpdateTarget.Daemon && it.isNotBlank()
            },
        )
        if (UpdatesSession.updatableCount(r) >= 2) {
            ChargeDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                ChargeTextAction(
                    text = if (
                        r.moduleCanSwitch || r.appCanSwitch || r.daemonCanSwitch
                    ) {
                        t("android.updates.process_all")
                    } else {
                        t("android.updates.update_all")
                    },
                    enabled = !busy,
                    onClick = {
                        val moduleUrl = r.moduleRemote?.zipUrl
                        if (UpdatesSession.canUpdateModule(r) && !moduleUrl.isNullOrBlank()) {
                            if (UpdatesSession.isModuleSwitch(r)) {
                                onPendingSwitch(UpdateTarget.Module)
                            } else {
                                onInstallModule(moduleUrl)
                            }
                        } else {
                            session.updateAll()
                        }
                    },
                )
            }
        }
    }

    val pageErr = when {
        !r.error.isNullOrBlank() -> r.error

        actionErrorTarget == null && !actionError.isNullOrBlank() -> actionError

        actionErrorTarget != null &&
            actionErrorTarget != UpdateTarget.Daemon &&
            !actionError.isNullOrBlank() -> actionError

        else -> null
    }
    if (!pageErr.isNullOrBlank()) {
        UpdateInlineNotice(
            text = pageErr,
            tone = UpdateNoticeTone.Warn,
            action = t("android.common.retry"),
            actionEnabled = !busy,
            onAction = {
                session.clearActionError()
                session.refresh()
            },
        )
    }
}
