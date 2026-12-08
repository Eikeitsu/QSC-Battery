package com.qsc.battery.ui.more

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qsc.battery.BuildConfig
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.i18n.LocalI18nMessages
import com.qsc.battery.data.i18n.LocaleRepository
import com.qsc.battery.ui.AppViewModelFactory
import com.qsc.battery.ui.design.charge.ChargeDivider
import com.qsc.battery.ui.design.charge.ChargeListRow
import com.qsc.battery.ui.design.charge.ChargeScreen
import com.qsc.battery.ui.design.charge.ChargeSection
import com.qsc.battery.ui.design.charge.ChargeTheme
import com.qsc.battery.ui.design.charge.ChargeToggleRow
import com.qsc.battery.ui.design.charge.ChargeTopBar
import com.qsc.battery.ui.util.LifecycleResumeEffect
import com.qsc.battery.xposed.XpRuntime
import kotlinx.coroutines.launch

/** 与 WebUI LINKS.bugReport、仓库 bug_report.yml 模板保持一致 */
private const val BUG_REPORT_URL =
    "https://github.com/Eikeitsu/QSC-Battery/issues/new?template=bug_report.yml"

@Composable
fun MoreScreen(
    container: AppContainer,
    onOpenAppearance: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenXp: () -> Unit,
    snackbar: SnackbarHostState,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messages = LocalI18nMessages.current
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = messages.t(key, replacements)
    val factory = remember(container) { AppViewModelFactory(container) }
    val vm: MoreViewModel = viewModel(factory = factory)
    val ui by vm.ui.collectAsStateWithLifecycle()
    val languageSelection by container.localeRepository.selection.collectAsStateWithLifecycle()
    var tileSheet by remember { mutableStateOf(false) }
    var languageDialog by remember { mutableStateOf(false) }
    var consentDialog by remember { mutableStateOf(false) }
    var adaptConfirmDialog by remember { mutableStateOf(false) }
    var recommendConfirmDialog by remember { mutableStateOf(false) }
    var bugReportDialog by remember { mutableStateOf(false) }
    var pendingReportKind by remember { mutableStateOf<String?>(null) }

    LifecycleResumeEffect { vm.refreshMeta() }

    val permHint = ui.permHint
    val xpStatus = ui.xpStatus

    ChargeScreen(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            ChargeTopBar(
                title = t("android.more.title"),
                subtitle = "v${BuildConfig.VERSION_NAME}",
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(ChargeTheme.dimens.sectionGap),
        ) {
            val chips = buildList {
                add(Triple(if (ui.rootOk) "Root ✓" else "Root ✗", ui.rootOk, false))
                add(
                    Triple(
                        if (ui.modulePresent) {
                            t("android.more.status.module_chip_ok")
                        } else {
                            t("android.more.status.module_chip_missing")
                        },
                        ui.modulePresent,
                        false,
                    ),
                )
                add(
                    when (xpStatus?.level) {
                        XpRuntime.Level.Active ->
                            Triple(t("android.more.status.xp_active"), true, false)

                        XpRuntime.Level.Enabled ->
                            Triple(t("android.more.status.xp_enabled"), true, false)

                        XpRuntime.Level.Framework ->
                            Triple(t("android.more.status.xp_disabled"), false, true)

                        XpRuntime.Level.ManagerOnly ->
                            Triple(t("android.more.status.xp_manager_only"), false, true)

                        else -> Triple(t("android.more.status.xp_missing"), false, false)
                    },
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                chips.forEach { (chip, ok, warn) ->
                    val tone = when {
                        ok -> ChargeTheme.colors.accent
                        warn -> ChargeTheme.colors.accent
                        else -> ChargeTheme.colors.danger
                    }
                    val fill = when {
                        ok -> ChargeTheme.colors.accent.copy(alpha = 0.16f)
                        warn -> ChargeTheme.colors.accent.copy(alpha = 0.10f)
                        else -> ChargeTheme.colors.danger.copy(alpha = 0.12f)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = fill,
                        border = BorderStroke(1.dp, tone.copy(alpha = if (ok) 0.55f else 0.40f)),
                    ) {
                        Text(
                            text = chip,
                            style = ChargeTheme.typography.caption,
                            color = if (ok || warn) tone else ChargeTheme.colors.danger,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            ChargeSection(title = t("android.language.section")) {
                ChargeListRow(
                    title = t("android.language.title"),
                    summary = when (languageSelection) {
                        LocaleRepository.DEFAULT_LOCALE -> t("android.language.zh_cn")
                        LocaleRepository.ENGLISH_LOCALE -> t("android.language.en_us")
                        else -> t("android.language.system")
                    },
                    onClick = { languageDialog = true },
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.language.refresh"),
                    summary = t("android.language.refresh_summary"),
                    onClick = {
                        scope.launch {
                            val ok = container.localeRepository.refreshLanguagePack()
                            snackbar.showSnackbar(
                                container.localeRepository.messages.value.t(
                                    if (ok) {
                                        "android.language.refresh_success"
                                    } else {
                                        "android.language.refresh_failed"
                                    },
                                ),
                            )
                        }
                    },
                )
            }

            ChargeSection(title = t("android.more.toolbox")) {
                ChargeListRow(
                    title = t("android.more.appearance"),
                    summary = t("android.more.appearance_summary"),
                    onClick = onOpenAppearance,
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.updates"),
                    summary = t("android.more.updates_summary"),
                    onClick = onOpenUpdates,
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.profiles"),
                    summary = t("android.more.profiles_summary"),
                    onClick = onOpenProfiles,
                )
            }

            ChargeSection(title = t("android.more.device_db.section")) {
                ChargeToggleRow(
                    title = t("android.more.device_db.consent"),
                    checked = ui.reportConsent,
                    summary = t("android.more.device_db.consent_summary"),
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
                    ChargeDivider()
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
                        onClick = { recommendConfirmDialog = true },
                    )
                }
                ChargeDivider()
                ChargeListRow(
                    title = t(
                        if (ui.adaptBusy) {
                            "android.more.device_db.adapt_submitting"
                        } else {
                            "android.more.device_db.adapt_submit"
                        },
                    ),
                    summary = if (ui.preferredPath.isNotBlank()) {
                        t(
                            "android.more.device_db.adapt_ready",
                            mapOf("path" to ui.preferredPath),
                        )
                    } else {
                        t("android.more.device_db.adapt_missing")
                    },
                    onClick = {
                        if (ui.anyReportBusy) return@ChargeListRow
                        adaptConfirmDialog = true
                    },
                )
                ChargeDivider()
                ChargeListRow(
                    title = t(
                        if (ui.reportBusy) {
                            "android.more.device_db.report_submitting"
                        } else {
                            "android.more.device_db.report_submit"
                        },
                    ),
                    summary = t("android.more.device_db.report_summary"),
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
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.device_db.bug_report"),
                    summary = t("android.more.device_db.bug_report_summary"),
                    onClick = { bugReportDialog = true },
                )
            }

            ChargeSection(title = t("android.more.diagnostics.section")) {
                ChargeToggleRow(
                    title = t("android.more.diagnostics.debug_log"),
                    checked = ui.debugOn,
                    summary = t("android.more.diagnostics.debug_log_summary"),
                    onCheckedChange = { vm.setDebugOn(it) },
                )
                ChargeDivider()
                ChargeListRow(
                    title = t(
                        if (ui.exporting) {
                            "android.more.diagnostics.exporting"
                        } else {
                            "android.more.diagnostics.export"
                        },
                    ),
                    summary = t("android.more.diagnostics.export_summary"),
                    onClick = {
                        if (!ui.exporting) {
                            vm.exportLogs { snackbar.showSnackbar(it) }
                        }
                    },
                )
            }

            ChargeSection(title = t("android.more.permissions.section")) {
                ChargeListRow(
                    title = t("android.more.permissions.redetect"),
                    summary = permHint.ifBlank { t("android.more.permissions.summary") },
                    onClick = {
                        vm.requestReOnboarding {
                            snackbar.showSnackbar(t("android.more.permissions.onboarding_reset"))
                        }
                    },
                )
                ChargeDivider()
                ChargeListRow(
                    title = "LSPosed / XP",
                    summary = xpStatus?.detail
                        ?: t("android.more.permissions.xp_summary"),
                    onClick = onOpenXp,
                )
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.permissions.tiles"),
                    summary = t("android.more.permissions.tiles_summary"),
                    onClick = { tileSheet = true },
                )
            }

            ChargeSection(title = t("android.more.about")) {
                ChargeListRow(
                    title = t("android.more.version"),
                    value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                )
                ChargeDivider()
                ChargeListRow(title = t("android.more.package_name"), summary = BuildConfig.APPLICATION_ID)
                ChargeDivider()
                ChargeListRow(title = t("android.more.module_id"), value = BuildConfig.MODULE_ID)
                ChargeDivider()
                ChargeListRow(
                    title = t("android.more.description"),
                    summary = t("android.more.description_summary"),
                )
            }
        }
    }

    if (languageDialog) {
        fun selectLanguage(selection: String) {
            languageDialog = false
            scope.launch {
                val moduleWritten = container.localeRepository.setLocale(selection)
                val message = if (moduleWritten) {
                    container.localeRepository.messages.value.t("android.language.saved")
                } else {
                    container.localeRepository.messages.value.t("android.language.module_write_failed")
                }
                snackbar.showSnackbar(message)
            }
        }
        AlertDialog(
            onDismissRequest = { languageDialog = false },
            title = { Text(t("android.language.title")) },
            text = {
                Column {
                    TextButton(onClick = { selectLanguage(LocaleRepository.SYSTEM_LOCALE) }) {
                        Text(t("android.language.system"))
                    }
                    TextButton(onClick = { selectLanguage(LocaleRepository.DEFAULT_LOCALE) }) {
                        Text(t("android.language.zh_cn"))
                    }
                    TextButton(onClick = { selectLanguage(LocaleRepository.ENGLISH_LOCALE) }) {
                        Text(t("android.language.en_us"))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { languageDialog = false }) {
                    Text(t("android.common.cancel"))
                }
            },
        )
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
                        t(
                            "android.more.dialog.adapt_body",
                            mapOf("path" to ui.preferredPath),
                        )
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
            text = {
                Text(
                    t("android.more.dialog.bug_report_body"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        bugReportDialog = false
                        val ok = runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(BUG_REPORT_URL)),
                            )
                        }.isSuccess
                        if (!ok) {
                            scope.launch {
                                snackbar.showSnackbar(
                                    t("android.more.dialog.browser_failed"),
                                )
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
            text = {
                Text(t("android.more.dialog.consent_body"))
            },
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

    if (tileSheet) {
        AlertDialog(
            onDismissRequest = { tileSheet = false },
            title = { Text(t("android.more.permissions.tiles")) },
            text = {
                Text(t("android.more.dialog.tiles_body"))
            },
            confirmButton = {
                TextButton(onClick = { tileSheet = false }) {
                    Text(t("android.common.got_it"))
                }
            },
        )
    }
}
