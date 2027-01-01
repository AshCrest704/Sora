@file:OptIn(ExperimentalScrollBarApi::class)

package com.ashcrest.sora.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashcrest.sora.R
import com.ashcrest.sora.app.SoraBackButton
import com.ashcrest.sora.app.effect.BgEffectBackground
import com.ashcrest.sora.util.VersionInfo
import com.ashcrest.sora.util.WebViewProvider
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 关于页。结构与 Miuix 官方示例 `example/shared/.../AboutPage.kt` 一致：
 * 大图标 + 项目名 + 版本号作为可淡出的页头，页面滚动后顶栏标题才淡入，
 * 内容用 [GlassCard] 包裹 [ArrowPreference] 分组。
 */
@Composable
fun AboutScreen(
    blurEnabled: Boolean,
    active: Boolean = true,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var showLicenses by remember { mutableStateOf(false) }

    val surface = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surface)
    val samplingBackdrop: Backdrop? = if (blurEnabled) backdrop else null
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val effectBackdrop = rememberLayerBackdrop(backgroundColor = surface)
    val samplingEffectBackdrop: Backdrop? = if (blurEnabled) effectBackdrop else null
    val onOffsetChanged: (Float) -> Unit = remember(topAppBarScrollBehavior) {
        { topAppBarScrollBehavior.state.overscrollOffset = it }
    }
    val logoBlend = remember {
        listOf(
            BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
            BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
            BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
        )
    }

    val scrollProgress by remember(lazyListState) {
        computedStateOf {
            when {
                lazyListState.firstVisibleItemIndex > 0 -> 1f
                else -> {
                    val spacer = lazyListState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.key == "logoSpacer" }
                    if (spacer != null && spacer.size > 0) {
                        (lazyListState.firstVisibleItemScrollOffset.toFloat() / spacer.size)
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                }
            }
        }
    }
    val contentScrolled by remember(lazyListState) {
        computedStateOf { lazyListState.canScrollBackward }
    }
    val showTitle = scrollProgress >= 0.45f
    val titleAlpha by animateFloatAsState(
        targetValue = if (showTitle) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            GlassTopAppBar(
                title = "关于",
                isContentScrolled = contentScrolled,
                backdrop = samplingBackdrop,
                scrollBehavior = topAppBarScrollBehavior,
                expandable = false,
                progressiveBlur = blurEnabled,
                titleAlpha = { titleAlpha },
                navigationIcon = {
                    SoraBackButton(onBack = onBack)
                },
            )
        },
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val listPadding = remember(innerPadding) {
            object : PaddingValues by innerPadding {
                override fun calculateBottomPadding() = 0.dp
            }
        }
        val logoPadding = remember(innerPadding) {
            object : PaddingValues by innerPadding {
                override fun calculateTopPadding() = innerPadding.calculateTopPadding() + 52.dp
                override fun calculateBottomPadding() = 0.dp
            }
        }
        val logoHeightPx = remember { mutableIntStateOf(0) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurEnabled) Modifier.layerBackdrop(backdrop) else Modifier)
                .background(surface)
        ) {
            BgEffectBackground(
                dynamicBackground = shaderSupported && active,
                isOs3Effect = true,
                isFullSize = true,
                modifier = Modifier.fillMaxSize(),
                bgModifier = if (blurEnabled) Modifier.layerBackdrop(effectBackdrop) else Modifier,
                alpha = { 1f - scrollProgress },
            ) {
                Layout(
                    modifier = Modifier.fillMaxSize(),
                    content = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(logoPadding),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(88.dp)
                                    .graphicsLayer {
                                        val iconProgress = ((scrollProgress - 0.35f) / 0.15f).coerceIn(0f, 1f)
                                        alpha = 1 - iconProgress
                                        scaleX = 1 - (iconProgress * 0.05f)
                                        scaleY = 1 - (iconProgress * 0.05f)
                                    }
                                    .squircleSurface(Color.White, cornerRadius = 24.dp),
                            ) {
                                Image(
                                    modifier = Modifier.size(74.dp),
                                    painter = painterResource(R.drawable.ic_launcher_foreground),
                                    contentDescription = null,
                                )
                            }
                            Text(
                                modifier = Modifier
                                    .padding(top = 12.dp, bottom = 5.dp)
                                    .graphicsLayer {
                                        val projectNameProgress = ((scrollProgress - 0.20f) / 0.15f).coerceIn(0f, 1f)
                                        alpha = 1 - projectNameProgress
                                        scaleX = 1 - (projectNameProgress * 0.05f)
                                        scaleY = 1 - (projectNameProgress * 0.05f)
                                    }
                                    .then(
                                        if (samplingEffectBackdrop != null) {
                                            Modifier.textureBlur(
                                                backdrop = samplingEffectBackdrop,
                                                shape = RoundedCornerShape(16.dp),
                                                blurRadius = 100f,
                                                noiseCoefficient = BlurDefaults.NoiseCoefficient,
                                                colors = BlurDefaults.blurColors(blendColors = logoBlend),
                                                contentBlendMode = BlendMode.DstIn,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ),
                                text = "Sora",
                                color = MiuixTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = 35.sp,
                            )
                            Text(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        val versionProgress = ((scrollProgress - 0.05f) / 0.15f).coerceIn(0f, 1f)
                                        alpha = 1 - versionProgress
                                        scaleX = 1 - (versionProgress * 0.05f)
                                        scaleY = 1 - (versionProgress * 0.05f)
                                    },
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                text = "v" + VersionInfo.versionName + " (" + VersionInfo.versionCode + ")",
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
    
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = lazyListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scrollEndHaptic()
                                    .overScrollVertical(onOffsetChanged = onOffsetChanged)
                                    .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
                                overscrollEffect = null,
                                contentPadding = listPadding,
                            ) {
                                item(key = "logoSpacer") {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .layout { measurable, constraints ->
                                                val totalHeight = (
                                                    logoHeightPx.intValue -
                                                        listPadding.calculateTopPadding().roundToPx() +
                                                        126.dp.roundToPx()
                                                    ).coerceAtLeast(0)
                                                val placeable = measurable.measure(
                                                    constraints.copy(minHeight = totalHeight, maxHeight = totalHeight),
                                                )
                                                layout(placeable.width, placeable.height) {
                                                    placeable.place(0, 0)
                                                }
                                            },
                                    )
                                }
    
                                item(key = "about") {
                                    Box {
                                        Spacer(Modifier.fillParentMaxHeight())
                                        Column(
                                            modifier = Modifier.padding(bottom = bottomPadding + 24.dp),
                                        ) {
                                            GlassCard(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                            ) {
                                                ArrowPreference(
                                                    title = "查看源码",
                                                    endActions = { EndValue("GitHub") },
                                                    onClick = { onOpenUrl("https://github.com/AshCrest704/Sora") },
                                                )
                                                ArrowPreference(
                                                    title = "问题反馈",
                                                    endActions = { EndValue("Issues") },
                                                    onClick = { onOpenUrl("https://github.com/AshCrest704/Sora/issues") },
                                                )
                                            }
                                            GlassCard(
                                                modifier = Modifier
                                                    .padding(horizontal = 12.dp)
                                                    .padding(top = 12.dp),
                                            ) {
                                                ArrowPreference(
                                                    title = "许可证",
                                                    endActions = { EndValue("Apache-2.0") },
                                                    onClick = {
                                                        uriHandler.openUri("https://www.apache.org/licenses/LICENSE-2.0.txt")
                                                    },
                                                )
                                                ArrowPreference(
                                                    title = "第三方许可",
                                                    onClick = { showLicenses = true },
                                                )
                                            }
                                            GlassCard(
                                                modifier = Modifier
                                                    .padding(horizontal = 12.dp)
                                                    .padding(top = 12.dp),
                                            ) {
                                                BasicComponent(
                                                    title = "版本",
                                                    summary = "v" + VersionInfo.versionName +
                                                        " (" + VersionInfo.versionCode + ")",
                                                )
                                                BasicComponent(
                                                    title = "包名",
                                                    summary = "com.ashcrest.sora",
                                                )
                                                BasicComponent(
                                                    title = "系统 WebView",
                                                    summary = webViewSummary(context),
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(12.dp))
                                        }
                                    }
                                }
                            }
                            VerticalScrollBar(
                                adapter = rememberScrollBarAdapter(lazyListState),
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxSize(),
                                trackPadding = listPadding,
                                topAppBarScrollBehavior = topAppBarScrollBehavior,
                            )
                        }
                    },
                ) { measurables, constraints ->
                    val relaxed = constraints.copy(minWidth = 0, minHeight = 0)
                    val logoPlaceable = measurables[0].measure(relaxed)
                    if (logoHeightPx.intValue != logoPlaceable.height) {
                        logoHeightPx.intValue = logoPlaceable.height
                    }
                    val listPlaceable = measurables[1].measure(relaxed)
                    val width = constraints.constrainWidth(maxOf(logoPlaceable.width, listPlaceable.width))
                    val height = constraints.constrainHeight(maxOf(logoPlaceable.height, listPlaceable.height))
                    layout(width, height) {
                        logoPlaceable.placeRelative(0, 0)
                        listPlaceable.placeRelative(0, 0)
                    }
                }
            }
        }

        LicensesDialog(
            show = showLicenses,
            backdrop = samplingBackdrop,
            onDismiss = { showLicenses = false },
        )
    }
}

@Composable
private fun EndValue(text: String) {
    Text(
        text = text,
        fontSize = MiuixTheme.textStyles.body2.fontSize,
        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
    )
}

@Composable
private fun LicensesDialog(
    show: Boolean,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
) {
    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = "第三方许可",
        summary = "Sora 使用的开源组件及其许可证",
    ) {
        Column {
            LICENSES.forEach { (name, license) ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    BasicComponent(
                        modifier = Modifier.fillMaxWidth(),
                        title = name,
                        summary = license,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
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

private val LICENSES = listOf(
    "Kotlin / Kotlin Coroutines" to "Apache-2.0",
    "Jetpack Compose / AndroidX" to "Apache-2.0",
    "Compose Miuix" to "Apache-2.0",
    "Room / DataStore" to "Apache-2.0",
    "OkHttp" to "Apache-2.0",
    "Coil" to "Apache-2.0",
)

private fun webViewSummary(context: android.content.Context): String {
    val info = WebViewProvider.query(context)
    return if (info.available) {
        listOfNotNull(info.packageName, info.versionName).joinToString(" ")
    } else {
        "不可用：" + (info.error ?: "未知原因")
    }
}
