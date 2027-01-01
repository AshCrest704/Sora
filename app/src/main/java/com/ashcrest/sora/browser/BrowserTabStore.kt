package com.ashcrest.sora.browser

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class StoredBrowserTab(
    val url: String,
    val title: String = "",
    val isPrivate: Boolean = false,
)

class BrowserTabStore(context: Context) {

    private val file = File(context.filesDir, "browser_tabs.json")
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun load(): List<StoredBrowserTab> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            json.decodeFromString<List<StoredBrowserTab>>(file.readText())
        }.getOrDefault(emptyList())
    }

    suspend fun save(tabs: List<StoredBrowserTab>) = withContext(Dispatchers.IO) {
        saveNow(tabs)
    }

    /** 同步写盘：供 Activity 销毁路径使用，避免协程被取消后丢状态。 */
    fun saveNow(tabs: List<StoredBrowserTab>) {
        runCatching {
            file.writeText(json.encodeToString<List<StoredBrowserTab>>(tabs))
        }
    }
}
