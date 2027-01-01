package com.ashcrest.sora.app

import androidx.compose.runtime.Immutable
import com.ashcrest.sora.bookmarks.Bookmark
import com.ashcrest.sora.data.preferences.SoraSettings
import com.ashcrest.sora.downloads.DownloadRecord
import com.ashcrest.sora.history.BrowserHistory
import com.ashcrest.sora.scripts.UserScript
import com.ashcrest.sora.wallpaper.BingWallpaper

enum class SoraDestination(val label: String) {
    Home("首页"),
    Bookmarks("书签"),
    History("历史"),
    Downloads("下载"),
    Settings("设置"),
}

@Immutable
data class HomeUiState(
    val bookmarks: List<Bookmark> = emptyList(),
    val history: List<BrowserHistory> = emptyList(),
    val downloads: List<DownloadRecord> = emptyList(),
    val scripts: List<UserScript> = emptyList(),
    val settings: SoraSettings = SoraSettings(),
    val wallpaper: BingWallpaper? = null,
    val wallpaperLoading: Boolean = false,
    val editing: Boolean = false,
    val transientMessage: String? = null,
    val settingsLoaded: Boolean = false,
)