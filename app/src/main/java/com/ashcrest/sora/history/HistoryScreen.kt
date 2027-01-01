package com.ashcrest.sora.history

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashcrest.sora.app.SoraEmptyHint
import com.ashcrest.sora.app.SoraActionButton
import com.ashcrest.sora.app.SoraGroupTitle
import com.ashcrest.sora.app.SoraPageScaffold
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Clear
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    history: List<BrowserHistory>,
    blurEnabled: Boolean,
    bottomPadding: Dp,
    onOpenUrl: (String) -> Unit,
    onDelete: (BrowserHistory) -> Unit,
    onClear: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }

    val filtered = remember(history, query) {
        if (query.isBlank()) {
            history
        } else {
            history.filter {
                it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true)
            }
        }
    }
    val grouped = remember(filtered) {
        val order = filtered.map { dayLabel(it.visitedAt) }.distinct()
        order.map { day -> day to filtered.filter { dayLabel(it.visitedAt) == day } }
    }

    SoraPageScaffold(
        title = "历史",
        blurEnabled = blurEnabled,
        bottomPadding = bottomPadding,
        actions = {
            SoraActionButton(
                symbol = MiuixIcons.Symbol.Clear,
                label = "清空历史记录",
                onClick = { confirmClear = true },
            )
        },
        dialogs = { backdrop: Backdrop? ->
            GlassDialog(
                show = confirmClear,
                onDismissRequest = { confirmClear = false },
                backdrop = backdrop,
                title = "清空历史记录",
                summary = "所有本地浏览历史将被删除，此操作不可撤销。",
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    GlassDialogButton(onClick = { confirmClear = false }, modifier = Modifier.weight(1f)) {
                        Text("取消", style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(
                        onClick = {
                            confirmClear = false
                            onClear()
                        },
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                    ) {
                        Text("清空", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        },
    ) {
        item(key = "search") {
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                label = "搜索历史记录",
                useLabelAsPlaceholder = true,
                singleLine = true,
                cornerRadius = 20.dp,
            )
        }
        if (grouped.isEmpty()) {
            item(key = "empty") {
                SoraEmptyHint(if (history.isEmpty()) "还没有浏览记录。" else "没有匹配的历史记录。")
            }
        }
        grouped.forEach { (day, entries) ->
            item(key = "day-$day") {
                SoraGroupTitle(day)
            }
            items(entries, key = { it.id }) { entry ->
                GlassCard(modifier = Modifier.padding(bottom = 8.dp)) {
                    BasicComponent(
                        title = entry.title,
                        summary = "${timeLabel(entry.visitedAt)} · ${entry.url}",
                        onClick = { onOpenUrl(entry.url) },
                        onClickLabel = entry.title,
                        endActions = {
                            TextButton(text = "删除", onClick = { onDelete(entry) })
                        },
                    )
                }
            }
        }
    }
}

private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

private fun dayLabel(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val today = dayFormat.format(Date(now))
    val yesterday = dayFormat.format(Date(now - 86_400_000L))
    val day = dayFormat.format(Date(timestamp))
    return when (day) {
        today -> "今天"
        yesterday -> "昨天"
        else -> day
    }
}

private fun timeLabel(timestamp: Long): String = timeFormat.format(Date(timestamp))
