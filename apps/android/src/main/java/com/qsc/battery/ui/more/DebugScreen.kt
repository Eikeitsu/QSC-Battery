package com.qsc.battery.ui.more

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.BuildConfig
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.ChargeChipTone
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeIconButton
import com.qsc.battery.ui.design.charge.ChargeLargeTopBarPage
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeStatusChip
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.util.LifecycleResumeEffect
import kotlinx.coroutines.launch

private const val BUG_REPORT_URL =
    "https://github.com/Eikeitsu/QSC-Battery/issues/new?template=bug_report.yml"

@Composable
fun DebugScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenXp: () -> Unit,
    onOpenLogs: () -> Unit,
    snackbar: SnackbarHostState,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messages = LocalI18nMessages.current
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)
    val factory = remember(container) { AppViewModelFactory(container) }
    val vm: MoreViewModel = viewModel(factory = factory)
    val ui by vm.ui.collectAsStateWithLifecycle()

    var consentDialog by remember { mutableStateOf(false) }
    var adaptConfirmDialog by remember { mutableStateOf(false) }
    var recommendConfirmDialog by remember { mutableStateOf(false) }
    var bugReportDialog by remember { mutableStateOf(false) }
    var pendingReportKind by remember { mutableStateOf<String?>(null) }

    LifecycleResumeEffect { vm.refreshMeta() }

    ChargeLargeTopBarPage(
        title = t("android.more.debug_page.title"),
        subtitle = "${Build.MANUFACTURER} ${Build.MODEL} · SDK ${Build.VERSION.SDK_INT}",
        onBack = onBack,
        actions = {
            ChargeIconButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = t("android.home.refresh"),
                onClick = { vm.refreshMeta() },
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ChargeTheme.dimens.pageHorizontal)
                .padding(
                    top = ChargeTheme.dimens.pageContentTop,
                    bottom = ChargeTheme.dimens.bottomBarContentGap,
                ),
            verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
        ) {
            // 1. Root 与运行环境
            ChargeSection(title = t("android.more.debug_page.root_section")) {
                ChargeListRow(
                    title = t("android.more.debug_page.root_status"),
                    summary = ui.rootEnv.ifBlank { t("android.common.unknown") },
                    leadingIcon = Icons.Outlined.Security,
                    trailing = {
                        ChargeStatusChip(
                            text = if (ui.rootOk) "Root ✓" else "Root ✗",
                            tone = if (ui.rootOk) ChargeChipTone.Ok else ChargeChipTone.Warn,
                        )
                    },
                    onClick = {
                        vm.retryRootNow { ok ->
                            snackbar.showSnackbar(
                                t(
                                    if (ok) {
                                        "android.onboarding.granted"
                                    } else {
                                        "android.onboarding.root_missing"
                                    },
                                ),
                            )
                        }
                    },
                )
                ChargeDivider(insetStart = 72.dp)
                ChargeListRow(
                    title = t("android.more.debug_page.su_paths"),
                    summary = ui.suPaths.ifBlank { "none" },
                    leadingIcon = Icons.Outlined.Terminal,
                    monoSummary = true,
                )
                if (ui.rootDiagRaw.isNotBlank()) {
                    ChargeDivider(insetStart = 72.dp)
                    ChargeListRow(
                        title = t("android.more.debug_page.root_diag_raw"),
                        summary = ui.rootDiagRaw,
                        leadingIcon = Icons.Outlined.Description,
                        monoSummary = true,
                    )
                }
                ChargeDivider(insetStart = 72.dp)
                ChargeListRow(
                    title = t("android.more.debug_page.copy_env"),
                    summary = t("android.more.debug_page.copy_env_summary"),
                    leadingIcon = Icons.Outlined.ContentCopy,
                    onClick = {
                        val summary = buildString {
                            appendLine("app=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                            appendLine("device=${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
                            appendLine("rootOk=${ui.rootOk} env=${ui.rootEnv}")
                            appendLine("suPaths=${ui.suPaths}")
                            if (ui.rootDiagRaw.isNotBlank()) appendLine("rootDiag=${ui.rootDiagRaw}")
                            appendLine("modulePresent=${ui.modulePresent} preferred=${ui.preferredPath}")
                            appendLine("xp=${ui.xpStatus?.level} detail=${ui.xpStatus?.detail.orEmpty()}")
                        }
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("QSC-Diag", summary))
                        scope.launch {
                            snackbar.showSnackbar(t("android.more.debug_page.copied"))
                        }
                    },
                )
            }

            // 2. 作用域与节点
            ChargeSection(title = t("android.more.debug_page.scope_section")) {
                ChargeListRow(
                    title = "LSPosed / XP",
                    summary = ui.xpStatus?.detail ?: t("android.more.permissions.xp_summary"),
                    leadingIcon = Icons.Outlined.Extension,
                    onClick = onOpenXp,
                )
                ChargeDivider(insetStart = 72.dp)
                ChargeListRow(
                    title = t("android.more.debug_page.preferred_node"),
                    summary = ui.preferredPath.ifBlank { t("android.more.device_db.adapt_missing") },
                    leadingIcon = Icons.Outlined.Memory,
                    monoSummary = ui.preferredPath.isNotBlank(),
                )
            }

            // 3. 日志与抓包
            ChargeSection(title = t("android.more.diagnostics.section")) {
                ChargeToggleRow(
                    title = t("android.more.diagnostics.debug_log"),
                    checked = ui.debugOn,
                    summary = t("android.more.diagnostics.debug_log_summary"),
                    leadingIcon = Icons.Outlined.BugReport,
                    onCheckedChange = { vm.setDebugOn(it) },
                )
                ChargeDivider(insetStart = 72.dp)
                ChargeListRow(
                    title = t(
                        if (ui.exporting) {
                            "android.more.diagnostics.exporting"
                        } else {
                            "android.more.diagnostics.export"
                        },
                    ),
                    summary = t("android.more.diagnostics.export_summary"),
                    leadingIcon = Icons.Outlined.FileDownload,
                    onClick = {
                        if (!ui.exporting) {
                            vm.exportLogs { snackbar.showSnackbar(it) }
                        }
                    },
                )
                ChargeDivider(insetStart = 72.dp)
                ChargeListRow(
                    title = t("android.more.debug_page.open_logs"),
                    summary = t("android.more.debug_page.open_logs_summary"),
                    leadingIcon = Icons.Outlined.Description,
                    onClick = onOpenLogs,
                )
            }

            // 4. 设备数据库与问题反馈
            ChargeSection(title = t("android.more.device_db.section")) {
                ChargeToggleRow(
                    title = t("android.more.device_db.consent"),
                    checked = ui.reportConsent,
                    summary = t("android.more.device_db.consent_summary"),
                    leadingIcon = Icons.Outlined.PrivacyTip,
                    onCheckedChange = { on ->
                        if (on && !ui.reportConsent) {
                            consentDialog = true
                            pendingReportKind = null
                        } else {
                            vm.setReportConsent(on) { _, msg -> snackbar.showSnackbar(msg) }
                        }
                    },
                )
                ui.recommended?.let { rec ->
                    ChargeDivider(insetStart = 72.dp)
                    ChargeListRow(
                        title = t("android.more.device_db.apply_recommendation"),
                        summary = t(
                            "android.more.device_db.recommendation_summary",
                            mapOf(
                                "name" to rec.name,
                                "count" to rec.sampleCount,
                                "path" to rec.preferredSwitch,
                            ),
                        ),
                        leadingIcon = Icons.Outlined.AutoAwesome,
                        onClick = { recommendConfirmDialog = true },
                    )
                }
                ChargeDivider(insetStart = 72.dp)
                ChargeListRow(
                    title = t(
                        if (ui.adaptBusy) {
                            "android.more.device_db.adapt_submitting"
                        } else {
                            "android.more.device_db.adapt_submit"
                        },
                    ),
                    summary = if (ui.preferredPath.isNotBlank()) {
                        t("android.more.device_db.adapt_ready", mapOf("path" to ui.preferredPath))
                    } else {
                        t("android.more.device_db.adapt_missing")
                    },
                    leadingIcon = Icons.Outlined.CloudUpload,
                    onClick = {
                        if (ui.anyReportBusy) return@ChargeListRow
                        adaptConfirmDialog = true
                    },
                )
                ChargeDivider(insetStart = 72.dp)
                ChargeListRow(
                    title = t(
                        if (ui.reportBusy) {
                            "android.more.device_db.report_submitting"
                        } else {
                            "android.more.device_db.report_submit"
                        },
                    ),
                    summary = t("android.more.device_db.report_summary"),
                    leadingIcon = Icons.Outlined.PhoneAndroid,
                    onClick = {
                        if (ui.anyReportBusy) return@ChargeListRow
                        if (!ui.reportConsent) {
                            pendingReportKind = "device-report"
                            consentDialog = true
                        } else {
                            vm.submitDeviceReport("device-report") {
                                snackbar.showSnackbar(it)
                            }
                        }
                    },
                )
                ChargeDivider(insetStart = 72.dp)
                ChargeListRow(
                    title = t("android.more.device_db.bug_report"),
                    summary = t("android.more.device_db.bug_report_summary"),
                    leadingIcon = Icons.Outlined.BugReport,
                    onClick = { bugReportDialog = true },
                )
            }
        }
    }

    val recommended = ui.recommended
    if (recommendConfirmDialog && recommended != null) {
        AlertDialog(
            onDismissRequest = { recommendConfirmDialog = false },
            title = { Text(t("android.more.dialog.recommend_title")) },
            text = {
                Text(
                    t(
                        "android.more.dialog.recommend_body",
                        mapOf(
                            "path" to recommended.preferredSwitch,
                            "start" to recommended.start,
                            "stop" to recommended.stop,
                        ),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        recommendConfirmDialog = false
                        vm.applyRecommended { snackbar.showSnackbar(it) }
                    },
                ) { Text(t("android.common.apply")) }
            },
            dismissButton = {
                TextButton(onClick = { recommendConfirmDialog = false }) {
                    Text(t("android.common.cancel"))
                }
            },
        )
    }

    if (adaptConfirmDialog) {
        val hasPref = ui.preferredPath.isNotBlank()
        AlertDialog(
            onDismissRequest = { adaptConfirmDialog = false },
            title = {
                Text(
                    t(
                        if (hasPref) {
                            "android.more.dialog.adapt_title"
                        } else {
                            "android.more.dialog.adapt_help_title"
                        },
                    ),
                )
            },
            text = {
                Text(
                    if (hasPref) {
                        t("android.more.dialog.adapt_body", mapOf("path" to ui.preferredPath))
                    } else {
                        t("android.more.dialog.adapt_help_body")
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        adaptConfirmDialog = false
                        vm.submitDeviceReport("device-adapt") {
                            snackbar.showSnackbar(it)
                            vm.refreshMeta()
                        }
                    },
                ) {
                    Text(
                        t(
                            if (hasPref) {
                                "android.common.submit"
                            } else {
                                "android.more.dialog.submit_anyway"
                            },
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { adaptConfirmDialog = false }) {
                    Text(t("android.common.cancel"))
                }
            },
        )
    }

    if (bugReportDialog) {
        AlertDialog(
            onDismissRequest = { bugReportDialog = false },
            title = { Text(t("android.more.device_db.bug_report")) },
            text = { Text(t("android.more.dialog.bug_report_body")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        bugReportDialog = false
                        val ok = runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BUG_REPORT_URL)))
                        }.isSuccess
                        if (!ok) {
                            scope.launch {
                                snackbar.showSnackbar(t("android.more.dialog.browser_failed"))
                            }
                        }
                    },
                ) { Text(t("android.more.dialog.open_github")) }
            },
            dismissButton = {
                TextButton(onClick = { bugReportDialog = false }) {
                    Text(t("android.common.cancel"))
                }
            },
        )
    }

    if (consentDialog) {
        AlertDialog(
            onDismissRequest = {
                consentDialog = false
                pendingReportKind = null
            },
            title = { Text(t("android.more.dialog.consent_title")) },
            text = { Text(t("android.more.dialog.consent_body")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        consentDialog = false
                        val kind = pendingReportKind
                        pendingReportKind = null
                        vm.setReportConsent(true) { ok, msg ->
                            if (!ok) {
                                snackbar.showSnackbar(msg)
                                return@setReportConsent
                            }
                            if (kind != null) {
                                vm.submitDeviceReport(kind) { snackbar.showSnackbar(it) }
                            } else {
                                snackbar.showSnackbar(msg)
                            }
                        }
                    },
                ) { Text(t("android.common.agree")) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        consentDialog = false
                        pendingReportKind = null
                    },
                ) { Text(t("android.common.cancel")) }
            },
        )
    }
}
