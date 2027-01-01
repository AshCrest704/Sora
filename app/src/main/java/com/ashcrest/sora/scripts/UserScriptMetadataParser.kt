package com.ashcrest.sora.scripts

/**
 * 解析 Tampermonkey / ScriptCat 常见 `.user.js` 元数据块。
 */
object UserScriptMetadataParser {

    data class Metadata(
        val name: String,
        val namespace: String?,
        val version: String?,
        val description: String?,
        val matchRules: List<String>,
        val includeRules: List<String>,
        val excludeRules: List<String>,
        val runAt: String,
        val grants: List<String>,
        val requires: List<String>,
        val connectHosts: List<String>,
        val updateUrl: String?,
    )

    private val headerRegex = Regex("//\\s*==UserScript==([\\s\\S]*?)//\\s*==/UserScript==")
    private val lineRegex = Regex("^//\\s*@([\\w-]+)\\s*(.*)$")

    fun parse(source: String): Metadata? {
        val block = headerRegex.find(source)?.groupValues?.get(1) ?: return null
        val values = mutableMapOf<String, MutableList<String>>()
        block.lineSequence().forEach { raw ->
            val line = raw.trim()
            val match = lineRegex.matchEntire(line) ?: return@forEach
            val key = match.groupValues[1]
            val value = match.groupValues[2].trim()
            values.getOrPut(key) { mutableListOf() }.add(value)
        }
        val name = values["name"]?.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return Metadata(
            name = name,
            namespace = values["namespace"]?.firstOrNull(),
            version = values["version"]?.firstOrNull(),
            description = values["description"]?.firstOrNull(),
            matchRules = values["match"].orEmpty(),
            includeRules = values["include"].orEmpty(),
            excludeRules = values["exclude"].orEmpty(),
            runAt = values["run-at"]?.firstOrNull() ?: "document-idle",
            grants = values["grant"].orEmpty(),
            requires = values["require"].orEmpty(),
            connectHosts = values["connect"].orEmpty(),
            updateUrl = values["updateURL"]?.firstOrNull()
                ?: values["downloadURL"]?.firstOrNull(),
        )
    }

    fun toUserScript(source: String, sourceUrl: String? = null): UserScript? {
        val meta = parse(source) ?: return null
        return UserScript(
            name = meta.name,
            namespace = meta.namespace,
            version = meta.version,
            description = meta.description,
            sourceCode = source,
            sourceUrl = sourceUrl,
            matchRules = meta.matchRules + meta.includeRules,
            excludeRules = meta.excludeRules,
            runAt = meta.runAt,
            grants = meta.grants,
            connectHosts = meta.connectHosts,
            requireUrls = meta.requires,
            updateUrl = meta.updateUrl,
        )
    }

    fun parseVersion(source: String): String? = parse(source)?.version
}
