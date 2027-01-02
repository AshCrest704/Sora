package com.ashcrest.sora.wallpaper

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Bing 每日壁纸：每日刷新一次，本地缓存当前与上一张，失败时回退缓存。
 */
class BingWallpaperRepository(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build(),
) {

    private val json = Json { ignoreUnknownKeys = true }
    private val cacheFile: File get() = File(context.filesDir, "bing_wallpaper.json")

    suspend fun cached(): BingWallpaper? = withContext(Dispatchers.IO) {
        readCache().current
    }

    suspend fun load(forceRefresh: Boolean = false): BingWallpaperCache =
        withContext(Dispatchers.IO) {
            val cached = readCache()
            val today = java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
            val cachedValid = cached.current != null &&
                cached.current.date == today &&
                isUsable(cached.current)
            if (!forceRefresh && cachedValid) {
                return@withContext cached
            }
            val fetched = runCatching { fetch() }.getOrNull()
            if (fetched == null) {
                return@withContext if (cached.current != null && isUsable(cached.current)) cached else BingWallpaperCache()
            }
            val updated = BingWallpaperCache(
                current = fetched,
                previous = cached.current?.takeIf { it.url != fetched.url } ?: cached.previous,
                fetchedAt = System.currentTimeMillis(),
            )
            writeCache(updated)
            updated
        }

    private fun isUsable(wallpaper: BingWallpaper): Boolean {
        if (wallpaper.localPath.isNotBlank() && File(wallpaper.localPath).exists()) return true
        val imageId = wallpaper.url.substringAfter("th?id=", "")
        return imageId.substringBefore('&').contains('_')
    }

    private fun fetch(): BingWallpaper {
        val url = "https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=1"
        val request = Request.Builder().url(url).header("User-Agent", "Sora/1.0").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val root = json.parseToJsonElement(body)
            val images = root.asObject()["images"]?.asArray() ?: error("no images")
            val first = images.firstOrNull()?.asObject() ?: error("empty images")
            val fullUrl = first["url"]?.asString().orEmpty()
            val base = first["urlbase"]?.asString().orEmpty()
            val path = when {
                fullUrl.isNotBlank() -> fullUrl
                base.isNotBlank() -> "${base}_1920x1080.jpg"
                else -> error("missing wallpaper url")
            }
            val imageUrl = if (path.startsWith("http")) path else "https://www.bing.com$path"
            val date = first["startdate"]?.asString().orEmpty()
            val localPath = downloadImage(imageUrl, date)?.absolutePath.orEmpty()
            return BingWallpaper(
                url = imageUrl,
                title = first["title"]?.asString().orEmpty(),
                copyright = first["copyright"]?.asString().orEmpty(),
                date = date,
                region = "",
                localPath = localPath,
            )
        }
    }

    private fun downloadImage(imageUrl: String, date: String): File? {
        val target = File(context.filesDir, "bing_wallpaper_${date.ifBlank { "current" }}.jpg")
        if (target.exists() && target.length() > 0) return target
        val request = Request.Builder().url(imageUrl).header("User-Agent", "Sora/1.0").build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                val tmp = File(target.parentFile, target.name + ".tmp")
                tmp.writeBytes(body.bytes())
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    target.writeBytes(tmp.readBytes())
                    tmp.delete()
                }
                target.takeIf { it.exists() && it.length() > 0 }
            }
        }.getOrNull()
    }

    private fun readCache(): BingWallpaperCache {
        if (!cacheFile.exists()) return BingWallpaperCache()
        return runCatching {
            json.decodeFromString(BingWallpaperCache.serializer(), cacheFile.readText())
        }.getOrDefault(BingWallpaperCache())
    }

    private fun writeCache(cache: BingWallpaperCache) {
        runCatching {
            cacheFile.writeText(json.encodeToString(BingWallpaperCache.serializer(), cache))
        }
    }
}

private fun kotlinx.serialization.json.JsonElement.asObject(): kotlinx.serialization.json.JsonObject =
    this as kotlinx.serialization.json.JsonObject

private fun kotlinx.serialization.json.JsonElement.asArray(): kotlinx.serialization.json.JsonArray =
    this as kotlinx.serialization.json.JsonArray

private fun kotlinx.serialization.json.JsonElement.asString(): String =
    (this as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
