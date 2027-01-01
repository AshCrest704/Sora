package com.ashcrest.sora.bookmarks

import kotlinx.coroutines.flow.Flow
import java.net.URI

class BookmarkRepository(private val dao: BookmarkDao) {

    fun observeAll(): Flow<List<Bookmark>> = dao.observeAll()

    suspend fun getAll(): List<Bookmark> = dao.getAll()

    suspend fun add(
        title: String,
        url: String,
        faviconUri: String? = null,
        coverImageUri: String? = null,
        customIconUri: String? = null,
    ): Long {
        val now = System.currentTimeMillis()
        val normalizedUrl = url.trim()
        val resolvedTitle = title.trim().ifBlank { titleFromUrl(normalizedUrl) }
        val bookmark = Bookmark(
            title = resolvedTitle,
            url = normalizedUrl,
            faviconUri = faviconUri?.takeIf { it.isNotBlank() } ?: faviconFor(normalizedUrl),
            coverImageUri = coverImageUri,
            customIconUri = customIconUri?.takeIf { it.isNotBlank() },
            createdAt = now,
            updatedAt = now,
            sortIndex = dao.maxSortIndex() + 1,
        )
        return dao.insert(bookmark)
    }

    suspend fun update(bookmark: Bookmark) {
        dao.update(bookmark.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun delete(bookmark: Bookmark) = dao.delete(bookmark)

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun reorder(orderedIds: List<Long>) {
        val now = System.currentTimeMillis()
        orderedIds.forEachIndexed { index, id -> dao.updateSortIndex(id, index, now) }
    }

    companion object {
        fun faviconFor(url: String): String? = runCatching {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            if ((scheme == "http" || scheme == "https") && !host.isNullOrBlank()) {
                val port = if (uri.port > 0) ":${uri.port}" else ""
                "$scheme://$host$port/favicon.ico"
            } else {
                null
            }
        }.getOrNull()

        fun titleFromUrl(url: String): String = runCatching {
            val uri = URI(url)
            uri.host?.removePrefix("www.")?.takeIf { it.isNotBlank() } ?: url
        }.getOrDefault(url)
    }
}
