package com.qsc.battery.data.i18n

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.qsc.battery.core.ModulePaths
import com.qsc.battery.core.RootBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class I18nMessages(
    val locale: String,
    private val messages: Map<String, String>,
    private val fallback: Map<String, String>,
) {
    fun t(key: String, replacements: Map<String, Any?> = emptyMap()): String {
        var text = messages[key] ?: fallback[key] ?: key
        replacements.forEach { (name, value) ->
            text = text.replace("{$name}", value?.toString().orEmpty())
        }
        return text
    }

    companion object {
        val Empty = I18nMessages(LocaleRepository.DEFAULT_LOCALE, emptyMap(), emptyMap())
    }
}

val LocalI18nMessages = staticCompositionLocalOf { I18nMessages.Empty }

@Composable
fun t(key: String, replacements: Map<String, Any?> = emptyMap()): String = LocalI18nMessages.current.t(key, replacements)

class LocaleRepository(
    context: Context,
    private val root: RootBridge,
) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()
    private val assetCache = ConcurrentHashMap<String, Map<String, String>>()
    private val fallbackMessages = loadAsset(DEFAULT_LOCALE)
    private val initialSelection = preferences.getString(PREFERENCE_LOCALE, null)
        ?.takeIf(::isValidSelection)
        ?: SYSTEM_LOCALE
    private val initialLocale = resolveLocale(initialSelection)
    private val _selection = MutableStateFlow(initialSelection)
    val selection: StateFlow<String> = _selection.asStateFlow()
    private val _messages = MutableStateFlow(messagesFor(initialLocale))
    val messages: StateFlow<I18nMessages> = _messages.asStateFlow()

    suspend fun refresh(fetchRemote: Boolean = true) = withContext(Dispatchers.IO) {
        val selected = resolveSelection()
        val locale = resolveLocale(selected)
        _selection.value = selected
        val next = messagesFor(locale, loadModulePack(locale))
        if (_messages.value != next) _messages.value = next
        if (fetchRemote && shouldSoftRefresh(locale)) refreshRemote(locale)
    }

    suspend fun refreshLanguagePack(): Boolean = withContext(Dispatchers.IO) {
        val selected = resolveSelection()
        val locale = resolveLocale(selected)
        _selection.value = selected
        val next = messagesFor(locale, loadModulePack(locale))
        if (_messages.value != next) _messages.value = next
        refreshRemote(locale)
    }

    suspend fun setLocale(selection: String): Boolean = withContext(Dispatchers.IO) {
        require(isValidSelection(selection)) { "Unsupported locale selection" }
        preferences.edit().putString(PREFERENCE_LOCALE, selection).apply()
        _selection.value = selection
        val locale = resolveLocale(selection)
        val next = messagesFor(locale)
        if (_messages.value != next) _messages.value = next
        val moduleWritten = writeModuleSelection(selection)
        // 切换语言时强制拉一次该语言包，避免 24h 节流挡住新 locale
        refreshRemote(locale)
        moduleWritten
    }

    private suspend fun resolveSelection(): String {
        val stored = preferences.getString(PREFERENCE_LOCALE, null)
        if (stored != null && isValidSelection(stored)) return stored
        for (path in listOf(ModulePaths.POWER_CONF, ModulePaths.CONF)) {
            val configured = root.readFile(path)
                ?.lineSequence()
                ?.map(String::trim)
                ?.firstOrNull { it.startsWith("$PREFERENCE_LOCALE=") }
                ?.substringAfter('=')
                ?.substringBefore('#')
                ?.trim()
            if (configured != null && isValidSelection(configured)) return configured
        }
        return SYSTEM_LOCALE
    }

    private fun messagesFor(
        locale: String,
        moduleMessages: Map<String, String> = emptyMap(),
    ): I18nMessages {
        val bundled = loadAsset(locale)
        val selected = bundled + moduleMessages + (loadFile(cacheFile(locale)) ?: emptyMap())
        return I18nMessages(locale, selected, fallbackMessages)
    }

    private fun shouldSoftRefresh(locale: String): Boolean {
        val fetchedAt = preferences.getLong("$PREFERENCE_FETCHED_AT_PREFIX$locale", 0L)
        return fetchedAt <= 0L || System.currentTimeMillis() - fetchedAt >= SOFT_REFRESH_INTERVAL_MS
    }

    private suspend fun refreshRemote(locale: String): Boolean = withContext(Dispatchers.IO) {
        // 总预算约 18s：单请求 callTimeout=12s，避免 Worker→Pages 串行拖死 UI 协程
        val remote = withTimeoutOrNull(18_000L) {
            fetchWorkerPack(locale) ?: fetchStaticPack(locale)
        } ?: return@withContext false
        if (!writeCache(locale, remote.raw)) return@withContext false
        // 模块 shell 只需要 shared + module 范围，写盘前裁剪，减少 qsc_t 的 grep 体积
        root.writeFile("${ModulePaths.DATADIR}/i18n/$locale.json", moduleScopeRaw(remote.messages))
        preferences.edit()
            .putLong("$PREFERENCE_FETCHED_AT_PREFIX$locale", System.currentTimeMillis())
            .apply()
        if (_messages.value.locale == locale) {
            _messages.value = I18nMessages(
                locale,
                loadAsset(locale) + remote.messages,
                fallbackMessages,
            )
        }
        true
    }

    private fun fetchWorkerPack(locale: String): RemotePack? {
        for (base in WORKER_BASES) {
            val catalog = getJson("$base/v1/i18n/catalog") ?: continue
            if (!catalog.optJSONObject("locales").hasLocale(locale)) continue
            parsePack(getText("$base/v1/i18n/$locale") ?: continue)?.let { return it }
        }
        return null
    }

    private fun fetchStaticPack(locale: String): RemotePack? {
        val catalog = getJson("$STATIC_BASE/catalog.json")
        val entry = catalog?.optJSONObject("locales")?.optJSONObject(locale)
        val file = entry?.optString("file")
            ?.takeIf(::isSafeStaticFile)
            ?: "$locale.json"
        return parsePack(getText("$STATIC_BASE/$file") ?: return null)
    }

    private fun getJson(url: String): JSONObject? = getText(url)?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun getText(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body ?: return@use null
                val length = body.contentLength()
                if (length > MAX_PACK_BYTES) return@use null
                body.string().takeIf { it.toByteArray().size.toLong() <= MAX_PACK_BYTES }
            }
        }.getOrNull()
    }

    private fun parsePack(raw: String): RemotePack? {
        val rootObject = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val objectWithMessages = rootObject.optJSONObject("messages") ?: rootObject
        val parsed = parseMessages(objectWithMessages) ?: return null
        if (parsed.isEmpty()) return null
        val canonical = JSONObject(parsed).toString(2)
        return RemotePack(canonical, parsed)
    }

    private fun loadAsset(locale: String): Map<String, String> = assetCache.getOrPut(locale) {
        runCatching {
            appContext.assets.open("i18n/$locale.json")
                .bufferedReader()
                .use { parseMessages(JSONObject(it.readText())) ?: emptyMap() }
        }.getOrDefault(emptyMap())
    }

    private fun loadFile(file: File): Map<String, String>? {
        if (!file.isFile || file.length() !in 1..MAX_PACK_BYTES) return null
        return runCatching { parsePack(file.readText())?.messages }.getOrNull()
    }

    private suspend fun loadModulePack(locale: String): Map<String, String> {
        val raw = root.readFile("${ModulePaths.DATADIR}/i18n/$locale.json") ?: return emptyMap()
        return parsePack(raw)?.messages ?: emptyMap()
    }

    private fun parseMessages(json: JSONObject): Map<String, String>? {
        val result = linkedMapOf<String, String>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = json.opt(key)
            if (
                key.length > MAX_KEY_LENGTH ||
                value !is String ||
                value.length > MAX_MESSAGE_LENGTH
            ) {
                return null
            }
            result[key] = value
        }
        return result
    }

    private fun writeCache(locale: String, raw: String): Boolean = runCatching {
        val target = cacheFile(locale)
        target.parentFile?.mkdirs()
        val temporary = File(target.parentFile, "${target.name}.tmp")
        temporary.writeText(raw)
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }
        true
    }.getOrDefault(false)

    private fun cacheFile(locale: String) = File(appContext.filesDir, "i18n/$locale.json")

    private suspend fun writeModuleSelection(selection: String): Boolean {
        val value = if (isValidSelection(selection)) selection else return false
        val file = ModulePaths.POWER_CONF
        val script = "mkdir -p '${ModulePaths.MODDIR}/config'; " +
            "[ -f '$file' ] || printf '# QSC power conf\\n' > '$file'; " +
            "tmp='$file.i18n.\$\$'; " +
            "awk -v k='$PREFERENCE_LOCALE' -v v='$value' '" +
            "BEGIN{done=0} {if(!done && index(\$0,k\"=\")==1){print k\"=\"v;done=1}else print} " +
            "END{if(!done)print k\"=\"v}' '$file' > \"\$tmp\" && mv -f \"\$tmp\" '$file'"
        return root.exec(script).ok
    }

    private fun resolveLocale(selection: String): String {
        if (selection != SYSTEM_LOCALE) return normalizeLocale(selection)
        return normalizeLocale(Locale.getDefault().toLanguageTag())
    }

    // 仅中文系统走中文包，其余（含空值）统一回退 en-US
    private fun normalizeLocale(locale: String): String = if (
        locale.replace('_', '-').startsWith("zh", ignoreCase = true)
    ) {
        DEFAULT_LOCALE
    } else {
        ENGLISH_LOCALE
    }

    private fun moduleScopeRaw(messages: Map<String, String>): String =
        JSONObject(messages.filterKeys { MODULE_KEY_HEADS.contains(it.substringBefore('.')) }).toString(2)

    private fun isSafeStaticFile(file: String): Boolean {
        val parts = file.replace('\\', '/').split('/')
        return STATIC_FILE.matches(file) && parts.none { it.isBlank() || it == "." || it == ".." }
    }

    private fun isValidSelection(value: String): Boolean = value == SYSTEM_LOCALE || value == DEFAULT_LOCALE || value == ENGLISH_LOCALE

    private fun JSONObject?.hasLocale(locale: String): Boolean = this?.optJSONObject(locale) != null

    private data class RemotePack(
        val raw: String,
        val messages: Map<String, String>,
    )

    companion object {
        const val SYSTEM_LOCALE = "system"
        const val DEFAULT_LOCALE = "zh-CN"
        const val ENGLISH_LOCALE = "en-US"
        private const val PREFERENCES_NAME = "qsc_i18n"
        private const val PREFERENCE_LOCALE = "ui_locale"
        private const val PREFERENCE_FETCHED_AT_PREFIX = "fetched_at_"
        private const val SOFT_REFRESH_INTERVAL_MS = 24L * 60L * 60L * 1_000L
        private const val MAX_PACK_BYTES = 1_048_576L
        private const val MAX_KEY_LENGTH = 160
        private const val MAX_MESSAGE_LENGTH = 8_192
        private val STATIC_FILE = Regex("""[A-Za-z0-9._/-]+\.json""")
        // 与 i18n/scopes.json 的 module 范围（shared + module）一致；check-i18n 会校验此处
        private val MODULE_KEY_HEADS = setOf(
            "app",
            "action",
            "install",
            "hot_update",
            "status",
            "notify",
            "log",
            "common",
            "low_batt",
        )
        private val WORKER_BASES = listOf(
            "https://qsc.angelxyj.dpdns.org",
            "https://qsc.angelxyj.ds5.net",
            "https://qsc-api.xuxiaomo.workers.dev",
        )
        private const val STATIC_BASE = "https://eikeitsu.github.io/QSC-Battery/i18n"
    }
}
