package com.ashcrest.sora.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashcrest.sora.app.HomeUiState
import com.ashcrest.sora.app.SoraPageScaffold
import com.ashcrest.sora.scripts.ScriptsScreen
import com.ashcrest.sora.scripts.UserScript
import com.ashcrest.sora.util.UrlResolver
import com.ashcrest.sora.util.VersionInfo
import com.ashcrest.sora.util.WebViewProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val REGIONS = listOf(
    "zh-CN" to "中国",
    "en-US" to "美国",
    "en-GB" to "英国",
    "ja-JP" to "日本",
    "de-DE" to "德国",
)

private enum class SettingsDialog {
    SearchEngine,
    Region,
    Privacy,
    About,
    License,
}

@Composable
fun SettingsScreen(
    state: HomeUiState,
    bottomPadding: Dp,
    onClearWebsiteData: () -> Unit,
    onSetSearchEngine: (String) -> Unit,
    onSetWallpaperEnabled: (Boolean) -> Unit,
    onSetWallpaperRegion: (String) -> Unit,
    onSetBlurEnabled: (Boolean) -> Unit,
    onSetSmoothCorners: (Boolean) -> Unit,
    onSetRestoreTabs: (Boolean) -> Unit,
    onSetJavaScriptEnabled: (Boolean) -> Unit,
    onSetCookieAcceptEnabled: (Boolean) -> Unit,
    onSetThirdPartyCookiesEnabled: (Boolean) -> Unit,
    onSetHistoryEnabled: (Boolean) -> Unit,
    onSetAutoRunScripts: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onImportScript: (String) -> Unit,
    onSetScriptEnabled: (UserScript, Boolean) -> Unit,
    onDeleteScript: (UserScript) -> Unit,
    onUpdateScriptSource: (UserScript, String) -> Unit,
) {
    var subPage by rememberSaveable { mutableStateOf("main") }
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    val settings = state.settings
    val context = androidx.compose.ui.platform.LocalContext.current

    if (subPage == "scripts") {
        ScriptsScreen(
            scripts = state.scripts,
            autoRun = settings.autoRunUserScripts,
            blurEnabled = settings.blurEnabled,
            bottomPadding = bottomPadding,
            onBack = { subPage = "main" },
            onImport = onImportScript,
            onSetEnabled = onSetScriptEnabled,
            onDelete = onDeleteScript,
            onUpdateSource = onUpdateScriptSource,
        )
        return
    }

    val engine = UrlResolver.SearchEngine.fromId(settings.searchEngineId)
    val regionLabel = REGIONS.firstOrNull { it.first == settings.wallpaperRegion }?.second
        ?: settings.wallpaperRegion
    val scriptCount = state.scripts.size
    val enabledCount = state.scripts.count { it.enabled }

    SoraPageScaffold(
        title = "设置",
        blurEnabled = settings.blurEnabled,
        bottomPadding = bottomPadding,
        dialogs = { backdrop: Backdrop? ->
            ChoiceDialog(
                show = dialog == SettingsDialog.SearchEngine,
                backdrop = backdrop,
                title = "默认搜索引擎",
                options = UrlResolver.SearchEngine.entries.map { it.label },
                selectedIndex = UrlResolver.SearchEngine.entries.indexOf(engine),
                onDismiss = { dialog = null },
                onSelect = { index ->
                    onSetSearchEngine(UrlResolver.SearchEngine.entries[index].id)
                    dialog = null
                },
            )
            ChoiceDialog(
                show = dialog == SettingsDialog.Region,
                backdrop = backdrop,
                title = "壁纸地区",
                options = REGIONS.map { it.second },
                selectedIndex = REGIONS.indexOfFirst { it.first == settings.wallpaperRegion },
                onDismiss = { dialog = null },
                onSelect = { index ->
                    onSetWallpaperRegion(REGIONS[index].first)
                    dialog = null
                },
            )
            InfoDialog(
                show = dialog == SettingsDialog.Privacy,
                backdrop = backdrop,
                title = "隐私与权限",
                paragraphs = listOf(
                    "Sora 使用系统 WebView 做网页渲染，不内置 Chromium，也不收集网页内容。",
                    "摄像头、麦克风与文件选择只有在网页主动请求且你确认时才会授权。",
                    "SSL 证书错误一律拦截，不提供忽略选项。",
                    "file://、content://、intent:// 等危险协议会被直接阻止；mailto、tel、sms 需要你确认。",
                    "下载走系统下载器，文件保存在 Download/Sora 目录。",
                ),
                onDismiss = { dialog = null },
            )
            InfoDialog(
                show = dialog == SettingsDialog.About,
                backdrop = backdrop,
                title = "关于 Sora",
                paragraphs = listOf(
                    "Sora ${VersionInfo.versionName} (${VersionInfo.versionCode})",
                    "包名：com.ashcrest.sora",
                    webViewDescription(context),
                ),
                onDismiss = { dialog = null },
            )
            InfoDialog(
                show = dialog == SettingsDialog.License,
                backdrop = backdrop,
                title = "开源许可",
                paragraphs = listOf(
                    "Sora 使用 Kotlin、Jetpack Compose、Compose Miuix、AndroidX、Room、OkHttp 与 Coil。",
                    "各组件的许可文本以各自上游发布为准：Apache License 2.0 或 MIT。",
                    "系统 WebView 由设备厂商提供，不包含在 Sora 的安装包中。",
                ),
                onDismiss = { dialog = null },
            )
        },
    ) {
        item(key = "search") {
            ArrowPreference(
                title = "默认搜索引擎",
                summary = engine.label,
                onClick = { dialog = SettingsDialog.SearchEngine },
            )
            SwitchPreference(
                title = "记录浏览历史",
                summary = "隐私模式的标签页不会写入历史",
                checked = settings.historyEnabled,
                onCheckedChange = onSetHistoryEnabled,
            )
        }
        item(key = "home") {
            SwitchPreference(
                title = "Bing 每日壁纸",
                summary = "首页使用每日图片作为背景",
                checked = settings.bingWallpaperEnabled,
                onCheckedChange = onSetWallpaperEnabled,
            )
            ArrowPreference(
                title = "壁纸地区",
                summary = regionLabel,
                onClick = { dialog = SettingsDialog.Region },
            )
            SwitchPreference(
                title = "界面模糊效果",
                summary = "玻璃顶栏与首页渐进式模糊",
                checked = settings.blurEnabled,
                onCheckedChange = onSetBlurEnabled,
            )
            SwitchPreference(
                title = "平滑圆角",
                summary = "使用 Miuix 连续圆角绘制",
                checked = settings.smoothCorners,
                onCheckedChange = onSetSmoothCorners,
            )
        }
        item(key = "browse") {
            SwitchPreference(
                title = "恢复上次的标签页",
                summary = "重新打开应用时恢复未关闭的页面",
                checked = settings.restoreTabsOnLaunch,
                onCheckedChange = onSetRestoreTabs,
            )
            SwitchPreference(
                title = "启用 JavaScript",
                summary = "关闭后多数网页将无法正常显示",
                checked = settings.javaScriptEnabled,
                onCheckedChange = onSetJavaScriptEnabled,
            )
            SwitchPreference(
                title = "接受 Cookie",
                summary = "关闭后登录状态无法保持",
                checked = settings.cookieAcceptEnabled,
                onCheckedChange = onSetCookieAcceptEnabled,
            )
            SwitchPreference(
                title = "允许第三方 Cookie",
                summary = "默认关闭，降低跨站跟踪风险",
                checked = settings.thirdPartyCookiesEnabled,
                onCheckedChange = onSetThirdPartyCookiesEnabled,
            )
        }
        item(key = "data") {
            ArrowPreference(
                title = "清除网站数据",
                summary = "Cookie、缓存、表单与已保存密码",
                onClick = onClearWebsiteData,
            )
            ArrowPreference(
                title = "清空历史记录",
                summary = "删除全部本地浏览历史",
                onClick = onClearHistory,
            )
        }
        item(key = "scripts") {
            SwitchPreference(
                title = "启用用户脚本",
                summary = "在匹配的页面上自动运行已启用的脚本",
                checked = settings.autoRunUserScripts,
                onCheckedChange = onSetAutoRunScripts,
            )
            ArrowPreference(
                title = "用户脚本管理",
                summary = "共 $scriptCount 个脚本，已启用 $enabledCount 个",
                onClick = { subPage = "scripts" },
            )
        }
        item(key = "about") {
            ArrowPreference(
                title = "隐私与权限",
                summary = "阅读 Sora 的权限边界说明",
                onClick = { dialog = SettingsDialog.Privacy },
            )
            ArrowPreference(
                title = "关于 Sora",
                summary = "版本 ${VersionInfo.versionName} (${VersionInfo.versionCode})",
                onClick = { dialog = SettingsDialog.About },
            )
            ArrowPreference(
                title = "开源许可",
                summary = "使用的开源组件与许可协议",
                onClick = { dialog = SettingsDialog.License },
            )
        }
    }
}

private fun webViewDescription(context: android.content.Context): String {
    val info = WebViewProvider.query(context)
    return if (info.available) {
        "系统 WebView：${info.packageName} ${info.versionName ?: ""}"
    } else {
        "系统 WebView 不可用：${info.error ?: "未知原因"}"
    }
}

@Composable
private fun ChoiceDialog(
    show: Boolean,
    backdrop: Backdrop?,
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = title,
        summary = "请选择一项",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { index, option ->
                GlassDialogButton(
                    onClick = { onSelect(index) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(option, style = MiuixTheme.textStyles.button)
                }
            }
            GlassDialogButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("取消", style = MiuixTheme.textStyles.button)
            }
        }
    }
}

@Composable
private fun InfoDialog(
    show: Boolean,
    backdrop: Backdrop?,
    title: String,
    paragraphs: List<String>,
    onDismiss: () -> Unit,
) {
    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = title,
        summary = "请选择一项",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            paragraphs.forEach { text ->
                Text(
                    text = text,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                )
            }
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("关闭", style = MiuixTheme.textStyles.button)
            }
        }
    }
}