package com.ashcrest.sora.downloads

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloads")
data class DownloadRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    val mimeType: String? = null,
    val contentLength: Long = -1,
    val downloadedBytes: Long = 0,
    val status: String = "pending",
    val localUri: String? = null,
    val downloadId: Long? = null,
    val failureReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val isActive: Boolean
        get() = status == DownloadStatus.PENDING ||
            status == DownloadStatus.RUNNING ||
            status == DownloadStatus.PAUSED
}

object DownloadStatus {
    const val PENDING = "pending"
    const val RUNNING = "running"
    const val PAUSED = "paused"
    const val SUCCESSFUL = "successful"
    const val FAILED = "failed"
    const val CANCELED = "canceled"
}
