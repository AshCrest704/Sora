package com.ashcrest.sora.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.SystemClock
import android.webkit.DownloadListener
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.ashcrest.sora.data.preferences.SoraSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URI

data class DownloadRequest(
    val url: String,
    val userAgent: String?,
    val contentDisposition: String?,
    val mimeType: String?,
    val contentLength: Long,
)

data class LinkContextInfo(
    val type: Int,
    val url: String,
    val imageUrl: String?,
)

/**
 * 单个标签页的 WebView 会话。
 *
 * WebView 在真正需要展示时才创建；后台标签超过上限时由 Controller 销毁 WebView 并保留标签状态，
 * 再次选中时按原 URL 恢复。Compose 重组不会重新创建实例。
 */
class BrowserSession(
    private val context: Context,
    val tabId: Long,
    initialUrl: String? = null,
    val isPrivate: Boolean = false,
    private val onStateChanged: (BrowserTab) -> Unit,
    private val onWebViewCreated: (Long, WebView) -> Unit,
    private val onWebViewDestroyed: (Long, WebView) -> Unit,
    private val onBeforeNavigate: (Long, String) -> Unit,
    private val onPageStarted: (Long, String) -> Unit,
    private val onPageFinished: (Long, String, String) -> Unit,
    private val onSpaUrlChanged: (Long, String) -> Unit,
    private val onDownloadRequested: (DownloadRequest) -> Unit,
    private val onExternalUrl: (Long, String) -> Unit,
    private val onBlockedScheme: (Long, String) -> Unit,
    private val onFileChooserRequested: (Long, WebChromeClient.FileChooserParams, ValueCallback<Array<Uri>>) -> Unit,
    private val onPermissionRequested: (Long, PermissionRequest) -> Unit,
    private val onContextMenuRequested: (Long, LinkContextInfo) -> Unit,
) {

    private val _state = MutableStateFlow(
        BrowserTab(
            id = tabId,
            url = initialUrl ?: "about:blank",
            title = if (initialUrl == null) "新标签页" else titleFromUrl(initialUrl),
            faviconUrl = initialUrl?.let(::faviconFor),
            isPrivate = isPrivate,
            isSuspended = initialUrl != null,
        )
    )
    val state: StateFlow<BrowserTab> = _state.asStateFlow()

    var webView: WebView? = null
        private set
    private var lastProgressValue = -1
    private var lastProgressAt = 0L

    fun restoreStoredTitle(title: String?) {
        if (!title.isNullOrBlank()) {
            _state.value = _state.value.copy(title = title)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun ensureWebView(settings: SoraSettings): WebView {
        webView?.let { return it }
        val view = WebView(context)
        WebViewConfiguration.apply(view, settings)
        bindCallbacks(view)
        webView = view
        update { it.copy(isSuspended = false) }
        onWebViewCreated(tabId, view)
        return view
    }

    fun applySettings(settings: SoraSettings) {
        webView?.let { WebViewConfiguration.apply(it, settings) }
    }

    fun loadUrl(url: String) {
        update { it.copy(url = url, title = titleFromUrl(url), faviconUrl = faviconFor(url), errorMessage = null) }
        webView?.loadUrl(url)
    }

    fun goBack() {
        if (webView?.canGoBack() == true) webView?.goBack()
    }

    fun goForward() {
        if (webView?.canGoForward() == true) webView?.goForward()
    }

    fun reload() {
        webView?.reload()
    }

    fun stop() {
        webView?.stopLoading()
        update { it.copy(isLoading = false) }
    }

    fun destroyWebView() {
        val current = webView ?: return
        webView = null
        onWebViewDestroyed(tabId, current)
        runCatching {
            current.stopLoading()
            current.webViewClient = WebViewClient()
            current.webChromeClient = WebChromeClient()
            current.removeAllViews()
            current.destroy()
        }
        update { it.copy(isSuspended = true, isLoading = false) }
    }

    fun destroy() {
        destroyWebView()
    }

    private fun bindCallbacks(view: WebView) {
        view.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (view !== webView) return
                val target = url.orEmpty()
                lastProgressValue = -1
                lastProgressAt = 0L
                update {
                    it.copy(
                        url = target,
                        faviconUrl = faviconFor(target),
                        isLoading = true,
                        progress = 0,
                        errorMessage = null,
                        isSecure = target.startsWith("https://"),
                    )
                }
                onPageStarted(tabId, target)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view !== webView) return
                val target = url.orEmpty()
                val title = view?.title?.takeIf { it.isNotBlank() } ?: titleFromUrl(target)
                val hadError = _state.value.errorMessage != null
                update {
                    it.copy(
                        url = target,
                        title = title,
                        faviconUrl = faviconFor(target),
                        isLoading = false,
                        progress = if (hadError) it.progress else 100,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true,
                        isSecure = target.startsWith("https://"),
                        isSuspended = false,
                    )
                }
                if (!hadError) {
                    onPageFinished(tabId, target, title)
                }
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                val current = view ?: return
                val target = url ?: return
                if (current !== webView) return
                val previous = _state.value.url
                if (target != previous) {
                    update {
                        it.copy(
                            url = target,
                            faviconUrl = faviconFor(target),
                            canGoBack = current.canGoBack(),
                            canGoForward = current.canGoForward(),
                            isSecure = target.startsWith("https://"),
                        )
                    }
                }
                if (!_state.value.isLoading) {
                    onSpaUrlChanged(tabId, target)
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (view !== webView || request?.isForMainFrame != true) return
                update {
                    it.copy(
                        isLoading = false,
                        errorMessage = webErrorText(error),
                    )
                }
            }

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                if (view !== webView) return
                handler?.cancel()
                update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "此网站的安全证书无效，Sora 已阻止访问。",
                    )
                }
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                if (view !== webView) return true
                val uri = request?.url ?: return true
                return handleUri(uri)
            }
        }

        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (view !== webView) return
                val progress = newProgress.coerceIn(0, 100)
                val now = SystemClock.uptimeMillis()
                val shouldPublish = progress == 100 ||
                    lastProgressValue < 0 ||
                    progress - lastProgressValue >= 5 ||
                    now - lastProgressAt >= 200L
                if (shouldPublish && progress != _state.value.progress) {
                    lastProgressValue = progress
                    lastProgressAt = now
                    update { it.copy(progress = progress) }
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (view !== webView || title.isNullOrBlank()) return
                update { it.copy(title = title) }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: WebChromeClient.FileChooserParams?,
            ): Boolean {
                if (webView !== this@BrowserSession.webView || filePathCallback == null || fileChooserParams == null) {
                    return false
                }
                onFileChooserRequested(tabId, fileChooserParams, filePathCallback)
                return true
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                onPermissionRequested(tabId, request)
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?,
            ): Boolean = false
        }

        view.setDownloadListener(
            DownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
                if (url.isBlank()) return@DownloadListener
                onDownloadRequested(
                    DownloadRequest(
                        url = url,
                        userAgent = userAgent,
                        contentDisposition = contentDisposition,
                        mimeType = mimetype,
                        contentLength = contentLength,
                    )
                )
            }
        )

        view.setOnLongClickListener { clicked ->
            val result = (clicked as? WebView)?.hitTestResult ?: return@setOnLongClickListener false
            val type = result.type
            val url = result.extra?.takeIf { it.isNotBlank() }
            if (url == null) return@setOnLongClickListener false
            when (type) {
                WebView.HitTestResult.ANCHOR_TYPE,
                WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                    onContextMenuRequested(tabId, LinkContextInfo(type, url, null))
                    true
                }

                WebView.HitTestResult.IMAGE_TYPE,
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
                WebView.HitTestResult.IMAGE_ANCHOR_TYPE -> {
                    onContextMenuRequested(tabId, LinkContextInfo(type, url, url))
                    true
                }

                else -> false
            }
        }
    }

    private fun handleUri(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase().orEmpty()
        return when (scheme) {
            "http", "https", "about" -> {
                onBeforeNavigate(tabId, uri.toString())
                false
            }

            "mailto", "tel", "sms" -> {
                onExternalUrl(tabId, uri.toString())
                true
            }

            else -> {
                onBlockedScheme(tabId, scheme.ifBlank { "未知" })
                true
            }
        }
    }

    private fun update(transform: (BrowserTab) -> BrowserTab) {
        val next = transform(_state.value)
        _state.value = next
        onStateChanged(next)
    }

    private fun webErrorText(error: WebResourceError?): String {
        return when (error?.errorCode) {
            WebViewClient.ERROR_HOST_LOOKUP -> "无法解析服务器地址，请检查网络连接。"
            WebViewClient.ERROR_CONNECT -> "无法连接到服务器。"
            WebViewClient.ERROR_TIMEOUT -> "连接超时，请稍后重试。"
            WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> "安全连接建立失败。"
            WebViewClient.ERROR_BAD_URL -> "网址格式无效。"
            WebViewClient.ERROR_UNSUPPORTED_SCHEME -> "不支持的网址协议。"
            WebViewClient.ERROR_TOO_MANY_REQUESTS -> "请求过于频繁，请稍后重试。"
            WebViewClient.ERROR_REDIRECT_LOOP -> "页面重定向次数过多。"
            else -> error?.description?.toString()?.takeIf { it.isNotBlank() } ?: "页面加载失败。"
        }
    }

    companion object {
        fun faviconFor(url: String): String? = runCatching {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            if ((scheme == "http" || scheme == "https") && !host.isNullOrBlank()) {
                val port = if (uri.port > 0) ":${uri.port}" else ""
                "$scheme://$host$port/favicon.ico"
            } else {
                null
            }
        }.getOrNull()

        fun titleFromUrl(url: String): String = runCatching {
            val uri = URI(url)
            uri.host?.removePrefix("www.")?.takeIf { it.isNotBlank() } ?: url
        }.getOrDefault(url.takeIf { it != "about:blank" } ?: "新标签页")
    }
}
