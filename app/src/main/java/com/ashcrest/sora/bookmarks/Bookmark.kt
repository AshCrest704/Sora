package com.ashcrest.sora.bookmarks

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val faviconUri: String? = null,
    val coverImageUri: String? = null,
    val customIconUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val sortIndex: Int = 0,
)

/**
 * 图标显示优先级：用户自定义图标 > 网站 favicon > 标题首字文本图标。
 */
fun Bookmark.iconSource(): IconSource = when {
    !customIconUri.isNullOrBlank() -> IconSource.Custom(customIconUri)
    !faviconUri.isNullOrBlank() -> IconSource.Favicon(faviconUri)
    else -> IconSource.Monogram(monogram())
}

fun Bookmark.monogram(): String =
    title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"

sealed interface IconSource {
    data class Custom(val uri: String) : IconSource
    data class Favicon(val uri: String) : IconSource
    data class Monogram(val text: String) : IconSource
}
