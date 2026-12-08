package com.qsc.battery.update

import com.qsc.battery.data.model.UpdateChannel
import com.qsc.battery.data.model.UpdateCheckResult
import com.qsc.battery.data.i18n.I18nMessages
import com.qsc.battery.data.repo.DaemonRepository
import com.qsc.battery.data.repo.ModuleInstallRepository
import com.qsc.battery.data.repo.SettingsRepository
import com.qsc.battery.data.repo.StatusRepository
import com.qsc.battery.data.repo.UpdateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class UpdateTarget { Module, App, Daemon }

sealed interface UpdateWork {
    data object Idle : UpdateWork
    data object Checking : UpdateWork
    data class Downloading(
        val target: UpdateTarget,
        val fraction: Float?,
        val label: String,
    ) : UpdateWork

    data class Installing(val target: UpdateTarget, val label: String) : UpdateWork
}

/**
 * 更新页会话：检查/下载不绑定 Composable 生命周期，离开页面后仍可观察进度。
 */
class UpdatesSession(
    private val updates: UpdateRepository,
    private val modules: ModuleInstallRepository,
    private val daemon: DaemonRepository,
    private val status: StatusRepository,
    private val settings: SettingsRepository,
    private val notifier: UpdateDownloadNotifier,
    private val messages: () -> I18nMessages,
    private val scope: CoroutineScope,
) {
    private fun t(key: String, replacements: Map<String, Any?> = emptyMap()) =
        messages().t(key, replacements)

    private val _channel = MutableStateFlow(UpdateChannel.Stable)
    val channel: StateFlow<UpdateChannel> = _channel.asStateFlow()

    private val _preferCdn = MutableStateFlow(false)
    val preferCdn: StateFlow<Boolean> = _preferCdn.asStateFlow()

    private val _result = MutableStateFlow<UpdateCheckResult?>(null)
    val result: StateFlow<UpdateCheckResult?> = _result.asStateFlow()

    private val _work = MutableStateFlow<UpdateWork>(UpdateWork.Idle)
    val work: StateFlow<UpdateWork> = _work.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _actionErrorTarget = MutableStateFlow<UpdateTarget?>(null)
    val actionErrorTarget: StateFlow<UpdateTarget?> = _actionErrorTarget.asStateFlow()

    private val _snackbar = MutableStateFlow<String?>(null)
    val snackbar: StateFlow<String?> = _snackbar.asStateFlow()

    private val mutex = Mutex()
    private var checkJob: Job? = null
    private var actionJob: Job? = null
    private var booted = false

    fun consumeSnackbar(): String? {
        val m = _snackbar.value
        _snackbar.value = null
        return m
    }

    fun clearActionError() {
        _actionError.value = null
        _actionErrorTarget.value = null
    }

    /** 首次进入：读设置并检查。 */
    fun ensureBootstrapped() {
        if (booted) return
        booted = true
        scope.launch {
            _channel.value = settings.updateChannel()
            _preferCdn.value = settings.preferCdn()
            scheduleCheck(debounceMs = 0L)
        }
    }

    fun setChannel(next: UpdateChannel) {
        if (next == _channel.value) return
        _channel.value = next
        scope.launch {
            settings.setUpdateChannel(next)
            scheduleCheck(debounceMs = 300L)
        }
    }

    fun setPreferCdn(on: Boolean) {
        if (on == _preferCdn.value) return
        _preferCdn.value = on
        scope.launch {
            settings.setPreferCdn(on)
            if (_channel.value == UpdateChannel.Ci) {
                scheduleCheck(debounceMs = 200L)
            }
        }
    }

    fun refresh() {
        scheduleCheck(debounceMs = 0L)
    }

    fun updateTarget(target: UpdateTarget) {
        if (_work.value !is UpdateWork.Idle) return
        actionJob?.cancel()
        actionJob = scope.launch {
            mutex.withLock {
                runCatching { performUpdate(target) }
                    .onFailure { fail(it.message ?: t("android.common.failed"), target) }
            }
        }
    }

    /** 模块 → 守护 → APP；任一项失败即停止。模块请走控制台页，此处跳过。 */
    fun updateAll() {
        if (_work.value !is UpdateWork.Idle) return
        val r = _result.value ?: return
        val order = buildList {
            if (canUpdateDaemon(r)) add(UpdateTarget.Daemon)
            if (canUpdateApp(r)) add(UpdateTarget.App)
        }
        if (order.isEmpty()) return
        actionJob?.cancel()
        actionJob = scope.launch {
            mutex.withLock {
                for (t in order) {
                    val ok = runCatching { performUpdate(t) }.getOrElse {
                        fail(it.message ?: t("android.common.failed"), t)
                        return@withLock
                    }
                    if (!ok) return@withLock
                }
            }
        }
    }

    private fun scheduleCheck(debounceMs: Long) {
        checkJob?.cancel()
        checkJob = scope.launch {
            if (debounceMs > 0) delay(debounceMs)
            if (_work.value !is UpdateWork.Idle && _work.value !is UpdateWork.Checking) {
                // 下载/安装中不打断；稍后由成功回调再 refresh
                return@launch
            }
            mutex.withLock {
                if (_work.value is UpdateWork.Downloading || _work.value is UpdateWork.Installing) {
                    return@withLock
                }
                _work.value = UpdateWork.Checking
                _actionError.value = null
                _actionErrorTarget.value = null
                val ch = _channel.value
                val cdn = _preferCdn.value
                val r = runCatching { updates.check(status, ch, cdn) }
                    .onFailure {
                        _actionError.value = it.message ?: t("android.updates.check_failed")
                        _actionErrorTarget.value = null
                        _snackbar.value = it.message ?: t("android.updates.check_failed")
                    }
                    .getOrNull()
                if (r != null) {
                    _result.value = r
                }
                _work.value = UpdateWork.Idle
            }
        }
    }

    private suspend fun performUpdate(target: UpdateTarget): Boolean {
        val r = _result.value ?: return false
        _actionError.value = null
        _actionErrorTarget.value = null
        return when (target) {
            UpdateTarget.Module -> {
                // 模块安装改由 ModuleInstallConsoleScreen 展示命令行过程
                false
            }

            UpdateTarget.App -> {
                val url = r.appRemote?.apkUrl ?: return false
                if (!canUpdateApp(r)) return false
                downloadAnd(
                    target = UpdateTarget.App,
                    url = url,
                    fileName = "QSC-Battery.apk",
                    downloadTitle = t("android.updates.download_app"),
                ) { file ->
                    _work.value = UpdateWork.Installing(
                        UpdateTarget.App,
                        t("android.updates.opening_installer"),
                    )
                    notifier.progress(
                        t("android.updates.install_app"),
                        t("android.updates.complete_install"),
                        null,
                    )
                    modules.promptInstallApk(file)
                    notifier.success(
                        t("android.updates.app_install"),
                        t("android.updates.installer_opened"),
                    )
                    _snackbar.value = t("android.updates.complete_and_refresh")
                    // 安装器可能还要读文件：后台延迟静默删，不提示
                    scope.launch(Dispatchers.IO) {
                        delay(180_000L)
                        updates.deleteCacheUpdateFile("QSC-Battery.apk")
                    }
                }
                true
            }

            UpdateTarget.Daemon -> {
                if (!canUpdateDaemon(r)) return false
                val preferCdn = _preferCdn.value
                val (manifest, pages) = updates.channelDaemonUrls(_channel.value, preferCdn)
                val impl = daemon.preferredImpl()
                val remoteManifest = r.daemonRemote?.manifestUrl ?: manifest
                _work.value = UpdateWork.Downloading(
                    UpdateTarget.Daemon,
                    null,
                    t("android.updates.downloading_daemon"),
                )
                notifier.start(
                    t("android.updates.install_daemon"),
                    t("android.common.downloading"),
                )
                val prep = runCatching {
                    updates.prepareChannelDaemonInstall(
                        manifestUrl = remoteManifest,
                        impl = impl,
                        preferCdn = preferCdn,
                    ) { read, total ->
                        val f = if (total != null && total > 0L) {
                            (read.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
                        } else {
                            null
                        }
                        val label = if (f != null) {
                            t(
                                "android.updates.daemon_download_progress",
                                mapOf("percent" to (f * 100).toInt()),
                            )
                        } else {
                            t("android.updates.downloading_daemon")
                        }
                        scope.launch(Dispatchers.Main.immediate) {
                            _work.value = UpdateWork.Downloading(UpdateTarget.Daemon, f, label)
                        }
                        notifier.progress(t("android.updates.install_daemon"), label, f)
                    }
                }.getOrElse {
                    fail(it.message ?: t("android.updates.daemon_download_failed"), UpdateTarget.Daemon)
                    return false
                }
                try {
                    _work.value = UpdateWork.Installing(
                        UpdateTarget.Daemon,
                        t("android.updates.installing_daemon"),
                    )
                    notifier.progress(
                        t("android.updates.install_daemon"),
                        t("android.common.installing"),
                        null,
                    )
                    var msg = daemon.install(
                        impl = impl,
                        manifestUrl = prep.localManifest,
                        pagesBase = r.daemonRemote?.baseUrl ?: pages,
                        localBin = prep.localBin,
                        preferCdn = preferCdn,
                    )
                    // 旧版 qscd_fetch 不认本地清单/二进制时，回退到 HTTP 拉取
                    if (!msg.contains("ok=1") && prep.localBin != null) {
                        msg = daemon.install(
                            impl = impl,
                            manifestUrl = remoteManifest,
                            pagesBase = r.daemonRemote?.baseUrl ?: pages,
                            preferCdn = preferCdn,
                        )
                    }
                    if (msg.contains("ok=1")) {
                        notifier.success(
                            t("android.updates.daemon_updated"),
                            t("android.updates.install_complete"),
                        )
                        _snackbar.value = t("android.updates.daemon_updated")
                        _work.value = UpdateWork.Idle
                        scheduleCheck(0L)
                        true
                    } else {
                        fail(humanizeDaemonError(msg, messages()), UpdateTarget.Daemon)
                        false
                    }
                } finally {
                    // 后台静默清理临时文件，成败不提示
                    scope.launch(Dispatchers.IO) {
                        runCatching { updates.cleanupChannelDaemonBin() }
                    }
                }
            }
        }
    }

    private suspend fun downloadAnd(
        target: UpdateTarget,
        url: String,
        fileName: String,
        downloadTitle: String,
        after: suspend (java.io.File) -> Unit,
    ) {
        _work.value = UpdateWork.Downloading(target, null, "$downloadTitle…")
        notifier.start(downloadTitle, t("android.common.preparing"))
        val file = updates.downloadToCache(url, fileName) { read, total ->
            val f = if (total != null && total > 0L) {
                (read.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
            } else {
                null
            }
            val label = if (f != null) "$downloadTitle ${(f * 100).toInt()}%" else "$downloadTitle…"
            // download callback is on IO; hop to Main for Compose collectors
            scope.launch(Dispatchers.Main.immediate) {
                _work.value = UpdateWork.Downloading(target, f, label)
            }
            notifier.progress(downloadTitle, label, f)
        }
        after(file)
        _work.value = UpdateWork.Idle
    }

    private fun fail(message: String, target: UpdateTarget) {
        _actionError.value = message
        _actionErrorTarget.value = target
        _snackbar.value = message
        _work.value = UpdateWork.Idle
        notifier.failure(t("android.updates.update_failed"), message.take(80))
    }

    companion object {
        fun canUpdateModule(r: UpdateCheckResult): Boolean = !r.moduleRemote?.zipUrl.isNullOrBlank() &&
            (r.moduleHasUpdate || r.moduleCanSwitch || r.moduleLocal == null)

        fun isModuleSwitch(r: UpdateCheckResult): Boolean = r.moduleCanSwitch && !r.moduleHasUpdate && r.moduleLocal != null

        fun canUpdateApp(r: UpdateCheckResult): Boolean = (r.appHasUpdate || r.appCanSwitch) && !r.appRemote?.apkUrl.isNullOrBlank()

        fun isAppSwitch(r: UpdateCheckResult): Boolean = r.appCanSwitch && !r.appHasUpdate

        fun canUpdateDaemon(r: UpdateCheckResult): Boolean = (r.daemonHasUpdate || r.daemonCanSwitch) && r.daemonRemote?.manifestUrl != null

        fun isDaemonSwitch(r: UpdateCheckResult): Boolean = r.daemonCanSwitch && !r.daemonHasUpdate

        fun updatableCount(r: UpdateCheckResult): Int {
            var n = 0
            if (canUpdateModule(r)) n++
            if (canUpdateApp(r)) n++
            if (canUpdateDaemon(r)) n++
            return n
        }

        fun humanizeDaemonError(raw: String, messages: I18nMessages): String {
            val code = Regex("""(?m)^error=(\S+)""")
                .find(raw)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                .orEmpty()
            return when (code) {
                "unsupported_arch" -> messages.t("android.updates.daemon_error.unsupported_arch")

                "manifest_download_failed" -> messages.t("android.updates.daemon_error.manifest_download")

                "manifest_invalid_version" -> messages.t("android.updates.daemon_error.invalid_version")

                "manifest_no_entry" -> messages.t("android.updates.daemon_error.no_entry")

                "download_failed" -> messages.t("android.updates.daemon_error.download")

                "no_sha256_tool" -> messages.t("android.updates.daemon_error.no_sha")

                "sha256_mismatch" -> messages.t("android.updates.daemon_error.sha_mismatch")

                "probe_failed" -> messages.t("android.updates.daemon_error.probe_failed")

                "bad_impl" -> messages.t("android.updates.daemon_error.bad_impl")

                else -> if (code.isNotBlank()) {
                    messages.t("android.updates.daemon_error.code", mapOf("code" to code))
                } else {
                    raw.lineSequence()
                        .map { it.trim() }
                        .firstOrNull { it.isNotBlank() && !it.startsWith("ok=") }
                        ?.take(120)
                        ?: messages.t("android.updates.daemon_error.generic")
                }
            }
        }
    }
}
