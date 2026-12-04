package com.qsc.battery.data.repo

import com.qsc.battery.core.ModulePaths
import com.qsc.battery.core.RootBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DeviceReportRepository(
    private val root: RootBridge,
) {
    suspend fun isConsented(): Boolean = withContext(Dispatchers.IO) {
        val r = root.exec(
            "cat '${ModulePaths.DATADIR}/device_report_consent' 2>/dev/null",
        )
        val v = r.out.trim()
        // 无标记文件 = 默认同意；显式 0 才关闭
        v.isEmpty() || v.startsWith("1")
    }

    /** 读 device.profile 的 preferred_switch；无则 null */
    suspend fun preferredSwitchPath(): String? = withContext(Dispatchers.IO) {
        val r = root.exec(
            "grep '^preferred_switch=' '${ModulePaths.DEVICE_PROFILE}' 2>/dev/null | " +
                "head -n1 | cut -d= -f2-",
        )
        r.out.trim().ifBlank { null }
    }

    suspend fun setConsent(on: Boolean): Boolean = withContext(Dispatchers.IO) {
        val v = if (on) "1" else "0"
        root.exec(
            "mkdir -p '${ModulePaths.DATADIR}' 2>/dev/null; " +
                "echo $v > '${ModulePaths.DATADIR}/device_report_consent'",
        ).ok
    }

    private fun shellPrelude(): String =
        "MODDIR='${ModulePaths.MODDIR}'; . \"\$MODDIR/bin/common.sh\" || exit 1; "

    /** 本地诊断：与网络 POST 分步、分超时 */
    private suspend fun ensureDiagnose(): Boolean {
        val script = shellPrelude() +
            "qsc_device_report_ensure_diagnose; echo RC:\$?"
        val r = root.exec(script, DIAGNOSE_TIMEOUT_MS)
        if (r.err.trim() == "timeout") return false
        val rc = Regex("""RC:(\d+)""")
            .find("${r.out}\n${r.err}")
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
        return rc == 0
    }

    private suspend fun hasDiagnoseFile(): Boolean {
        val r = root.exec(
            "[ -s /sdcard/qsc_diagnose.txt ] && echo 1 || echo 0",
        )
        return r.out.trim().startsWith("1")
    }

    /**
     * @param kind `device-report` | `device-adapt`
     */
    suspend fun submit(kind: String): Result<String> = withContext(Dispatchers.IO) {
        val k = if (kind == "device-adapt") "device-adapt" else "device-report"
        // 不覆盖 QSC_DEVICE_REPORT_URL，走 shell 内置三域名回退
        // 适配：缺诊断时先单独跑 diagnose（本地超时），再 POST（网络超时）
        if (k == "device-adapt" && !hasDiagnoseFile()) {
            if (!ensureDiagnose()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "缺少诊断报告且自动诊断失败/超时：请 Action 音量下→上生成 " +
                            "/sdcard/qsc_diagnose.txt 后再提交（测开关建议插电做，不强求）",
                    ),
                )
            }
        }
        val script = shellPrelude() +
            "qsc_device_report_post $k; echo RC:\$?"
        val r = root.exec(script, NETWORK_TIMEOUT_MS)
        val blob = "${r.out}\n${r.err}"
        if (r.err.trim() == "timeout" && !blob.contains("RC:")) {
            return@withContext Result.failure(
                IllegalStateException("网络提交超时，请稍后重试"),
            )
        }
        val rc = Regex("""RC:(\d+)""")
            .find(blob)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: if (r.ok) 0 else 1
        if (rc == 0) {
            val resp = root.exec(
                "cat '${ModulePaths.DATADIR}/device_report_last_response' 2>/dev/null",
            ).out
            val commented =
                resp.contains("\"action\":\"commented\"") ||
                    resp.contains("\"action\": \"commented\"")
            val msg = when {
                k != "device-adapt" -> "已上报"
                commented -> "已追加到既有适配 Issue（机器人无法在线聊，材料写在评论里）"
                else -> "已提交（已创建 GitHub Issue）"
            }
            return@withContext Result.success(msg)
        }
        if (rc == 2) {
            return@withContext Result.failure(
                IllegalStateException("无 curl/wget，已写入 pending，请稍后重试"),
            )
        }
        if (rc == 3) {
            return@withContext Result.failure(
                IllegalStateException(
                    "求助适配需要诊断报告：请 Action 音量下→上生成 /sdcard/qsc_diagnose.txt " +
                        "后再提交（测开关建议插电做，不强求）",
                ),
            )
        }
        val err = root.exec(
            "cat '${ModulePaths.DATADIR}/device_report_last_error' 2>/dev/null; " +
                "cat '${ModulePaths.DATADIR}/device_report_last_response' 2>/dev/null",
        ).out
        when {
            err.contains("duplicate") || err.contains("409") -> {
                Result.failure(IllegalStateException("已有相同记录，无需重复提交"))
            }

            else -> {
                Result.failure(
                    IllegalStateException(
                        err.ifBlank { "提交失败 rc=$rc" }.take(200),
                    ),
                )
            }
        }
    }

    companion object {
        /** 仅本地 diagnose.sh */
        private const val DIAGNOSE_TIMEOUT_MS = 90_000L
        /** 组包 + curl/wget 上传（shell 内另有 connect/max-time） */
        private const val NETWORK_TIMEOUT_MS = 60_000L
    }
}
