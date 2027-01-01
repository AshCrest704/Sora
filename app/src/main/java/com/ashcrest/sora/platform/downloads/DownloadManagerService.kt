package com.ashcrest.sora.platform.downloads

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import com.ashcrest.sora.downloads.DownloadRecord
import com.ashcrest.sora.downloads.DownloadStatus

class DownloadManagerService(context: Context) {

    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(DownloadManager::class.java)

    fun enqueue(
        url: String,
        fileName: String,
        mimeType: String?,
        userAgent: String?,
        cookie: String?,
        wifiOnly: Boolean = false,
    ): Long {
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(fileName)
            .setDescription("Sora 下载")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Sora/$fileName")
            .setAllowedOverMetered(!wifiOnly)
            .setAllowedOverRoaming(false)

        mimeType?.takeIf { it.isNotBlank() }?.let(request::setMimeType)
        userAgent?.takeIf { it.isNotBlank() }?.let { request.addRequestHeader("User-Agent", it) }
        cookie?.takeIf { it.isNotBlank() }?.let { request.addRequestHeader("Cookie", it) }
        return manager.enqueue(request)
    }

    fun sync(record: DownloadRecord): DownloadRecord {
        val downloadId = record.downloadId ?: return record
        val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId))
        return cursor.use { if (it != null && it.moveToFirst()) mapCursor(record, it) else record }
    }

    fun pause(downloadId: Long) {
        runCatching { manager.remove(downloadId) }
    }

    fun cancel(downloadId: Long) {
        runCatching { manager.remove(downloadId) }
    }

    fun openUri(downloadId: Long): Uri? =
        runCatching { manager.getUriForDownloadedFile(downloadId) }.getOrNull()

    private fun mapCursor(record: DownloadRecord, cursor: Cursor): DownloadRecord {
        val statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
        val downloadedIndex = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
        val totalIndex = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
        val reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
        val localUriIndex = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)

        val platformStatus = if (statusIndex >= 0) cursor.getInt(statusIndex) else DownloadManager.STATUS_PENDING
        val reason = if (reasonIndex >= 0) cursor.getInt(reasonIndex) else 0
        val downloaded = if (downloadedIndex >= 0) cursor.getLong(downloadedIndex).coerceAtLeast(0L) else 0L
        val total = if (totalIndex >= 0) cursor.getLong(totalIndex) else -1L
        val localUri = if (localUriIndex >= 0) cursor.getString(localUriIndex) else null

        val mappedStatus = when (platformStatus) {
            DownloadManager.STATUS_PENDING -> DownloadStatus.PENDING
            DownloadManager.STATUS_RUNNING -> DownloadStatus.RUNNING
            DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
            DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.SUCCESSFUL
            DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
            else -> record.status
        }
        val failure = if (mappedStatus == DownloadStatus.FAILED) {
            when (reason) {
                DownloadManager.ERROR_INSUFFICIENT_SPACE -> "存储空间不足"
                DownloadManager.ERROR_DEVICE_NOT_FOUND -> "存储设备不可用"
                DownloadManager.ERROR_HTTP_DATA_ERROR -> "网络传输中断"
                DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "服务器拒绝下载请求"
                DownloadManager.ERROR_CANNOT_RESUME -> "无法继续下载"
                else -> "下载失败（原因码 $reason）"
            }
        } else {
            null
        }

        return record.copy(
            status = mappedStatus,
            downloadedBytes = downloaded,
            contentLength = if (total > 0) total else record.contentLength,
            localUri = localUri ?: record.localUri,
            failureReason = failure,
            updatedAt = System.currentTimeMillis(),
        )
    }
}
