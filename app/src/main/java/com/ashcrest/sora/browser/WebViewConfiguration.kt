package com.ashcrest.sora.browser

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import com.ashcrest.sora.data.preferences.SoraSettings

/**
 * 系统 WebView 统一配置：安全边界优先，不伪造 UA，不暴露高权限 JS Bridge。
 */
object WebViewConfiguration {

    @SuppressLint("SetJavaScriptEnabled")
    fun apply(webView: WebView, settings: SoraSettings) {
        val webSettings = webView.settings
        webSettings.javaScriptEnabled = settings.javaScriptEnabled
        webSettings.domStorageEnabled = true
        webSettings.databaseEnabled = true
        webSettings.loadsImagesAutomatically = true
        webSettings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        webSettings.allowFileAccess = false
        webSettings.allowContentAccess = false
        webSettings.allowFileAccessFromFileURLs = false
        webSettings.allowUniversalAccessFromFileURLs = false
        webSettings.javaScriptCanOpenWindowsAutomatically = false
        webSettings.setSupportMultipleWindows(false)
        webSettings.builtInZoomControls = true
        webSettings.displayZoomControls = false
        webSettings.useWideViewPort = true
        webSettings.loadWithOverviewMode = true
        webSettings.cacheMode = WebSettings.LOAD_DEFAULT
        webSettings.mediaPlaybackRequiresUserGesture = true
        webSettings.safeBrowsingEnabled = true
        webView.isVerticalScrollBarEnabled = true
        webView.isHorizontalScrollBarEnabled = false
        webView.overScrollMode = WebView.OVER_SCROLL_IF_CONTENT_SCROLLS
        CookieManager.getInstance().setAcceptCookie(settings.cookieAcceptEnabled)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, settings.thirdPartyCookiesEnabled)
    }
}
