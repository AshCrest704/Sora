package com.ashcrest.sora.settings

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ashcrest.sora.app.HomeUiState
import com.ashcrest.sora.app.SoraGroupTitle
import com.ashcrest.sora.app.SoraPageScaffold
import com.ashcrest.sora.util.UrlResolver
import com.ashcrest.sora.util.VersionInfo
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val REGIONS = listOf(
    "zh-CN" to "中国",
    "en-US" to "美国",
    "en-GB" to "英国",
    "ja-JP" to "日本",
    "de-DE" to "德国",
)

private const val BACKGROUND_CUSTOM = 2

private val BACKGROUND_IMAGE_OPTIONS = listOf("默认", "每日壁纸", "自定义")
private const val MIUI_GALLERY_PICKER = "com.miui.gallery.picker.PickGalleryActivity"

private enum class SettingsDialog {
    Region,
    Privacy,
}

@Composable
fun SettingsScreen(
    state: HomeUiState,
    bottomPadding: Dp,
    onClearWebsiteData: () -> Unit,
    onSetSearchEngine: (String) -> Unit,
    onSetWallpaperRegion: (String) -> Unit,
    onSetBackgroundImageMode: (Int) -> Unit,
    onSetCustomBackgroundUri: (String) -> Unit,
    onSetRestoreTabs: (Boolean) -> Unit,
    onSetJavaScriptEnabled: (Boolean) -> Unit,
    onSetCookieAcceptEnabled: (Boolean) -> Unit,
    onSetThirdPartyCookiesEnabled: (Boolean) -> Unit,
    onSetHistoryEnabled: (Boolean) -> Unit,
    onSetAutoRunScripts: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenScripts: () -> Unit,
) {
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    val settings = state.settings
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val blurEnabled = settings.blurEnabled && shaderSupported
    val context = LocalContext.current
    val backgroundMode = settings.backgroundImageMode.coerceIn(0, BACKGROUND_IMAGE_OPTIONS.lastIndex)
    val customBackgroundUri = settings.customBackgroundUri

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        onSetCustomBackgroundUri(uri.toString())
    }

    fun launchGalleryPicker() {
        val miuiPicker = Intent(Intent.ACTION_PICK).apply {
            setClassName("com.miui.gallery", MIUI_GALLERY_PICKER)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        val miuiAvailable = runCatching {
            context.packageManager.resolveActivity(miuiPicker, 0) != null
        }.getOrDefault(false)
        if (miuiAvailable) {
            runCatching { galleryPicker.launch(miuiPicker) }
        } else {
            val fallback = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { galleryPicker.launch(fallback) }
        }
    }

    val engine = UrlResolver.SearchEngine.fromId(settings.searchEngineId)
    val regionLabel = REGIONS.firstOrNull { it.first == settings.wallpaperRegion }?.second
        ?: settings.wallpaperRegion
    val scriptCount = state.scripts.size
    val enabledCount = state.scripts.count { it.enabled }

    SoraPageScaffold(
        title = "设置",
        blurEnabled = blurEnabled,
        bottomPadding = bottomPadding,
        dialogs = { backdrop: Backdrop? ->
            ChoiceDialog(
                show = dialog == SettingsDialog.Region,
                backdrop = backdrop,
                title = "壁纸地区",
                summary = "选择 Bing 每日壁纸使用的地区",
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
                summary = "Sora 的权限边界与数据处理方式",
                paragraphs = listOf(
                    "Sora 使用系统 WebView 做网页渲染，不内置 Chromium，也不收集网页内容。",
                    "摄像头、麦克风与文件选择只有在网页主动请求且你确认时才会授权。",
                    "SSL 证书错误一律拦截，不提供忽略选项。",
                    "file://、content://、intent:// 等危险协议会被直接阻止；mailto、tel、sms 需要你确认。",
                    "下载走系统下载器，文件保存在 Download/Sora 目录。",
                ),
                onDismiss = { dialog = null },
            )
        },
    ) { backdrop ->
        item(key = "themeTitle") { SoraGroupTitle("主题") }
        item(key = "theme") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
                ArrowPreference(
                    title = "主题设置",
                    summary = "自定义更多主题选项",
                    onClick = onOpenTheme,
                )
            }
        }
        item(key = "searchTitle") { SoraGroupTitle("搜索") }
        item(key = "search") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
                GlassDropdownPreference(
                    title = "默认搜索引擎",
                    summary = "选择搜索框使用的搜索引擎",
                    items = UrlResolver.SearchEngine.entries.map { it.label },
                    selectedIndex = UrlResolver.SearchEngine.entries.indexOf(engine),
                    onSelectedIndexChange = { index ->
                        onSetSearchEngine(UrlResolver.SearchEngine.entries[index].id)
                    },
                    backdrop = backdrop,
                )
                SwitchPreference(
                    title = "记录浏览历史",
                    summary = "隐私模式的标签页不会写入历史",
                    checked = settings.historyEnabled,
                    onCheckedChange = onSetHistoryEnabled,
                )
            }
        }
        item(key = "homeTitle") { SoraGroupTitle("首页") }
        item(key = "wallpaperIntro") {
            val copyright = state.wallpaper?.copyright?.takeIf { it.isNotBlank() }
            Text(
                text = copyright ?: "每日壁纸：每天自动更换一张 Bing 精选图片作为首页背景。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item(key = "backgroundImage") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
                GlassDropdownPreference(
                    title = "背景图像",
                    summary = "可以选择默认、每日壁纸或自定义图像",
                    items = BACKGROUND_IMAGE_OPTIONS,
                    selectedIndex = backgroundMode,
                    onSelectedIndexChange = { index ->
                        onSetBackgroundImageMode(index)
                    },
                    backdrop = backdrop,
                )
                ArrowPreference(
                    title = "壁纸地区",
                    summary = regionLabel,
                    onClick = { dialog = SettingsDialog.Region },
                )
                CapturedAnimatedVisibility(
                    visible = backgroundMode == BACKGROUND_CUSTOM,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
                        CustomBackgroundCard(
                            uri = customBackgroundUri,
                            onClick = { launchGalleryPicker() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }
        item(key = "browseTitle") { SoraGroupTitle("浏览") }
        item(key = "browse") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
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
        }
        item(key = "dataTitle") { SoraGroupTitle("数据") }
        item(key = "data") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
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
        }
        item(key = "scriptsTitle") { SoraGroupTitle("脚本") }
        item(key = "scripts") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
                SwitchPreference(
                    title = "启用用户脚本",
                    summary = "在匹配的页面上自动运行已启用的脚本",
                    checked = settings.autoRunUserScripts,
                    onCheckedChange = onSetAutoRunScripts,
                )
                ArrowPreference(
                    title = "用户脚本管理",
                    summary = "共 $scriptCount 个脚本，已启用 $enabledCount 个",
                    onClick = onOpenScripts,
                )
            }
        }
        item(key = "aboutTitle") { SoraGroupTitle("关于") }
        item(key = "about") {
            GlassCard(modifier = Modifier.padding(bottom = 12.dp)) {
                ArrowPreference(
                    title = "隐私与权限",
                    summary = "阅读 Sora 的权限边界说明",
                    onClick = { dialog = SettingsDialog.Privacy },
                )
                ArrowPreference(
                    title = "关于 Sora",
                    summary = "版本 ${VersionInfo.versionName} (${VersionInfo.versionCode})",
                    onClick = onOpenAbout,
                )
            }
        }
    }
}

@Composable
private fun ChoiceDialog(
    show: Boolean,
    backdrop: Backdrop?,
    title: String,
    summary: String,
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
        summary = summary,
    ) {
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEachIndexed { index, option ->
                RadioButtonPreference(
                    title = option,
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                )
            }
            Spacer(Modifier.height(6.dp))
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("取消", style = MiuixTheme.textStyles.button)
            }
        }
    }
}

@Composable
private fun CustomBackgroundCard(
    uri: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasImage = uri.isNotBlank()
    val shape = RoundedCornerShape(20.dp)
    val containerColor = MiuixTheme.colorScheme.surfaceContainer
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 220.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(containerColor)
                .clickable(onClick = onClick)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = if (hasImage) "更换自定义背景图像" else "选择自定义背景图像"
                }
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (hasImage) {
                AsyncImage(
                    model = uri,
                    contentDescription = "自定义背景图像",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        if (hasImage) Color.Black.copy(alpha = 0.45f)
                        else MiuixTheme.colorScheme.secondaryContainer,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                    contentDescription = null,
                    tint = if (hasImage) Color.White else MiuixTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
private fun InfoDialog(
    show: Boolean,
    backdrop: Backdrop?,
    title: String,
    summary: String,
    paragraphs: List<String>,
    onDismiss: () -> Unit,
) {
    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = title,
        summary = summary,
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
