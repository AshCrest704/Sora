package com.ashcrest.sora.scripts

/**
 * 用户脚本 URL 匹配：支持 `*` 通配符与 `@match` 的 scheme/host/path 形式。
 */
object UserScriptMatcher {

    fun matches(script: UserScript, url: String): Boolean {
        if (!script.enabled) return false
        if (script.excludeRules.any { globMatches(it, url) }) return false
        return script.matchRules.any { globMatches(it, url) }
    }

    fun globMatches(pattern: String, url: String): Boolean {
        val regex = buildRegex(pattern) ?: return false
        return regex.matches(url)
    }

    private fun buildRegex(pattern: String): Regex? {
        if (pattern.isBlank()) return null
        if (pattern == "<all_urls>") return Regex("^https?://.*$")
        val sb = StringBuilder("^")
        var i = 0
        while (i < pattern.length) {
            val c = pattern[i]
            when (c) {
                '*' -> {
                    if (i + 1 < pattern.length && pattern[i + 1] == '*') i++
                    sb.append(".*")
                }
                '?' -> sb.append(".")
                '.', '(', ')', '+', '|', '^', '$', '{', '}', '[', ']', '\\' -> sb.append('\\').append(c)
                else -> sb.append(c)
            }
            i++
        }
        sb.append("$")
        return runCatching { Regex(sb.toString()) }.getOrNull()
    }
}
