package com.qsc.battery.data.repo

import com.qsc.battery.core.ModulePaths
import com.qsc.battery.core.RootBridge
import com.qsc.battery.data.i18n.I18nMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** 远程已审核预设（GET /v1/preset 返回的 reviewed 项）；仅用于展示与用户确认后写入 */
data class RecommendedPreset(
    val id: String,
    val name: String,
    val preferredSwitch: String,
    val start: String,
    val stop: String,
    val reassert: String,
    val sampleCount: Int,
)

class DeviceReportRepository(
    private val root: RootBridge,
    private val messages: () -> I18nMessages,
) {
    private fun t(key: String, replacements: Map<String, Any?> = emptyMap()) =
        messages().t(key, replacements)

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
     * 拉取本机型的远程推荐节点（仅 reviewed）。只做 GET，不上传任何资料。
     * 调用方应仅在用户已同意上报时调用（与隐私开关一致）。
     */
    suspend fun fetchRecommendedPreset(): RecommendedPreset? = withContext(Dispatchers.IO) {
        val script = "m=\$(getprop ro.product.model | tr -cd 'A-Za-z0-9._-'); " +
            "d=\$(getprop ro.product.device | tr -cd 'A-Za-z0-9._-'); " +
            "for b in $PRESET_BASES; do " +
            "out=\$(curl -fsS --max-time 10 \"\$b/v1/preset?model=\$m&device=\$d\" 2>/dev/null) || " +
            "out=\$(wget -qO- -T 10 \"\$b/v1/preset?model=\$m&device=\$d\" 2>/dev/null); " +
            "[ -n \"\$out\" ] && { printf '%s' \"\$out\"; exit 0; }; " +
            "done"
        val body = root.exec(script, FETCH_TIMEOUT_MS).out.trim()
        if (body.isEmpty()) return@withContext null
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return@withContext null
        if (!json.optBoolean("ok", false)) return@withContext null
        val arr = json.optJSONArray("presets") ?: return@withContext null
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            if (p.optString("review_status") != "reviewed") continue
            val prof = p.optJSONObject("profile") ?: continue
            val preset = RecommendedPreset(
                id = p.optString("id"),
                name = p.optString("name"),
                preferredSwitch = prof.optString("preferred_switch"),
                start = prof.optString("preferred_start"),
                stop = prof.optString("preferred_stop"),
                reassert = prof.optString("reassert", "0"),
                sampleCount = p.optInt("sample_count", 0),
            )
            if (isSafePreset(preset)) return@withContext preset
        }
        null
    }

    /** 用户确认后写入 device.profile（与 WebUI applyDeviceProfileExport 同一字段） */
    suspend fun applyRecommendedPreset(p: RecommendedPreset): Boolean = withContext(Dispatchers.IO) {
        if (!isSafePreset(p)) return@withContext false
        val f = ModulePaths.DEVICE_PROFILE
        val cmds = mutableListOf(
            "mkdir -p '${ModulePaths.DATADIR}' 2>/dev/null",
            "[ -f '$f' ] || echo '# QSC device.profile' > '$f'",
        )
        val kv = listOf(
            "preferred_switch" to p.preferredSwitch,
            "preferred_start" to p.start,
            "preferred_stop" to p.stop,
            "reassert" to p.reassert,
        )
        for ((k, v) in kv) {
            val sv = v.replace("'", "")
            cmds += "tmp=\"$f.set.\$\$\"; " +
                "awk -v k='$k' -v v='$sv' 'BEGIN{done=0} { if(!done && index(\$0,k\"=\")==1){ print k\"=\"v; done=1 } else print } " +
                "END{ if(!done) print k\"=\"v }' '$f' > \"\$tmp\" && mv -f \"\$tmp\" '$f'"
        }
        root.exec(cmds.joinToString("; ")).ok
    }

    private fun isSafePreset(p: RecommendedPreset): Boolean {
        val path = p.preferredSwitch
        val pathOk = (path.startsWith("/sys/") || path.startsWith("/proc/")) &&
            !path.contains("..") && PATH_RE.matches(path)
        val nodeOk = NODE_RE.matches(p.start) && NODE_RE.matches(p.stop)
        return pathOk && nodeOk && (p.reassert == "0" || p.reassert == "1")
    }

    private fun shellPrelude(): String = "MODDIR='${ModulePaths.MODDIR}'; . \"\$MODDIR/bin/common.sh\" || exit 1; "

    /** 本地诊断：与网络 POST 分步、分超时 */
    private suspend fun ensureDiagnose(): Boolean {
        val script = shellPrelude() + "qsc_device_report_ensure_diagnose; echo RC:\$?"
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
                        t("android.device_report.diagnose_failed"),
                    ),
                )
            }
        }
        val script = shellPrelude() + "qsc_device_report_post $k; echo RC:\$?"
        val r = root.exec(script, NETWORK_TIMEOUT_MS)
        val blob = "${r.out}\n${r.err}"
        if (r.err.trim() == "timeout" && !blob.contains("RC:")) {
            return@withContext Result.failure(
                IllegalStateException(t("android.device_report.network_timeout")),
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
                k != "device-adapt" -> t("android.device_report.reported")
                commented -> t("android.device_report.commented")
                else -> t("android.device_report.issue_created")
            }
            return@withContext Result.success(msg)
        }
        if (rc == 2) {
            return@withContext Result.failure(
                IllegalStateException(t("android.device_report.no_downloader")),
            )
        }
        if (rc == 3) {
            return@withContext Result.failure(
                IllegalStateException(
                    t("android.device_report.diagnose_required"),
                ),
            )
        }
        val err = root.exec(
            "cat '${ModulePaths.DATADIR}/device_report_last_error' 2>/dev/null; " +
                "cat '${ModulePaths.DATADIR}/device_report_last_response' 2>/dev/null",
        ).out
        when {
            err.contains("duplicate") || err.contains("409") -> {
                Result.failure(IllegalStateException(t("android.device_report.duplicate")))
            }

            else -> {
                Result.failure(
                    IllegalStateException(
                        err.ifBlank {
                            t("android.device_report.submit_failed", mapOf("code" to rc))
                        }.take(200),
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

        /** 预设查询只读，超时更短；与模块 device_report.sh 的域名优先级一致 */
        private const val FETCH_TIMEOUT_MS = 35_000L
        private const val PRESET_BASES =
            "https://qsc.angelxyj.dpdns.org https://qsc.angelxyj.ds5.net https://qsc-api.xuxiaomo.workers.dev"
        private val PATH_RE = Regex("^[A-Za-z0-9._/:+-]+$")
        private val NODE_RE = Regex("^[A-Za-z0-9_]{1,16}$")
    }
}
