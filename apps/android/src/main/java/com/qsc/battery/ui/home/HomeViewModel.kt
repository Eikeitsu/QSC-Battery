package com.qsc.battery.ui.home

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qsc.battery.core.RootManagerApp
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.model.ChargeEvent
import com.qsc.battery.data.model.StatusBundle
import com.qsc.battery.xposed.XpRuntime
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val status: StatusBundle = StatusBundle(),
    val conf: Map<String, String> = emptyMap(),
    val configProfiles: List<String> = emptyList(),
    val rootEnv: String = "",
    val managerApp: RootManagerApp? = null,
    val xpLevel: XpRuntime.Level? = null,
    val recentEvents: List<ChargeEvent> = emptyList(),
    val refreshing: Boolean = false,
    val pullRefreshing: Boolean = false,
    val bootstrapped: Boolean = false,
    val rootSettled: Boolean = false,
)

/**
 * 首页状态：只读 Magisk 状态/软开关，不触碰 XP 充电节点。
 */
class HomeViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val _ui = MutableStateFlow(HomeUiState())
    val ui: StateFlow<HomeUiState> = _ui.asStateFlow()

    suspend fun refresh(full: Boolean = false) {
        val firstLoad = !_ui.value.bootstrapped
        if (full) _ui.update { it.copy(refreshing = true) }
        try {
            val next = container.statusRepository.load()
            val manager = container.root.findInstalledManager(container.appContext)
            _ui.update {
                it.copy(
                    status = next,
                    managerApp = manager,
                    rootSettled = true,
                    bootstrapped = true,
                )
            }
            coroutineScope {
                val envDef = async {
                    if (full || firstLoad || _ui.value.rootEnv.isBlank()) {
                        container.root.detectRootEnv(container.appContext)
                    } else {
                        _ui.value.rootEnv
                    }
                }
                val xpDef = async {
                    if (full || firstLoad) {
                        runCatching {
                            XpRuntime.probe(
                                container.appContext,
                                container.root,
                                container.localeRepository.messages.value,
                            ).level
                        }.getOrNull()
                    } else {
                        _ui.value.xpLevel
                    }
                }
                val confDef = async {
                    if ((full || firstLoad || next.modulePresent) && next.modulePresent) {
                        container.configRepository.loadConf()
                    } else {
                        _ui.value.conf
                    }
                }
                val profilesDef = async {
                    if ((full || firstLoad || next.modulePresent) && next.modulePresent) {
                        container.profilesRepository.listNames()
                    } else {
                        _ui.value.configProfiles
                    }
                }
                val eventsDef = async {
                    if ((full || firstLoad) && next.modulePresent) {
                        runCatching {
                            container.logRepository.loadEvents(maxLines = 20).take(RECENT_EVENTS)
                        }.getOrDefault(_ui.value.recentEvents)
                    } else {
                        _ui.value.recentEvents
                    }
                }
                _ui.update {
                    it.copy(
                        conf = confDef.await(),
                        configProfiles = profilesDef.await(),
                        recentEvents = eventsDef.await(),
                        rootEnv = envDef.await(),
                        xpLevel = xpDef.await(),
                    )
                }
            }
        } finally {
            if (full) _ui.update { it.copy(refreshing = false) }
        }
    }

    /** 首页一键重新申请 Root 并全量刷新。 */
    fun retryRoot() {
        if (_ui.value.refreshing) return
        viewModelScope.launch {
            _ui.update { it.copy(refreshing = true) }
            try {
                container.root.isRootAvailable(retry = true)
                refresh(full = true)
            } finally {
                _ui.update { it.copy(refreshing = false) }
            }
        }
    }

    fun setModuleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            // Magisk soft switch only — APP never writes charge nodes
            container.statusRepository.setModuleEnabled(enabled)
            refresh(full = false)
        }
    }

    /** 应用「我的 → 配置档」里保存的档位 */
    fun applyConfigProfile(name: String) {
        viewModelScope.launch {
            val ok = container.profilesRepository.applyProfile(name, container.configRepository)
            if (ok) {
                container.settingsRepository.setActiveConfigProfile(name)
                refresh(full = true)
            }
        }
    }

    fun refreshAsync(full: Boolean = true) {
        viewModelScope.launch { refresh(full = full) }
    }

    /** 下拉刷新：独立的状态位，避免定时轮询也把下拉指示器拉出来。 */
    fun pullRefresh(onDone: () -> Unit = {}) {
        if (_ui.value.pullRefreshing) return
        viewModelScope.launch {
            _ui.update { it.copy(pullRefreshing = true) }
            val started = SystemClock.elapsedRealtime()
            try {
                refresh(full = true)
                // 刷新过快时指示器一闪而过，保留一个最短展示时间
                val spent = SystemClock.elapsedRealtime() - started
                if (spent < PULL_MIN_VISIBLE_MS) delay(PULL_MIN_VISIBLE_MS - spent)
            } finally {
                _ui.update { it.copy(pullRefreshing = false) }
            }
            onDone()
        }
    }

    private companion object {
        const val PULL_MIN_VISIBLE_MS = 450L
        const val RECENT_EVENTS = 3
    }
}
