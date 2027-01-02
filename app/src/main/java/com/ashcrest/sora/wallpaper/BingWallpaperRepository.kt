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

    private companion object {
        const val TAG = "SoraWallpaper"
        const val CACHE_TTL_MS = 20L * 60 * 60 * 1000
    }
    private val cacheFile: File get() = File(context.filesDir, "bing_wallpaper.json")

    suspend fun cached(): BingWallpaper? = withContext(Dispatchers.IO) {
        readCache().current
    }

    suspend fun load(forceRefresh: Boolean = false): BingWallpaperCache =
        withContext(Dispatchers.IO) {
            val cached = readCache()
            val today = java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
            val cacheFresh = cached.fetchedAt > 0 &&
                System.currentTimeMillis() - cached.fetchedAt < CACHE_TTL_MS
            val cachedValid = cached.current != null &&
                cacheFresh &&
                isUsable(cached.current) &&
                (cached.current.date == today || cached.fetchedAt > 0)
            if (!forceRefresh && cachedValid) {
                return@withContext cached
            }
            val fetched = runCatching { fetch() }.onFailure { android.util.Log.w(TAG, "Bing daily fetch failed", it) }.getOrNull()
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
        val local = wallpaper.localPath.takeIf { it.isNotBlank() }?.let(::File)
        if (local != null && local.exists() && local.length() > 0 && isDecodable(local)) return true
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
            val portraitUrl = if (base.isNotBlank()) {
                val portraitPath = base + "_1080x1920.jpg"
                if (portraitPath.startsWith("http")) portraitPath else "https://www.bing.com$portraitPath"
            } else {
                imageUrl
            }
            val date = first["startdate"]?.asString().orEmpty()
            val downloaded = downloadImage(listOf(portraitUrl, imageUrl), date)
            android.util.Log.i(TAG, "Bing daily image: url=$imageUrl portrait=$portraitUrl local=${downloaded?.absolutePath} date=$date")
            return BingWallpaper(
                url = imageUrl,
                title = first["title"]?.asString().orEmpty(),
                copyright = first["copyright"]?.asString().orEmpty(),
                date = date,
                region = "",
                localPath = downloaded?.absolutePath.orEmpty(),
            )
        }
    }

    private fun downloadImage(imageUrls: List<String>, date: String): File? {
        val target = File(context.filesDir, "bing_wallpaper_${date.ifBlank { "current" }}.jpg")
        if (target.exists() && target.length() > 0 && isDecodable(target)) return target
        for (imageUrl in imageUrls) {
            if (imageUrl.isBlank()) continue
            val request = Request.Builder().url(imageUrl).header("User-Agent", "Sora/1.0").build()
            val file = runCatching {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        android.util.Log.w(TAG, "Bing image HTTP ${response.code}: $imageUrl")
                        return@use null
                    }
                    val bytes = response.body.bytes()
                    if (bytes.isEmpty()) return@use null
                    val tmp = File(target.parentFile, target.name + ".tmp")
                    tmp.writeBytes(bytes)
                    if (!isDecodable(tmp)) {
                        tmp.delete()
                        android.util.Log.w(TAG, "Bing image not decodable: $imageUrl (${bytes.size} bytes)")
                        return@use null
                    }
                    if (target.exists()) target.delete()
                    if (!tmp.renameTo(target)) {
                        target.writeBytes(tmp.readBytes())
                        tmp.delete()
                    }
                    target.takeIf { it.exists() && it.length() > 0 }
                }
            }.onFailure { android.util.Log.w(TAG, "Bing image download failed: $imageUrl", it) }.getOrNull()
            if (file != null) return file
        }
        return null
    }

    private fun isDecodable(file: File): Boolean = runCatching {
        val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.absolutePath, options)
        options.outWidth > 0 && options.outHeight > 0
    }.getOrDefault(false)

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
