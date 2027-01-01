package com.ashcrest.sora.util

import java.net.IDN
import java.net.URLEncoder

/**
 * 地址栏、首页搜索框、书签打开入口共用的 URL / 搜索词解析器。
 */
object UrlResolver {

    private val schemeRegex = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
    private val hostLikeRegex = Regex(
        "^([a-zA-Z0-9]([a-zA-Z0-9-]*[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,}(:\\d+)?(/.*)?$"
    )
    private val ipv4Regex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?(/.*)?$")
    private val localhostRegex = Regex("^localhost(:\\d+)?(/.*)?$", RegexOption.IGNORE_CASE)

    enum class SearchEngine(val id: String, val label: String, val queryUrl: String) {
        BING("bing", "Bing", "https://www.bing.com/search?q=%s"),
        GOOGLE("google", "Google", "https://www.google.com/search?q=%s"),
        BAIDU("baidu", "百度", "https://www.baidu.com/s?wd=%s"),
        DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s");

        companion object {
            fun fromId(id: String?): SearchEngine = entries.firstOrNull { it.id == id } ?: BING
        }
    }

    sealed interface Result {
        data class Url(val url: String) : Result
        data class Search(val query: String, val url: String) : Result
    }

    fun resolve(input: String, engine: SearchEngine = SearchEngine.BING): Result? {
        val text = input.trim()
        if (text.isEmpty()) return null

        if (schemeRegex.containsMatchIn(text)) {
            val normalized = normalizeScheme(text)
            return Result.Url(normalized)
        }

        if (text.startsWith("about:") || text.startsWith("data:") || text.startsWith("file:")) {
            return Result.Url(text)
        }

        if (looksLikeHost(text)) {
            return Result.Url("https://${normalizeHost(text)}")
        }

        return Result.Search(text, buildSearchUrl(text, engine))
    }

    fun buildSearchUrl(query: String, engine: SearchEngine = SearchEngine.BING): String {
        val encoded = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
        return engine.queryUrl.format(encoded)
    }

    fun normalizeScheme(url: String): String {
        val lower = url.substringBefore("://").lowercase()
        return lower + url.substring(lower.length)
    }

    private fun looksLikeHost(text: String): Boolean {
        if (text.contains(' ')) return false
        if (localhostRegex.matches(text)) return true
        if (ipv4Regex.matches(text)) return true
        return hostLikeRegex.matches(text)
    }

    private fun normalizeHost(text: String): String {
        val hostPart = text.substringBefore('/')
        val rest = text.removePrefix(hostPart)
        val host = hostPart.substringBefore(':')
        val port = hostPart.removePrefix(host)
        val asciiHost = runCatching { IDN.toASCII(host) }.getOrDefault(host)
        return asciiHost + port + rest
    }
}
