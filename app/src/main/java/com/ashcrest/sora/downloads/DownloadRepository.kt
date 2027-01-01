package com.ashcrest.sora.downloads

import kotlinx.coroutines.flow.Flow

class DownloadRepository(private val dao: DownloadDao) {

    fun observeAll(): Flow<List<DownloadRecord>> = dao.observeAll()

    suspend fun getById(id: Long): DownloadRecord? = dao.getById(id)

    suspend fun getByDownloadId(downloadId: Long): DownloadRecord? = dao.getByDownloadId(downloadId)

    suspend fun getActive(): List<DownloadRecord> = dao.getActive()

    suspend fun uniqueFileName(preferred: String): String {
        if (dao.countByFileName(preferred) == 0) return preferred
        val dot = preferred.lastIndexOf('.')
        val base = if (dot > 0) preferred.substring(0, dot) else preferred
        val extension = if (dot > 0) preferred.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = "$base ($index)$extension"
            if (dao.countByFileName(candidate) == 0) return candidate
            index++
        }
    }

    suspend fun record(
        url: String,
        fileName: String,
        mimeType: String?,
        contentLength: Long,
        downloadId: Long?,
    ): Long = dao.insert(
        DownloadRecord(
            url = url,
            fileName = fileName,
            mimeType = mimeType,
            contentLength = contentLength,
            downloadId = downloadId,
            status = DownloadStatus.PENDING,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
        )
    )

    suspend fun update(record: DownloadRecord) {
        dao.update(record.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun delete(id: Long) = dao.deleteById(id)
}
