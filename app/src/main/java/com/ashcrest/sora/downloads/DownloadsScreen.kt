package com.ashcrest.sora.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashcrest.sora.app.SoraPageScaffold
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun DownloadsScreen(
    downloads: List<DownloadRecord>,
    blurEnabled: Boolean,
    bottomPadding: Dp,
    onOpen: (DownloadRecord) -> Unit,
    onShare: (DownloadRecord) -> Unit,
    onCancel: (DownloadRecord) -> Unit,
    onDelete: (DownloadRecord) -> Unit,
) {
    SoraPageScaffold(
        title = "下载",
        blurEnabled = blurEnabled,
        bottomPadding = bottomPadding,
    ) {
        if (downloads.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = "还没有下载任务。下载内容保存到系统 Download/Sora 目录。",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }
        items(downloads, key = { it.id }) { record ->
            DownloadRow(
                record = record,
                onOpen = { onOpen(record) },
                onShare = { onShare(record) },
                onCancel = { onCancel(record) },
                onDelete = { onDelete(record) },
            )
        }
    }
}

@Composable
private fun DownloadRow(
    record: DownloadRecord,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        BasicComponent(
            title = record.fileName,
            summary = summaryOf(record),
            onClick = if (record.status == DownloadStatus.SUCCESSFUL) onOpen else onCancel,
            onClickLabel = record.fileName,
            endActions = {
                Row {
                    if (record.status == DownloadStatus.SUCCESSFUL) {
                        TextButton(text = "分享", onClick = onShare)
                    }
                    if (record.isActive) {
                        TextButton(text = "取消", onClick = onCancel)
                    }
                    TextButton(text = "删除", onClick = onDelete)
                }
            },
        )
        val fraction = progressFraction(record)
        if (fraction != null && fraction < 1f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(3.dp)
                    .background(
                        color = MiuixTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(2.dp),
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(3.dp)
                        .background(
                            color = MiuixTheme.colorScheme.primary,
                            shape = RoundedCornerShape(2.dp),
                        )
                )
            }
        }
    }
}

private fun progressFraction(record: DownloadRecord): Float? {
    if (record.contentLength <= 0) return null
    if (record.status != DownloadStatus.RUNNING && record.status != DownloadStatus.PAUSED) return null
    return (record.downloadedBytes.toFloat() / record.contentLength).coerceIn(0f, 1f)
}

private fun summaryOf(record: DownloadRecord): String {
    val status = when (record.status) {
        DownloadStatus.PENDING -> "等待中"
        DownloadStatus.RUNNING -> "下载中"
        DownloadStatus.PAUSED -> "已暂停"
        DownloadStatus.SUCCESSFUL -> "已完成"
        DownloadStatus.FAILED -> record.failureReason ?: "下载失败"
        DownloadStatus.CANCELED -> "已取消"
        else -> record.status
    }
    val size = when {
        record.contentLength > 0 -> "${formatBytes(record.downloadedBytes)} / ${formatBytes(record.contentLength)}"
        record.downloadedBytes > 0 -> formatBytes(record.downloadedBytes)
        else -> null
    }
    return listOfNotNull(status, size).joinToString(" · ")
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format("%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}