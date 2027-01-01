package com.ashcrest.sora.app

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ashcrest.sora.bookmarks.BookmarksScreen
import com.ashcrest.sora.downloads.DownloadsScreen
import com.ashcrest.sora.history.HistoryScreen
import com.ashcrest.sora.home.HomeScreen
import com.ashcrest.sora.settings.SettingsScreen
import com.ashcrest.sora.util.UrlResolver
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Bookmark
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.HomeButton
import top.yukonga.miuix.kmp.icon.symbol.BrowsingHistory
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SoraApp(
    state: HomeUiState,
    viewModel: SoraViewModel,
    onOpenUrl: (String) -> Unit,
    onClearWebsiteData: () -> Unit,
) {
    var destination by rememberSaveable { mutableStateOf(SoraDestination.Home) }
    val context = LocalContext.current

    LaunchedEffect(state.transientMessage) {
        val text = state.transientMessage ?: return@LaunchedEffect
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        viewModel.clearTransientMessage()
    }

    SoraTheme(darkTheme = false, smoothCorners = state.settings.smoothCorners) {
        val surface = MiuixTheme.colorScheme.surface
        val blurActive = state.settings.blurEnabled
        val page: LayerBackdrop? = if (blurActive) rememberLayerBackdrop(backgroundColor = surface) else null
        val behindRail: LayerBackdrop? = if (blurActive) rememberLayerBackdrop() else null
        val bars: LayerBackdrop? = if (blurActive) rememberLayerBackdrop(backgroundColor = surface) else null
        val railState = rememberGlassNavigationRailState(initialExpanded = false)

        val navigationItems = remember {
            listOf(
                GlassNavigationItem(MiuixIcons.Symbol.HomeButton.toImageVector(), SoraDestination.Home.label),
                GlassNavigationItem(MiuixIcons.Symbol.Bookmark.toImageVector(), SoraDestination.Bookmarks.label),
                GlassNavigationItem(MiuixIcons.Symbol.BrowsingHistory.toImageVector(), SoraDestination.History.label),
                GlassNavigationItem(MiuixIcons.Symbol.Download.toImageVector(), SoraDestination.Downloads.label),
                GlassNavigationItem(MiuixIcons.Symbol.Settings.toImageVector(), SoraDestination.Settings.label),
            )
        }

        val onSearch: (String) -> Unit = { input ->
            val resolved = UrlResolver.resolve(
                input,
                UrlResolver.SearchEngine.fromId(state.settings.searchEngineId),
            )
            val url = when (resolved) {
                is UrlResolver.Result.Url -> resolved.url
                is UrlResolver.Result.Search -> resolved.url
                null -> null
            }
            if (url != null) onOpenUrl(url)
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            val bottomInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues()
            val pageBottomPadding = if (wide) 24.dp else 104.dp

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(surface)
                    .then(if (page != null) Modifier.layerBackdrop(page) else Modifier)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (behindRail != null) Modifier.layerBackdrop(behindRail) else Modifier)
                        .padding(start = if (wide) 88.dp else 0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (bars != null) Modifier.layerBackdrop(bars) else Modifier)
                    ) {
                        when (destination) {
                            SoraDestination.Home -> HomeScreen(
                                state = state,
                                wide = wide,
                                bottomBarHeight = if (wide) 0.dp else 96.dp,
                                onSearch = onSearch,
                                onOpenBookmark = { onOpenUrl(it.url) },
                                onEditBookmarks = viewModel::toggleEditing,
                                onAddBookmark = viewModel::addBookmark,
                                onDeleteBookmark = viewModel::deleteBookmark,
                                onMoveBookmark = viewModel::moveBookmark,
                            )

                            SoraDestination.Bookmarks -> BookmarksScreen(
                                bookmarks = state.bookmarks,
                                blurEnabled = blurActive,
                                bottomPadding = pageBottomPadding,
                                onOpenUrl = onOpenUrl,
                                onAdd = viewModel::addBookmark,
                                onUpdate = viewModel::updateBookmark,
                                onDelete = viewModel::deleteBookmark,
                            )

                            SoraDestination.History -> HistoryScreen(
                                history = state.history,
                                blurEnabled = blurActive,
                                bottomPadding = pageBottomPadding,
                                onOpenUrl = onOpenUrl,
                                onDelete = viewModel::deleteHistory,
                                onClear = viewModel::clearHistory,
                            )

                            SoraDestination.Downloads -> DownloadsScreen(
                                downloads = state.downloads,
                                blurEnabled = blurActive,
                                bottomPadding = pageBottomPadding,
                                onOpen = { viewModel.openDownload(context, it) },
                                onShare = { viewModel.shareDownload(context, it) },
                                onCancel = viewModel::cancelDownload,
                                onDelete = { viewModel.deleteDownload(it, deleteLocalFile = false) },
                            )

                            SoraDestination.Settings -> SettingsScreen(
                                state = state,
                                bottomPadding = pageBottomPadding,
                                onOpenUrl = onOpenUrl,
                                onClearWebsiteData = onClearWebsiteData,
                                onSetSearchEngine = viewModel::setSearchEngine,
                                onSetWallpaperEnabled = viewModel::setWallpaperEnabled,
                                onSetWallpaperRegion = viewModel::setWallpaperRegionPreference,
                                onSetBlurEnabled = viewModel::setBlurEnabled,
                                onSetSmoothCorners = viewModel::setSmoothCorners,
                                onSetRestoreTabs = viewModel::setRestoreTabs,
                                onSetJavaScriptEnabled = viewModel::setJavaScriptEnabled,
                                onSetCookieAcceptEnabled = viewModel::setCookieAcceptEnabled,
                                onSetThirdPartyCookiesEnabled = viewModel::setThirdPartyCookiesEnabled,
                                onSetHistoryEnabled = viewModel::setHistoryEnabled,
                                onSetAutoRunScripts = viewModel::setAutoRunScripts,
                                onClearHistory = viewModel::clearHistory,
                                onImportScript = viewModel::importUserScript,
                                onSetScriptEnabled = viewModel::setUserScriptEnabled,
                                onDeleteScript = viewModel::deleteUserScript,
                                onUpdateScriptSource = viewModel::updateUserScriptSource,
                            )
                        }
                    }
                }

                if (!wide) {
                    GlassNavigationBar(
                        items = navigationItems,
                        selectedIndex = destination.ordinal,
                        onSelect = { destination = SoraDestination.entries[it] },
                        backdrop = bars,
                        capsuleMaxWidth = GlassNavigationBarDefaults.maxWidth(navigationItems.size),
                        defaultWindowInsetsPadding = false,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp)
                            .padding(bottom = bottomInset.calculateBottomPadding() + 12.dp),
                    )
                }
            }

            if (wide) {
                GlassNavigationRail(
                    items = navigationItems,
                    selectedIndex = destination.ordinal,
                    onSelect = { destination = SoraDestination.entries[it] },
                    state = railState,
                    backdrop = behindRail,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)),
                    defaultWindowInsetsPadding = false,
                )
            }
        }
    }
}