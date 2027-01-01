package com.ashcrest.sora.scripts

import android.webkit.JavascriptInterface
import android.webkit.WebView
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

data class GmMenuCommand(
    val tabId: Long,
    val token: String,
    val commandId: String,
    val scriptId: Long,
    val title: String,
)

/**
 * 单个 WebView 的受控 GM API 桥。
 *
 * 网页只能看到随机命名的桥对象，但不知道每个脚本随机 token，也无法绕过 grant 与 @connect 校验。
 * 每个脚本的 GM 存储按 scriptId 隔离；网络请求不携带网页 Cookie，并拒绝敏感请求头。
 */
class GMApiBridge(
    private val webView: WebView,
    private val store: GMValueStore,
    private val client: OkHttpClient,
    private val dispatchGlobalName: String,
    private val onLog: (String) -> Unit,
    private val onMenuCommand: (scriptId: Long, token: String, commandId: String, title: String) -> Unit,
) {

    private data class ScriptContext(
        val scriptId: Long,
        val grants: Set<String>,
        val connectHosts: Set<String>,
        val pageHost: String,
    )

    private val contexts = ConcurrentHashMap<String, ScriptContext>()

    fun registerScript(token: String, script: UserScript, pageHost: String) {
        contexts[token] = ScriptContext(
            scriptId = script.id,
            grants = script.grants.toSet(),
            connectHosts = script.connectHosts.toSet(),
            pageHost = pageHost.lowercase(),
        )
    }

    fun clearScripts() {
        contexts.clear()
    }

    @JavascriptInterface
    fun gmGetValue(token: String, key: String, defaultValue: String?): String? {
        val context = authorized(token, "GM_getValue") ?: return defaultValue
        return store.get(context.scriptId, key) ?: defaultValue
    }

    @JavascriptInterface
    fun gmSetValue(token: String, key: String, value: String) {
        val context = authorized(token, "GM_setValue") ?: return
        store.set(context.scriptId, key, value)
    }

    @JavascriptInterface
    fun gmDeleteValue(token: String, key: String) {
        val context = authorized(token, "GM_deleteValue") ?: return
        store.delete(context.scriptId, key)
    }

    @JavascriptInterface
    fun gmListValues(token: String): String {
        val context = authorized(token, "GM_listValues") ?: return "{}"
        return JSONObject(store.list(context.scriptId)).toString()
    }

    @JavascriptInterface
    fun gmLog(token: String, message: String) {
        val context = contexts[token] ?: return
        if (!context.grants.contains("GM_log")) return
        val sanitized = message.replace(Regex("[\\r\\n]+"), " ").take(800)
        onLog("[脚本 ${context.scriptId}] $sanitized")
    }

    /**
     * 返回非空字符串表示同步拒绝原因；异步结果通过 window[dispatchGlobalName] 回调。
     */
    @JavascriptInterface
    fun gmRequest(token: String, requestId: String, detailsJson: String): String? {
        val context = authorized(token, "GM_xmlhttpRequest")
            ?: return "脚本未声明 GM_xmlhttpRequest 权限"
        val details = runCatching { JSONObject(detailsJson) }.getOrNull()
            ?: return "请求参数不是合法 JSON"
        val url = details.optString("url").trim()
        val uri = runCatching { java.net.URI(url) }.getOrNull()
            ?: return "URL 无效"
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        if ((scheme != "http" && scheme != "https") || host.isNullOrBlank()) {
            return "仅允许 http/https 网络请求"
        }
        if (!isConnectAllowed(context, host)) {
            return "目标域名 $host 不在脚本 @connect 白名单内"
        }

        val method = details.optString("method", "GET").uppercase()
        if (method !in setOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD")) {
            return "不支持的 HTTP 方法：$method"
        }

        val headers = linkedMapOf<String, String>()
        details.optJSONObject("headers")?.let { headerObject ->
            val keys = headerObject.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val value = headerObject.optString(name)
                val lower = name.lowercase()
                if (lower in blockedHeaders || name.contains('\n') || value.contains('\n')) continue
                headers[name] = value
            }
        }

        val bodyText = if (details.isNull("data")) null else details.optString("data")
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "Sora/1.0")
        headers.forEach { (name, value) -> requestBuilder.header(name, value) }

        val requestBody = when {
            method in setOf("GET", "HEAD") -> null
            bodyText != null -> bodyText.toRequestBody(
                headers.entries.firstOrNull { it.key.equals("Content-Type", true) }
                    ?.value
                    ?.toMediaTypeOrNull()
            )
            else -> ByteArray(0).toRequestBody(null)
        }
        requestBuilder.method(method, requestBody)

        client.newCall(requestBuilder.build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                dispatch(token, requestId, errorPayload("网络请求失败：${e.message ?: e.javaClass.simpleName}"))
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = runCatching {
                        it.body?.string().orEmpty().take(MAX_RESPONSE_CHARS)
                    }.getOrDefault("")
                    val headersJson = JSONObject()
                    it.headers.forEach { (name, value) ->
                        if (headersJson.has(name)) {
                            headersJson.put(name, headersJson.optString(name) + "\n" + value)
                        } else {
                            headersJson.put(name, value)
                        }
                    }
                    val payload = JSONObject()
                        .put("status", it.code)
                        .put("statusText", it.message)
                        .put("responseText", body)
                        .put("responseHeaders", headersJson.toString())
                        .put("finalUrl", it.request.url.toString())
                    dispatch(token, requestId, payload.toString())
                }
            }
        })
        return null
    }

    @JavascriptInterface
    fun gmRegisterMenuCommand(token: String, commandId: String, title: String) {
        val context = authorized(token, "GM_registerMenuCommand") ?: return
        val cleanTitle = title.replace(Regex("[\\r\\n]+"), " ").trim().take(80)
        if (cleanTitle.isNotBlank()) {
            onMenuCommand(context.scriptId, token, commandId, cleanTitle)
        }
    }

    private fun authorized(token: String, grant: String): ScriptContext? =
        contexts[token]?.takeIf { it.grants.contains(grant) }

    private fun dispatch(token: String, requestId: String, payload: String) {
        val tokenLiteral = JSONObject.quote(token)
        val requestLiteral = JSONObject.quote(requestId)
        val payloadLiteral = JSONObject.quote(payload)
        val js = """
            (function(){
              var registry = window[${JSONObject.quote(dispatchGlobalName)}];
              var entry = registry && registry[$tokenLiteral];
              if (entry && typeof entry.dispatch === 'function') {
                entry.dispatch($requestLiteral, $payloadLiteral);
              }
            })();
        """.trimIndent()
        webView.post { webView.evaluateJavascript(js, null) }
    }

    private fun errorPayload(message: String): String =
        JSONObject().put("error", message).toString()

    private fun isConnectAllowed(context: ScriptContext, host: String): Boolean {
        val normalizedHost = host.lowercase()
        return context.connectHosts.any { raw ->
            val rule = raw.trim().lowercase().substringBefore(':')
            when {
                rule.isEmpty() -> false
                rule == "*" -> true
                rule == "self" -> normalizedHost == context.pageHost
                rule.startsWith("*.") -> {
                    val suffix = rule.removePrefix("*.")
                    normalizedHost == suffix || normalizedHost.endsWith(".$suffix")
                }
                else -> normalizedHost == rule
            }
        }
    }

    companion object {
        private const val MAX_RESPONSE_CHARS = 5 * 1024 * 1024
        private val blockedHeaders = setOf(
            "host",
            "cookie",
            "origin",
            "referer",
            "content-length",
            "connection",
            "transfer-encoding",
            "proxy-authorization",
        )
    }
}

interface GMValueStore {
    fun get(scriptId: Long, key: String): String?
    fun set(scriptId: Long, key: String, value: String)
    fun delete(scriptId: Long, key: String)
    fun list(scriptId: Long): Map<String, String>
}
