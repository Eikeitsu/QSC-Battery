package com.qsc.battery.core

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

data class ExecResult(
    val code: Int,
    val out: String,
    val err: String,
) {
    val ok: Boolean get() = code == 0
}

enum class RootFailureKind {
    /** App 进程看不到任何 su（KernelSU 未授权常态，或 Magisk 排除列表 / Shamiko 白名单等隐藏了 su） */
    SuHidden,

    /** 找到了 su，但等待授权超时（弹窗未点或被系统拦截） */
    Timeout,

    /** 找到了 su，但请求被立即拒绝 */
    Rejected,
}

data class RootManagerApp(
    val name: String,
    val packageName: String,
)

data class RootDiag(
    val kind: RootFailureKind,
    val shellStatus: Int?,
    val elapsedMs: Long,
    val suFound: String,
    val probe: String?,
) {
    fun logSummary(): String = "kind=$kind shell=${shellStatus ?: "none"} t=${elapsedMs}ms su=$suFound probe=${probe ?: "-"}"
}

class RootBridge {
    private val probeMutex = Mutex()

    /**
     * @param retry true = 用户主动「重新检测」或进入引导页：丢掉缓存的非 root shell 重新请求 su
     */
    suspend fun isRootAvailable(retry: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        probeMutex.withLock {
            val cached = Shell.getCachedShell()
            if (!retry && cached?.isRoot == true) {
                lastDiag = null
                return@withLock true
            }
            val inflight = probeFuture
            if (inflight != null && !inflight.isDone) {
                return@withLock awaitProbe(inflight, retry)
            }
            if (retry) dropNonRootShell()
            // 若已有缓存的非 root shell，本次不会真正执行 su，别用 0ms 空结果覆盖上次真实诊断
            val hadCachedShell = Shell.getCachedShell() != null
            if (!retry && hadCachedShell && Shell.getCachedShell()?.isRoot != true && lastDiag != null) {
                return@withLock false
            }
            val started = SystemClock.elapsedRealtime()
            val future = CompletableFuture.supplyAsync(
                { runCatching { Shell.getShell().isRoot }.getOrDefault(false) },
                probeExecutor,
            )
            probeFuture = future
            val ok = awaitProbe(future, retry)
            if (future.isDone) probeFuture = null
            if (ok) {
                lastDiag = null
            } else if (!hadCachedShell || lastDiag == null) {
                recordFailure(SystemClock.elapsedRealtime() - started, allowProbe = retry)
            }
            ok
        }
    }

    fun cachedRootOk(): Boolean = Shell.getCachedShell()?.isRoot == true

    private fun awaitProbe(future: CompletableFuture<Boolean>, retry: Boolean): Boolean {
        val timeoutMs = if (retry) 20_000L else 8_000L
        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    /** 当前 App 进程可见的 su 路径（即使已获 Root 也可供调试页展示） */
    fun visibleSuPaths(): String = SU_DIRS.plus(System.getenv("PATH").orEmpty().split(':'))
        .filter { it.isNotBlank() }
        .distinct()
        .map { File(it, "su") }
        .filter { it.exists() }
        .joinToString(", ") { it.path + if (it.canExecute()) "" else "(noexec)" }
        .ifEmpty { "none" }

    private fun recordFailure(elapsedMs: Long, allowProbe: Boolean) {
        val cached = Shell.getCachedShell()
        val suFound = visibleSuPaths().let { if (it == "none") "" else it }
        val probeResult = if (allowProbe && suFound.isNotEmpty() && elapsedMs < 1_500L) probeSuQuick() else null
        val kind = when {
            suFound.isEmpty() -> RootFailureKind.SuHidden
            elapsedMs >= 7_500L || probeResult?.startsWith("waiting") == true -> RootFailureKind.Timeout
            else -> RootFailureKind.Rejected
        }
        val diag = RootDiag(
            kind = kind,
            shellStatus = cached?.status,
            elapsedMs = elapsedMs,
            suFound = suFound.ifEmpty { "none" },
            probe = probeResult,
        )
        lastDiag = diag
        if (probeResult?.contains("uid=0") == true) dropNonRootShell()
        Log.w(TAG, "root unavailable: ${diag.logSummary()}")
    }

    private fun probeSuQuick(): String = try {
        val p = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
        var out = ""
        val reader = Thread { out = runCatching { p.inputStream.bufferedReader().readText() }.getOrDefault("") }
        reader.start()
        if (!p.waitFor(2, TimeUnit.SECONDS)) {
            p.destroyForcibly()
            "waiting(prompt/daemon)"
        } else {
            reader.join(300)
            "exit=${p.exitValue()} out=${out.trim().take(120)}"
        }
    } catch (e: IOException) {
        "exec failed: ${e.message?.take(120)}"
    } catch (e: SecurityException) {
        "exec denied: ${e.message?.take(120)}"
    }

    // libsu 首次 su 失败（拒绝/超时/弹窗被系统拦）会退回 sh 并缓存为主 shell，
    // 之后 getShell() 一直返回它：不再调 su，授权弹窗不会再出现，在 Magisk 里补授权也要杀进程才认。
    // 关掉它让下次 getShell() 重新走 su。只在用户主动重试时调用，后台检测不重试，避免反复弹授权窗
    private fun dropNonRootShell() {
        val cached = Shell.getCachedShell() ?: return
        if (cached.isRoot) return
        runCatching { cached.close() }
    }

    /** 最近一次 root 检测失败的诊断；成功后清空 */
    fun lastDiagnostic(): RootDiag? = lastDiag

    /** 无需 Root 即可识别已安装的常见 Root 管理器（供未授权时展示并一键拉起） */
    fun findInstalledManager(context: Context): RootManagerApp? {
        val pm = context.packageManager
        for ((pkg, label) in KNOWN_MANAGERS) {
            val found = runCatching {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
            if (found) return RootManagerApp(name = label, packageName = pkg)
        }
        return null
    }

    fun openManagerApp(context: Context, manager: RootManagerApp? = findInstalledManager(context)): Boolean {
        val target = manager ?: return false
        val intent = context.packageManager.getLaunchIntentForPackage(target.packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /** 已获 Root 时探测管理器名称与版本（进程内缓存，避免轮询重复跑 shell） */
    suspend fun detectRootEnv(context: Context): String {
        cachedEnvLabel?.let { return it }
        if (!isRootAvailable()) {
            return findInstalledManager(context)?.name.orEmpty()
        }
        val r = exec(
            "if [ -x /data/adb/ksud ] || command -v ksud >/dev/null 2>&1; then " +
                "v=\$( (/data/adb/ksud -V || ksud -V) 2>/dev/null | head -n1 | sed 's/^ksud //' ); " +
                "printf 'KernelSU %s' \"\$v\"; " +
                "elif [ -x /data/adb/ap/bin/apd ] || command -v apd >/dev/null 2>&1; then " +
                "v=\$( (/data/adb/ap/bin/apd -V || apd -V) 2>/dev/null | head -n1 | sed 's/^apd //' ); " +
                "printf 'APatch %s' \"\$v\"; " +
                "elif command -v magisk >/dev/null 2>&1; then " +
                "mv=\$(magisk -v 2>/dev/null | cut -d: -f1); " +
                "vc=\$(magisk -V 2>/dev/null); " +
                "z=''; [ -d /data/adb/modules/zygisksu ] && z=' · ReZygisk'; " +
                "printf 'Magisk %s (%s)%s' \"\$mv\" \"\$vc\" \"\$z\"; " +
                "else printf 'Root'; fi",
            timeoutMs = 4_000L,
        )
        val label = r.out.trim().ifBlank { findInstalledManager(context)?.name ?: "Root" }
        if (r.ok && label.isNotBlank()) cachedEnvLabel = label
        return label
    }

    private companion object {
        const val TAG = "QscRoot"
        val SU_DIRS = listOf("/system/bin", "/system/xbin", "/sbin", "/debug_ramdisk", "/vendor/bin", "/product/bin")
        val KNOWN_MANAGERS = listOf(
            "me.weishu.kernelsu" to "KernelSU",
            "com.rifsxd.ksunext" to "KernelSU Next",
            "com.sukisu.ultra" to "SukiSU",
            "me.bmax.apatch" to "APatch",
            "com.topjohnwu.magisk" to "Magisk",
            "io.github.vvb2060.magisk" to "Magisk Alpha",
            "io.github.huskydg.magisk" to "Kitsune Mask",
        )

        @Volatile
        var lastDiag: RootDiag? = null

        @Volatile
        var cachedEnvLabel: String? = null

        @Volatile
        var probeFuture: CompletableFuture<Boolean>? = null

        val probeExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "qsc-root-probe").apply { isDaemon = true }
        }
    }

    suspend fun exec(cmd: String, timeoutMs: Long = 15_000L): ExecResult = withContext(Dispatchers.IO) {
        val result = withTimeoutOrNull(timeoutMs.coerceAtLeast(1_000L)) {
            Shell.cmd(cmd).exec()
        }
        if (result == null) {
            return@withContext ExecResult(code = -1, out = "", err = "timeout")
        }
        ExecResult(
            code = result.code,
            out = result.out.joinToString("\n"),
            err = result.err.joinToString("\n"),
        )
    }

    suspend fun exists(path: String): Boolean {
        val r = exec("[ -e '$path' ]")
        return r.ok
    }

    /** 一次 shell 检查多个路径，任一存在即返回 true。 */
    suspend fun existsAny(paths: List<String>): Boolean {
        if (paths.isEmpty()) return false
        val list = paths.joinToString(" ") { "'${it.replace("'", "")}'" }
        val r = exec("for p in $list; do [ -e \"\$p\" ] && exit 0; done; exit 1")
        return r.ok
    }

    /** 返回列表中第一个存在的路径。 */
    suspend fun firstExisting(paths: List<String>): String? {
        if (paths.isEmpty()) return null
        val list = paths.joinToString(" ") { "'${it.replace("'", "")}'" }
        val r = exec("for p in $list; do if [ -e \"\$p\" ]; then printf '%s' \"\$p\"; exit 0; fi; done")
        return r.out.trim().takeIf { candidate -> candidate.isNotEmpty() && paths.contains(candidate) }
    }

    suspend fun readFile(path: String): String? {
        val r = exec("cat '$path' 2>/dev/null")
        return if (r.ok) r.out else null
    }

    suspend fun writeFile(path: String, content: String): Boolean {
        val b64 = Base64.getEncoder().encodeToString(content.toByteArray(StandardCharsets.UTF_8))
        val dir = path.substringBeforeLast('/', missingDelimiterValue = "")
        val r = exec(
            "mkdir -p '$dir' 2>/dev/null; " +
                "echo '$b64' | base64 -d > '$path.tmp' && mv '$path.tmp' '$path'",
        )
        return r.ok
    }

    suspend fun touch(path: String): Boolean = exec("mkdir -p \"\$(dirname '$path')\"; touch '$path'").ok

    suspend fun rm(path: String): Boolean = exec("rm -f '$path'").ok
}
