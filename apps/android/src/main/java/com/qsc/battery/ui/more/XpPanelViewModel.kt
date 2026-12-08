package com.qsc.battery.ui.more

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qsc.battery.data.AppContainer
import com.qsc.battery.xposed.XpRuntime
import com.qsc.battery.xposed.XpServiceHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class XpPanelUiState(
    val status: XpRuntime.Status? = null,
    val toggles: XpServiceHolder.ToggleState = XpServiceHolder.ToggleState(
        wakeEnabled = true,
        xpOff = false,
        verboseLog = false,
    ),
    val busy: Boolean = false,
    val message: String? = null,
)

/**
 * XP 面板：仅 LSPosed 作用域/开关与诊断。
 * 不停充、不写充电节点（Magisk 独占）。
 */
class XpPanelViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val _ui = MutableStateFlow(XpPanelUiState())
    val ui: StateFlow<XpPanelUiState> = _ui.asStateFlow()

    private fun t(key: String, replacements: Map<String, Any?> = emptyMap()) =
        container.localeRepository.messages.value.t(key, replacements)

    private fun messages() = container.localeRepository.messages.value

    fun refresh() {
        viewModelScope.launch {
            val status = XpRuntime.probe(container.appContext, container.root, messages())
            val toggles = XpServiceHolder.readToggleState(container.root)
            _ui.update { it.copy(status = status, toggles = toggles) }
        }
    }

    fun requestSystemScope() {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            val msg = XpServiceHolder.requestSystemScope(messages())
                ?: t("android.xp.service_disconnected")
            refreshBlocking()
            _ui.update { it.copy(busy = false, message = msg) }
        }
    }

    fun setWakeEnabled(on: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            XpServiceHolder.setWakeEnabled(on, container.root)
            refreshBlocking()
            _ui.update {
                it.copy(
                    busy = false,
                    message = t(if (on) "android.xp.msg.wake_on" else "android.xp.msg.wake_off"),
                )
            }
        }
    }

    fun setXpOff(on: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            XpServiceHolder.setXpOff(on, container.root)
            refreshBlocking()
            _ui.update {
                it.copy(
                    busy = false,
                    message = t(
                        if (on) "android.xp.msg.soft_off_on" else "android.xp.msg.soft_off_off",
                    ),
                )
            }
        }
    }

    fun setVerboseLog(on: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            XpServiceHolder.setVerboseLog(on, container.root)
            refreshBlocking()
            _ui.update { it.copy(busy = false) }
        }
    }

    fun setScreenEdge(on: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            XpServiceHolder.setScreenEdge(on, container.root)
            refreshBlocking()
            _ui.update {
                it.copy(
                    busy = false,
                    message = t(
                        if (on) {
                            "android.xp.msg.screen_edge_on"
                        } else {
                            "android.xp.msg.screen_edge_off"
                        },
                    ),
                )
            }
        }
    }

    fun setDozeEdge(on: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            XpServiceHolder.setDozeEdge(on, container.root)
            refreshBlocking()
            _ui.update {
                it.copy(
                    busy = false,
                    message = t(
                        if (on) "android.xp.msg.doze_edge_on" else "android.xp.msg.doze_edge_off",
                    ),
                )
            }
        }
    }

    fun setBcastEdge(on: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            XpServiceHolder.setBcastEdge(on, container.root)
            refreshBlocking()
            _ui.update {
                it.copy(
                    busy = false,
                    message = t(
                        if (on) {
                            "android.xp.msg.bcast_edge_on"
                        } else {
                            "android.xp.msg.bcast_edge_off"
                        },
                    ),
                )
            }
        }
    }

    fun consumeMessage() {
        _ui.update { it.copy(message = null) }
    }

    private suspend fun refreshBlocking() {
        val status = XpRuntime.probe(container.appContext, container.root, messages())
        val toggles = XpServiceHolder.readToggleState(container.root)
        _ui.update { it.copy(status = status, toggles = toggles) }
    }
}
