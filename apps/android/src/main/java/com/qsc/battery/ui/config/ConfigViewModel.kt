package com.qsc.battery.ui.config

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qsc.battery.data.AppContainer
import com.qsc.battery.data.model.ConfigKeys
import com.qsc.battery.data.model.CurrentConfig
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    /** 本次提示是否可撤销（撤销自身产生的保存不再提供撤销） */
    val saveUndoable: Boolean = false,
    val lastDaemonMessage: String? = null,
)

/** 一次自动保存前的旧值，供「撤销」恢复。 */
private class UndoSnapshot(
    val conf: Map<String, String>,
    val current: CurrentConfig?,
)

/**
 * 策略页：读写 Magisk config/current；不经 XP 写充电节点。
 *
 * 改动自动保存：
 * - 防抖：编辑停顿 [SAVE_DEBOUNCE_MS] 后再写，连续改动合并成一次；
 * - 节流：写入串行（单飞），只写与已落盘值不同的键，写入期间的新改动并入下一轮；
 * - 离开页面 / 退到后台时立即收尾，不丢待写改动。
 */
class ConfigViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val _ui = MutableStateFlow(ConfigUiState())
    val ui: StateFlow<ConfigUiState> = _ui.asStateFlow()

    private val writeLock = Mutex()
    private var persistedConf: Map<String, String> = emptyMap()
    private var persistedCurrent = CurrentConfig()
    private var undoSnapshot: UndoSnapshot? = null
    private var applyingUndo = false

    init {
        viewModelScope.launch { observeEdits() }
    }

    @OptIn(FlowPreview::class)
    private suspend fun observeEdits() {
        _ui.map { it.conf to it.current }
            .distinctUntilChanged()
            .debounce(SAVE_DEBOUNCE_MS)
            .collect { persistPending(announce = true) }
    }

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
        writeLock.withLock {
            // 重新读盘会覆盖本地状态：先把尚未落盘的改动写掉
            persistLocked(announce = false)
            loadFromDisk()
        }
    }

    private suspend fun loadFromDisk() {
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
                // 先记下落盘基线再换状态，避免把刚读到的值当成「待保存改动」
                persistedConf = conf
                persistedCurrent = current
                undoSnapshot = null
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

    /** 离开页面 / 退到后台：立即写出待保存改动（页面销毁后仍由进程级作用域完成）。 */
    fun flushNow() {
        container.appScope.launch { persistPending(announce = false) }
    }

    override fun onCleared() {
        flushNow()
    }

    private suspend fun persistPending(announce: Boolean) {
        writeLock.withLock { persistLocked(announce) }
    }

    /** 只写与落盘基线不同的键；失败则把这些键回退到基线并提示。需持有 [writeLock]。 */
    private suspend fun persistLocked(announce: Boolean) {
        val st = _ui.value
        if (!st.ready || !st.rootOk || !st.moduleOk) return
        val confDiff = st.conf.filter { (k, v) -> persistedConf[k] != v }
        val currentChanged = st.current != persistedCurrent
        if (confDiff.isEmpty() && !currentChanged) {
            applyingUndo = false
            return
        }
        val repo = container.configRepository
        val okConf = confDiff.isEmpty() || repo.setConfValues(confDiff)
        val okCur = !currentChanged || repo.saveCurrent(st.current)
        val undoable = !applyingUndo
        applyingUndo = false
        val oldConf = persistedConf
        val oldCurrent = persistedCurrent
        if (okConf && okCur) {
            persistedConf = oldConf + confDiff
            if (currentChanged) persistedCurrent = st.current
            if (!announce) return
            undoSnapshot = if (undoable) {
                UndoSnapshot(
                    conf = confDiff.keys.mapNotNull { k -> oldConf[k]?.let { k to it } }.toMap(),
                    current = oldCurrent.takeIf { currentChanged },
                )
            } else {
                null
            }
            _ui.update {
                it.copy(lastSaveMessage = t("android.config.save_ok_next_cycle"), saveUndoable = undoable)
            }
        } else {
            // 写入失败：界面回到磁盘上的旧值，避免显示与实际不一致
            _ui.update { cur ->
                val revertedConf = confDiff.keys
                    .filter { k -> cur.conf[k] == confDiff[k] }
                    .mapNotNull { k -> oldConf[k]?.let { k to it } }
                cur.copy(
                    conf = cur.conf + revertedConf,
                    current = if (currentChanged && cur.current == st.current) oldCurrent else cur.current,
                    lastSaveMessage = t("android.common.save_failed"),
                    saveUndoable = false,
                )
            }
        }
    }

    /** 撤销上一次自动保存：恢复旧值并立即写回（不走防抖，也不再提供二次撤销）。 */
    fun undoLastSave() {
        val snap = undoSnapshot ?: return
        undoSnapshot = null
        applyingUndo = true
        _ui.update { st ->
            st.copy(
                conf = st.conf + snap.conf,
                current = snap.current ?: st.current,
                saveUndoable = false,
            )
        }
        viewModelScope.launch { persistPending(announce = true) }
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
        _ui.update { it.copy(lastSaveMessage = null, saveUndoable = false) }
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

    private companion object {
        /** 编辑停顿多久后落盘：足够合并连点开关，又不至于让「已保存」滞后太久 */
        const val SAVE_DEBOUNCE_MS = 600L
    }
}
