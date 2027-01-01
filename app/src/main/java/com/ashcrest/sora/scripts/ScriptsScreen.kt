package com.ashcrest.sora.scripts

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ScriptsScreen(
    scripts: List<UserScript>,
    autoRun: Boolean,
    blurEnabled: Boolean,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onImport: (String) -> Unit,
    onSetEnabled: (UserScript, Boolean) -> Unit,
    onDelete: (UserScript) -> Unit,
    onUpdateSource: (UserScript, String) -> Unit,
) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<UserScript?>(null) }
    var compatibilityVisible by remember { mutableStateOf(false) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (text != null) onImport(text)
    }

    SoraPageScaffold(
        title = "用户脚本",
        blurEnabled = blurEnabled,
        bottomPadding = bottomPadding,
        onBack = onBack,
        actions = {
            SoraActionButton(
                symbol = MiuixIcons.Symbol.Import,
                label = "导入脚本",
                onClick = { importer.launch(arrayOf("*/*")) },
            )
        },
        dialogs = { backdrop: Backdrop? ->
            val target = selected
            ScriptEditorDialog(
                script = target,
                backdrop = backdrop,
                onDismiss = { selected = null },
                onSetEnabled = onSetEnabled,
                onDelete = onDelete,
                onUpdateSource = onUpdateSource,
            )
            GlassDialog(
                show = compatibilityVisible,
                onDismissRequest = { compatibilityVisible = false },
                backdrop = backdrop,
                title = "脚本兼容边界",
                summary = "Sora 的脚本环境是自建的 WebView 兼容层，不是 Tampermonkey 或 ScriptCat。",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "已支持：GM_getValue / GM_setValue / GM_deleteValue / GM_listValues / " +
                            "GM_addStyle / GM_log / GM_xmlhttpRequest / GM_registerMenuCommand。",
                        style = MiuixTheme.textStyles.body2,
                    )
                    Text(
                        text = "未支持：GM_notification、GM_openInTab、GM_setClipboard、unsafeWindow 真实隔离。" +
                            "@require 资源不会自动下载加载。",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.error,
                    )
                    Text(
                        text = "GM_xmlhttpRequest 必须声明 @connect，仅允许 http/https，不携带网页 Cookie。",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    )
                    GlassDialogButton(
                        onClick = { compatibilityVisible = false },
                        modifier = Modifier.fillMaxWidth(),
                        role = GlassDialogButtonRole.Primary,
                    ) {
                        Text("知道了", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        },
    ) {
        item(key = "settingsTitle") { SoraGroupTitle("脚本设置") }
        item(key = "settings") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
                BasicComponent(
                    title = "脚本总开关",
                    summary = if (autoRun) "已允许脚本在匹配页面自动运行" else "全局关闭，仅保留脚本内容",
                    onClick = {},
                    endActions = {
                        Text(
                            text = if (autoRun) "已开启" else "已关闭",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        )
                    },
                )
                BasicComponent(
                    title = "兼容性说明",
                    summary = "查看已支持与未支持的 GM API",
                    onClick = { compatibilityVisible = true },
                )
            }
        }
        item(key = "scriptsTitle") { SoraGroupTitle("已安装脚本") }
        if (scripts.isEmpty()) {
            item(key = "empty") {
                SoraEmptyHint("还没有用户脚本，点右上角“导入”选择 .user.js 文件。")
            }
        }
        items(scripts, key = { it.id }) { script ->
            GlassCard(modifier = Modifier.padding(bottom = 8.dp)) {
                BasicComponent(
                    title = script.name,
                    summary = scriptSummary(script),
                    onClick = { selected = script },
                    onClickLabel = script.name,
                    endActions = {
                        Row {
                            TextButton(
                                text = if (script.enabled) "停用" else "启用",
                                onClick = { onSetEnabled(script, !script.enabled) },
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ScriptEditorDialog(
    script: UserScript?,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onSetEnabled: (UserScript, Boolean) -> Unit,
    onDelete: (UserScript) -> Unit,
    onUpdateSource: (UserScript, String) -> Unit,
) {
    val target = script
    var source by remember(target?.id) { mutableStateOf(target?.sourceCode.orEmpty()) }

    GlassDialog(
        show = target != null,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = target?.name ?: "用户脚本",
        summary = target?.let { describe(it) },
    ) {
        if (target == null) return@GlassDialog
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val unsupported = target.grants.filter { it in UserScriptGrants.knownUnsupported }
            if (unsupported.isNotEmpty()) {
                Text(
                    text = "脚本声明的 ${unsupported.joinToString("、")} 当前不支持。",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            if (target.requireUrls.isNotEmpty()) {
                Text(
                    text = "@require 资源不会自动加载：${target.requireUrls.joinToString("、")}",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            TextField(
                value = source,
                onValueChange = { source = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                label = "脚本源码",
                singleLine = false,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassDialogButton(
                    onClick = { onSetEnabled(target, !target.enabled) },
                ) {
                    Text(if (target.enabled) "停用" else "启用", style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = {
                        onDelete(target)
                        onDismiss()
                    },
                ) {
                    Text("删除", style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = {
                        onUpdateSource(target, source)
                        onDismiss()
                    },
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text("保存", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

private fun describe(script: UserScript): String {
    val parts = mutableListOf<String>()
    script.version?.takeIf { it.isNotBlank() }?.let { parts += "v$it" }
    parts += if (script.enabled) "已启用" else "已停用"
    parts += script.runAt
    return parts.joinToString(" · ")
}

private fun scriptSummary(script: UserScript): String {
    val parts = mutableListOf<String>()
    script.version?.takeIf { it.isNotBlank() }?.let { parts += "v$it" }
    parts += "${script.matchRules.size} 条匹配规则"
    parts += if (script.enabled) "已启用" else "已停用"
    return parts.joinToString(" · ")
}
