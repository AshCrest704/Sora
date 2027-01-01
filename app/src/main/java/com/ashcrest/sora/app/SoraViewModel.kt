package com.ashcrest.sora.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ashcrest.sora.SoraApplication
import com.ashcrest.sora.bookmarks.Bookmark
import com.ashcrest.sora.downloads.DownloadRecord
import com.ashcrest.sora.downloads.DownloadStatus
import com.ashcrest.sora.history.BrowserHistory
import com.ashcrest.sora.platform.downloads.DownloadManagerService
import com.ashcrest.sora.scripts.UserScript
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SoraViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SoraApplication
    private val downloadManager = DownloadManagerService(app)

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null
    private var lastWallpaperRegion: String? = null

    init {
        viewModelScope.launch {
            app.bookmarkRepository.observeAll().collect { bookmarks ->
                _uiState.update { it.copy(bookmarks = bookmarks) }
            }
        }
        viewModelScope.launch {
            app.historyRepository.observeAll().collect { history ->
                _uiState.update { it.copy(history = history) }
            }
        }
        viewModelScope.launch {
            app.downloadRepository.observeAll().collect { downloads ->
                _uiState.update { it.copy(downloads = downloads) }
                ensureDownloadPolling(downloads)
            }
        }
        viewModelScope.launch {
            app.userScriptRepository.observeAll().collect { scripts ->
                _uiState.update { it.copy(scripts = scripts) }
            }
        }
        viewModelScope.launch {
            app.preferences.settings.collect { settings ->
                _uiState.update { it.copy(settings = settings, settingsLoaded = true) }
                if (settings.bingWallpaperEnabled || settings.backgroundImageMode == 1) {
                    if (lastWallpaperRegion != settings.wallpaperRegion) {
                        lastWallpaperRegion = settings.wallpaperRegion
                        refreshWallpaper(settings.wallpaperRegion)
                    }
                }
            }
        }
    }

    fun toggleEditing() {
        _uiState.update { it.copy(editing = !it.editing) }
    }

    fun clearTransientMessage() {
        _uiState.update { it.copy(transientMessage = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(transientMessage = message) }
    }

    fun setWallpaperEnabled(enabled: Boolean) {
        viewModelScope.launch {
            app.preferences.setBingWallpaperEnabled(enabled)
            if (enabled) refreshWallpaper(_uiState.value.settings.wallpaperRegion)
        }
    }

    fun setWallpaperRegion(region: String) {
        viewModelScope.launch {
            app.preferences.setWallpaperRegion(region)
            lastWallpaperRegion = region
            refreshWallpaper(region, force = true)
        }
    }

    fun setBackgroundImageMode(mode: Int) {
        viewModelScope.launch {
            app.preferences.setBackgroundImageMode(mode)
            if (mode == 1) refreshWallpaper(_uiState.value.settings.wallpaperRegion)
        }
    }

    fun setCustomBackgroundUri(uri: String) = persist { app.preferences.setCustomBackgroundUri(uri) }

    fun refreshWallpaper(region: String = _uiState.value.settings.wallpaperRegion, force: Boolean = false) {
        if (_uiState.value.wallpaperLoading && !force) return
        viewModelScope.launch {
            _uiState.update { it.copy(wallpaperLoading = true) }
            val cache = runCatching {
                app.wallpaperRepository.load(region, forceRefresh = force)
            }.getOrNull()
            _uiState.update {
                it.copy(
                    wallpaper = cache?.current ?: it.wallpaper,
                    wallpaperLoading = false,
                )
            }
        }
    }

    fun addBookmark(
        title: String,
        url: String,
        customIconUri: String? = null,
    ) {
        val trimmedUrl = url.trim()
        if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
            showMessage("书签地址必须以 http:// 或 https:// 开头")
            return
        }
        viewModelScope.launch {
            app.bookmarkRepository.add(
                title = title,
                url = trimmedUrl,
                customIconUri = customIconUri,
            )
            showMessage("书签已添加")
        }
    }

    fun updateBookmark(bookmark: Bookmark) {
        if (!bookmark.url.startsWith("http://") && !bookmark.url.startsWith("https://")) {
            showMessage("书签地址必须以 http:// 或 https:// 开头")
            return
        }
        viewModelScope.launch {
            app.bookmarkRepository.update(bookmark)
            showMessage("书签已更新")
        }
    }

    fun deleteBookmark(bookmark: Bookmark) {
        viewModelScope.launch { app.bookmarkRepository.delete(bookmark) }
    }

    fun moveBookmark(bookmark: Bookmark, delta: Int) {
        viewModelScope.launch {
            val current = _uiState.value.bookmarks.toMutableList()
            val index = current.indexOfFirst { it.id == bookmark.id }
            val target = index + delta
            if (index < 0 || target !in current.indices) return@launch
            val moved = current.removeAt(index)
            current.add(target, moved)
            app.bookmarkRepository.reorder(current.map { it.id })
        }
    }

    fun deleteHistory(entry: BrowserHistory) {
        viewModelScope.launch { app.historyRepository.delete(entry.id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            app.historyRepository.clear()
            showMessage("历史记录已清空")
        }
    }

    fun importUserScript(source: String, sourceUrl: String? = null) {
        viewModelScope.launch {
            val script = app.userScriptRepository.import(source, sourceUrl)
            showMessage(if (script == null) "脚本解析失败：缺少 ==UserScript== 元数据" else "已导入：${script.name}")
        }
    }

    fun setUserScriptEnabled(script: UserScript, enabled: Boolean) {
        viewModelScope.launch { app.userScriptRepository.setEnabled(script, enabled) }
    }

    fun deleteUserScript(script: UserScript) {
        viewModelScope.launch {
            app.userScriptRepository.delete(script.id)
            showMessage("脚本已删除")
        }
    }

    fun updateUserScriptSource(script: UserScript, source: String) {
        viewModelScope.launch {
            val updated = app.userScriptRepository.updateSource(script, source)
            showMessage(if (updated == null) "脚本解析失败，原版本已保留" else "脚本已更新")
        }
    }

    fun cancelDownload(record: DownloadRecord) {
        viewModelScope.launch {
            record.downloadId?.let(downloadManager::cancel)
            app.downloadRepository.update(
                record.copy(
                    status = DownloadStatus.CANCELED,
                    failureReason = null,
                    localUri = null,
                )
            )
        }
    }

    fun deleteDownload(record: DownloadRecord, deleteLocalFile: Boolean = false) {
        viewModelScope.launch {
            record.downloadId?.let { id ->
                if (record.isActive) downloadManager.cancel(id)
                if (deleteLocalFile && record.status == DownloadStatus.SUCCESSFUL) {
                    val uri = downloadManager.openUri(id)
                    if (uri != null) {
                        runCatching { app.contentResolver.delete(uri, null, null) }
                    }
                }
            }
            app.downloadRepository.delete(record.id)
        }
    }

    fun openDownload(context: Context, record: DownloadRecord) {
        val downloadId = record.downloadId ?: return
        val uri = downloadManager.openUri(downloadId)
        if (uri == null) {
            showMessage("文件尚未下载完成或已被移走")
            return
        }
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, record.mimeType ?: "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            )
        }.onFailure { showMessage("没有可打开该文件的应用") }
    }

    fun shareDownload(context: Context, record: DownloadRecord) {
        val downloadId = record.downloadId ?: return
        val uri = downloadManager.openUri(downloadId)
        if (uri == null) {
            showMessage("文件尚未下载完成或已被移走")
            return
        }
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = record.mimeType ?: "*/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "分享文件"))
        }.onFailure { showMessage("没有可分享该文件的应用") }
    }

    fun setSearchEngine(id: String) = persist { app.preferences.setSearchEngine(id) }
    fun setColorMode(mode: Int) = persist { app.preferences.setColorMode(mode) }
    fun setUiScale(scale: Float) = persist { app.preferences.setUiScale(scale) }
    fun setPredictiveBackEnabled(enabled: Boolean) = persist { app.preferences.setPredictiveBackEnabled(enabled) }
    fun setSwipeBackEnabled(enabled: Boolean) = persist { app.preferences.setSwipeBackEnabled(enabled) }
    fun setMonetAccentIndex(index: Int) = persist { app.preferences.setMonetAccentIndex(index) }
    fun setMonetPaletteStyle(index: Int) = persist { app.preferences.setMonetPaletteStyle(index) }
    fun setMonetColorSpec(index: Int) = persist { app.preferences.setMonetColorSpec(index) }
    fun setMonetPureBlack(enabled: Boolean) = persist { app.preferences.setMonetPureBlack(enabled) }
    fun setWallpaperRegionPreference(region: String) = setWallpaperRegion(region)
    fun setAutoRunScripts(enabled: Boolean) = persist { app.preferences.setAutoRunScripts(enabled) }
    fun setRestoreTabs(enabled: Boolean) = persist { app.preferences.setRestoreTabs(enabled) }
    fun setBlurEnabled(enabled: Boolean) = persist { app.preferences.setBlurEnabled(enabled) }
    fun setJavaScriptEnabled(enabled: Boolean) = persist { app.preferences.setJavaScriptEnabled(enabled) }
    fun setCookieAcceptEnabled(enabled: Boolean) = persist { app.preferences.setCookieAcceptEnabled(enabled) }
    fun setThirdPartyCookiesEnabled(enabled: Boolean) = persist { app.preferences.setThirdPartyCookiesEnabled(enabled) }
    fun setHistoryEnabled(enabled: Boolean) = persist { app.preferences.setHistoryEnabled(enabled) }
    fun setDefaultStartPage(page: String) = persist { app.preferences.setDefaultStartPage(page) }

    private fun persist(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private fun ensureDownloadPolling(downloads: List<DownloadRecord>) {
        if (downloads.none { it.isActive && it.downloadId != null }) return
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                val active = _uiState.value.downloads.filter { it.isActive && it.downloadId != null }
                if (active.isEmpty()) break
                active.forEach { record ->
                    val synced = runCatching { downloadManager.sync(record) }.getOrDefault(record)
                    app.downloadRepository.update(synced)
                }
                delay(1000)
            }
        }
    }
}
