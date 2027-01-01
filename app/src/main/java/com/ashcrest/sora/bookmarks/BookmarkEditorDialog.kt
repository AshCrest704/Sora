package com.ashcrest.sora.bookmarks

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun BookmarkEditorDialog(
    show: Boolean,
    bookmark: Bookmark?,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String, customIconUri: String?) -> Unit,
) {
    val titleState = rememberTextFieldState(bookmark?.title.orEmpty())
    val urlState = rememberTextFieldState(bookmark?.url.orEmpty())
    val iconState = rememberTextFieldState(bookmark?.customIconUri.orEmpty())
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    LaunchedEffect(show, bookmark?.id) {
        if (show) {
            titleState.setTextAndPlaceCursorAtEnd(bookmark?.title.orEmpty())
            urlState.setTextAndPlaceCursorAtEnd(bookmark?.url.orEmpty())
            iconState.setTextAndPlaceCursorAtEnd(bookmark?.customIconUri.orEmpty())
            error = null
        }
    }

    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            iconState.setTextAndPlaceCursorAtEnd(uri.toString())
        }
    }

    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = if (bookmark == null) "添加书签" else "编辑书签",
        summary = "支持自定义图标；留空时使用网站 favicon，失败后回退首字符。",
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassTextField(
                state = titleState,
                modifier = Modifier.fillMaxWidth(),
                label = "标题（可选）",
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            )
            GlassTextField(
                state = urlState,
                modifier = Modifier.fillMaxWidth(),
                label = "网址（https://…）",
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            GlassTextField(
                state = iconState,
                modifier = Modifier.fillMaxWidth(),
                label = "自定义图标 URI（可选）",
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    text = "选择本地图片",
                    onClick = { iconPicker.launch(arrayOf("image/*")) },
                )
                TextButton(
                    text = "清除图标",
                    onClick = { iconState.setTextAndPlaceCursorAtEnd("") },
                )
            }
            error?.let {
                Text(
                    text = it,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("取消", style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = {
                        val url = urlState.text.toString().trim()
                        if (!url.startsWith("http://") && !url.startsWith("https://")) {
                            error = "请输入以 http:// 或 https:// 开头的网址"
                        } else {
                            onSave(
                                titleState.text.toString().trim(),
                                url,
                                iconState.text.toString().trim().takeIf { it.isNotBlank() },
                            )
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text("保存", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}
