package com.ashcrest.sora.browser

data class BrowserTab(
    val id: Long,
    val url: String = "about:blank",
    val title: String = "新标签页",
    val faviconUrl: String? = null,
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = false,
    val isPrivate: Boolean = false,
    val isSuspended: Boolean = false,
    val errorMessage: String? = null,
)
