package com.ashcrest.sora.wallpaper

import kotlinx.serialization.Serializable

@Serializable
data class BingWallpaper(
    val url: String,
    val title: String = "",
    val copyright: String = "",
    val date: String = "",
    val region: String = "",
    val localPath: String = "",
)

@Serializable
data class BingWallpaperCache(
    val current: BingWallpaper? = null,
    val previous: BingWallpaper? = null,
    val fetchedAt: Long = 0,
)
