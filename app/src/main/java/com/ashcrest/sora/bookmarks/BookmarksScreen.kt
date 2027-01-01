package com.ashcrest.sora.bookmarks

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashcrest.sora.app.SoraEmptyHint
import com.ashcrest.sora.app.SoraActionButton
import com.ashcrest.sora.app.SoraPageScaffold
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add

@Composable
fun BookmarksScreen(
    bookmarks: List<Bookmark>,
    blurEnabled: Boolean,
    bottomPadding: Dp,
    onOpenUrl: (String) -> Unit,
    onAdd: (title: String, url: String, customIconUri: String?) -> Unit,
    onUpdate: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
) {
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Bookmark?>(null) }
    val editingTarget = editing

    SoraPageScaffold(
        title = "书签",
        blurEnabled = blurEnabled,
        bottomPadding = bottomPadding,
        actions = {
            SoraActionButton(
                symbol = MiuixIcons.Symbol.Add,
                label = "添加书签",
                onClick = { showAdd = true },
            )
        },
        dialogs = { backdrop ->
            BookmarkEditorDialog(
                show = showAdd,
                bookmark = null,
                backdrop = backdrop,
                onDismiss = { showAdd = false },
                onSave = { title, url, icon -> onAdd(title, url, icon) },
            )
            BookmarkEditorDialog(
                show = editingTarget != null,
                bookmark = editingTarget,
                backdrop = backdrop,
                onDismiss = { editing = null },
                onSave = { title, url, icon ->
                    val target = editingTarget ?: return@BookmarkEditorDialog
                    onUpdate(
                        target.copy(
                            title = title.ifBlank { target.title },
                            url = url,
                            customIconUri = icon,
                            updatedAt = System.currentTimeMillis(),
                        )
                    )
                },
            )
        },
    ) {
        if (bookmarks.isEmpty()) {
            item(key = "empty") { SoraEmptyHint("还没有书签，点右上角“添加”新建。") }
        } else {
            items(bookmarks, key = { it.id }) { bookmark ->
                GlassCard(modifier = Modifier.padding(bottom = 8.dp)) {
                    BasicComponent(
                        title = bookmark.title,
                        summary = bookmark.url,
                        onClick = { onOpenUrl(bookmark.url) },
                        onClickLabel = bookmark.title,
                        endActions = {
                            Row {
                                TextButton(text = "编辑", onClick = { editing = bookmark })
                                TextButton(text = "删除", onClick = { onDelete(bookmark) })
                            }
                        },
                    )
                }
            }
        }
    }
}
