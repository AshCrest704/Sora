package com.ashcrest.sora.home

import android.net.Uri
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.ashcrest.sora.R
import com.ashcrest.sora.app.HomeUiState
import com.ashcrest.sora.bookmarks.Bookmark
import com.ashcrest.sora.bookmarks.BookmarkEditorDialog
import com.ashcrest.sora.bookmarks.IconSource
import com.ashcrest.sora.bookmarks.iconSource
import com.ashcrest.sora.bookmarks.monogram
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun HomeScreen(
    state: HomeUiState,
    wide: Boolean,
    bottomBarHeight: Dp,
    wallpaperLayer: androidx.compose.runtime.MutableState<WallpaperLayer>,
    onSearch: (String) -> Unit,
    onOpenBookmark: (Bookmark) -> Unit,
    onEditBookmarks: () -> Unit,
    onAddBookmark: (title: String, url: String, customIconUri: String?) -> Unit,
    onDeleteBookmark: (Bookmark) -> Unit,
    onMoveBookmark: (Bookmark, Int) -> Unit,
) {
    val surface = MiuixTheme.colorScheme.surface
    val wallpaper = state.wallpaper
    val backgroundMode = state.settings.backgroundImageMode
    val customBackgroundUri = state.settings.customBackgroundUri
    val backgroundModel: Any? = when (backgroundMode) {
        1 -> wallpaper?.let { wp ->
            val local = wp.localPath.takeIf { it.isNotBlank() }
                ?.let { path -> java.io.File(path) }
                ?.takeIf { it.exists() && it.length() > 0 }
            local ?: wp.url
        }
        2 -> customBackgroundUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
        else -> null
    }
    val showWallpaper = backgroundModel != null
    val shaderSupported = remember { isRuntimeShaderSupported() }
    val blurActive = state.settings.blurEnabled && shaderSupported
    val contentBackdrop = rememberLayerBackdrop()
    val scrollState = rememberScrollState()
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    val wallpaperKey = when (backgroundMode) {
        1 -> wallpaper?.localPath?.takeIf { it.isNotBlank() } ?: wallpaper?.url.orEmpty()
        2 -> customBackgroundUri
        else -> ""
    }
    val layerKey = "$backgroundMode:$wallpaperKey"
    val displayedLayer: WallpaperLayer? = wallpaperLayer.value.takeIf { it.key.isNotEmpty() } ?: null
    LaunchedEffect(backgroundMode, wallpaper?.localPath, wallpaper?.url, customBackgroundUri) {
        val current = wallpaperLayer.value
        if (backgroundMode == 1) {
            val path = wallpaper?.localPath.orEmpty()
            if (current.key == layerKey) return@LaunchedEffect
            var bitmap: androidx.compose.ui.graphics.ImageBitmap? = null
            if (path.isNotBlank()) {
                val file = java.io.File(path)
                if (file.exists() && file.length() > 0) {
                    bitmap = withContext(Dispatchers.IO) {
                        runCatching {
                            BitmapFactory.decodeFile(path)?.asImageBitmap()
                        }.getOrNull()
                    }
                }
            }
            val model: Any? = if (bitmap != null) null else wallpaper?.url?.takeIf { it.isNotBlank() }
            wallpaperLayer.value = if (bitmap != null || model != null) {
                WallpaperLayer(key = layerKey, bitmap = bitmap, model = model)
            } else {
                WallpaperLayer(key = "", bitmap = null, model = null)
            }
        } else if (backgroundMode == 2 && backgroundModel != null) {
            if (current.key != layerKey) {
                wallpaperLayer.value = WallpaperLayer(key = layerKey, bitmap = null, model = backgroundModel)
            }
        } else {
            if (current.key.isNotEmpty()) {
                wallpaperLayer.value = WallpaperLayer(key = "", bitmap = null, model = null)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(surface),
            ) {
                Crossfade(
                    targetState = displayedLayer ?: EmptyWallpaperLayer,
                    animationSpec = tween(durationMillis = 800),
                    label = "homeWallpaper",
                ) { layer ->
                    if (layer.bitmap != null) {
                        Image(
                            bitmap = layer.bitmap,
                            contentDescription = "Bing 每日壁纸",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (layer.model != null) {
                        AsyncImage(
                            model = layer.model,
                            contentDescription = if (backgroundMode == 1) "Bing 每日壁纸" else "背景图像",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .verticalScroll(scrollState, overscrollEffect = null)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(bottom = bottomBarHeight + 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(if (wide) 56.dp else 38.dp))
                SoraLogo()
                Spacer(Modifier.height(22.dp))
                SearchBox(wide = wide, onSearch = onSearch)
                Spacer(Modifier.height(26.dp))
                BookmarkSection(
                    state = state,
                    wide = wide,
                    overWallpaper = showWallpaper,
                    onOpenBookmark = onOpenBookmark,
                    onEditBookmarks = onEditBookmarks,
                    onRequestAdd = { showAddDialog = true },
                    onDeleteBookmark = onDeleteBookmark,
                    onMoveBookmark = onMoveBookmark,
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onEditBookmarks,
                    cornerRadius = 50.dp,
                    minWidth = 96.dp,
                    minHeight = 40.dp,
                    colors = ButtonDefaults.buttonColors(
                        color = if (showWallpaper) Color.Black.copy(alpha = 0.34f)
                        else MiuixTheme.colorScheme.secondaryContainer,
                        contentColor = if (showWallpaper) Color.White
                        else MiuixTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Text(
                        text = if (state.editing) "完成" else "编辑",
                        style = MiuixTheme.textStyles.button,
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        if (showWallpaper && blurActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBarHeight + 12.dp)
                    .align(Alignment.TopCenter)
                    .progressiveTextureBlur(
                        backdrop = contentBackdrop,
                        shape = RoundedCornerShape(0.dp),
                        blurRadius = 20f,
                        gradient = ProgressiveBlur.Top,
                    )
            )
        }
    }
    BookmarkEditorDialog(
        show = showAddDialog,
        bookmark = null,
        backdrop = contentBackdrop.takeIf { blurActive },
        onDismiss = { showAddDialog = false },
        onSave = { title, url, icon -> onAddBookmark(title, url, icon) },
    )
}

@Composable
private fun SoraLogo() {
    Image(
        painter = painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = "Sora",
        modifier = Modifier.size(108.dp),
    )
}

@Composable
private fun SearchBox(
    wide: Boolean,
    onSearch: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val maxWidth = if (wide) 560.dp else 640.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (wide) 32.dp else 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth),
            label = "搜索或输入网址",
            useLabelAsPlaceholder = true,
            singleLine = true,
            cornerRadius = 24.dp,
            insideMargin = DpSize(16.dp, 14.dp),
            colors = TextFieldDefaults.textFieldColors(
                backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                labelColor = MiuixTheme.colorScheme.onSurfaceSecondary,
                borderColor = MiuixTheme.colorScheme.primary,
            ),
            leadingIcon = {
                Icon(
                    imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                    contentDescription = "搜索",
                    modifier = Modifier.size(22.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                if (query.isNotBlank()) onSearch(query)
            }),
        )
    }
}

@Composable
private fun BookmarkSection(
    state: HomeUiState,
    wide: Boolean,
    overWallpaper: Boolean,
    onOpenBookmark: (Bookmark) -> Unit,
    onEditBookmarks: () -> Unit,
    onRequestAdd: () -> Unit,
    onDeleteBookmark: (Bookmark) -> Unit,
    onMoveBookmark: (Bookmark, Int) -> Unit,
) {
    val columns = if (wide) 6 else 4
    val bookmarks = state.bookmarks
    val rowHeight = if (state.editing) 132.dp else 92.dp
    val gridHeight = rowHeight * ((bookmarks.size + columns - 1) / columns)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (wide) 32.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (bookmarks.isEmpty()) {
            Text(
                text = "还没有书签，点击下方“编辑”添加",
                style = MiuixTheme.textStyles.body2,
                color = if (overWallpaper) Color.White else MiuixTheme.colorScheme.onSurfaceSecondary,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (overWallpaper) {
                            Modifier
                                .squircleClip(24.dp)
                                .background(Color.Black.copy(alpha = 0.28f))
                                .padding(horizontal = 4.dp, vertical = 8.dp)
                        } else {
                            Modifier
                        }
                    ),
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridHeight),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    userScrollEnabled = false,
                ) {
                    items(bookmarks, key = { it.id }) { bookmark ->
                        BookmarkTile(
                            bookmark = bookmark,
                            editing = state.editing,
                            overWallpaper = overWallpaper,
                            onClick = { onOpenBookmark(bookmark) },
                            onDelete = { onDeleteBookmark(bookmark) },
                            onMoveUp = { onMoveBookmark(bookmark, -1) },
                            onMoveDown = { onMoveBookmark(bookmark, 1) },
                        )
                    }
                }
            }
        }
        if (state.editing) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onRequestAdd,
                cornerRadius = 50.dp,
                minWidth = 104.dp,
                minHeight = 36.dp,
                colors = ButtonDefaults.buttonColors(
                    color = MiuixTheme.colorScheme.primary,
                    contentColor = MiuixTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(text = "添加书签", style = MiuixTheme.textStyles.button)
            }
        }
    }
}

@Composable
private fun BookmarkTile(
    bookmark: Bookmark,
    editing: Boolean,
    overWallpaper: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val tint = if (overWallpaper) Color.White else MiuixTheme.colorScheme.onSurface
    val tileColor = if (overWallpaper) Color.Transparent else MiuixTheme.colorScheme.surface
    var iconFailed by remember(bookmark.id, bookmark.customIconUri, bookmark.faviconUri) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .squircleClip(16.dp)
            .background(tileColor)
            .clickable(enabled = !editing, onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(42.dp),
            contentAlignment = Alignment.Center,
        ) {
            val source = bookmark.iconSource()
            when (source) {
                is IconSource.Custom -> BookmarkImage(
                    model = source.uri,
                    onFailed = { iconFailed = true },
                )

                is IconSource.Favicon -> BookmarkImage(
                    model = source.uri,
                    onFailed = { iconFailed = true },
                )

                is IconSource.Monogram -> MonogramIcon(source.text, tint)
            }
            if (iconFailed) {
                MonogramIcon(bookmark.monogram(), tint)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = bookmark.title,
            color = tint,
            style = MiuixTheme.textStyles.body2.copy(
                shadow = if (overWallpaper) Shadow(Color.Black.copy(alpha = 0.75f), blurRadius = 4f) else null,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (editing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                SmallAction("↑", onMoveUp)
                SmallAction("↓", onMoveDown)
                SmallAction("删", onDelete)
            }
        } else {
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun BookmarkImage(
    model: String,
    onFailed: () -> Unit,
) {
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        onError = { onFailed() },
        modifier = Modifier
            .size(32.dp)
            .squircleClip(8.dp),
    )
}

@Composable
private fun MonogramIcon(text: String, tint: Color) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .squircleClip(11.dp)
            .background(
                if (tint == Color.White) Color.Black.copy(alpha = 0.32f)
                else MiuixTheme.colorScheme.secondaryContainer,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (tint == Color.White) Color.White else MiuixTheme.colorScheme.onSecondaryContainer,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SmallAction(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        cornerRadius = 50.dp,
        minWidth = 26.dp,
        minHeight = 22.dp,
        insideMargin = PaddingValues(horizontal = 5.dp, vertical = 1.dp),
        colors = ButtonDefaults.buttonColors(
            color = MiuixTheme.colorScheme.secondaryContainer,
            contentColor = MiuixTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Text(text = label, style = MiuixTheme.textStyles.body2)
    }
}
data class WallpaperLayer(
    val key: String,
    val bitmap: androidx.compose.ui.graphics.ImageBitmap?,
    val model: Any?,
)

val EmptyWallpaperLayer = WallpaperLayer(key = "", bitmap = null, model = null)