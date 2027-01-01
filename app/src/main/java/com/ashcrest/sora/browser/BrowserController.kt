package com.ashcrest.sora.browser

import android.app.DownloadManager
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import com.ashcrest.sora.SoraApplication
import com.ashcrest.sora.data.preferences.SoraSettings
import com.ashcrest.sora.platform.downloads.DownloadManagerService
import com.ashcrest.sora.scripts.GmMenuCommand
import com.ashcrest.sora.scripts.ScriptRuntime
import com.ashcrest.sora.scripts.UserScript
import com.ashcrest.sora.scripts.UserScriptMatcher
import com.ashcrest.sora.util.UrlResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

data class FileChooserRequest(
    val requestId: Long,
    val tabId: Long,
    val params: WebChromeClient.FileChooserParams,
    val callback: ValueCallback<Array<Uri>>,
)

data class WebPermissionRequest(
    val requestId: Long,
    val tabId: Long,
    val request: PermissionRequest,
)

data class ExternalLinkRequest(
    val tabId: Long,
    val url: String,
)

data class ContextMenuRequest(
    val tabId: Long,
    val info: LinkContextInfo,
)

class BrowserController(private val app: SoraApplication) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val tabStore = BrowserTabStore(app)
    private val downloadService = DownloadManagerService(app)
    private val scriptClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val sessions = linkedMapOf<Long, BrowserSession>()
    private val runtimes = mutableMapOf<Long, ScriptRuntime>()
    private val lastUsedAt = mutableMapOf<Long, Long>()
    private val preparedUrls = mutableMapOf<Long, String>()
    private var nextTabId = 1L
    private var requestSequence = 1L
    private var restoreRequested = false
    private var enabledScripts: List<UserScript> = emptyList()

    private val _tabs = MutableStateFlow<List<BrowserTab>>(emptyList())
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow<Long?>(null)
    val activeTabId: StateFlow<Long?> = _activeTabId.asStateFlow()

    private val _menuCommands = MutableStateFlow<Map<Long, List<GmMenuCommand>>>(emptyMap())
    val menuCommands: StateFlow<Map<Long, List<GmMenuCommand>>> = _menuCommands.asStateFlow()

    private val _scriptLogs = MutableStateFlow<List<String>>(emptyList())
    val scriptLogs: StateFlow<List<String>> = _scriptLogs.asStateFlow()

    private val _pendingFileChooser = MutableStateFlow<FileChooserRequest?>(null)
    val pendingFileChooser: StateFlow<FileChooserRequest?> = _pendingFileChooser.asStateFlow()

    private val _pendingPermission = MutableStateFlow<WebPermissionRequest?>(null)
    val pendingPermission: StateFlow<WebPermissionRequest?> = _pendingPermission.asStateFlow()

    private val _pendingExternalLink = MutableStateFlow<ExternalLinkRequest?>(null)
    val pendingExternalLink: StateFlow<ExternalLinkRequest?> = _pendingExternalLink.asStateFlow()

    private val _pendingContextMenu = MutableStateFlow<ContextMenuRequest?>(null)
    val pendingContextMenu: StateFlow<ContextMenuRequest?> = _pendingContextMenu.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    var currentSettings: SoraSettings = SoraSettings()
        private set

    val activeSession: BrowserSession?
        get() = _activeTabId.value?.let { sessions[it] }

    init {
        scope.launch {
            app.userScriptRepository.observeAll().collect { scripts ->
                enabledScripts = scripts.filter { it.enabled }
            }
        }
    }

    fun restoreTabsIfNeeded(restoreTabs: Boolean) {
        if (restoreRequested) return
        restoreRequested = true
        if (!restoreTabs) return
        scope.launch {
            val stored = tabStore.load()
            if (stored.isEmpty() || sessions.isNotEmpty()) return@launch
            stored.forEachIndexed { index, item ->
                createSession(
                    url = item.url,
                    title = item.title,
                    isPrivate = item.isPrivate,
                    loadImmediately = false,
                    select = index == 0,
                )
            }
        }
    }

    fun updateSettings(settings: SoraSettings) {
        currentSettings = settings
        CookieManager.getInstance().setAcceptCookie(settings.cookieAcceptEnabled)
        sessions.values.forEach { it.applySettings(settings) }
    }

    fun openTab(
        url: String? = null,
        isPrivate: Boolean = false,
        select: Boolean = true,
        loadImmediately: Boolean = url != null,
    ): Long {
        return createSession(
            url = url,
            title = null,
            isPrivate = isPrivate,
            loadImmediately = loadImmediately,
            select = select,
        )
    }

    fun selectTab(id: Long) {
        if (!sessions.containsKey(id)) return
        _activeTabId.value = id
        lastUsedAt[id] = System.currentTimeMillis()
        enforceLiveWebViewLimit()
        persistTabs()
    }

    fun closeTab(id: Long) {
        val session = sessions.remove(id) ?: return
        session.destroy()
        runtimes.remove(id)?.destroy()
        lastUsedAt.remove(id)
        preparedUrls.remove(id)
        _menuCommands.update { it - id }
        _tabs.update { list -> list.filterNot { it.id == id } }
        if (_activeTabId.value == id) {
            _activeTabId.value = _tabs.value.lastOrNull()?.id
        }
        _pendingFileChooser.value?.takeIf { it.tabId == id }?.let { pending ->
            pending.callback.onReceiveValue(null)
            _pendingFileChooser.value = null
        }
        _pendingPermission.value?.takeIf { it.tabId == id }?.let { pending ->
            pending.request.deny()
            _pendingPermission.value = null
        }
        _pendingContextMenu.value?.takeIf { it.tabId == id }?.let { _pendingContextMenu.value = null }
        _pendingExternalLink.value?.takeIf { it.tabId == id }?.let { _pendingExternalLink.value = null }
        persistTabs()
    }

    fun closeAllTabs() {
        sessions.keys.toList().forEach(::closeTab)
    }

    fun navigate(input: String) {
        val resolved = UrlResolver.resolve(
            input,
            UrlResolver.SearchEngine.fromId(currentSettings.searchEngineId),
        ) ?: return
        val url = when (resolved) {
            is UrlResolver.Result.Url -> resolved.url
            is UrlResolver.Result.Search -> resolved.url
        }
        val session = activeSession
        if (session == null) {
            openTab(url = url)
        } else {
            loadUrlInSession(session, url)
        }
    }

    fun navigateToUrl(url: String) {
        val session = activeSession
        if (session == null) openTab(url = url) else loadUrlInSession(session, url)
    }

    fun goBack() = activeSession?.goBack()

    fun goForward() = activeSession?.goForward()

    fun reload() {
        val session = activeSession ?: return
        val url = session.state.value.url
        if (url.isNotBlank() && url != "about:blank") {
            prepareScripts(session, url, reset = true)
        }
        session.reload()
    }

    fun stop() = activeSession?.stop()

    /**
     * 由 AndroidView factory 调用：确保会话有 WebView，并在首次/恢复时加载原 URL。
     */
    fun obtainWebView(session: BrowserSession): WebView {
        val wasMissing = session.webView == null
        val webView = session.ensureWebView(currentSettings)
        if (wasMissing) {
            val url = session.state.value.url
            if (url.isNotBlank() && url != "about:blank") {
                prepareScripts(session, url, reset = true)
                session.loadUrl(url)
            }
        }
        lastUsedAt[session.tabId] = System.currentTimeMillis()
        return webView
    }

    fun onFileChooserResult(uris: Array<Uri>?) {
        val pending = _pendingFileChooser.value ?: return
        _pendingFileChooser.value = null
        pending.callback.onReceiveValue(uris?.takeIf { it.isNotEmpty() })
    }

    fun grantPendingWebPermission() {
        val pending = _pendingPermission.value ?: return
        _pendingPermission.value = null
        val allowed = pending.request.resources.filter {
            it == PermissionRequest.RESOURCE_VIDEO_CAPTURE ||
                it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
        }
        if (allowed.isEmpty()) {
            pending.request.deny()
        } else {
            pending.request.grant(allowed.toTypedArray())
        }
    }

    fun denyPendingWebPermission() {
        val pending = _pendingPermission.value ?: return
        _pendingPermission.value = null
        pending.request.deny()
    }

    fun confirmPendingExternalLink() {
        val pending = _pendingExternalLink.value ?: return
        _pendingExternalLink.value = null
        val scheme = runCatching { Uri.parse(pending.url).scheme?.lowercase() }.getOrNull()
        if (scheme !in setOf("mailto", "tel", "sms")) {
            _message.value = "已拒绝不安全的外部跳转。"
            return
        }
        runCatching {
            app.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(pending.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            _message.value = "没有可处理该链接的应用。"
        }
    }

    fun dismissPendingExternalLink() {
        _pendingExternalLink.value = null
    }

    fun dismissContextMenu() {
        _pendingContextMenu.value = null
    }

    fun openContextLinkInNewTab() {
        val url = _pendingContextMenu.value?.info?.url ?: return
        _pendingContextMenu.value = null
        if (url.startsWith("http://") || url.startsWith("https://")) {
            openTab(url = url)
        } else {
            _message.value = "只能在新标签页中打开 http/https 链接。"
        }
    }

    fun runScriptMenuCommand(command: GmMenuCommand) {
        runtimes[command.tabId]?.runMenuCommand(command.token, command.commandId)
    }

    fun clearScriptLogs() {
        _scriptLogs.value = emptyList()
    }

    fun clearMessage() {
        _message.value = null
    }

    fun clearBrowsingData(onComplete: (String) -> Unit = {}) {
        scope.launch {
            val succeeded = withContext(Dispatchers.IO) {
                runCatching {
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                    WebStorage.getInstance().deleteAllData()
                    WebViewDatabase.getInstance(app).clearHttpAuthUsernamePassword()
                    WebViewDatabase.getInstance(app).clearFormData()
                    WebViewDatabase.getInstance(app).clearUsernamePassword()
                }.isSuccess
            }
            onComplete(if (succeeded) "网站数据已清除" else "清除网站数据失败")
        }
    }
    fun persistTabsNow() {
        persistTabs()
    }

    fun destroy() {
        tabStore.saveNow(_tabs.value.map { StoredBrowserTab(it.url, it.title, it.isPrivate) })
        sessions.values.forEach { it.destroy() }
        sessions.clear()
        runtimes.values.forEach { it.destroy() }
        runtimes.clear()
        scope.cancel()
    }

    private fun createSession(
        url: String?,
        title: String?,
        isPrivate: Boolean,
        loadImmediately: Boolean,
        select: Boolean,
    ): Long {
        val id = nextTabId++
        val session = BrowserSession(
            context = app,
            tabId = id,
            initialUrl = url,
            isPrivate = isPrivate,
            onStateChanged = { tab ->
                _tabs.update { list -> list.map { if (it.id == tab.id) tab else it } }
            },
            onWebViewCreated = { tabId, webView ->
                runtimes[tabId]?.destroy()
                runtimes[tabId] = ScriptRuntime(
                    tabId = tabId,
                    webView = webView,
                    store = app.gmValueStore,
                    client = scriptClient,
                    onLog = { addScriptLog(it) },
                    onMenuCommandsChanged = { commands ->
                        _menuCommands.update { it + (tabId to commands) }
                    },
                )
            },
            onWebViewDestroyed = { tabId, _ ->
                runtimes.remove(tabId)?.destroy()
                _menuCommands.update { it - tabId }
                preparedUrls.remove(tabId)
            },
            onBeforeNavigate = { tabId, targetUrl ->
                sessions[tabId]?.let { prepareScripts(it, targetUrl, reset = true) }
            },
            onPageStarted = { tabId, targetUrl ->
                sessions[tabId]?.let { tabSession ->
                    if (preparedUrls[tabId] != targetUrl) {
                        prepareScripts(tabSession, targetUrl, reset = true)
                    }
                }
            },
            onPageFinished = { tabId, finalUrl, pageTitle ->
                sessions[tabId]?.let { tabSession ->
                    scope.launch {
                        if (!tabSession.isPrivate) {
                            app.historyRepository.record(
                                title = pageTitle,
                                url = finalUrl,
                                faviconUri = BrowserSession.faviconFor(finalUrl),
                                enabled = currentSettings.historyEnabled,
                            )
                        }
                        persistTabs()
                    }
                    injectScriptsForPage(tabSession, finalUrl)
                }
            },
            onSpaUrlChanged = { tabId, newUrl ->
                sessions[tabId]?.let { injectScriptsForPage(it, newUrl) }
            },
            onDownloadRequested = ::handleDownload,
            onExternalUrl = { tabId, targetUrl ->
                _pendingExternalLink.value = ExternalLinkRequest(tabId, targetUrl)
            },
            onBlockedScheme = { _, scheme ->
                _message.value = "已阻止不安全的链接协议：$scheme"
            },
            onFileChooserRequested = { tabId, params, callback ->
                _pendingFileChooser.value?.callback?.onReceiveValue(null)
                _pendingFileChooser.value = FileChooserRequest(
                    requestId = requestSequence++,
                    tabId = tabId,
                    params = params,
                    callback = callback,
                )
            },
            onPermissionRequested = { tabId, request ->
                _pendingPermission.value?.request?.deny()
                _pendingPermission.value = WebPermissionRequest(
                    requestId = requestSequence++,
                    tabId = tabId,
                    request = request,
                )
            },
            onContextMenuRequested = { tabId, info ->
                _pendingContextMenu.value = ContextMenuRequest(tabId, info)
            },
        )
        sessions[id] = session
        lastUsedAt[id] = System.currentTimeMillis()
        session.restoreStoredTitle(title)
        val initialTab = session.state.value
        _tabs.update { it + initialTab }
        if (select || _activeTabId.value == null) {
            _activeTabId.value = id
        }
        if (url != null && loadImmediately) {
            loadUrlInSession(session, url)
        }
        enforceLiveWebViewLimit()
        persistTabs()
        return id
    }

    private fun loadUrlInSession(session: BrowserSession, url: String) {
        session.ensureWebView(currentSettings)
        prepareScripts(session, url, reset = true)
        session.loadUrl(url)
        lastUsedAt[session.tabId] = System.currentTimeMillis()
        enforceLiveWebViewLimit()
    }

    private fun handleDownload(request: DownloadRequest) {
        val scheme = runCatching { Uri.parse(request.url).scheme?.lowercase() }.getOrNull()
        if (scheme != "http" && scheme != "https") {
            _message.value = "该链接由网页内部生成，暂时无法交给系统下载。"
            return
        }
        val guessedName = URLUtil.guessFileName(
            request.url,
            request.contentDisposition,
            request.mimeType,
        )
        val safeName = sanitizeFileName(guessedName)
        val cookie = CookieManager.getInstance().getCookie(request.url)
        scope.launch {
            val uniqueName = withContext(Dispatchers.IO) {
                app.downloadRepository.uniqueFileName(safeName)
            }
            val downloadId = runCatching {
                downloadService.enqueue(
                    url = request.url,
                    fileName = uniqueName,
                    mimeType = request.mimeType,
                    userAgent = request.userAgent,
                    cookie = cookie,
                    wifiOnly = false,
                )
            }.getOrNull()
            if (downloadId == null) {
                _message.value = "无法创建下载任务。"
                return@launch
            }
            app.downloadRepository.record(
                url = request.url,
                fileName = uniqueName,
                mimeType = request.mimeType,
                contentLength = request.contentLength,
                downloadId = downloadId,
            )
            _message.value = "已开始下载：$uniqueName"
        }
    }

    private fun prepareScripts(session: BrowserSession, url: String, reset: Boolean) {
        val runtime = runtimes[session.tabId] ?: return
        if (reset) runtime.resetForPage(url)
        preparedUrls[session.tabId] = url
        if (!currentSettings.autoRunUserScripts || session.isPrivate) return
        val matching = matchingScripts(url)
        if (matching.isNotEmpty()) {
            runtime.injectDocumentStart(matching)
        }
    }

    private fun injectScriptsForPage(session: BrowserSession, url: String) {
        if (!currentSettings.autoRunUserScripts || session.isPrivate) return
        val runtime = runtimes[session.tabId] ?: return
        val matching = matchingScripts(url)
        if (preparedUrls[session.tabId] != url) {
            runtime.resetForPage(url)
            preparedUrls[session.tabId] = url
            if (matching.isNotEmpty()) runtime.injectDocumentStart(matching)
        }
        if (matching.isNotEmpty()) {
            runtime.injectDocumentEnd(matching, url)
        }
    }

    private fun matchingScripts(url: String): List<UserScript> {
        if (url.isBlank() || url == "about:blank") return emptyList()
        return enabledScripts.filter { UserScriptMatcher.matches(it, url) }
    }

    private fun enforceLiveWebViewLimit() {
        val activeId = _activeTabId.value
        val inactive = sessions.values
            .filter { it.tabId != activeId && it.webView != null }
            .sortedByDescending { lastUsedAt[it.tabId] ?: 0L }
        inactive.drop(MAX_INACTIVE_LIVE_WEBVIEWS).forEach { it.destroyWebView() }
    }

    private fun persistTabs() {
        val snapshot = _tabs.value.map {
            StoredBrowserTab(url = it.url, title = it.title, isPrivate = it.isPrivate)
        }
        scope.launch {
            tabStore.save(snapshot)
        }
    }

    private fun addScriptLog(message: String) {
        _scriptLogs.update { logs -> (logs + message).takeLast(60) }
    }

    private fun sanitizeFileName(name: String): String {
        val cleaned = name
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trimEnd('.')
            .take(120)
        return cleaned.ifBlank { "download.bin" }
    }

    companion object {
        private const val MAX_INACTIVE_LIVE_WEBVIEWS = 3
    }
}
