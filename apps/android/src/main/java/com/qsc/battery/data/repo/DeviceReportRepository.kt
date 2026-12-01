package com.qsc.battery.data.repo

import com.qsc.battery.core.ModulePaths
import com.qsc.battery.core.RootBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DeviceReportRepository(
    private val root: RootBridge,
) {
    suspend fun isConsented(): Boolean =
        withContext(Dispatchers.IO) {
            val r =
                root.exec(
                    "cat '${ModulePaths.DATADIR}/device_report_consent' 2>/dev/null",
                )
            r.out.trim().startsWith("1")
        }

    suspend fun setConsent(on: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val v = if (on) "1" else "0"
            root
                .exec(
                    "mkdir -p '${ModulePaths.DATADIR}' 2>/dev/null; echo $v > '${ModulePaths.DATADIR}/device_report_consent'",
                ).ok
        }

    /**
     * @param kind `device-report` | `device-adapt`
     */
    suspend fun submit(kind: String): Result<String> =
        withContext(Dispatchers.IO) {
            val k = if (kind == "device-adapt") "device-adapt" else "device-report"
            // 不覆盖 QSC_DEVICE_REPORT_URL，走 shell 内置三域名回退
            val script =
                """
                MODDIR='${ModulePaths.MODDIR}'
                . "${'$'}MODDIR/bin/common.sh" || exit 1
                qsc_device_report_post $k
                echo RC:${'$'}?
                """.trimIndent()
            val r = root.exec(script)
            val blob = "${r.out}\n${r.err}"
            val rc =
                Regex("""RC:(\d+)""")
                    .find(blob)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull()
                    ?: if (r.ok) 0 else 1
            when (rc) {
                0 ->
                    Result.success(
                        if (k == "device-adapt") {
                            "已提交（将创建 GitHub Issue）"
                        } else {
                            "已入队（将批量开草稿 PR 入库）"
                        },
                    )
                2 ->
                    Result.failure(
                        IllegalStateException("无 curl/wget，已写入 pending，请稍后重试"),
                    )
                else -> {
                    val err =
                        root
                            .exec(
                                "cat '${ModulePaths.DATADIR}/device_report_last_error' 2>/dev/null; cat '${ModulePaths.DATADIR}/device_report_last_response' 2>/dev/null",
                            ).out
                    when {
                        err.contains("duplicate_device") ->
                            Result.failure(
                                IllegalStateException("该机型已有适配 Issue，请先搜索仓库 Issues 再补充评论"),
                            )
                        err.contains("duplicate") || err.contains("409") ->
                            Result.failure(IllegalStateException("资料库已有相同记录（排重）"))
                        else ->
                            Result.failure(
                                IllegalStateException(err.ifBlank { "提交失败 rc=$rc" }.take(200)),
                            )
                    }
                }
            }
        }
}
