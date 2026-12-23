package com.qsc.battery.core

import android.os.SystemClock
import android.util.Log
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.TimeUnit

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
    /**
     * @param retry true = 用户主动「重新检测」或进入引导页：丢掉缓存的非 root shell 重新请求 su
     */
    suspend fun isRootAvailable(retry: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        if (retry) dropNonRootShell()
        // 若已有缓存的非 root shell，本次不会真正执行 su，别用 0ms 空结果覆盖上次真实诊断
        val hadCachedShell = Shell.getCachedShell() != null
        val started = SystemClock.elapsedRealtime()
        // 主动申请时给足弹窗时间（Magisk 默认倒计时 10s）；普通首页刷新保持 8s 避免卡骨架屏
        val timeoutMs = if (retry) 20_000L else 8_000L
        val ok = withTimeoutOrNull(timeoutMs) {
            Shell.getShell().isRoot
        } ?: false
        if (ok) {
            lastDiag = null
        } else if (!hadCachedShell || lastDiag == null) {
            recordFailure(SystemClock.elapsedRealtime() - started, allowProbe = retry)
        }
        ok
    }

    private fun recordFailure(elapsedMs: Long, allowProbe: Boolean) {
        val cached = Shell.getCachedShell()
        val suFound = SU_DIRS.plus(System.getenv("PATH").orEmpty().split(':'))
            .filter { it.isNotBlank() }
            .distinct()
            .map { File(it, "su") }
            .filter { it.exists() }
            .joinToString(",") { it.path + if (it.canExecute()) "" else "(noexec)" }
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

    private companion object {
        const val TAG = "QscRoot"
        val SU_DIRS = listOf("/system/bin", "/system/xbin", "/sbin", "/debug_ramdisk", "/vendor/bin", "/product/bin")

        @Volatile
        var lastDiag: RootDiag? = null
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
