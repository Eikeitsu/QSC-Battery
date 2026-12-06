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

    fun refreshMeta() {
        viewModelScope.launch {
            val st = container.statusRepository.load()
            val snap = checker.snapshot(st.modulePresent, container.root)
            val xp = XpRuntime.probe(container.appContext, container.root)
            val debugOn = container.root.exists(ModulePaths.DEBUG_ON)
            val consent = container.deviceReportRepository.isConsented()
            val preferred = container.deviceReportRepository.preferredSwitchPath().orEmpty()
            val hint = buildString {
                append(if (snap.root == PermStatus.Ok) "Root ✓  " else "Root ✗  ")
                append(if (snap.modulePresent) "模块 ✓  " else "模块 ✗  ")
                append(if (snap.notifications == PermStatus.Ok) "通知 ✓  " else "通知 ✗  ")
                append(
                    when (xp.level) {
                        XpRuntime.Level.Active -> "XP ✓"
                        XpRuntime.Level.Enabled -> "XP 已启用"
                        XpRuntime.Level.Framework -> "XP 未启用"
                        XpRuntime.Level.ManagerOnly -> "XP 管理器 ○"
                        else -> "XP ✗"
                    },
                )
            }
            _ui.update {
                it.copy(
                    permHint = hint,
                    xpStatus = xp,
                    debugOn = debugOn,
                    reportConsent = consent,
                    preferredPath = preferred,
                )
            }
        }
        // 推荐节点单独后台拉取，不阻塞主状态刷新；未同意上报或已有 preferred 时不查询
        viewModelScope.launch {
            val consent = container.deviceReportRepository.isConsented()
            val preferred = container.deviceReportRepository.preferredSwitchPath().orEmpty()
            val rec = if (consent && preferred.isBlank()) {
                container.deviceReportRepository.fetchRecommendedPreset()
            } else {
                null
            }
            _ui.update { it.copy(recommended = rec) }
        }
    }

    fun applyRecommended(onResult: suspend (String) -> Unit) {
        val rec = _ui.value.recommended ?: return
        viewModelScope.launch {
            val ok = container.deviceReportRepository.applyRecommendedPreset(rec)
            if (ok) {
                _ui.update { it.copy(recommended = null) }
                onResult("已写入推荐节点，请用 Action 测开关确认能停充")
                refreshMeta()
            } else {
                onResult("写入推荐节点失败")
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
                onResult(true, if (on) "已同意上报机型资料" else "已关闭自动上报")
            } else {
                onResult(false, "无法写入同意标记")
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
                onFailure = { onResult(it.message ?: "提交失败") },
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
                        .onSuccess { onResult("已打开分享：${file.name}") }
                        .onFailure { onResult("分享失败：${it.message ?: "未知错误"}") }
                },
                onFailure = { onResult("导出失败：${it.message ?: "未知错误"}") },
            )
        }
    }

    fun requestReOnboarding(onDone: suspend () -> Unit) {
        viewModelScope.launch {
            container.settingsRepository.setOnboardingDone(false)
            onDone()
        }
    }
}
