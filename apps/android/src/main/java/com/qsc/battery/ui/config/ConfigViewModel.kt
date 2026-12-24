package com.qsc.battery.ui.config

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.model.ConfigKeys
import com.qsc.battery.data.model.CurrentConfig
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConfigUiState(
    val conf: Map<String, String> = emptyMap(),
    val current: CurrentConfig = CurrentConfig(),
    val ready: Boolean = false,
    val rootOk: Boolean = false,
    val moduleOk: Boolean = false,
    val daemonStatus: String = "",
    val stopSchedules: List<String> = emptyList(),
    val quietSchedules: List<String> = emptyList(),
    val nightSchedules: List<String> = emptyList(),
    val lastSaveMessage: String? = null,
    val lastDaemonMessage: String? = null,
)

/**
 * 策略页：读写 Magisk config/current；不经 XP 写充电节点。
 */
class ConfigViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val _ui = MutableStateFlow(ConfigUiState())
    val ui: StateFlow<ConfigUiState> = _ui.asStateFlow()

    private fun t(key: String, replacements: Map<String, Any?> = emptyMap()) = container.localeRepository.messages.value.t(key, replacements)

    fun v(key: String): String = _ui.value.conf[key].orEmpty()

    fun setLocal(key: String, value: String) {
        _ui.update { st ->
            // 不可变拷贝，保证 StateFlow/Compose 能感知 conf 变化并立刻重绘
            if (st.conf[key] == value) st else st.copy(conf = st.conf + (key to value))
        }
    }

    /** 同一帧合并多项，避免连续 setLocal 时中间态闪一下 */
    fun setLocals(vararg pairs: Pair<String, String>) {
        if (pairs.isEmpty()) return
        _ui.update { st ->
            var next = st.conf
            var changed = false
            for ((k, v) in pairs) {
                if (next[k] != v) {
                    next = next + (k to v)
                    changed = true
                }
            }
            if (changed) st.copy(conf = next) else st
        }
    }

    fun updateCurrent(block: (CurrentConfig) -> CurrentConfig) {
        _ui.update { it.copy(current = block(it.current)) }
    }

    fun resetKey(key: String) {
        val def = ConfigKeys.DEFAULTS[key] ?: return
        setLocal(key, def)
        if (key == "power_stop" && def != "100" && v("charge_full") == "1") {
            setLocal("charge_full", "0")
        }
    }

    fun resetKeys(keys: Collection<String>) {
        val pairs = keys.mapNotNull { k -> ConfigKeys.DEFAULTS[k]?.let { k to it } }.toTypedArray()
        setLocals(*pairs)
    }

    fun resetCurrentSection() {
        val def = CurrentConfig()
        _ui.update {
            it.copy(
                current = it.current.copy(
                    current_control = def.current_control,
                    bypass_enable = def.bypass_enable,
                    bypass_mode = def.bypass_mode,
                    usb_slow_block_enable = def.usb_slow_block_enable,
                    usb_slow_block_min_level = def.usb_slow_block_min_level,
                    temperature_current = def.temperature_current,
                    safety_temp_max = def.safety_temp_max,
                    default_current_max_limit = def.default_current_max_limit,
                ),
            )
        }
    }

    suspend fun reload() {
        // 并行拉 root/状态/配置，缩短策略页「等待渲染」空窗（#3）
        coroutineScope {
            val rootOkDef = async { container.root.isRootAvailable() }
            val stDef = async { container.statusRepository.load() }
            val rootOk = rootOkDef.await()
            val st = stDef.await()
            val moduleOk = st.modulePresent
            if (moduleOk) {
                val confDef = async { container.configRepository.loadConf() }
                val currentDef = async { container.configRepository.loadCurrent() }
                val daemonDef = async { container.daemonRepository.status() }
                val schedulesDef = async { container.configRepository.loadSchedules() }
                val conf = confDef.await()
                val current = currentDef.await()
                val daemonStatus = daemonDef.await()
                val (stop, quiet, night) = schedulesDef.await()
                _ui.update {
                    it.copy(
                        rootOk = rootOk,
                        moduleOk = true,
                        conf = conf,
                        current = current,
                        daemonStatus = daemonStatus,
                        stopSchedules = stop,
                        quietSchedules = quiet,
                        nightSchedules = night,
                        ready = true,
                    )
                }
            } else {
                _ui.update {
                    it.copy(rootOk = rootOk, moduleOk = false, ready = true)
                }
            }
        }
    }

    fun save(advancedOnly: Boolean) {
        viewModelScope.launch {
            val st = _ui.value
            val okConf = container.configRepository.setConfValues(st.conf)
            val okCur = container.configRepository.saveCurrent(st.current)
            val okNight = if (advancedOnly) {
                container.configRepository.replaceMultilineKey("night_schedule", st.nightSchedules)
            } else {
                true
            }
            val msg = if (okConf && okCur && okNight) {
                t(
                    if (advancedOnly) {
                        "android.config.save_ok"
                    } else {
                        "android.config.save_ok_next_cycle"
                    },
                )
            } else {
                t("android.common.save_failed")
            }
            _ui.update { it.copy(lastSaveMessage = msg) }
        }
    }

    fun setNightSchedules(lines: List<String>) {
        _ui.update { it.copy(nightSchedules = lines) }
    }

    fun saveNightSchedules(lines: List<String>) {
        viewModelScope.launch {
            val normalized = lines.mapNotNull { normalizeScheduleRange(it) }
            val ok = container.configRepository.replaceMultilineKey("night_schedule", normalized)
            _ui.update {
                it.copy(
                    nightSchedules = normalized,
                    lastSaveMessage = t(
                        if (ok) {
                            "android.config.schedule.night_saved"
                        } else {
                            "android.config.schedule.night_save_failed"
                        },
                    ),
                )
            }
        }
    }

    /** 打开夜间省电且无时段时写入默认跨天窗口 */
    fun ensureDefaultNightSchedule() {
        if (_ui.value.nightSchedules.isNotEmpty()) return
        val def = listOf("23:00-07:00")
        _ui.update { it.copy(nightSchedules = def) }
        viewModelScope.launch {
            container.configRepository.replaceMultilineKey("night_schedule", def)
        }
    }

    fun consumeSaveMessage() {
        _ui.update { it.copy(lastSaveMessage = null) }
    }

    fun checkDaemon() {
        viewModelScope.launch {
            val msg = container.daemonRepository.check()
            val status = container.daemonRepository.status()
            _ui.update { it.copy(daemonStatus = status, lastDaemonMessage = msg) }
        }
    }

    fun installDaemon(impl: String) {
        viewModelScope.launch {
            val msg = container.daemonRepository.install(impl)
            val status = container.daemonRepository.status()
            _ui.update { it.copy(daemonStatus = status, lastDaemonMessage = msg) }
        }
    }

    fun consumeDaemonMessage() {
        _ui.update { it.copy(lastDaemonMessage = null) }
    }
}
