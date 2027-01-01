package com.ashcrest.sora.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun SoraPageScaffold(
    title: String,
    blurEnabled: Boolean,
    bottomPadding: Dp,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    dialogs: @Composable (Backdrop?) -> Unit = {},
    content: LazyListScope.(Backdrop?) -> Unit,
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
    val contentScrolled by remember(listState) {
        computedStateOf { listState.canScrollBackward }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            GlassTopAppBar(
                title = title,
                subtitle = subtitle,
                isContentScrolled = contentScrolled,
                backdrop = samplingBackdrop,
                scrollBehavior = scrollBehavior,
                expandable = true,
                progressiveBlur = blurEnabled,
                navigationIcon = {
                    if (onBack != null) {
                        SoraBackButton(onBack = onBack)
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
            ) {
                content(samplingBackdrop)
            }
            dialogs(samplingBackdrop)
        }
    }
}

@Composable
fun SoraGroupTitle(text: String) {
    SmallTitle(
        text = text,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
fun SoraEmptyHint(text: String) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 32.dp),
    )
}

@Composable
fun SoraBackButton(
    label: String = "返回",
    onBack: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    GlassIconButton(onClick = onBack) {
        Symbol(
            symbol = MiuixIcons.Symbol.ChevronBackward,
            contentDescription = label,
            modifier = Modifier
                .size(28.dp)
                .graphicsLayer {
                    scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                },
            tint = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun SoraActionButton(
    symbol: VariableSymbol,
    label: String,
    onClick: () -> Unit,
) {
    GlassIconButton(onClick = onClick) {
        Symbol(
            symbol = symbol,
            contentDescription = label,
            modifier = Modifier.size(28.dp),
            tint = MiuixTheme.colorScheme.onSurface,
        )
    }
}
