package com.ashcrest.sora.history

import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: HistoryDao) {

    fun observeAll(): Flow<List<BrowserHistory>> = dao.observeAll()

    suspend fun record(
        title: String,
        url: String,
        faviconUri: String? = null,
        enabled: Boolean = true,
    ) {
        if (!enabled) return
        if (url.isBlank() || url.startsWith("about:")) return
        val existing = dao.findByUrl(url)
        val now = System.currentTimeMillis()
        if (existing != null) {
            dao.insert(
                existing.copy(
                    title = title.ifBlank { existing.title },
                    visitedAt = now,
                    visitCount = existing.visitCount + 1,
                    faviconUri = faviconUri ?: existing.faviconUri,
                )
            )
        } else {
            dao.insert(BrowserHistory(title = title.ifBlank { url }, url = url, visitedAt = now, faviconUri = faviconUri))
        }
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun clear() = dao.clear()
}
