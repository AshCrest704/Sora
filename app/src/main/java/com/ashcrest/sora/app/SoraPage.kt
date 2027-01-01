package com.ashcrest.sora.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun SoraPageScaffold(
    title: String,
    blurEnabled: Boolean,
    bottomPadding: Dp,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    dialogs: @Composable (Backdrop?) -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val surface = MiuixTheme.colorScheme.surface
    val backdrop = rememberLayerBackdrop(backgroundColor = surface)
    val samplingBackdrop: Backdrop? = if (blurEnabled) backdrop else null
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val layoutDirection = LocalLayoutDirection.current
    val onOffsetChanged: (Float) -> Unit = remember(scrollBehavior) {
        { scrollBehavior.state.overscrollOffset = it }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            GlassTopAppBar(
                title = title,
                backdrop = samplingBackdrop,
                scrollBehavior = scrollBehavior,
                expandable = false,
                navigationIcon = {
                    if (onBack != null) {
                        TextButton(text = "返回", onClick = onBack)
                    }
                },
                actions = actions,
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurEnabled) Modifier.layerBackdrop(backdrop) else Modifier)
                    .background(surface)
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = onOffsetChanged)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                overscrollEffect = null,
                contentPadding = PaddingValues(
                    start = innerPadding.calculateStartPadding(layoutDirection) + 12.dp,
                    top = innerPadding.calculateTopPadding(),
                    end = innerPadding.calculateEndPadding(layoutDirection) + 12.dp,
                    bottom = bottomPadding + 24.dp,
                ),
                content = content,
            )
            dialogs(samplingBackdrop)
        }
    }
}
