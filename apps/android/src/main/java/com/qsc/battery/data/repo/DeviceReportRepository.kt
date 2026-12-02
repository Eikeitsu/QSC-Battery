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

    /**
     * @param kind `device-report` | `device-adapt`
     */
    suspend fun submit(kind: String): Result<String> = withContext(Dispatchers.IO) {
        val k = if (kind == "device-adapt") "device-adapt" else "device-report"
        // 不覆盖 QSC_DEVICE_REPORT_URL，走 shell 内置三域名回退
        val script = buildString {
            append("MODDIR='${ModulePaths.MODDIR}'; ")
            append(". \"${'$'}MODDIR/bin/common.sh\" || exit 1; ")
            append("qsc_device_report_post $k; ")
            append("echo RC:${'$'}?")
        }
        val r = root.exec(script)
        val blob = "${r.out}\n${r.err}"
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
                    "适配材料不足：请先插电测开关写出 preferred，或先跑诊断生成 /sdcard/qsc_diagnose.txt",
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
}
