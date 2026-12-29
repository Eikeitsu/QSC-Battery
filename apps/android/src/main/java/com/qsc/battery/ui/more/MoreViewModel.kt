package com.qsc.battery.ui.more

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qsc.battery.core.ModulePaths
import com.qsc.battery.core.PermStatus
import com.qsc.battery.core.PermissionChecker
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.repo.RecommendedPreset
import com.qsc.battery.xposed.XpRuntime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MoreUiState(
    val permHint: String = "",
    val rootOk: Boolean = false,
    val rootEnv: String = "",
    val suPaths: String = "",
    val rootDiagRaw: String = "",
    val modulePresent: Boolean = false,
    val moduleVersion: String = "",
    val xpStatus: XpRuntime.Status? = null,
    val debugOn: Boolean = false,
    val exporting: Boolean = false,
    val reportConsent: Boolean = true,
    val adaptBusy: Boolean = false,
    val reportBusy: Boolean = false,
    /** 已测出的 preferred 路径；空表示还不能交适配 */
    val preferredPath: String = "",
    /** 远程已审核推荐节点（仅 preferred 为空且已同意上报时拉取；应用需用户确认） */
    val recommended: RecommendedPreset? = null,
) {
    val anyReportBusy: Boolean get() = adaptBusy || reportBusy
}

class MoreViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val checker = PermissionChecker(container.appContext)
    private val _ui = MutableStateFlow(MoreUiState())
    val ui: StateFlow<MoreUiState> = _ui.asStateFlow()

    private fun t(key: String, replacements: Map<String, Any?> = emptyMap()) =
        container.localeRepository.messages.value.t(key, replacements)

    fun refreshMeta() {
        viewModelScope.launch {
            val st = container.statusRepository.load()
            val rootOk = st.rootOk || container.root.cachedRootOk()
            val rootEnv = if (rootOk) {
                container.root.detectRootEnv(container.appContext)
            } else {
                container.root.findInstalledManager(container.appContext)?.name.orEmpty()
            }
            val suPaths = container.root.visibleSuPaths()
            val rootDiagRaw = container.root.lastDiagnostic()?.logSummary().orEmpty()
            _ui.update {
                it.copy(
                    rootOk = rootOk,
                    rootEnv = rootEnv,
                    suPaths = suPaths,
                    rootDiagRaw = rootDiagRaw,
                    modulePresent = st.modulePresent,
                    moduleVersion = st.version,
                )
            }
            val xp = if (rootOk || _ui.value.xpStatus == null) {
                XpRuntime.probe(
                    container.appContext,
                    container.root,
                    container.localeRepository.messages.value,
                )
            } else {
                _ui.value.xpStatus
            }
            val snap = checker.snapshot(st.modulePresent, container.root, xpOverride = xp)
            val debugOn = if (rootOk) container.root.exists(ModulePaths.DEBUG_ON) else false
            val consent = container.deviceReportRepository.isConsented()
            val preferred = container.deviceReportRepository.preferredSwitchPath().orEmpty()
            val hint = buildString {
                append(if (snap.root == PermStatus.Ok) "Root ✓  " else "Root ✗  ")
                append(
                    if (snap.modulePresent) {
                        t("android.more.status.module_ok")
                    } else {
                        t("android.more.status.module_missing")
                    },
                )
                append("  ")
                append(
                    if (snap.notifications == PermStatus.Ok) {
                        t("android.more.status.notifications_ok")
                    } else {
                        t("android.more.status.notifications_missing")
                    },
                )
                append("  ")
                append(
                    when (xp?.level) {
                        XpRuntime.Level.Active -> t("android.more.status.xp_active")
                        XpRuntime.Level.Enabled -> t("android.more.status.xp_enabled")
                        XpRuntime.Level.Framework -> t("android.more.status.xp_disabled")
                        XpRuntime.Level.ManagerOnly -> t("android.more.status.xp_manager")
                        else -> t("android.more.status.xp_missing")
                    },
                )
            }
            _ui.update {
                it.copy(
                    permHint = hint,
                    rootOk = snap.root == PermStatus.Ok,
                    modulePresent = snap.modulePresent,
                    moduleVersion = st.version,
                    xpStatus = xp,
                    debugOn = debugOn,
                    reportConsent = consent,
                    preferredPath = preferred,
                )
            }
            // 推荐节点单独后台拉取，不阻塞主状态刷新；复用上面已读出的 consent/preferred
            if (consent && preferred.isBlank()) {
                launch {
                    val rec = container.deviceReportRepository.fetchRecommendedPreset()
                    _ui.update { it.copy(recommended = rec) }
                }
            } else {
                _ui.update { it.copy(recommended = null) }
            }
        }
    }

    fun applyRecommended(onResult: suspend (String) -> Unit) {
        val rec = _ui.value.recommended ?: return
        viewModelScope.launch {
            val ok = container.deviceReportRepository.applyRecommendedPreset(rec)
            if (ok) {
                _ui.update { it.copy(recommended = null) }
                onResult(t("android.more.recommend_applied"))
                refreshMeta()
            } else {
                onResult(t("android.more.recommend_failed"))
            }
        }
    }

    fun setReportConsent(
        on: Boolean,
        onResult: suspend (ok: Boolean, message: String) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            val ok = container.deviceReportRepository.setConsent(on)
            if (ok) {
                _ui.update { it.copy(reportConsent = on) }
                onResult(
                    true,
                    if (on) t("android.more.consent_enabled") else t("android.more.consent_disabled"),
                )
            } else {
                onResult(false, t("android.more.consent_write_failed"))
            }
        }
    }

    fun submitDeviceReport(kind: String, onResult: suspend (String) -> Unit) {
        if (_ui.value.anyReportBusy) return
        val adapt = kind == "device-adapt"
        viewModelScope.launch {
            _ui.update {
                if (adapt) it.copy(adaptBusy = true) else it.copy(reportBusy = true)
            }
            val result = container.deviceReportRepository.submit(kind)
            _ui.update {
                if (adapt) it.copy(adaptBusy = false) else it.copy(reportBusy = false)
            }
            result.fold(
                onSuccess = { onResult(it) },
                onFailure = { onResult(it.message ?: t("android.more.submit_failed")) },
            )
        }
    }

    fun setDebugOn(enabled: Boolean) {
        viewModelScope.launch {
            val ok = if (enabled) {
                container.root.touch(ModulePaths.DEBUG_ON)
            } else {
                container.root.rm(ModulePaths.DEBUG_ON)
            }
            if (ok) {
                _ui.update { it.copy(debugOn = enabled) }
            }
        }
    }

    fun exportLogs(onResult: suspend (String) -> Unit) {
        if (_ui.value.exporting) return
        viewModelScope.launch {
            _ui.update { it.copy(exporting = true) }
            val result = container.logRepository.exportLogsZip()
            _ui.update { it.copy(exporting = false) }
            result.fold(
                onSuccess = { file ->
                    runCatching { container.logRepository.shareExportedLogs(file) }
                        .onSuccess {
                            onResult(t("android.more.share_opened", mapOf("name" to file.name)))
                        }
                        .onFailure {
                            onResult(
                                t(
                                    "android.more.share_failed",
                                    mapOf("error" to (it.message ?: t("android.common.unknown_error"))),
                                ),
                            )
                        }
                },
                onFailure = {
                    onResult(
                        t(
                            "android.more.export_failed",
                            mapOf("error" to (it.message ?: t("android.common.unknown_error"))),
                        ),
                    )
                },
            )
        }
    }

    fun requestReOnboarding(onDone: suspend () -> Unit) {
        viewModelScope.launch {
            container.settingsRepository.setOnboardingDone(false)
            onDone()
        }
    }

    fun retryRootNow(onDone: suspend (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = container.root.isRootAvailable(retry = true)
            refreshMeta()
            onDone(ok)
        }
    }
}
