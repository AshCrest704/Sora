package com.ashcrest.sora.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ArrowLeft
import top.yukonga.miuix.kmp.icon.symbol.ArrowRight
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun BrowserScreen(
    controller: BrowserController,
    onBack: () -> Unit,
) {
    val tabs by controller.tabs.collectAsStateWithLifecycle()
    val activeId by controller.activeTabId.collectAsStateWithLifecycle()
    val activeTab = tabs.firstOrNull { it.id == activeId }
    val session = controller.activeSession
    val message by controller.message.collectAsStateWithLifecycle()
    val pendingChooser by controller.pendingFileChooser.collectAsStateWithLifecycle()
    val pendingPermission by controller.pendingPermission.collectAsStateWithLifecycle()
    val pendingExternal by controller.pendingExternalLink.collectAsStateWithLifecycle()
    val pendingMenu by controller.pendingContextMenu.collectAsStateWithLifecycle()
    val menuCommands by controller.menuCommands.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var address by remember { mutableStateOf("") }
    var showTabs by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    LaunchedEffect(activeTab?.url) {
        address = activeTab?.url.orEmpty().takeUnless { it == "about:blank" }.orEmpty()
    }
    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        controller.clearMessage()
    }

    val fileChooser = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        controller.onFileChooserResult(
            WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        )
    }
    LaunchedEffect(pendingChooser?.requestId) {
        val pending = pendingChooser ?: return@LaunchedEffect
        val intent = runCatching { pending.params.createIntent() }.getOrNull()
        if (intent == null) {
            controller.onFileChooserResult(null)
        } else {
            runCatching { fileChooser.launch(intent) }.onFailure { controller.onFileChooserResult(null) }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) controller.grantPendingWebPermission()
        else controller.denyPendingWebPermission()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BrowserIconButton("返回", MiuixIcons.Symbol.ChevronBackward.toImageVector(), onBack)
            BrowserIconButton("后退", MiuixIcons.Symbol.ArrowLeft.toImageVector(), { controller.goBack() })
            BrowserIconButton("前进", MiuixIcons.Symbol.ArrowRight.toImageVector(), { controller.goForward() })
            TextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.weight(1f),
                label = "搜索或输入网址",
                useLabelAsPlaceholder = true,
                singleLine = true,
                cornerRadius = 20.dp,
                insideMargin = DpSize(12.dp, 8.dp),
                colors = TextFieldDefaults.textFieldColors(
                    backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                    labelColor = MiuixTheme.colorScheme.onSurfaceSecondary,
                    borderColor = MiuixTheme.colorScheme.primary,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    if (address.isNotBlank()) controller.navigate(address)
                }),
            )
            BrowserIconButton(
                label = if (activeTab?.isLoading == true) "停止" else "刷新",
                icon = if (activeTab?.isLoading == true) {
                    MiuixIcons.Symbol.Close.toImageVector()
                } else {
                    MiuixIcons.Symbol.Refresh.toImageVector()
                },
                onClick = { if (activeTab?.isLoading == true) controller.stop() else controller.reload() },
            )
            Button(
                onClick = { showTabs = true },
                cornerRadius = 50.dp,
                minWidth = 40.dp,
                minHeight = 36.dp,
                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    color = MiuixTheme.colorScheme.secondaryContainer,
                    contentColor = MiuixTheme.colorScheme.onSecondaryContainer,
                ),
            ) {
                Text(text = "${tabs.size}", style = MiuixTheme.textStyles.body2)
            }
        }

        if (activeTab?.isLoading == true) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(MiuixTheme.colorScheme.secondaryContainer)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((activeTab.progress.coerceIn(0, 100)) / 100f)
                        .height(2.dp)
                        .background(MiuixTheme.colorScheme.primary)
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (session != null) {
                key(session.tabId) {
                    AndroidView(
                        factory = {
                            val view = controller.obtainWebView(session)
                            (view.parent as? ViewGroup)?.removeView(view)
                            view
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "还没有打开的标签页",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    )
                    TextButton(text = "新建标签页", onClick = { controller.openTab() })
                }
            }

            val error = activeTab?.errorMessage
            if (error != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MiuixTheme.colorScheme.surface),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(text = error, style = MiuixTheme.textStyles.body1)
                    TextButton(text = "重试", onClick = { controller.reload() })
                }
            }
        }
    }

    GlassDialog(
        show = showTabs,
        onDismissRequest = { showTabs = false },
        backdrop = null,
        title = "标签页",
        summary = "共 ${tabs.size} 个标签",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            tabs.forEach { tab ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassDialogButton(
                        onClick = {
                            controller.selectTab(tab.id)
                            showTabs = false
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (tab.isPrivate) "隐私 · ${tab.title}" else tab.title,
                            style = MiuixTheme.textStyles.button,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    GlassDialogButton(onClick = { controller.closeTab(tab.id) }) {
                        Text("关闭", style = MiuixTheme.textStyles.button)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassDialogButton(
                    onClick = {
                        controller.openTab()
                        showTabs = false
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("新标签", style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = {
                        controller.openTab(isPrivate = true)
                        showTabs = false
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("隐私标签", style = MiuixTheme.textStyles.button)
                }
            }
            val commands = activeId?.let { menuCommands[it] }.orEmpty()
            if (commands.isNotEmpty()) {
                Text(
                    text = "脚本菜单",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                )
                commands.forEach { command ->
                    GlassDialogButton(
                        onClick = {
                            controller.runScriptMenuCommand(command)
                            showTabs = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(command.title, style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }

    val external = pendingExternal
    GlassDialog(
        show = external != null,
        onDismissRequest = { controller.dismissPendingExternalLink() },
        backdrop = null,
        title = "打开外部应用",
        summary = external?.url ?: "",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassDialogButton(
                onClick = { controller.dismissPendingExternalLink() },
                modifier = Modifier.weight(1f),
            ) {
                Text("取消", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = { controller.confirmPendingExternalLink() },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("打开", style = MiuixTheme.textStyles.button)
            }
        }
    }

    val permission = pendingPermission
    GlassDialog(
        show = permission != null,
        onDismissRequest = { controller.denyPendingWebPermission() },
        backdrop = null,
        title = "网页请求设备权限",
        summary = "该网页请求使用摄像头或麦克风，只有你在下方确认后才会授权。",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassDialogButton(
                onClick = { controller.denyPendingWebPermission() },
                modifier = Modifier.weight(1f),
            ) {
                Text("拒绝", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    val resources = permission?.request?.resources.orEmpty()
                    val needed = mutableListOf<String>()
                    if (resources.any { it == android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE }) {
                        needed += android.Manifest.permission.CAMERA
                    }
                    if (resources.any { it == android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE }) {
                        needed += android.Manifest.permission.RECORD_AUDIO
                    }
                    if (needed.isEmpty()) controller.denyPendingWebPermission()
                    else permissionLauncher.launch(needed.toTypedArray())
                },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text("允许", style = MiuixTheme.textStyles.button)
            }
        }
    }

    val linkMenu = pendingMenu
    GlassDialog(
        show = linkMenu != null,
        onDismissRequest = { controller.dismissContextMenu() },
        backdrop = null,
        title = when (linkMenu?.info?.type) {
            android.webkit.WebView.HitTestResult.IMAGE_TYPE,
            android.webkit.WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
            android.webkit.WebView.HitTestResult.IMAGE_ANCHOR_TYPE -> "图片"
            else -> "链接"
        },
        summary = linkMenu?.info?.url ?: "",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GlassDialogButton(
                onClick = {
                    val url = linkMenu?.info?.url
                    controller.dismissContextMenu()
                    if (url != null) controller.navigateToUrl(url)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("打开", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = { controller.openContextLinkInNewTab() },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("在新标签页打开", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    val url = linkMenu?.info?.url
                    if (url != null) copyToClipboard(context, url)
                    controller.dismissContextMenu()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("复制链接", style = MiuixTheme.textStyles.button)
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return
    runCatching { manager.setPrimaryClip(ClipData.newPlainText("链接", text)) }
}

@Composable
private fun BrowserIconButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        cornerRadius = 50.dp,
        minWidth = 36.dp,
        minHeight = 36.dp,
        insideMargin = PaddingValues(6.dp),
        colors = ButtonDefaults.buttonColors(
            color = MiuixTheme.colorScheme.secondaryContainer,
            contentColor = MiuixTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(20.dp),
            tint = MiuixTheme.colorScheme.onSecondaryContainer,
        )
    }
}
