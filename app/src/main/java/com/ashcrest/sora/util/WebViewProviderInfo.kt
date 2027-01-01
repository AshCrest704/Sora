package com.ashcrest.sora.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.webkit.WebView

/**
 * 系统 WebView Provider 能力查询：统一获取包名与版本。
 */
data class WebViewProviderInfo(
    val packageName: String?,
    val versionName: String?,
    val available: Boolean,
    val error: String? = null,
)

object WebViewProvider {

    fun query(context: Context): WebViewProviderInfo {
        return try {
            val pkg = WebView.getCurrentWebViewPackage()
                ?: return WebViewProviderInfo(null, null, false, "系统未提供 WebView Provider")
            val version = runCatching {
                pkg.versionName ?: context.packageManager
                    .getPackageInfo(pkg.packageName, 0).versionName
            }.getOrNull()
            WebViewProviderInfo(pkg.packageName, version, true)
        } catch (t: Throwable) {
            WebViewProviderInfo(null, null, false, t.message ?: t.javaClass.simpleName)
        }
    }

    fun androidApiLevel(): Int = Build.VERSION.SDK_INT
}
