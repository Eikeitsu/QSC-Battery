package com.qsc.battery.data.net

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 基于系统 HttpURLConnection 的 GET 封装（阻塞调用，需在 IO 线程使用）。
 * 手动跟随重定向：GitHub Release 等下载会跳到其它域名；拒绝 https 降级到 http。
 */
class HttpFetcher(
    private val connectTimeoutMs: Int,
    private val readTimeoutMs: Int,
    private val userAgent: String? = null,
) {
    class Response(
        val code: Int,
        /** 响应头声明的长度，未知时为 -1 */
        val contentLength: Long,
        val body: InputStream,
    ) {
        val isSuccessful: Boolean get() = code in 200..299

        fun text(): String = body.bufferedReader(Charsets.UTF_8).readText()
    }

    fun <T> get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        block: (Response) -> T,
    ): T {
        var current = URL(url)
        repeat(MAX_REDIRECTS + 1) {
            val conn = current.openConnection() as HttpURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = connectTimeoutMs
                conn.readTimeout = readTimeoutMs
                conn.requestMethod = "GET"
                userAgent?.let { conn.setRequestProperty("User-Agent", it) }
                headers.forEach { (name, value) -> conn.setRequestProperty(name, value) }
                val code = conn.responseCode
                if (code in REDIRECT_CODES) {
                    val location = conn.getHeaderField("Location") ?: throw IOException("HTTP $code without Location")
                    val next = URL(current, location)
                    if (current.protocol == "https" && next.protocol != "https") {
                        throw IOException("refused insecure redirect")
                    }
                    current = next
                    return@repeat
                }
                val stream = if (code in 200..299) {
                    conn.inputStream
                } else {
                    conn.errorStream ?: ByteArrayInputStream(ByteArray(0))
                }
                return stream.use { block(Response(code, conn.contentLengthLong, it)) }
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("too many redirects")
    }

    private companion object {
        const val MAX_REDIRECTS = 5
        val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
