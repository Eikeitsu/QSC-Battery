package com.qsc.battery.ui.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.t
import com.qsc.battery.data.model.UpdateChannel
import com.qsc.battery.data.model.UpdateCheckResult
import com.qsc.battery.ui.design.charge.ChargeDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 冷启动后静默查一次正式版；有可升级项再弹窗。失败/已是最新不打扰。
 */
@Composable
fun StartupUpdatePrompt(
    container: AppContainer,
    onGoUpdates: () -> Unit,
) {
    var prompt by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        delay(900)
        val result = withContext(Dispatchers.IO) {
            runCatching {
                container.updateRepository.check(
                    statusRepo = container.statusRepository,
                    channel = UpdateChannel.Stable,
                    preferCdn = false,
                )
            }.getOrNull()
        } ?: return@LaunchedEffect
        if (!(result.moduleHasUpdate || result.appHasUpdate || result.daemonHasUpdate)) {
            return@LaunchedEffect
        }
        val fp = startupUpdateFingerprint(result)
        val snoozed = withContext(Dispatchers.IO) {
            container.settingsRepository.startupUpdateSnooze()
        }
        if (fp.isNotEmpty() && fp == snoozed) return@LaunchedEffect
        prompt = result
    }

    val r = prompt
    val showPrompt = r != null && !dismissed

    fun snoozeAndClose() {
        dismissed = true
        val fp = r?.let { startupUpdateFingerprint(it) }.orEmpty()
        if (fp.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            container.settingsRepository.setStartupUpdateSnooze(fp)
        }
    }

    if (r == null) return

    val body = buildString {
        append(t("android.updates.startup.body_intro"))
        append('\n')
        if (r.moduleHasUpdate) {
            val local = r.moduleLocal?.version?.ifBlank { null } ?: "--"
            val remote = r.moduleRemote?.version?.ifBlank { null } ?: "--"
            append(
                t(
                    "android.updates.startup.line_module",
                    mapOf("local" to local, "remote" to remote),
                ),
            )
            append('\n')
        }
        if (r.appHasUpdate) {
            val remote = r.appRemote?.version?.ifBlank { null } ?: "--"
            append(
                t(
                    "android.updates.startup.line_app",
                    mapOf("local" to r.appLocalVersion, "remote" to remote),
                ),
            )
            append('\n')
        }
        if (r.daemonHasUpdate) {
            val local = r.daemonLocalVersion?.ifBlank { null } ?: "--"
            val remote = r.daemonRemote?.version?.ifBlank { null } ?: "--"
            append(
                t(
                    "android.updates.startup.line_daemon",
                    mapOf("local" to local, "remote" to remote),
                ),
            )
            append('\n')
        }
        append('\n')
        append(t("android.updates.startup.body_footer"))
    }.trimEnd()

    ChargeDialog(
        show = showPrompt,
        title = t("android.updates.startup.title"),
        summary = body,
        onDismissRequest = { snoozeAndClose() },
        confirmText = t("android.updates.startup.go"),
        onConfirm = {
            snoozeAndClose()
            container.updatesSession.setChannel(UpdateChannel.Stable)
            onGoUpdates()
        },
        dismissText = t("android.updates.startup.later"),
        onDismissAction = { snoozeAndClose() },
    )
}

private fun startupUpdateFingerprint(r: UpdateCheckResult): String = buildString {
    if (r.moduleHasUpdate) append("m").append(r.moduleRemote?.versionCode ?: 0)
    if (r.appHasUpdate) append("a").append(r.appRemote?.versionCode ?: 0)
    if (r.daemonHasUpdate) append("d").append(r.daemonRemote?.versionCode ?: 0)
}
