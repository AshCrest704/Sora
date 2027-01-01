package com.ashcrest.sora.util

import com.ashcrest.sora.BuildConfig

object VersionInfo {
    val versionName: String get() = BuildConfig.VERSION_NAME
    val versionCode: Int get() = BuildConfig.VERSION_CODE
}
