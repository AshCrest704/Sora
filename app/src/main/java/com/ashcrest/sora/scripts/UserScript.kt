package com.ashcrest.sora.scripts

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_scripts")
data class UserScript(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val namespace: String? = null,
    val version: String? = null,
    val description: String? = null,
    val sourceCode: String,
    val sourceUrl: String? = null,
    val enabled: Boolean = true,
    val matchRules: List<String> = emptyList(),
    val excludeRules: List<String> = emptyList(),
    val runAt: String = "document-idle",
    val grants: List<String> = emptyList(),
    val connectHosts: List<String> = emptyList(),
    val requireUrls: List<String> = emptyList(),
    val updateUrl: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

object UserScriptGrants {
    val supported = setOf(
        "GM_getValue",
        "GM_setValue",
        "GM_deleteValue",
        "GM_listValues",
        "GM_addStyle",
        "GM_log",
        "GM_xmlhttpRequest",
        "GM_registerMenuCommand",
    )

    val knownUnsupported = setOf(
        "GM_notification",
        "GM_openInTab",
        "GM_setClipboard",
        "unsafeWindow",
    )
}
